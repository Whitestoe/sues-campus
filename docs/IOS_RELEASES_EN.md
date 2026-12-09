# iOS Build and Release Policy

[简体中文](IOS_RELEASES.md) | **English**

## Version source

iOS versions are defined in `ios/project.yml`:

- `MARKETING_VERSION`: user-visible version;
- `CURRENT_PROJECT_VERSION`: build number.

Until real-device testing is complete, the app stays in the `0.x` test stage and
must not be described as stable.

## Build

The build requires macOS, Xcode, and XcodeGen, or the repository workflow at
`.github/workflows/ios-unsigned-ipa.yml`.

```bash
cd ios
xcodegen generate
xcodebuild \
  -project SUESCampus.xcodeproj \
  -scheme SUESCampus \
  -configuration Release \
  -sdk iphoneos \
  -destination "generic/platform=iOS" \
  -derivedDataPath build \
  CODE_SIGNING_ALLOWED=NO \
  CODE_SIGNING_REQUIRED=NO \
  CODE_SIGN_IDENTITY="" \
  build
```

See [iOS installation and first-time setup](IOS_INSTALL_SIDESTORE_EN.md) for
unsigned IPA packaging and installation instructions. The recommended iOS
installation path uses the official LiveContainer + SideStore package.

## Stable assets

Versioned releases must use immutable tags:

```text
Tag:   ios-v<MARKETING_VERSION>
Asset: SUESCampus-<MARKETING_VERSION>-unsigned.ipa
```

Each versioned Release should include:

- the unsigned IPA;
- the IPA SHA-256 checksum;
- `LICENSE`, `LICENSES/`, and `THIRD_PARTY_NOTICES.md`;
- the corresponding build commit SHA;
- GitHub's generated source archive for the same tag.

## Release rules

1. Update `MARKETING_VERSION`, CHANGELOG, and any affected privacy text.
2. Commit and push `main`.
3. Create an `ios-vX.Y.Z` tag.
4. Build the IPA from that tag.
5. Verify that the IPA, source commit, and license files belong to the same
   version.
6. Never replace a published Release asset with an IPA built from another
   commit.

A manual workflow run creates only an Actions artifact and does not publish a
Release. A versioned Release is created only when an `ios-v*` tag is pushed.
