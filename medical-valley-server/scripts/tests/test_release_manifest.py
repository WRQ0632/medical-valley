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
