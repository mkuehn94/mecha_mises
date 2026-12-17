from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from monitor import healthy, update


class MonitorTest(unittest.TestCase):
    def test_outage_and_recovery_only_once(self):
        messages = []
        with tempfile.TemporaryDirectory() as directory:
            for online in [True, False, True, False, False, False, True, True]:
                update(Path(directory) / "state.json", online, messages.append)
        self.assertEqual(len(messages), 2)
        self.assertIn("nicht erreichbar", messages[0])
        self.assertIn("wieder erreichbar", messages[1])

    @patch("monitor.urllib.request.urlopen", side_effect=TimeoutError)
    def test_timeout_marks_service_down(self, _):
        self.assertFalse(healthy("https://test.invalid/health"))

    def test_delivery_is_retried(self):
        def fail(_):
            raise OSError

        with tempfile.TemporaryDirectory() as directory:
            state = Path(directory) / "state.json"
            update(state, False, fail)
            with self.assertRaises(OSError):
                update(state, False, fail)
            messages = []
            update(state, False, messages.append)
            self.assertEqual(len(messages), 1)
