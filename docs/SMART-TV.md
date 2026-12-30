# Kashi Live on Samsung and LG TVs

`smart/` is Kashi Live as a web app for Samsung (Tizen 4.0+, 2018 and later) and LG (webOS TV 4.0+, 2018 and later). The channels, categories, fonts and version number come from the Android app at build time, so they are kept in one place.

What it has: the channel list with categories, countries and search, favorites, recently watched, your own M3U list, several sources per channel with automatic fallback, Persian and English. Once a day it takes the reviewed channels and links of the `lineup-v1` branch, without being installed again.

What it does not have yet: the programme guide, recording, captions, manual quality selection, the optional channel packs, channel logos and phone control. A VPN is not possible for an app on these TVs. A stream that does not open on your network needs a VPN on the router.

It has been tested in Chrome and against simulated TV interfaces. It has not yet been tried on a real TV.

## The files

Every pull request and every push to main builds both files. They are under **Artifacts** of the run [Samsung and LG TVs](../../../actions/workflows/smart.yml). A tag such as `v0.32.0` also puts them on that version's release.

| TV | File |
|---|---|
| LG | `kashi-live-lg.ipk` |
| Samsung | `kashi-live-samsung.wgt` |

## LG

1. Make a free account at [webostv.developer.lge.com](https://webostv.developer.lge.com). On the TV install **Developer Mode** from the LG store, sign in and switch it on. The TV restarts.
2. In the same app switch on **Key Server** and note the passphrase and the TV's address.
3. On a computer in the same network, with [Node.js](https://nodejs.org):

```sh
npm install -g @webos-tools/cli
ares-setup-device
ares-novacom --device tv --getkey
ares-install --device tv kashi-live-lg.ipk
```

In `ares-setup-device` add a device named `tv` with the TV's address, port 9922 and user `prisoner`. Developer Mode runs out after a limited time. Extend it in the same app on the TV, or LG removes the installed apps.

## Samsung

A Samsung TV only takes an app that is signed with a Samsung certificate holding that TV's own number (DUID). The file GitHub makes is signed with a throwaway certificate, so it has to be signed again.

1. On the TV open **Apps**, type `12345`, switch **Developer mode** on, enter the computer's address and restart the TV.
2. Install [Tizen Studio](https://developer.tizen.org/development/tizen-studio/download) with the **TV Extensions** and **Samsung Certificate Extension** packages.
3. In **Device Manager** connect to the TV. In **Certificate Manager** make a **Samsung** certificate (type TV). It takes the DUID of the connected TV.
4. Sign and install:

```sh
tizen package -t wgt -s <certificate profile> -- kashi-live-samsung.wgt
tizen install -n kashi-live-samsung.wgt -t <TV name from "sdb devices">
```

To let GitHub sign releases with your certificate, add these four repository secrets: `TIZEN_AUTHOR_P12_BASE64`, `TIZEN_AUTHOR_PASSWORD`, `TIZEN_DIST_P12_BASE64` and `TIZEN_DIST_PASSWORD`. The two files are in Base64. Only a tag uses them. The result installs only on the TVs whose DUID is in the certificate.

## The remote

| Button | In the list | While playing |
|---|---|---|
| Arrows | Move | Up and Down change the channel |
| OK | Play | Show the buttons |
| Yellow | Favorite | Favorite |
| Channel +/− | A page up or down | Change the channel |
| Back | Clear the search, then the category, then leave | Hide the buttons, then back to the list |

## Working on it

Node 22.13 or newer, and Chrome for the interface test. No packages to install.

```sh
node smart/build.js out
node smart/test/build.js
node smart/test/catalog.js
node smart/test/platform.js
node smart/test/ui.js pictures
```

`ChannelGroups.kt` is read by the build. If its lists are written in another form, the build stops and says so. The scripts must stay readable for Chrome 53: ES2015, no CSS grid, no `gap`.
