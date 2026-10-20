#!/usr/bin/env python3
"""Record candidate artifact hashes and source identity without uploading private files."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import stat
import zipfile


def safe_artifact_path(name):
    # Inspect each component, not just the beginning/end of the full relative path.
    parts = name.rstrip('/').split('/')
    if not parts or any(not part or part in ('.', '..') or part.startswith('.') for part in parts) or '\\' in name:
        raise ValueError('Unsafe or hidden candidate artifact path')
    basename = parts[-1].lower()
    if (re.fullmatch(r'application[-.]local\.(yml|yaml|properties)', basename)
            or basename.endswith(('.local.yml', '.local.yaml', '.local.properties', '.sql', '.dump', '.log', '.pem', '.key', '.p12', '.pfx'))
            or any(part.lower() in ('backups', 'logs') for part in parts)):
        raise ValueError('Private configuration, backup or key must not be packaged')


def manifest(kind, artifact, commit):
    if not re.fullmatch(r'[a-f0-9]{40}', commit):
        raise ValueError('Full source commit SHA required')
    artifact = Path(artifact)
    if kind not in ('server', 'web'):
        raise ValueError('Unknown candidate artifact kind')
    if artifact.is_symlink():
        raise ValueError('Candidate artifact must not be a symlink')
    if kind == 'server':
        with zipfile.ZipFile(artifact) as archive:
            names = archive.namelist()
            if len(names) != len(set(names)):
                raise ValueError('Duplicate candidate JAR entries')
            for entry in archive.infolist():
                safe_artifact_path(entry.filename)
                if stat.S_ISLNK(entry.external_attr >> 16):
                    raise ValueError('Candidate JAR must not contain symlinks')
            registration = next((name for name in ('META-INF/spring.factories', 'BOOT-INF/classes/META-INF/spring.factories') if name in names), None)
            if not registration or b'StartupSafetyEnvironmentPostProcessor' not in archive.read(registration):
                raise ValueError('Candidate JAR is missing startup safety registration')
        files = {artifact.name: artifact}
    else:
        if not (artifact / 'index.html').is_file():
            raise ValueError('Candidate web directory must contain index.html')
        files = {}
        for path in artifact.rglob('*'):
            name = path.relative_to(artifact).as_posix()
            safe_artifact_path(name)
            mode = path.lstat().st_mode
            if stat.S_ISLNK(mode) or not (stat.S_ISREG(mode) or stat.S_ISDIR(mode)):
                raise ValueError('Candidate web artifact contains a link or special file')
            if stat.S_ISREG(mode):
                files[name] = path
    hashes = {name: {'size': path.stat().st_size, 'sha256': hashlib.sha256(path.read_bytes()).hexdigest()}
              for name, path in sorted(files.items())}
    digest = hashlib.sha256(json.dumps(hashes, sort_keys=True, separators=(',', ':')).encode()).hexdigest()
    return {'sourceCommit': commit, 'kind': kind, 'files': hashes, 'manifestSHA256': digest}


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--kind', choices=('server', 'web'), required=True)
    parser.add_argument('--input', required=True)
    parser.add_argument('--output', required=True)
    parser.add_argument('--commit', default=os.environ.get('GITHUB_SHA', ''))
    args = parser.parse_args()
    result = manifest(args.kind, args.input, args.commit)
    output = Path(args.output)
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + '\n')
    print(json.dumps({'kind': args.kind, 'sourceCommit': result['sourceCommit'], 'manifestSHA256': result['manifestSHA256']}))
