import hashlib
from io import BytesIO
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import Mock

from robolectric import ensure


class ImageTest(unittest.TestCase):
    def test_corrupt_cache_retry_alternate_and_offline_hit(self):
        with TemporaryDirectory() as folder:
            path = Path(folder) / "android-all-instrumented-test.jar"
            path.write_bytes(b"broken")
            sha = hashlib.sha256(b"correct").hexdigest()
            fetch = Mock(side_effect=[OSError("offline"), BytesIO(b"partial"), BytesIO(b"correct")])
            ensure(path, sha, fetch, Mock())
            ensure(path, sha, fetch, Mock())
            self.assertEqual(fetch.call_count, 3)
            self.assertNotEqual(fetch.call_args_list[0].args, fetch.call_args_list[1].args)
            self.assertEqual(path.read_bytes(), b"correct")
            self.assertFalse(path.with_suffix(".part").exists())

    def test_fail_before_gradle_if_neither_source_verifies(self):
        with TemporaryDirectory() as folder:
            path = Path(folder) / "android-all-instrumented-test.jar"
            with self.assertRaises(OSError):
                ensure(path, "unknown", Mock(side_effect=OSError("offline")), Mock())
            self.assertEqual(list(path.parent.iterdir()), [])


if __name__ == "__main__":
    unittest.main()
