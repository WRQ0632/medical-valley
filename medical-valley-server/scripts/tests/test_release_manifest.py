import importlib.util
from pathlib import Path
import tempfile
import unittest
import zipfile

spec = importlib.util.spec_from_file_location('candidate_manifest', Path(__file__).resolve().parents[1] / 'release_manifest.py')
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


class ManifestTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.base = Path(self.tmp.name)
        self.commit = 'a' * 40

    def test_web_content_change_changes_hash_without_absolute_paths(self):
        (self.base / 'index.html').write_text('<html>synthetic</html>')
        first = module.manifest('web', self.base, self.commit)
        self.assertEqual(list(first['files']), ['index.html'])
        (self.base / 'index.html').write_text('<html>changed</html>')
        self.assertNotEqual(first['manifestSHA256'], module.manifest('web', self.base, self.commit)['manifestSHA256'])

    def test_web_private_files_are_rejected(self):
        (self.base / 'index.html').write_text('synthetic')
        (self.base / '.env').write_text('SYNTHETIC=not-a-secret')
        with self.assertRaises(ValueError):
            module.manifest('web', self.base, self.commit)

    def test_server_registration_and_private_configuration_checked(self):
        artifact = self.base / 'synthetic.jar'
        with zipfile.ZipFile(artifact, 'w') as archive:
            archive.writestr('META-INF/spring.factories', 'StartupSafetyEnvironmentPostProcessor')
        self.assertEqual(module.manifest('server', artifact, self.commit)['sourceCommit'], self.commit)
        with zipfile.ZipFile(artifact, 'a') as archive:
            archive.writestr('BOOT-INF/classes/application.local.yml', 'synthetic')
        with self.assertRaises(ValueError):
            module.manifest('server', artifact, self.commit)

    def test_unidentified_source_and_missing_registration_rejected(self):
        with self.assertRaises(ValueError):
            module.manifest('web', self.base, 'main')
        artifact = self.base / 'synthetic.jar'
        with zipfile.ZipFile(artifact, 'w') as archive:
            archive.writestr('synthetic', 'content')
        with self.assertRaises(ValueError):
            module.manifest('server', artifact, self.commit)

    def test_nested_environment_files_are_rejected(self):
        (self.base / 'index.html').write_text('synthetic')
        nested = self.base / 'assets'
        nested.mkdir()
        (nested / '.env.production').write_text('SYNTHETIC=fixture')
        with self.assertRaises(ValueError):
            module.manifest('web', self.base, self.commit)

    def test_symlink_directory_is_rejected_even_when_rglob_skips_its_contents(self):
        (self.base / 'index.html').write_text('synthetic')
        outside = self.base / 'external'
        outside.mkdir()
        (self.base / 'assets').symlink_to(outside, target_is_directory=True)
        with self.assertRaises(ValueError):
            module.manifest('web', self.base, self.commit)

    def test_server_common_local_config_spellings_are_rejected(self):
        for name in ['BOOT-INF/classes/application-local.yaml', 'BOOT-INF/classes/application.local.properties',
                     'BOOT-INF/classes/config/.env.production']:
            with self.subTest(name=name):
                artifact = self.base / 'synthetic.jar'
                with zipfile.ZipFile(artifact, 'w') as archive:
                    archive.writestr('META-INF/spring.factories', 'StartupSafetyEnvironmentPostProcessor')
                    archive.writestr(name, 'SYNTHETIC=fixture')
                with self.assertRaises(ValueError):
                    module.manifest('server', artifact, self.commit)

    def test_archive_path_escape_and_symlink_are_rejected(self):
        for name, symlink in [('../application.yml', False), ('BOOT-INF/classes/config-link', True)]:
            with self.subTest(name=name):
                artifact = self.base / 'synthetic.jar'
                with zipfile.ZipFile(artifact, 'w') as archive:
                    archive.writestr('META-INF/spring.factories', 'StartupSafetyEnvironmentPostProcessor')
                    info = zipfile.ZipInfo(name)
                    if symlink:
                        info.create_system = 3
                        info.external_attr = 0o120777 << 16
                    archive.writestr(info, 'synthetic')
                with self.assertRaises(ValueError):
                    module.manifest('server', artifact, self.commit)
