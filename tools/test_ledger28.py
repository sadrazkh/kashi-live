import unittest

from ledger28 import merge_probe, update


class Ledger(unittest.TestCase):
    def test_retry_is_idempotent_and_availability_is_not_decoding(self):
        row = dict(id="GEMFit.tr",ref="1"*24,host="cp12.adabmedia.com",advanced=True,
                   advertised=dict(resolutions=["960x540"]))
        report = dict(utc="2026-12-30T05:00:00+00:00",samples=[row])
        saved = update({},report)
        old = saved[row["ref"]]["lastAdvance"]
        saved = update(saved,report)
        report.update(utc="2026-12-30T17:00:00+00:00",
                      samples=[dict(row,advanced=False,second="HTTP 403")])
        saved = update(saved,report)
        record = saved[row["ref"]]
        self.assertEqual((record["passed"],record["failed"]),(1,1))
        self.assertEqual(record["failure"],"HTTP 403")
        self.assertEqual(record["lastAdvance"],old)
        self.assertEqual(record["provider"],"adabmedia.com")

    def test_playback_requires_unique_route_and_real_probe(self):
        row = dict(id="Test.ir",host="test.example",reviewOnly=False)
        state = {"a":row,"b":row.copy()}
        result = dict(row,result="verified",width=960,height=540)
        probe = dict(mode="backup",complete=True,results=[result])
        merge_probe(state,probe,1)
        self.assertNotIn("lastPlayback",row)
        del state["b"]
        merge_probe(state,probe,2)
        self.assertEqual(row["decodedSize"],[960,540])
        result["result"]="timeout"
        merge_probe(state,probe,3)
        self.assertEqual(row["lastPlayback"],2)
        self.assertEqual(row["probeResult"],"timeout")

    def test_playback_metrics_and_windows_exclude_private_data(self):
        route = dict(id="a",host="test.example",ref="b"*24,advanced=True,
                     window720h=dict(advancing=3,observed=4))
        state=update({},dict(utc="2026-12-30T00:00:00+00:00",samples=[route]))
        result=dict(route,result="stalled",api=34,decoder="c2.goldfish.h264.decoder",codec="video/avc",
                    frameOnly=False,audio=["fa","https://example.org"],errors=["ERROR_CODE_DECODING_FAILED","secret"])
        merge_probe(state,dict(mode="primary",complete=True,results=[result]),101)
        record=state[route["ref"]]
        self.assertEqual(record["advancementWindows"],{"720":[3,4]})
        self.assertEqual(record["device"],dict(api=34,decoder=result["decoder"],codec="video/avc",
                         frameOnly=False,audio=["fa"],errors=["ERROR_CODE_DECODING_FAILED"]))
        self.assertNotIn("lastPlayback",record)

    def test_no_candidate_url_is_saved(self):
        row = dict(id="Other.ir",ref="2"*24,host="media.example",advanced=False,
                   second="https://media.example/private.m3u8")
        record = update({},dict(utc="2026-12-30T00:00:00+00:00",reviewOnly=[row]))[row["ref"]]
        self.assertTrue(record["reviewOnly"])
        self.assertEqual(record["failure"],"check failed")
