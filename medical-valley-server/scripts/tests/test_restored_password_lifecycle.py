import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import Mock

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from accept_restored_api import recover_admin_session
from accept_backup_restore import seed


class RestoredPasswordLifecycleTests(unittest.TestCase):
    def actors(self):
        return {'parkToken': 'restored-token', 'parkAccount': 'synthetic',
                'parkPassword': 'Synthetic old passphrase', 'parkNextPassword': 'Synthetic next passphrase'}

    def test_required_restored_identity_changes_password_before_reading_business(self):
        call = Mock(side_effect=[{'passwordChangeRequired': True}, None, None, None,
                                 {'token': 'fresh-token', 'user': {'passwordChangeRequired': False}}])
        self.assertEqual(recover_admin_session(call, self.actors()), 'fresh-token')
        invocations = call.call_args_list
        self.assertEqual(len(invocations), 5)
        self.assertEqual(invocations[1].kwargs, {'status': 403, 'expected_code': 'PASSWORD_CHANGE_REQUIRED'})
        self.assertEqual(invocations[2].args[1:], ('/api/auth/password', 'restored-token'))
        self.assertEqual(invocations[2].kwargs['body']['oldPassword'], self.actors()['parkPassword'])
        self.assertEqual(invocations[3].kwargs, {'status': 401})
        self.assertEqual(invocations[4].kwargs['body']['password'], self.actors()['parkNextPassword'])

    def test_missing_required_state_is_not_silently_accepted(self):
        for user in ({}, {'passwordChangeRequired': False}):
            call = Mock(return_value=user)
            with self.assertRaises(AssertionError):
                recover_admin_session(call, self.actors())
            self.assertEqual(call.call_count, 1)

    def test_new_login_must_report_requirement_cleared(self):
        call = Mock(side_effect=[{'passwordChangeRequired': True}, None, None, None,
                                 {'token': 'fresh-token', 'user': {'passwordChangeRequired': True}}])
        with self.assertRaises(AssertionError):
            recover_admin_session(call, self.actors())

    def test_backup_fixture_keeps_required_flag_and_credentials_private(self):
        db = Mock()
        with tempfile.TemporaryDirectory() as directory:
            base = Path(directory)
            seed(db, 'medical_valley_review_synthetic', base)
            private = base / 'restore-actors.json'
            actors = json.loads(private.read_text())
            self.assertEqual(private.stat().st_mode & 0o077, 0)
            self.assertNotEqual(actors['parkPassword'], actors['parkNextPassword'])
            sql = '\n'.join(call.args[0] for call in db.execute.call_args_list)
            self.assertNotIn(actors['parkPassword'], sql)
            self.assertNotIn(actors['parkNextPassword'], sql)
            self.assertNotIn('password_change_required', sql)
            self.assertIn('UPDATE mv_admin_user SET login_password=', sql)
