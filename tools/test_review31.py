import hashlib
import unittest

import discovery24
import review31


class PublicReview(unittest.TestCase):
    def test_duplicate_backup_is_excluded(self):
        _, paths = discovery24.catalog()
        self.assertEqual(paths["https://dathls.wns.live/hls/stream.m3u8"], "DatisTV.ir")

    def test_blocked_local_label_is_not_an_unassigned_lead(self):
        data = dict(channels=[], feeds=[], streams=[], blocklist=[dict(channel="TelewebionSport2.ir")])
        for label in ("تلوبیون ورزشی ۲","تلوبیون ورزش ۲","تلوبیون اسپرت 2"):
            row=dict(channel="",title=label,group="Persian",url="https://example.org/show.m3u8")
            self.assertEqual(discovery24.analyze(data,[],{},[("fa",[(1,row)])])["review"],[])

    def test_language_tags_are_hints(self):
        self.assertTrue(review31.language_signal(dict(title="TV",group="fas")))
        self.assertTrue(review31.language_signal(dict(title="تلویزیون افغانستان")))
        self.assertFalse(review31.language_signal(dict(title="fast sports")))

    def test_bounded_rotation_and_conflict_exclusion(self):
        urls = ["https://one.wns.live/hls/stream.m3u8?token=private",
                "https://one.wns.live.example/hls/stream.m3u8",
                "https://cp12.adabmedia.com/hls/a/stream.m3u8",
                "https://one.wns.live/opaque/stream.m3u8"]
        urls += ["https://c%d.wns.live/hls/stream.m3u8" % i for i in range(22)]
        gem = "https://cp13.adabmedia.com/hls/gmkid/stream.m3u8"
        urls.append(gem)
        entries = list(enumerate(dict(url=u) for u in urls))
        rows = [dict(id="GEMKids.tr" if u==gem else "",kind="conflict" if i==2 else "unassigned",
                     ref=hashlib.sha256(u.encode()).hexdigest()[:24]) for i,u in enumerate(urls)]
        def batch(day):
            return review31.sample_leads(dict(review=rows),[("example",entries)],day,
                                         lambda items: [r["url"] for r in items])
        a,b=batch(1),batch(2)
        self.assertEqual(a["eligible"],23)
        self.assertEqual(len(a["samples"]),12)
        self.assertEqual(set(a["samples"]) & set(b["samples"]),{gem})
        self.assertEqual(set(a["samples"]+b["samples"]),set(urls[4:]))
        self.assertEqual(review31.sample_leads(dict(review=[]),[],1)["samples"],[])
