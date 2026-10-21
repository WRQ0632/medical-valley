import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from accept_backup_restore import validate_dump
from check_test_results import DATABASE_CLASSES, summarize
from review_db import REPO, ReviewDatabase, output_directory, private_json, review_schema, schema_snapshot


class RehearsalTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.base = Path(self.tmp.name).resolve()

    def config(self, **overrides):
        value = {'transport': 'socket', 'socket': str(self.base / 'mysql.sock'),
                 'datadir': str(self.base / 'data'), 'port': 13390, 'username': 'root',
                 'password': 'synthetic-not-a-real-password', 'version_prefix': '9.6.'}
        value.update(overrides)
        path = self.base / ('config-' + str(len(list(self.base.glob('config-*')))) + '.json')
        private_json(path, value)
        return path

    def db(self, **overrides):
        with patch.object(Path, 'is_socket', return_value=True):
            return ReviewDatabase(self.config(**overrides))

    def test_business_port_rejected_before_subprocess(self):
        with patch('review_db.subprocess.run') as command:
            with self.assertRaises(ValueError):
                self.db(port=3306)
            command.assert_not_called()

    def test_nontemporary_datadir_and_remote_transport_rejected(self):
        with self.assertRaises(ValueError):
            self.db(datadir='/usr/local/mysql/data')
        with self.assertRaises(ValueError):
            self.db(transport='tcp', host='example.invalid')

    def test_schema_identifier_rejects_business_and_sql_injection(self):
        for value in ('medical_valley', 'medical_valley_dev', 'medical_valley_review_x`;DROP DATABASE x;'):
            with self.assertRaises(ValueError):
                review_schema(value)

    def test_private_json_is_600_and_never_overwrites(self):
        path = self.config()
        self.assertEqual(path.stat().st_mode & 0o777, 0o600)
        content = path.read_bytes()
        with self.assertRaises(FileExistsError):
            private_json(path, {'different': True})
        self.assertEqual(path.read_bytes(), content)

    def test_public_config_and_repository_output_rejected(self):
        path = self.config()
        path.chmod(0o644)
        with self.assertRaises(ValueError):
            ReviewDatabase(path)
        with self.assertRaises(ValueError):
            output_directory(REPO / 'rehearsal-output-must-not-be-created')

    def test_container_access_requires_actions(self):
        with patch.dict(os.environ, {}, clear=True):
            with self.assertRaises(ValueError):
                self.db(transport='container', container_id='a' * 64, image='mysql:9.7')

    def test_container_password_only_in_environment(self):
        with patch.dict(os.environ, {'GITHUB_ACTIONS': 'true'}):
            db = self.db(transport='container', container_id='a' * 64, image='mysql:9.7')
        with patch('review_db.subprocess.run', return_value=subprocess.CompletedProcess([], 0, b'ok', b'')) as command:
            db.run(db.command())
            args, kwargs = command.call_args
            self.assertNotIn(db.config['password'], ' '.join(args[0]))
            self.assertEqual(kwargs['env']['MYSQL_PWD'], db.config['password'])
            self.assertIn('MYSQL_PWD', args[0])

    def test_identity_mismatch_rejected(self):
        db = self.db()
        for version, port, data in [('9.7.0', 13390, self.base / 'data'),
                                    ('9.6.0', 13391, self.base / 'data'),
                                    ('9.6.0', 13390, self.base / 'another-data')]:
            with patch.object(db, 'execute', return_value=f'{version}\t{port}\t{data}/\t{self.base}/mysql.sock\tuuid\tON'):
                with self.assertRaises(ValueError):
                    db.verify()

    def test_existing_schema_rejected_before_create(self):
        db = self.db()
        with patch.object(db, 'execute', return_value='1') as query:
            with self.assertRaises(ValueError):
                db.fresh_schema('medical_valley_review_existing')
            self.assertEqual(query.call_count, 1)

    def test_dump_keeps_binary_and_gtid_policy_without_database_switch(self):
        db, path = self.db(), self.base / 'synthetic.sql'
        with patch.object(db, 'run') as command:
            db.dump('medical_valley_review_dump', path)
            args = command.call_args.args[0]
            for option in ('--hex-blob', '--single-transaction', '--set-gtid-purged=OFF', '--no-tablespaces'):
                self.assertIn(option, args)
            self.assertNotIn('--databases', args)
            self.assertNotIn('--all-databases', args)
            self.assertEqual(path.stat().st_mode & 0o777, 0o600)

    def test_unsafe_dump_statements_rejected(self):
        path = self.base / 'unsafe.sql'
        for statement in ('USE medical_valley;', 'CREATE DATABASE x;', 'DROP DATABASE x;',
                          'SET @@GLOBAL.GTID_PURGED=\'x\';', '/*!80000 SET @@SESSION.SQL_LOG_BIN=0 */;'):
            path.write_text(statement)
            with self.assertRaises(ValueError):
                validate_dump(path)

    def test_failed_sql_never_echoes_sensitive_insert(self):
        db = self.db()
        response = subprocess.CompletedProcess([], 1, b'', b'ERROR INSERT token=synthetic-sensitive-value')
        with patch('review_db.subprocess.run', return_value=response):
            with self.assertRaises(RuntimeError) as error:
                db.execute('INSERT synthetic-sensitive-value')
            self.assertNotIn('synthetic-sensitive-value', str(error.exception))

    def reports(self):
        for name in DATABASE_CLASSES:
            (self.base / ('TEST-' + name + '.xml')).write_text(
                f'<testsuite name="review.{name}" tests="1" failures="0" errors="0" skipped="0"/>')

    def test_surefire_database_gates_cannot_silently_skip(self):
        self.reports()
        path = next(self.base.glob('TEST-*.xml'))
        path.write_text(path.read_text().replace('skipped="0"', 'skipped="1"'))
        with self.assertRaises(ValueError):
            summarize(self.base)

    def test_surefire_missing_class_cannot_silently_pass(self):
        self.reports()
        next(self.base.glob('TEST-*.xml')).unlink()
        with self.assertRaises(ValueError):
            summarize(self.base)

    def test_surefire_summary_has_counts_without_environment(self):
        self.reports()
        path = next(self.base.glob('TEST-*.xml'))
        path.write_text(path.read_text().replace('/>', '><properties><property name="DB_PASSWORD" value="synthetic-private-value"/></properties></testsuite>'))
        result = summarize(self.base)
        self.assertEqual(result, {'tests': len(DATABASE_CLASSES), 'failures': 0, 'errors': 0, 'skipped': 0})
        self.assertNotIn('synthetic-private-value', json.dumps(result))

    def test_snapshot_detects_byte_change_but_normalizes_redundant_charset(self):
        class Synthetic:
            def __init__(self, byte, explicit=False):
                self.byte, self.explicit = byte, explicit

            def execute(self, sql, schema):
                if sql.startswith('SHOW TABLES'): return 'mv_fixture'
                if sql.startswith('SHOW COLUMNS'): return 'content\tmediumblob'
                if sql.startswith('SELECT JSON_ARRAY'): return '["' + self.byte + '"]'
                return 'mv_fixture\tCREATE TABLE t (v varchar(5)' + (' CHARACTER SET utf8mb4' if self.explicit else '') + ' COLLATE utf8mb4_unicode_ci)'
        schema = 'medical_valley_review_snapshot'
        before = schema_snapshot(Synthetic('00FF'), schema)
        self.assertEqual(before, schema_snapshot(Synthetic('00FF', True), schema))
        self.assertNotEqual(before, schema_snapshot(Synthetic('00FE'), schema))


if __name__ == '__main__':
    unittest.main()
