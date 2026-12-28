# Kashi Live v0.8.1 integration notes

This patch uses version code 9. It adds no dependencies, permissions, activities or services. No Media3 API changes are required. The standalone build keeps its existing Media3 dependency. The host can continue to provide its own manifest and resources.

## TV input

The standalone MainActivity sets `android:windowSoftInputMode="stateAlwaysHidden|adjustPan"`. An embedding application with its own manifest should keep the same setting on its corresponding activity. This preserves the native TV keyboard, D-pad focus and accessibility text input.

## Version display

The standalone build derives `R.string.live_version` from the app's Gradle version name. When compiling the source inside another application, provide this string from the Live submodule tag, for example `0.8.1` for `v0.8.1`. The title row in Settings displays it between Unicode left-to-right isolate and pop directional isolate characters. The host package version is independent.

## Proxy-side name resolution

The public Kotlin hook `ir.kashi.live.Names.elsewhere` defaults to `{ false }`. A host can install a non-blocking callback that checks whether its current route resolves names at the far end of its proxy. Return false for direct connections. The callback is evaluated on the worker thread before each connection, including each HLS redirect.

The hook only skips the local DNS preflight for [recording and replay](HLS-RECORDING.md) and [personal guide downloads](EXTRA-GUIDE.md). It does not configure a proxy, change the connection implementation or ensure that the transport avoids local DNS. With the default setting every resolved address must pass the existing public address checks. Both modes reject IP literals, local suffixes and invalid host syntax. Only enable remote mode when the transport actually uses remote resolution and the proxy enforces the destination policy. Otherwise a name resolving to a private address could reach the internal network.

## Device acceptance

Run on Android TV API 30 and 34, with API 28 as an additional regression check. Start from the launcher, return from a channel and reopen after Home. At each point inspect the system input state and verify that a Down key from the focused search field selects the first card.

```sh
adb shell dumpsys input_method | grep mInputShown
adb shell input keyevent DPAD_DOWN
```

Expect the system keyboard to remain hidden. Check the built-in keyboard, phone text entry and Settings version. For a proxy-enabled host, verify DNS routing on the actual device for both a permitted HLS stream and a personal guide. Repeat on a direct connection after disabling the proxy.
