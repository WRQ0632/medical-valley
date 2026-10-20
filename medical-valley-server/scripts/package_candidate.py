#!/usr/bin/env python3
"""Freeze only validated application payloads, their manifest and exact source identity."""
import argparse
import gzip
import hashlib
import io
import json
import os
from pathlib import Path
import subprocess
import tarfile
from release_manifest import manifest


def require_source(root, commit):
    actual = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=root, text=True).strip()
    # Untracked production files can participate in Maven/Vite builds too.
    # Ignored build outputs remain allowed; no filenames or contents are logged.
    changes = subprocess.check_output(
        ['git', 'status', '--porcelain=v1', '--untracked-files=all'], cwd=root,
    )
    if actual != commit or changes:
        raise ValueError('Candidate source must match a clean full commit SHA')


def package(kind, artifact, commit, output_dir, *, api_base=None):
    if kind == 'web' and api_base != '':
        raise ValueError('This candidate requires an explicit empty API base for a same-origin proxy')
    artifact = Path(artifact)
    result = manifest(kind, artifact, commit)
    if kind == 'web':
        result['webApiBase'] = ''
        result['requiresSameOriginApiProxy'] = True
    # Read and compare the exact bytes to be included, so a changed payload fails closed.
    snapshots = {}
    for name, entry in result['files'].items():
        path = artifact if kind == 'server' else artifact / name
        content = path.read_bytes()
        if len(content) != entry['size'] or hashlib.sha256(content).hexdigest() != entry['sha256']:
            raise ValueError('Candidate changed after validation')
        snapshots[f'{kind}/{name}'] = content
    snapshots['manifest.json'] = (json.dumps(result, ensure_ascii=False, indent=2) + '\n').encode()
    output_dir = Path(output_dir)
    output_dir.mkdir(parents=True, exist_ok=False, mode=0o700)
    archive = output_dir / f'candidate-{kind}.tar.gz'
    try:
        with archive.open('xb') as raw, gzip.GzipFile(fileobj=raw, mode='wb', filename='', mtime=0) as zipped:
            with tarfile.open(fileobj=zipped, mode='w') as bundle:
                for name, content in sorted(snapshots.items()):
                    info = tarfile.TarInfo(name)
                    info.size, info.mode, info.mtime = len(content), 0o644, 0
                    bundle.addfile(info, io.BytesIO(content))
        receipt = {
            'sourceCommit': commit, 'kind': kind,
            'archive': archive.name, 'size': archive.stat().st_size,
            'sha256': hashlib.sha256(archive.read_bytes()).hexdigest(),
            'payloadManifestSHA256': result['manifestSHA256'],
            **({'webApiBase': '', 'requiresSameOriginApiProxy': True} if kind == 'web' else {}),
        }
        (output_dir / 'manifest.json').write_bytes(snapshots['manifest.json'])
        (output_dir / 'receipt.json').write_text(json.dumps(receipt, indent=2) + '\n')
        (output_dir / 'SHA256SUMS').write_text(f"{receipt['sha256']}  {archive.name}\n")
        return receipt
    except BaseException:
        # Do not leave a partial archive that could be mistaken for an approved candidate.
        for path in output_dir.iterdir():
            path.unlink()
        output_dir.rmdir()
        raise


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--kind', choices=('server', 'web'), required=True)
    parser.add_argument('--input', required=True)
    parser.add_argument('--output-dir', required=True)
    parser.add_argument('--commit', default=os.environ.get('GITHUB_SHA', ''))
    parser.add_argument('--source-root', type=Path, default=Path(__file__).resolve().parents[2])
    parser.add_argument('--web-api-base')
    args = parser.parse_args()
    require_source(args.source_root, args.commit)
    print(json.dumps(package(args.kind, args.input, args.commit, args.output_dir, api_base=args.web_api_base), sort_keys=True))
