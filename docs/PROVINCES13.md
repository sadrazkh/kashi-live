# Provincial listings

The [Baran channel bulletin](https://t.me/s/tv_baran?q=%23%DA%A9%D9%86%D8%AF%D8%A7%DA%A9%D8%AA%D9%88%D8%B1_%D8%B3%DB%8C%D9%85%D8%A7) supplies dated daily television listings. The [December 28 correction](https://t.me/TV_BARAN/119221) provided two unexpired events at 22:39 Tehran time, including the 23:00 news. Publisher reachability varies. No Telegram account, API credentials or media are used.

The export runner checks the publication time, local weekday, Solar Hijri date, station tag, broadcaster URL and increasing clock sequence. The newest valid bulletin wins. Consecutive starts bound intervals up to three hours. The final unbounded item is excluded. Calendar anchors stop before Nowruz 2029 pending review. Run python -B tools/test_provinces13.py offline.
