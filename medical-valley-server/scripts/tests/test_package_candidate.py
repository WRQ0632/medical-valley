import hashlib
import json
from pathlib import Path
import subprocess
import sys
import tarfile
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import package_candidate as candidate


class CandidatePackageTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.web = self.root / 'web'
        self.web.mkdir()
        (self.web / 'index.html').write_text('<html>synthetic</html>')
        self.commit = 'a' * 40

    def test_bundle_and_receipt_pin_exact_payload_bytes_and_source(self):
        out = self.root / 'delivery'
        receipt = candidate.package('web', self.web, self.commit, out, api_base='')
        archive = out / receipt['archive']
        self.assertEqual(hashlib.sha256(archive.read_bytes()).hexdigest(), receipt['sha256'])
        with tarfile.open(archive) as bundle:
            self.assertEqual(bundle.getnames(), ['manifest.json', 'web/index.html'])
            self.assertEqual(bundle.extractfile('web/index.html').read(), (self.web / 'index.html').read_bytes())
            manifest = json.load(bundle.extractfile('manifest.json'))
            self.assertEqual(manifest['sourceCommit'], self.commit)
            self.assertTrue(manifest['requiresSameOriginApiProxy'])
        self.assertEqual((out / 'SHA256SUMS').read_text(), receipt['sha256'] + '  candidate-web.tar.gz\n')
        self.assertEqual(json.loads((out / 'receipt.json').read_text()), receipt)

    def test_bundle_is_deterministic_for_same_bytes_and_cannot_overwrite(self):
        first = candidate.package('web', self.web, self.commit, self.root / 'one', api_base='')
        second = candidate.package('web', self.web, self.commit, self.root / 'two', api_base='')
        self.assertEqual(first['sha256'], second['sha256'])
        with self.assertRaises(FileExistsError):
            candidate.package('web', self.web, self.commit, self.root / 'one', api_base='')

    def test_unsafe_payload_and_unspecified_api_fail_before_output(self):
        for api in [None, 'http://localhost:8080', 'https://example.invalid']:
            with self.assertRaises(ValueError):
                candidate.package('web', self.web, self.commit, self.root / 'rejected', api_base=api)
        (self.web / '.env').write_text('SYNTHETIC=fixture')
        with self.assertRaises(ValueError):
            candidate.package('web', self.web, self.commit, self.root / 'rejected', api_base='')
        self.assertFalse((self.root / 'rejected').exists())

    def test_payload_changed_after_manifest_is_rejected(self):
        original = candidate.manifest
        def changed(*args):
            result = original(*args)
            (self.web / 'index.html').write_text('changed bytes')
            return result
        with patch.object(candidate, 'manifest', side_effect=changed):
            with self.assertRaises(ValueError):
                candidate.package('web', self.web, self.commit, self.root / 'rejected', api_base='')
        self.assertFalse((self.root / 'rejected').exists())

    def test_archive_failure_removes_partial_delivery(self):
        with patch.object(candidate.tarfile.TarFile, 'addfile', side_effect=OSError('synthetic failure')):
            with self.assertRaises(OSError):
                candidate.package('web', self.web, self.commit, self.root / 'rejected', api_base='')
        self.assertFalse((self.root / 'rejected').exists())

    def source_repo(self):
        repo = self.root / 'source'
        repo.mkdir()
        def git(*args):
            return subprocess.check_output(['git', *args], cwd=repo, text=True, stderr=subprocess.DEVNULL).strip()
        git('init', '-q')
        source = repo / 'tracked.txt'
        source.write_text('synthetic')
        git('add', 'tracked.txt')
        git('-c', 'user.name=Candidate test', '-c', 'user.email=fixture@example.invalid', 'commit', '-qm', 'fixture')
        sha = git('rev-parse', 'HEAD')
        return repo, source, git, sha

    def test_source_identity_checks_real_git_and_dirty_source(self):
        repo, source, git, sha = self.source_repo()
        candidate.require_source(repo, sha)
        with self.assertRaises(ValueError):
            candidate.require_source(repo, self.commit)
        source.write_text('dirty')
        with self.assertRaises(ValueError):
            candidate.require_source(repo, sha)
        git('add', 'tracked.txt')
        with self.assertRaises(ValueError):
            candidate.require_source(repo, sha)

    def test_untracked_production_sources_are_rejected(self):
        repo, _, _, sha = self.source_repo()
        for name in ['src/main/java/UncommittedFeature.java', 'src/views/New Page.vue']:
            with self.subTest(name=name):
                source = repo / name
                source.parent.mkdir(parents=True, exist_ok=True)
                source.write_text('synthetic production input')
                with self.assertRaises(ValueError):
                    candidate.require_source(repo, sha)
                source.unlink()

    def test_staged_new_source_is_rejected(self):
        repo, _, git, sha = self.source_repo()
        (repo / 'new.java').write_text('synthetic production input')
        git('add', 'new.java')
        with self.assertRaises(ValueError):
            candidate.require_source(repo, sha)

    def test_ignored_build_outputs_are_allowed(self):
        repo, _, git, _ = self.source_repo()
        (repo / '.gitignore').write_text('target/\ndist/\n')
        git('add', '.gitignore')
        git('-c', 'user.name=Candidate test', '-c', 'user.email=fixture@example.invalid', 'commit', '-qm', 'ignore outputs')
        for name in ['target/synthetic.jar', 'dist/index.html']:
            output = repo / name
            output.parent.mkdir()
            output.write_text('synthetic build output')
        candidate.require_source(repo, git('rev-parse', 'HEAD'))
