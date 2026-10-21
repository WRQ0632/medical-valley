#!/usr/bin/env python3
"""Prepare only the two workflow-owned service containers, never a developer database."""
import os
from pathlib import Path
from review_db import ReviewDatabase, output_directory, private_json


def main():
    if os.environ.get('GITHUB_ACTIONS') != 'true':
        raise ValueError('This preparation is only for GitHub Actions disposable services')
    base = output_directory(Path(os.environ['RUNNER_TEMP']) / 'medical-valley-review')
    ids = [os.environ['REVIEW_SOURCE_CONTAINER'], os.environ['REVIEW_RESTORE_CONTAINER']]
    for label, container in zip(('source', 'restore'), ids):
        private_json(base / (label + '-config.json'), {
            'transport': 'container', 'container_id': container, 'image': 'mysql:9.7',
            'version_prefix': '9.7.', 'datadir': '/var/lib/mysql/', 'port': 3306,
            'username': 'root', 'password': os.environ['DB_PASSWORD'],
        })
    source, restore = (ReviewDatabase(base / (name + '-config.json')) for name in ('source', 'restore'))
    identities = [source.verify(), restore.verify()]
    if identities[0]['uuid'] == identities[1]['uuid']:
        raise ValueError('CI backup and restore instances must be different')
    source.fresh_schema('medical_valley_review_ci')
    source.execute((Path(__file__).resolve().parents[1] / 'sql/mysql_bootstrap.sql').read_text(), 'medical_valley_review_ci')
    print('Two disposable CI instances verified; fresh review schema initialized')


if __name__ == '__main__':
    main()
