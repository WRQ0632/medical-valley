#!/usr/bin/env python3
"""Record candidate artifact hashes and source identity without uploading private files."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import zipfile


def manifest(kind, artifact, commit):
    if not re.fullmatch(r'[a-f0-9]{40}', commit):
        raise ValueError('Full source commit SHA required')
    artifact = Path(artifact)
    if artifact.is_symlink():
        raise ValueError('Candidate artifact must not be a symlink')
    if kind == 'server':
        with zipfile.ZipFile(artifact) as archive:
            names = archive.namelist()
            if any(name.endswith(('.local.yml', '/.env')) for name in names):
                raise ValueError('Private local configuration must not be packaged')
            registration = next((name for name in ('META-INF/spring.factories', 'BOOT-INF/classes/META-INF/spring.factories') if name in names), None)
            if not registration or b'StartupSafetyEnvironmentPostProcessor' not in archive.read(registration):
                raise ValueError('Candidate JAR is missing startup safety registration')
        files = {artifact.name: artifact}
    else:
        if not (artifact / 'index.html').is_file():
            raise ValueError('Candidate web directory must contain index.html')
        files = {path.relative_to(artifact).as_posix(): path for path in artifact.rglob('*') if path.is_file()}
        if any(path.is_symlink() or name.startswith('.') or name.endswith(('.local.yml', '.sql')) for name, path in files.items()):
            raise ValueError('Unexpected private file or symlink in candidate web artifact')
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
