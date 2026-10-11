import contextlib
import importlib.util
import io
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location('cloud_verifier', Path(__file__).parents[1] / 'verify_cloud_business.py')
verifier = importlib.util.module_from_spec(spec)
spec.loader.exec_module(verifier)


class CloudConfigurationTest(unittest.TestCase):
    def config(self, key):
        return {'CAMPUS_VERIFY_BASE_URL': 'https://demo.example.test',
                'CAMPUS_VERIFY_SSH_TARGET': 'ubuntu@server.example.test',
                'CAMPUS_VERIFY_SSH_KEY': str(key)}

    def test_explicit_configuration_builds_separate_ssh_arguments(self):
        with tempfile.TemporaryDirectory() as directory:
            key = Path(directory) / 'key with spaces'
            key.touch()
            base, command = verifier.load_config(self.config(key))
            self.assertEqual(base, 'https://demo.example.test')
            self.assertEqual(command[command.index('-i') + 1], str(key.resolve()))
            self.assertIn('StrictHostKeyChecking=yes', command)
            self.assertEqual(command[-2:], ['ubuntu@server.example.test', 'bash -s'])

    def test_missing_config_aborts_before_any_network_or_evidence_write(self):
        with patch.dict('os.environ', {}, clear=True), patch.object(verifier, 'remote') as remote, patch.object(verifier, 'Client') as client:
            output = io.StringIO()
            with contextlib.redirect_stdout(output):
                self.assertEqual(verifier.main(), 2)
            remote.assert_not_called()
            client.assert_not_called()
            self.assertIn('CAMPUS_VERIFY_', output.getvalue())

    def test_rejects_unsafe_urls_and_ssh_targets_without_echoing_values(self):
        with tempfile.TemporaryDirectory() as directory:
            key = Path(directory) / 'key'
            key.touch()
            for field, values in {
                'CAMPUS_VERIFY_BASE_URL': ['http://demo.example.test', 'https://u:private@example.test', 'https://demo.example.test/api', 'https://demo.example.test?x=1', 'https://demo.example.test#x'],
                'CAMPUS_VERIFY_SSH_TARGET': ['-oProxyCommand=anything', 'ubuntu@host;command', 'ubuntu@host other'],
                'CAMPUS_VERIFY_SSH_KEY': [str(Path(directory) / 'missing')],
            }.items():
                for value in values:
                    with self.subTest(field=field, value=value):
                        env = self.config(key)
                        env[field] = value
                        with self.assertRaises(ValueError) as error:
                            verifier.load_config(env)
                        self.assertNotIn(value, str(error.exception))


if __name__ == '__main__':
    unittest.main()
