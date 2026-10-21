"""Strict transport and identity checks for synthetic, disposable database rehearsals.

This is not a production backup tool. Native sockets must belong to a temporary
datadir. Container access is limited to explicitly named GitHub Actions services.
"""
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile

REPO = Path(__file__).resolve().parents[2]


def private_json(path, value):
    with open(os.open(path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600), 'w') as stream:
        json.dump(value, stream, ensure_ascii=False)


def review_schema(name):
    if not re.fullmatch(r'medical_valley_review_[a-z0-9_]{1,30}', name):
        raise ValueError('Explicit medical_valley_review_* schema required')
    return name


def output_directory(path):
    path = Path(path).resolve()
    if path.is_relative_to(REPO):
        raise ValueError('Private dump/config output must remain outside the repository')
    path.mkdir(parents=True, exist_ok=True, mode=0o700)
    if path.stat().st_mode & 0o077:
        raise ValueError('Private rehearsal output directory must have mode 700')
    return path


class ReviewDatabase:
    def __init__(self, path):
        path = Path(path)
        if path.stat().st_mode & 0o077:
            raise ValueError('Database configuration must have mode 600')
        self.config = json.loads(path.read_text())
        c = self.config
        if not isinstance(c.get('password'), str) or c.get('username') != 'root':
            raise ValueError('Explicit disposable-instance root credentials required')
        if not re.fullmatch(r'9\.\d+\.', c.get('version_prefix', '')):
            raise ValueError('Explicit expected MySQL version prefix required')
        self.prefix = []
        self.flags = ['--no-defaults', '--no-login-paths', '--user=root']
        if c.get('transport') == 'socket':
            socket, data = Path(c['socket']).resolve(), Path(c['datadir']).resolve()
            temporary = {Path(tempfile.gettempdir()).resolve(), Path('/tmp').resolve()}
            if (not any(data.is_relative_to(root) for root in temporary) or socket.parent != data.parent
                    or not socket.is_socket() or not 1024 <= c['port'] <= 65535 or c['port'] == 3306):
                raise ValueError('Verified temporary socket/datadir and independent port required')
            self.flags += ['--protocol=SOCKET', '--socket=' + str(socket)]
            self.mysql = c.get('mysql') or shutil.which('mysql') or '/usr/local/mysql/bin/mysql'
            self.mysqldump = c.get('mysqldump') or shutil.which('mysqldump') or '/usr/local/mysql/bin/mysqldump'
        elif c.get('transport') == 'container':
            if (os.environ.get('GITHUB_ACTIONS') != 'true'
                    or not re.fullmatch(r'[a-f0-9]{12,64}', c.get('container_id', ''))
                    or not re.fullmatch(r'mysql:9\.\d+(?:\.\d+)?', c.get('image', ''))):
                raise ValueError('Only explicitly identified GitHub Actions MySQL service containers are allowed')
            self.prefix = ['docker', 'exec', '-i', '--env', 'MYSQL_PWD', c['container_id']]
            self.flags += ['--protocol=TCP', '--host=127.0.0.1', '--port=3306']
            self.mysql, self.mysqldump = 'mysql', 'mysqldump'
        else:
            raise ValueError('Only temporary native sockets or CI service containers are supported')

    def command(self, dump=False):
        return self.prefix + [self.mysqldump if dump else self.mysql] + self.flags

    def run(self, command, *, data=None, stdout=subprocess.PIPE):
        env = os.environ.copy()
        env['MYSQL_PWD'] = self.config['password']
        result = subprocess.run(command, input=data, stdout=stdout, stderr=subprocess.PIPE,
                                env=env, timeout=60)
        if result.returncode:
            # SQL errors can echo INSERTs containing sessions or password hashes.
            raise RuntimeError('Disposable MySQL command failed; no SQL/credentials echoed')
        return result.stdout

    def execute(self, sql, schema=None):
        args = self.command() + ['--batch', '--raw', '--skip-column-names', '--default-character-set=utf8mb4']
        if schema:
            args += ['--database=' + review_schema(schema)]
        return self.run(args, data=sql.encode()).decode().strip()

    def verify(self):
        c = self.config
        if c['transport'] == 'container':
            image = subprocess.run(['docker', 'inspect', '--format', '{{.Config.Image}}', c['container_id']],
                                   capture_output=True, text=True, check=True, timeout=15).stdout.strip()
            if image != c['image']:
                raise ValueError('CI container image does not match the declared review service')
        values = self.execute('SELECT @@version,@@port,@@datadir,@@socket,@@server_uuid,@@gtid_mode;').split('\t')
        version, port, data, socket, server_uuid, gtid = values
        if (not version.startswith(c['version_prefix']) or int(port) != c['port']
                or Path(data).as_posix().rstrip('/') != Path(c['datadir']).as_posix().rstrip('/')
                or (c['transport'] == 'socket' and Path(socket).resolve() != Path(c['socket']).resolve())):
            raise ValueError('Actual instance identity differs from the verified target')
        return {'version': version, 'port': int(port), 'uuid': server_uuid, 'gtid': gtid}

    def fresh_schema(self, schema):
        review_schema(schema)
        if self.execute(f"SELECT COUNT(*) FROM information_schema.schemata WHERE schema_name='{schema}';") != '0':
            raise ValueError('Refusing to reuse an existing rehearsal schema')
        self.execute(f'CREATE DATABASE `{schema}` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;')

    def dump(self, schema, path):
        args = self.command(dump=True) + [
            '--single-transaction', '--quick', '--routines', '--triggers', '--hex-blob',
            '--set-gtid-purged=OFF', '--no-tablespaces', '--skip-add-locks',
            '--default-character-set=utf8mb4', review_schema(schema),
        ]
        with open(os.open(path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600), 'wb') as stream:
            self.run(args, stdout=stream)


def schema_snapshot(db, schema):
    """Hash all column bytes, not just counts; generated columns and BLOBs included."""
    import hashlib
    snapshot = {}
    for table in db.execute('SHOW TABLES;', schema).splitlines():
        if not re.fullmatch(r'mv_[a-z0-9_]+', table):
            raise ValueError('Unexpected table in the synthetic schema')
        fields = db.execute(f'SHOW COLUMNS FROM `{table}`;', schema).splitlines()
        names = [row.split('\t')[0] for row in fields]
        expression = ','.join(f'IF(`{name}` IS NULL,NULL,HEX(CAST(`{name}` AS BINARY)))' for name in names)
        rows = sorted(db.execute(f'SELECT JSON_ARRAY({expression}) FROM `{table}`;', schema).splitlines())
        ddl = db.execute(f'SHOW CREATE TABLE `{table}`;', schema).split('\t', 1)[1]
        # mysqldump makes column character sets explicit on restore. The named
        # collation already determines that same character set; normalize only this redundancy.
        ddl = re.sub(r' CHARACTER SET (\w+)(?= COLLATE \1_)', '', ddl)
        snapshot[table] = {'rows': len(rows), 'dataSHA256': hashlib.sha256('\n'.join(rows).encode()).hexdigest(),
                           'ddlSHA256': hashlib.sha256(ddl.encode()).hexdigest()}
    return snapshot
