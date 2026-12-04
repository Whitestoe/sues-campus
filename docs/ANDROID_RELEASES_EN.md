# Android Releases and Automatic Updates

[简体中文](ANDROID_RELEASES.md) | **English**

The Android app reads GitHub Releases at most once every 24 hours and accepts
these release formats:

```text
Stable tag: android-v<major>.<minor>.<patch>
Test tag:   android-v<major>.<minor>.<patch>-test.<n>
Asset:      SUES-Campus-<versionName>.apk
```

GitHub must provide a `sha256` digest for the APK. The app recalculates the
SHA-256 locally and opens the Android system installer through `FileProvider`
only after verification succeeds. Installation always requires user
confirmation, and Android rejects packages signed by a different key.

WorkManager performs downloads and displays progress notifications. Closing the
dialog or moving the app to the background does not cancel the download. Use
“Cancel download” in the notification or update dialog to stop it.

## Test and stable channels

For a release after `1.1.1`:

- use `1.1.2-test.1`, `1.1.2-test.2`, and so on for test builds;
- publish `1.1.2` after testing is complete;
- test releases must be marked as prereleases, while stable releases must not;
- stable installations ignore test releases;
- test installations receive later test builds and automatically move to the
  stable `1.1.2` release when it becomes available.

`versionCode` uses a fixed range so the stable build outranks every test build:

```text
major * 10_000_000 + minor * 100_000 + patch * 1_000 + ordinal
test ordinal = 1..998
stable ordinal = 999
```

For example, `1.1.2-test.1` is `10_102_001` and stable `1.1.2` is
`10_102_999`. The next patch, `1.1.3-test.1`, is `10_103_001`, which remains
higher than the previous stable build.

Moving from stable to test requires one manual test-APK installation. Keep the
same signing key afterward and future test and stable updates remain available
inside the app.

## Release steps

1. Increase both `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Commit the changes and push `main`.
3. Create a tag matching `versionName`:

   ```bash
   git tag android-v1.1.2-test.1
   git push origin android-v1.1.2-test.1
   ```

4. `android-release.yml` builds the signed APK, runs tests and lint, verifies
   the signature, and creates the GitHub Release. Tags containing `-test.` are
   published as prereleases. The workflow also uploads the APK checksum, license
   bundle, and source-commit metadata.

The Android-specific markers below are required around notes shown inside the
app. The workflow extracts only this section and refuses to publish if the
markers are missing.

This section should contain only user-visible additions, improvements, and
fixes. Do not include build methods, repository configuration, Secret
migration, Action versions, signing internals, or other implementation details.

```markdown
<!-- android-release-notes:start -->
### Fixes

- User-visible Android update content
<!-- android-release-notes:end -->
```

## Pre-release checks

- Keep `versionCode`, `versionName`, README, and CHANGELOG consistent.
- Never delete a release tag and point it at a different commit.
- The complete source must remain available from the same tag.
- `LICENSE`, `LICENSES/`, and `THIRD_PARTY_NOTICES.md` must be included in the
  repository or attached license bundle.
- APK, SHA-256, and license assets must use the stable release filenames.
- Never use personal accounts, cookies, tokens, real room numbers, or SMS
  contents as test data.

GitHub automatically creates source archives for release tags. The release
notes should still link to the corresponding source, license bundle, and
privacy documentation.

## GitHub Actions Secrets

Signing values belong in the protected `android-release` Environment Secrets,
not Repository Secrets:

- `ANDROID_RELEASE_KEYSTORE_BASE64`
- `ANDROID_RELEASE_KEYSTORE_PASSWORD`
- `ANDROID_RELEASE_KEY_ALIAS`
- `ANDROID_RELEASE_KEY_PASSWORD`

Only `android-v*` tags may use this environment. Repository administrators
should also configure:

- a `main` ruleset that blocks deletion and non-fast-forward updates;
- an `android-v*` tag ruleset that blocks deletion and tag movement;
- read-only default `GITHUB_TOKEN` permissions, with `contents: write` only in
  the release job;
- full-commit-SHA pinning for all Actions;
- CODEOWNERS review for workflows and signing configuration;
- Passkey or a hardware security key for the GitHub account.

The workflow verifies the release APK signing-certificate SHA-256 fingerprint:

```text
f3ae73d8068d20a80c48875d5c11775fdc79953241605705ec5c1e2d1e26f788
```

Continue using the same signing key for future updates. If the key is lost,
existing users must uninstall and reinstall the app. Keep at least two encrypted
offline backups and store passwords separately from the key files.
