import io
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import Mock, patch
import urllib.request

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import accept_ci_restored_http as runner


class RestoredHttpTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.base = Path(self.tmp.name)
        self.jar = self.base / 'synthetic.jar'
        self.jar.touch()
        self.db = Mock(config={'transport': 'container', 'container_id': 'a' * 64,
                               'password': 'synthetic-private-password'})
        self.db.execute.return_value = '1'

    def binding(self, host='127.0.0.1', port='13391'):
        return subprocess.CompletedProcess([], 0, json.dumps({'3306/tcp': [{'HostIp': host, 'HostPort': port}]}), '')

    def test_only_verified_restore_mapping_can_construct_jdbc(self):
        with patch.object(runner.subprocess, 'run', return_value=self.binding()):
            self.assertTrue(runner.restored_url(self.db, 'medical_valley_review_http_restored').startswith(
                'jdbc:mysql://127.0.0.1:13391/medical_valley_review_http_restored?'))
        self.db.verify.assert_called_once()
        for host, port in [('0.0.0.0', '13391'), ('127.0.0.1', '3306'), ('127.0.0.1', '13390')]:
            with patch.object(runner.subprocess, 'run', return_value=self.binding(host, port)):
                with self.assertRaises(ValueError):
                    runner.restored_url(self.db, 'medical_valley_review_http_restored')

    def test_missing_schema_or_nonrestored_target_refused_before_launch(self):
        with patch.object(runner.subprocess, 'Popen') as launch:
            for name in ['medical_valley', 'medical_valley_review_http_source']:
                with self.assertRaises(ValueError): runner.restored_url(self.db, name)
            self.db.execute.return_value = '0'
            with patch.object(runner.subprocess, 'run', return_value=self.binding()):
                with self.assertRaises(ValueError):
                    runner.restored_url(self.db, 'medical_valley_review_http_restored')
            launch.assert_not_called()

    def test_child_does_not_inherit_unsafe_java_or_spring_overrides(self):
        with patch.dict(os.environ, {'JAVA_TOOL_OPTIONS': '-Dspring.datasource.url=unsafe',
                                     'SPRING_APPLICATION_JSON': '{"app":{"ai":{"enabled":true}}}',
                                     'HTTP_PROXY': 'http://example.invalid', 'DB_URL': 'unsafe'}):
            command, env = runner.launch_settings(self.jar, 'jdbc:synthetic', self.db.config['password'])
        for key in ['JAVA_TOOL_OPTIONS', 'SPRING_APPLICATION_JSON', 'HTTP_PROXY']:
            self.assertNotIn(key, env)
        self.assertEqual(env['DB_URL'], 'jdbc:synthetic')
        self.assertEqual(env['APP_AI_ENABLED'], 'false')
        self.assertEqual(env['APP_JOBS_ENABLED'], 'false')
        self.assertNotIn(self.db.config['password'], ' '.join(command))
        self.assertIn('--spring.config.location=classpath:/', command)
        self.assertIn('--server.address=127.0.0.1', command)

    def test_occupied_port_fails_before_child_start_or_http(self):
        with patch.object(runner, 'ReviewDatabase', return_value=self.db), \
             patch.object(runner, 'restored_url', return_value='jdbc:synthetic'), \
             patch.object(runner.socket, 'socket') as probe, patch.object(runner.subprocess, 'Popen') as launch:
            probe.return_value.__enter__.return_value.bind.side_effect = OSError('occupied')
            with self.assertRaises(OSError):
                runner.run('config', 'medical_valley_review_http_restored', 'actors', self.base, self.jar)
            launch.assert_not_called()

    def test_http_failure_always_stops_only_owned_child_and_log_is_private(self):
        child = Mock()
        child.poll.return_value = None
        with patch.object(runner, 'ReviewDatabase', return_value=self.db), \
             patch.object(runner, 'restored_url', return_value='jdbc:synthetic'), \
             patch.object(runner.socket, 'socket'), patch.object(runner.subprocess, 'Popen', return_value=child), \
             patch.object(runner, 'wait_ready'), \
             patch.object(runner.subprocess, 'run', side_effect=subprocess.CalledProcessError(1, ['synthetic'])):
            with self.assertRaises(subprocess.CalledProcessError):
                runner.run('config', 'medical_valley_review_http_restored', 'actors', self.base, self.jar)
        child.terminate.assert_called_once()
        child.wait.assert_called_once()
        self.assertEqual((self.base / 'restored-backend.log').stat().st_mode & 0o777, 0o600)

    def test_hung_child_is_killed_and_waited_after_graceful_stop(self):
        child = Mock()
        child.poll.return_value = None
        child.wait.side_effect = [subprocess.TimeoutExpired('synthetic', 15), 0]
        runner.stop(child)
        child.terminate.assert_called_once()
        child.kill.assert_called_once()
        self.assertEqual(child.wait.call_count, 2)

    def test_readiness_refuses_ai_enabled_or_dead_child(self):
        child = Mock()
        child.poll.return_value = None
        opener = Mock()
        opener.open.return_value = io.BytesIO(
            json.dumps({'success': True, 'data': {'db': 'up', 'ai': 'enabled'}}).encode())
        with patch.object(runner.urllib.request, 'build_opener', return_value=opener):
            with self.assertRaises(RuntimeError): runner.wait_ready(child)
        child.poll.return_value = 1
        with patch.object(runner.urllib.request, 'build_opener', return_value=opener):
            with self.assertRaises(RuntimeError): runner.wait_ready(child)

    def test_redirects_never_forward_synthetic_sessions(self):
        request = urllib.request.Request('http://127.0.0.1:18081/api/auth/me', headers={'Authorization': 'Bearer synthetic'})
        self.assertIsNone(runner.NoRedirect().redirect_request(request, None, 302, 'Found', {}, 'https://example.invalid'))


if __name__ == '__main__':
    unittest.main()
