#!/usr/bin/env python3
"""Own a loopback-only backend for HTTP acceptance on the CI restored instance."""
import argparse
import json
import os
from pathlib import Path
import socket
import subprocess
import sys
import time
import urllib.error
import urllib.request

from review_db import ReviewDatabase, output_directory, review_schema

SERVER = Path(__file__).resolve().parents[1]


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def restored_url(db, schema):
    """Tie the JDBC target to the verified service's actual loopback port binding."""
    review_schema(schema)
    if not schema.endswith('_restored') or db.config['transport'] != 'container':
        raise ValueError('Only a CI service synthetic restored schema is allowed')
    db.verify()
    result = subprocess.run(['docker', 'inspect', '--format', '{{json .NetworkSettings.Ports}}',
                             db.config['container_id']], capture_output=True, text=True,
                            check=True, timeout=15)
    bindings = json.loads(result.stdout).get('3306/tcp')
    if bindings != [{'HostIp': '127.0.0.1', 'HostPort': '13391'}]:
        raise ValueError('Restore service must bind only 127.0.0.1:13391')
    if db.execute("SELECT COUNT(*) FROM information_schema.schemata WHERE schema_name='" + schema + "';") != '1':
        raise ValueError('Synthetic restored schema is missing')
    return ('jdbc:mysql://127.0.0.1:13391/' + schema
            + '?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai'
              '&allowPublicKeyRetrieval=true&useSSL=false')


def launch_settings(jar, jdbc, password):
    # A private cwd plus classpath-only configuration prevents loading a developer's
    # local configuration. Do not inherit JAVA_TOOL_OPTIONS or Spring overrides.
    env = {key: os.environ[key] for key in ('PATH', 'JAVA_HOME', 'LANG', 'TMPDIR') if key in os.environ}
    env.update(DB_URL=jdbc, DB_USERNAME='root', DB_PASSWORD=password,
               APP_AI_ENABLED='false', APP_AI_MOCK='false', APP_JOBS_ENABLED='false',
               APP_JOBS_RUN_ON_STARTUP='false', SPRING_PROFILES_ACTIVE='test')
    command = ['java', '-jar', str(jar), '--spring.config.location=classpath:/',
               '--spring.profiles.active=test', '--server.address=127.0.0.1', '--server.port=18081',
               '--spring.datasource.url=' + jdbc, '--spring.datasource.username=root',
               '--app.ai.enabled=false', '--app.ai.mock=false', '--app.jobs.enabled=false',
               '--app.jobs.run-on-startup=false']
    return command, env


def wait_ready(process, timeout=90):
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), NoRedirect())
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if process.poll() is not None:
            raise RuntimeError('Isolated restored backend exited before readiness; private log retained until cleanup')
        try:
            with opener.open('http://127.0.0.1:18081/api/health', timeout=2) as response:
                health = json.load(response)
            if health.get('success') and health.get('data', {}).get('db') == 'up':
                if health['data'].get('ai') != 'disabled':
                    raise RuntimeError('Restored backend must have AI disabled')
                # Never accept a stale health response after the owned child died.
                if process.poll() is not None:
                    raise RuntimeError('Owned restored backend exited during readiness')
                return
        except (urllib.error.URLError, TimeoutError, json.JSONDecodeError):
            pass
        time.sleep(0.25)
    raise RuntimeError('Isolated restored backend readiness timed out')


def stop(process):
    if process.poll() is None:
        process.terminate()
        try:
            process.wait(timeout=15)
        except subprocess.TimeoutExpired:
            process.kill()
            process.wait(timeout=10)


def run(config, schema, actors, output, jar):
    db = ReviewDatabase(config)
    jdbc = restored_url(db, schema)
    output = output_directory(output)
    jar = Path(jar).resolve(strict=True)
    # Reject an occupied port before starting or sending any synthetic sessions.
    with socket.socket() as probe:
        probe.bind(('127.0.0.1', 18081))
    command, env = launch_settings(jar, jdbc, db.config['password'])
    log_path = output / 'restored-backend.log'
    with open(os.open(log_path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600), 'wb') as log:
        process = subprocess.Popen(command, cwd=output, env=env, stdout=log, stderr=subprocess.STDOUT)
        try:
            wait_ready(process)
            subprocess.run([sys.executable, str(SERVER / 'scripts/accept_restored_api.py'),
                            '--base-url', 'http://127.0.0.1:18081', '--restore-config', str(Path(config).resolve()),
                            '--schema', schema, '--actors-file', str(Path(actors).resolve()),
                            '--output-dir', str(output)], check=True, timeout=180,
                           env={**env, 'GITHUB_ACTIONS': 'true'}, cwd=output)
        finally:
            stop(process)
    print('Restored HTTP acceptance completed; owned backend stopped')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--restore-config', required=True)
    parser.add_argument('--schema', required=True)
    parser.add_argument('--actors-file', required=True)
    parser.add_argument('--output-dir', required=True)
    parser.add_argument('--jar', required=True)
    args = parser.parse_args()
    run(args.restore_config, args.schema, args.actors_file, args.output_dir, args.jar)


if __name__ == '__main__':
    try:
        main()
    except Exception:
        # Do not echo subprocess arguments, HTTP bodies, configuration or sessions.
        print('Restored HTTP acceptance failed; private diagnostics will be cleaned by CI', file=sys.stderr)
        sys.exit(1)
