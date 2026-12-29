# Afghan services reviewed on 29 December 2026

The [three entries](../tools/dari23b.json) add one Dari service and zero strict Persian (`fas`) services. Both directory snapshots were checked for closed and blocked entries, and the bundled catalog was checked for duplicate channels and URLs.

| Service and public playlist source | Language evidence | UTC checks and HLS media sequence |
| --- | --- | --- |
| [Mozhda TV](https://fatv.live/en/watch/mozhda-tv-16m93am) | [Christian Daily International](https://www.christiandaily.com/news/mozhda-tv-goes-on-air-as-first-afghan-christian-tv-channel-in-historic-launch) reports Dari and Pashto programming. The single language field uses `prd`. AF represents the target country. | 13:09:15 to 13:09:36, 513059 to 513063 |
| [Pamir TV](https://fatv.live/en/watch/pamir-tv-yq4zxc) | The [station schedule](https://www.pamirtv.com/) includes Iranian and Tajik music. The Canadian directory feed retains `pus`, `tgk` and `eng`, with `pus` first. | 13:09:15 to 13:09:36, 68881 to 68885 |
| [RTA Sport](https://www.app.rta.af/editorial-guidelines) | The broadcaster identifies RTA-3 as its sports channel. The [directory](https://iptv-org.github.io/channels/af/RTASport) lists Pashto (`pus`). | 13:07:34 to 13:07:57, 63079794 to 63079798 |

Checks read HTTPS manifests only. For RTA Sport the first variant playlist supplied the sequence numbers. No media segments were requested. Language attribution relies on published information.
