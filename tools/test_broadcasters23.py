import unittest
from unittest.mock import patch

import broadcasters23 as b


class StaticPageTest(unittest.TestCase):
    def test_extraction(self):
        url = "https://www.example.org/"
        sample = """
        <a href="//elsewhere.example.org/live">offsite</a>
        <a href="https://www.example.org/live?x=2">token</a>
        <a href="/watch-live">Player</a>
        <video src="https://cdn.example.org/one.m3u8"></video>
        <video src="/two.m3u8"></video>
        <video src="http://cdn.example.org/no.m3u8"></video>
        <video src="/three.m3u8?key=1"></video>
        <video src="https://name:pw@example.org/secret.m3u8"></video>
        """
        values, page = b.inspect(url, sample)
        self.assertEqual(page, url + "watch-live")
        self.assertEqual(values, {"https://cdn.example.org/one.m3u8", url + "two.m3u8"})

    def test_visit_stops_after_two_pages(self):
        url = next(iter(b.PAGES))
        with patch.object(b,"read_page",side_effect=['<a href="/live">','<a href="/watch-live">']) as read:
            self.assertEqual(b.visit(url)["pages"], 2)
            self.assertEqual(read.call_count, 2)
        with patch.object(b,"read_page",side_effect=TimeoutError()):
            self.assertTrue(b.visit(url)["incomplete"])

    def test_private_dns_answer_rejected(self):
        with patch.object(b.socket,"getaddrinfo",return_value=[(None,None,None,None,("127.0.0.1",443))]):
            with self.assertRaises(ValueError):
                b.read_page("https://example.org/")

    def test_bound(self):
        self.assertLessEqual(len(b.PAGES), b.MAX_SITES)
        values, _ = b.inspect("https://example.org/", " ".join("/x%d.m3u8" % i for i in range(50)))
        self.assertEqual(len(values),16)
