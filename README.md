# Good Vibes

A lightweight native Android vibration utility.

## Features
- One-shot vibration with adjustable intensity and pulse length.
- Heartbeat pattern.
- Stop control.
- Automatic update check on launch and a manual **Check for Updates** button.
- Download updates from this repository's GitHub Releases and open Android's package installer.

## Build
The GitHub Actions workflow builds a debug APK on every push to `main`. It also builds and attaches an APK to a GitHub Release when you push a version tag such as `v1.0.1`.

1. Push changes to `main` to build a test APK.
2. Increase `versionCode` and `versionName` in `app/build.gradle.kts`.
3. Create and push a tag, for example: `git tag v1.0.1 && git push origin v1.0.1`.
4. The workflow publishes the APK to the matching GitHub Release. Installed apps can then find it through **Check for Updates**.

## Install
Download the APK from the repository's Actions artifact or Releases page. Android may ask you to allow installs from the browser or file manager used to open it.

## Important: update signing
The starter workflow builds a debug APK. GitHub-hosted runners can generate a different debug signing key on different runs, which means Android may reject an update over an already-installed copy.

For reliable in-place updates, configure a persistent signing keystore and its credentials as GitHub Actions secrets, then sign every release with that same key. Never publish the private keystore or its passwords in this repository.

Android always requires the user to approve installation. The app cannot silently install or replace itself.
