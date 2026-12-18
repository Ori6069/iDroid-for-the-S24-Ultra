<p align="center">
  <img src="assets/ultrafruit-logo.svg" alt="Ultra Fruit" width="96" height="96">
</p>

<h1 align="center">Ultra Fruit</h1>

<p align="center">
  iOS on the Samsung Galaxy S24 Ultra, inside an ordinary app.<br>
  A fork of <a href="https://github.com/tiann/iDroid">iDroid</a>, tuned for one phone.
</p>

---

Ultra Fruit is a fork of [iDroid](https://github.com/tiann/iDroid), which runs an unmodified
iOS on Android, natively on the phone's processor, without root, flashing or CPU emulation.
Everything iDroid does, Ultra Fruit does: read [iDroid's README](https://github.com/tiann/iDroid#readme)
for how it works, what it needs and how to set it up. This fork changes how it behaves on a
**Galaxy S24 Ultra** (Snapdragon 8 Gen 3, Adreno 750), the only phone it is tested on.

> **Work in progress, and personal.** Built and tested on one S24 Ultra. Ultra Fruit contains
> no Apple software: the app downloads the firmware from Apple's servers onto your phone.

## What is different from iDroid

- **Smooth scrolling on a warm phone.** When the S24 Ultra warms up, Android slows its GPU to
  about a third of its speed. "Keep cool" (on by default) gives iOS the iPhone 11's screen
  (828 × 1792), half the pixels: swiping on a warm phone went from about 25 to about 80
  pictures a second. The frame-rate limit that protects against heat lifts while a finger is
  on the screen.
- **Less heat, less waiting.** A lower frame rate while nobody touches the screen and the phone
  is warm; iOS services that sit idle are ended when memory runs short; the GPU's frame threads
  start only once Android gives the app all eight cores, so they get the fast ones.
- **No Home Screen flicker.** With dark or tinted icons, iOS's partial redraws left one screen
  buffer with an old wallpaper and the Home Screen flickered; iOS now redraws the whole screen.
- **A Dynamic Island.** A black pill around the camera, drawn by the app (a picture only: iOS
  shows no activities in it). It can be turned off in Settings.
- **Stay in iOS.** The app can pin itself, so a stray swipe or notification does not drop you
  out of iOS; an *Exit iOS* icon on iOS's Home Screen stops iOS and returns to Android.
- **Installing `.ipa` files.** Share an unencrypted `.ipa` to Ultra Fruit, or open it with
  Ultra Fruit, on Android, and it is installed in iOS. (App Store apps are encrypted and do not
  run.) iDroid's in-iOS Assistant is not in Ultra Fruit's APKs: it carries iDroid's name and
  icon, and its source here (renamed) needs a Mac to build.
- **Faster starts and a 30 fps camera,** and the GPU's shader cache is kept across updates.

Apple accounts, iCloud sign-in and the App Store do not work, as in iDroid: they need an
iPhone's security chip, and this fork does not try to fake one.

## Building

The Java app and `ikernel` build on any computer with the Android SDK and NDK. The parts that
need a Mac, Go or Rust (the GPU host, `fwprep`, the code that runs inside iOS) are taken from an
official iDroid APK of the same commit:

```sh
scripts/build.sh                                   # ikernel
VERSION_CODE=1 VERSION_NAME=0.1 scripts/repack-apk.sh iDroid-beta.apk   # -> build/apk/idroid.apk
```

On a Mac, iDroid's full build works as it does upstream ([docs/building.md](docs/building.md)).
Keep `build/debug.keystore`: only builds signed with the same key install over one another
and keep your copy of iOS.

## Legal

Ultra Fruit is an independent fork of iDroid. It is not made, tested or endorsed by the iDroid
project, and is not affiliated with or endorsed by Apple, Google or Samsung. Galaxy and S24
Ultra are trademarks of Samsung Electronics Co., Ltd.
iOS and iPhone are trademarks of Apple Inc.; Android is a trademark of Google LLC.

This repository contains no firmware and no code of Apple's. `kernel/gen/` holds names of
system calls and MIG routines taken from the tables in Apple's open-source XNU;
`gpu/bundle/compat/` declares a few calls and records as those sources give them, and names
one class of the firmware's IOGPU framework, for the link.

Ultra Fruit's icon and boot picture, a slice of orange, are its own drawing
(`tools/gen_logo.py`).

## License

Copyright (C) 2026 the iDroid authors and the Ultra Fruit authors (each commit's author, in
the git history).

Ultra Fruit, like iDroid, is free software: you can redistribute it and/or modify it under the terms of the
GNU General Public License as published by the Free Software Foundation, either version 3
of the License, or (at your option) any later version ([LICENSE](LICENSE)). It is
distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the
implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. Each source file
names its license on its first line (`SPDX-License-Identifier`).

As section 7(e) of the GPL allows, iDroid's license grants no rights under trademark law to
the name "iDroid" or to its picture ([TRADEMARKS.md](TRADEMARKS.md)), which is why this fork
has a name, an icon and an Android package (`dev.ultrafruit.panel`) of its own.

Other people's work in the repository and in the app stays under its own license:

- `gpu/patches/` holds changes to `reims-vgpu` and `metal2vulkan`, which are their authors'
  under the GNU GPL (version 2 or later) or LGPL (version 3 or later); the patches, and
  `gpu/bundle/compat/` that the bundle's build uses, carry those licenses
  (`GPL-2.0-or-later OR LGPL-3.0-or-later`). The app carries the two built from their
  sources at the commits `gpu/sources.lock` pins, with these patches.
- `tools/fwprep/aea/` is blacktop's, under the MIT license
  ([its LICENSE](tools/fwprep/aea/LICENSE)).

Contributions are under the license of the files they change, signed off under the
Developer Certificate of Origin: [CONTRIBUTING.md](CONTRIBUTING.md).
