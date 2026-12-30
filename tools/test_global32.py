import unittest
from global32 import candidates


class GlobalReview(unittest.TestCase):
    def test_group_and_redact_only_unassigned_public_rows(self):
        def entry(title, host, **kw):
            return dict(title=title, url="https://"+host+"/index.m3u8", channel=None, **kw)
        streams = [
            entry("Amber TV","a.amagi.tv"),entry("Amber","b.wurl.com"),
            entry("Amber","a.amagi.tv"),entry("Blocked HD","bad.amagi.tv"),
            entry("Known","k.wurl.com"),entry("Open","amagi.tv.example"),
            entry("Wrong","c.amagi.tv",referrer="private"),
            entry("Backup","old.amagi.tv")
        ]
        data = dict(channels=[dict(id="B.us",name="Blocked",closed=None,is_nsfw=False)],
                    blocklist=[dict(channel="B.us")], streams=streams)
        groups=candidates(data,[dict(id="K.us",name="Known TV")],
                          {"https://old.amagi.tv/index.m3u8":"K.us"})
        self.assertEqual([[r["row"] for r in g] for g in groups],[[1,2]])
        self.assertNotIn("https://",str(groups))
