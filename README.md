# Patreon Quiet

An LSPosed module that stops the Patreon app from showing an old episode in the media player when you
haven't played anything.

## What it does

Patreon's player card can turn up in the notification shade and on the lock screen with the last episode
you listened to, even days later and without opening the app. It mostly happens after a reboot.

- **No card until you press play.** Patreon's media notification stays hidden, and its media session stays
  inactive, until something actually plays.
- **Normal afterwards.** Once something plays, the player card and controls behave as usual until Android
  closes Patreon's process.

### How it works

Whenever another app or the system connects to Patreon's media browser service, Patreon loads the last
episode and posts a player notification for it. Android's Bluetooth service, for example, connects to every
app with a media library when it starts.

Inside Patreon, the module holds back media notifications and `MediaSession.setActive(true)` until the
session reports that it is playing or the app starts its playback foreground service. Connecting, browsing
and play commands are not touched. It only hooks Android's own classes, not Patreon's.

## Requirements

- A rooted phone with LSPosed (libxposed API 102), Android 14 or newer
- Tested with Patreon 126.51.0.15 on a motorola razr fold 2026, Android 16
- Not tested with Android Auto yet

## Install

1. Install the APK.
2. In LSPosed, enable **Patreon Quiet**. Its only scope is Patreon (`com.patreon.android`).
3. Force-stop Patreon, or reboot.

The module's messages are in LSPosed's log, tag `PatreonQuiet`.

## Building

No Gradle: `./build.sh` (JDK 17+, `aapt2`, `d8`, `zipalign`, `apksigner`; paths and the signing key are
set at the top of the script) writes `build/PatreonQuiet.apk`.

## License

Copyright (C) 2026 Henry Tryban

Patreon Quiet is free software: you can redistribute it and/or modify it under the terms of the
[GNU General Public License, version 3](LICENSE). Anyone who shares this module or a version of it
must share its full source under the same license.

The LSPosed API sources in `app/libxposed-api` are from [libxposed](https://github.com/libxposed/api),
under Apache 2.0 (see the LICENSE file there).

Not affiliated with Patreon. Patreon is a trademark of Patreon, Inc.

### Name

The license covers the code, not the Patreon Quiet name. If you publish a modified version, give it a
different name and app ID so it isn't mistaken for this module.
