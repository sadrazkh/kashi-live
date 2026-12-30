import gzip
import io
import json
import unittest
import xml.etree.ElementTree as ET

import discovery24 as discovery
import documentaries24 as docs
import manifest24 as hls


class Review(unittest.TestCase):
    def test_weekly_sources_stay_in_reviewed_repository(self):
        name="playlist_italy.m3u8"
        row=dict(name=name,type="file",download_url=discovery.FREE_ROOT+name)
        self.assertEqual(discovery.country_lists([row, row]), {"Free-TV / italy":row["download_url"]})
        for bad in [dict(row,type="symlink"),dict(row,name="../"+name),
                    dict(row,download_url="https://example.org/"+name)]:
            self.assertFalse(discovery.country_lists([bad]))

    def test_priority_report_counts_distinct_ids_per_kind(self):
        data=dict(feeds=[dict(channel="A.ir",languages=["fas"])],
                  channels=[dict(id="A.ir",categories=["sports"])])
        rows=[dict(kind="new",id="A.ir"),dict(kind="new",id="A.ir"),
              dict(kind="conflict",id="GEMTest.tr")]
        self.assertEqual(discovery.priorities(data,{"review":rows}),
                         {"Persian-new":["A.ir"],"sport-new":["A.ir"]})

    def test_labels_and_untrusted_links(self):
        body = """#EXTM3U
#EXTINF:-1 tvg-id="Alpha.ir" group-title="Sport, HD",Alpha
https://example.org/public.m3u8
#EXTINF:-1,Private
#EXTVLCOPT:http-user-agent=x
https://example.org/p.m3u8
#EXTINF:-1,Token
https://example.org/p.m3u8?token=x"""
        result = list(discovery.playlist(body))
        self.assertEqual(len(result),1)
        self.assertEqual(result[0][1]["title"],"Alpha")
        self.assertFalse(list(discovery.playlist(body+"\n#EXT-X-TARGETDURATION:8")))
        raw="https://raw.githubusercontent.com/abc/test/main/free.m3u"
        self.assertEqual(discovery.linked(raw+"\n"+raw+"\n"+raw+"?secret=1"),[raw])

    def test_public_buttons_ignore_radio_links_and_secret_urls(self):
        parser=discovery.ChannelButtons()
        tag='<button data-channel="alpha" data-title="پخش زنده خبر" data-stream="https://tv.example/news.m3u8">'
        parser.feed(tag+tag.replace("alpha","radio1")+tag.replace("news.","news?token=.")+
                    tag.replace("button","script"))
        self.assertEqual(len(parser.rows),1)
        self.assertEqual(parser.rows[0][1]["title"],"خبر")

    def test_cross_directory_matches_are_review_only(self):
        data = dict(feeds=[],blocklist=[dict(channel="Blocked.ir")],streams=[],channels=[])
        stations=[dict(id="A.ir",name="Alpha TV",categories=[],languages=["fas"])]
        text = """#EXTINF:-1,Alpha TV
https://alt.net/tv.m3u8
#EXTINF:-1 tvg-id="Blocked.ir",Sports
https://alt.net/ban.m3u8
#EXTINF:-1,Alpha
https://old.net/primary.m3u8
#EXTINF:-1,Wildlife
https://alt.net/other.m3u8"""
        entries=list(discovery.playlist(text))
        result=discovery.analyze(data,stations,{"https://old.net/primary.m3u8":"A.ir"},
                                 [("directory",entries),("two",entries)])
        self.assertEqual([r["kind"] for r in result["review"]],["alternate","unassigned"])
        self.assertEqual(result["review"][0]["locations"],{"directory":2,"two":2})
        self.assertNotIn("m3u8",json.dumps(result))
        self.assertEqual(result["sourceYield"]["two"],dict(unique=0,shared=2,new=0,alternate=1))

    def test_sample_only_fetches_same_origin_manifests(self):
        root="https://example.org/master.m3u8"
        files={root:"#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=5\nv.m3u8",
               "https://example.org/v.m3u8":"#EXTM3U\n#EXT-X-MEDIA-SEQUENCE:27\n#EXTINF:5,\nseg.ts"}
        self.assertEqual(hls.sample(root,files.__getitem__),27)
        for link in ["https://elsewhere.org/v.m3u8","v.m3u8?key=x"]:
            with self.assertRaises(ValueError):
                hls.sample(root,lambda u:files[u].replace("v.m3u8",link))

    def test_language_and_resolution_evidence(self):
        tags = ('#EXT-X-STREAM-INF:BANDWIDTH=2000,RESOLUTION=1920x1080\n'
                '#EXT-X-MEDIA:TYPE=AUDIO,LANGUAGE="fa",URI="private"\n'
                '#EXT-X-MEDIA:TYPE=SUBTITLES,GROUP-ID="1",LANGUAGE="en-GB"')
        self.assertEqual(hls.advertised(tags),dict(resolutions=["1920x1080"],audio=["fa"],subtitles=["en-gb"]))

    def test_variant_metadata_is_numeric_and_bounded(self):
        tag = "#EXT-X-STREAM-INF:BANDWIDTH=4200000,AVERAGE-BANDWIDTH=3100000,RESOLUTION=1280x720,FRAME-RATE=29.970"
        info = hls.advertised(tag+"\nprivate.m3u8\n"+tag)
        self.assertEqual(info["variants"],[dict(size="1280x720",fps=29.97,averageBps=3100000)])
        self.assertNotIn("private",json.dumps(info))

    def test_health_windows_count_gaps_and_conservative_retries(self):
        state = {}
        for slot,ok in [(10,True),(11,False),(11,True),(13,True)]:
            row = dict(ref="a"*24,advanced=ok)
            state = hls.history([row],state,slot*43200)
        self.assertEqual(row["window48h"],dict(observed=3,advancing=2,expected=4))
        self.assertEqual(row["window24h"],dict(observed=1,advancing=1,expected=2))
        self.assertEqual(row["window168h"],dict(observed=3,advancing=2,expected=14))
        self.assertEqual(row["window720h"],dict(observed=3,advancing=2,expected=60))
        self.assertEqual(hls.history([],state,72*43200),{"a"*24:{"13":True}})
        self.assertEqual(hls.history([],state,73*43200),{})
        self.assertGreaterEqual(len(hls.priority_paths()),17)

    def test_rotation_and_advancement(self):
        rows=hls.rotation(1,3)
        self.assertEqual(len(rows),3)
        self.assertNotEqual(rows,hls.rotation(3,3))
        self.assertEqual(hls.rotation(2,3),hls.rotation(3,3))
        # Use keyed observations to stay independent of worker scheduling.
        samples={r["url"]:iter([n,n+1 if n==1 else n]) for n,r in enumerate(rows)}
        result=hls.audit(rows,lambda _:None,lambda r:next(samples[r["url"]]))
        self.assertEqual([r["advanced"] for r in result],[False,True,False])

    def test_uk_edition_and_dates(self):
        page = ('<meta property="og:url" content="https://www.natgeotv.com/uk/schedule/natgeo/20261229">'
                '<li class="acilia-schedule-event is-today" data-datetime-timestamp="1798542000" '
                'data-end-timestamp="1798545600"><h3 >Sea &amp; Sky</h3></li>')
        self.assertEqual(list(docs.uk_events(page,"natgeo","20261229")),
                         [("NationalGeographic.uk",1798542000,1798545600,"Sea & Sky")])
        with self.assertRaises(ValueError):
            list(docs.uk_events(page,"natgeowild","20261229"))

    def test_documentary_editions_are_isolated(self):
        xml = (b'<tv><programme channel="BBCEarth.uk" start="20261229110000 +0000" '
               b'stop="20261229120000 +0000"><title lang="en">Earth</title></programme></tv>')
        now = 1798542000
        self.assertEqual(list(docs.listings(io.BytesIO(xml),docs.stations("us"),now)),[])
        self.assertEqual(len(list(docs.listings(io.BytesIO(xml),docs.stations("uk"),now))),1)

    def test_documentary_scope_and_previous(self):
        now = 1798542000
        show = (b'<programme channel="DocumentaryPlus.us" start="20261229110000 +0000" '
                b'stop="20261229120000 +0000"><title>Sea</title></programme>')
        data = b'<!DOCTYPE tv SYSTEM "xmltv.dtd"><tv>'+show+show.replace(b".us",b".uk")+b"</tv>"
        self.assertEqual(len(list(docs.listings(io.BytesIO(data),docs.stations(),now))),1)
        empty = gzip.compress(b"<tv/>")
        def download(url,limit):
            if url==docs.SOURCE:
                return gzip.compress(data)
            raise OSError()
        full = docs.extend(empty,None,now,download)
        cached = docs.extend(empty,full,now,lambda *_:empty)
        self.assertEqual(ET.fromstring(gzip.decompress(cached))[0].get("channel"),"DocumentaryPlus.us")
        self.assertEqual(docs.extend(empty,full,now+7200,lambda *_:empty),empty)
        with self.assertRaises(ValueError):
            list(docs.listings(io.BytesIO(b'<!DOCTYPE tv [<!ENTITY x "a">]><tv/>'),{},now))


if __name__ == "__main__":
    unittest.main()
