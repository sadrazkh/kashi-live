# GEM playlist monitoring

At 17:27 UTC on 28 December 2026 all 13 bundled GEM media playlists advanced by four sequence numbers between samples. All used the same host, ib.abntv.live. No independent public backup was confirmed. The [IPTV-org GEM list](https://raw.githubusercontent.com/iptv-org/iptv/master/streams/tr_gem.m3u) supplied no additional matching source. Other results repeated the [previous review](GEM11.md), including token-bound OneTV addresses. Authorized [personal backups](PLAYLIST.md#gem-identifiers) are optional and excluded from this audit.

Run `python -B tools/test_gem12.py` and `python -B tools/gem12.py` offline to check the review list. To perform the network check, run `python -B tools/gem12.py --check-live` on the build host. No monitor is packaged with the Android app.

The live run requests each reviewed HTTPS media playlist twice with a 15-second pause between rounds, four workers at most and a 16 KiB playlist limit. It follows no redirects, master variants or segment links. The JSON report gives each station ID, source role, hostname and two sequence samples or errors. A nonzero exit indicates an unconfirmed result. A playlist that advances can still fail to play. Regional availability and actual audio or video were outside this check.

Before adding GEM alternatives to [the update file](../tools/alternates11.json), verify identity, authorization, independent hosting, client host rules and a directly readable live HLS media playlist. Recheck the station/address pairs before updating the review digest in [the monitor](../tools/gem12.py). Health failures never alter app data.
