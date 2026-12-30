import json
import unittest

from playback27 import read_report


class PlaybackReports(unittest.TestCase):
    def test_ignore_stale_runs_and_keep_partial_results(self):
        data = '{"run":"a"}\n{"id":"GEMFit.tr","result":"timeout"}\n'
        self.assertEqual(read_report(data,"b"),([],False))
        rows, done = read_report(data,"a")
        self.assertFalse(done)
        self.assertEqual(rows[0]["result"],"timeout")
        self.assertEqual(read_report(data+'{"complete":true}\n',"a"),(rows,True))

    def test_incomplete_line_is_not_a_success(self):
        with self.assertRaises(json.JSONDecodeError):
            read_report('{"run":"a"}\n{"id":',"a")
