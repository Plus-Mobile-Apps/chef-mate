fastlane documentation
----

# Installation

Make sure you have the latest version of the Xcode command line tools installed:

```sh
xcode-select --install
```

For _fastlane_ installation instructions, see [Installing _fastlane_](https://docs.fastlane.tools/#installing-fastlane)

# Available Actions

## Android

### android release

```sh
[bundle exec] fastlane android release
```

Build release AAB and upload to Play Store internal track

### android screenshots

```sh
[bundle exec] fastlane android screenshots
```

Capture Play Store screenshots on an emulator into fastlane/screenshots/android.

Builds and installs the debug app, then launches it in screenshot mode: seeded fake data, no backend.

Uses the running emulator, or boots one: pass serial: or avd: to pick. Phone and 10" tablet come from one emulator.

### android marketing_screenshots

```sh
[bundle exec] fastlane android marketing_screenshots
```

Render captioned Play Store images from the captured screenshots (fastlane/marketing)

Shares captions.json with iOS; images are 9:16, as Play recommends for phones and tablets.

### android upload_screenshots

```sh
[bundle exec] fastlane android upload_screenshots
```

Replace the Play Store listing screenshots with the captioned ones in fastlane/screenshots/android-play.

For each locale and form factor uploaded, supply deletes the existing screenshots first.

Changes the store listing only: no binary, metadata or changelog is uploaded.

----


## Mac

### mac certificates

```sh
[bundle exec] fastlane mac certificates
```

Generate/refresh the Mac App Store certs + provisioning profile (read-write match).

Run once locally after enabling the macOS platform on the Chef Mate App Store record.

Pass force:true to regenerate the profile after enabling a new capability on the App ID.

### mac release

```sh
[bundle exec] fastlane mac release
```

Build the Mac App Store .pkg and upload it to App Store Connect.

----


## iOS

### ios certificates

```sh
[bundle exec] fastlane ios certificates
```

Generate/refresh signing certificates and provisioning profiles (read-write match)

Run this once after adding an app id (e.g. the watch app) so its profile is registered.

Pass force:true to regenerate profiles after enabling a new capability on an App ID.

### ios release

```sh
[bundle exec] fastlane ios release
```

Build release IPA and upload to App Store Connect

### ios screenshots

```sh
[bundle exec] fastlane ios screenshots
```

Capture App Store screenshots with snapshot (devices and languages are in fastlane/Snapfile).

The UI tests launch a debug build in screenshot mode: seeded fake data, no backend.

### ios watch_screenshots

```sh
[bundle exec] fastlane ios watch_screenshots
```

Capture Apple Watch screenshots (debug screenshot mode, no phone needed) into fastlane/screenshots/ios

Run after `screenshots`, which clears that folder.

### ios marketing_screenshots

```sh
[bundle exec] fastlane ios marketing_screenshots
```

Render captioned App Store images from the captured screenshots (fastlane/marketing)

### ios upload_screenshots

```sh
[bundle exec] fastlane ios upload_screenshots
```

Replace the App Store screenshots with the captioned ones in fastlane/screenshots/ios-marketing.

Deletes every existing screenshot for each locale first, Apple Watch included, so run watch_screenshots before marketing_screenshots.

Uploads to the version being prepared in App Store Connect; nothing is submitted for review.

----

This README.md is auto-generated and will be re-generated every time [_fastlane_](https://fastlane.tools) is run.

More information about _fastlane_ can be found on [fastlane.tools](https://fastlane.tools).

The documentation of _fastlane_ can be found on [docs.fastlane.tools](https://docs.fastlane.tools).
