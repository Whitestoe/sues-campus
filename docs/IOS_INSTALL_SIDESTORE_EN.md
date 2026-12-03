# Free iOS Installation Guide

[简体中文](IOS_INSTALL_SIDESTORE.md) | **English**

## Scope

The `ios/` project uses SwiftUI and GitHub Actions produces an unsigned IPA.
Users sign and install it with SideStore and their own free Apple ID. A paid
Apple Developer Program membership and a Mac are not required.

Free signing is not permanent. Certificates usually expire after about seven
days, so SideStore must refresh the app before expiration.

## Before installation

- A Windows or macOS computer for initial SideStore setup;
- An iPhone or iPad;
- The user's own free Apple ID;
- SideStore downloaded from an official distribution channel.

Do not use shared enterprise certificates, cracked signing services, or IPAs
from untrusted sources.

## Initial setup

1. Generate a pairing file on the computer according to SideStore's official
   documentation.
2. Import the pairing file into SideStore on the iPhone.
3. Sign in to SideStore with your own Apple ID and complete its initial setup.
4. Open the [iOS `ios-v0.1.0` Release](https://github.com/Whitestoe/sues-campus/releases/tag/ios-v0.1.0).
5. Download `SUESCampus-0.1.0-unsigned.ipa` and
   `SUESCampus-0.1.0-licenses.zip`. The `SUESCampus-unsigned-ipa` artifact is
   also available from the corresponding GitHub Actions run.
6. Import `SUESCampus-unsigned.ipa` into SideStore on the iPhone.
7. Select the IPA, sign it with the free Apple ID, and install it.

`ios-vX.Y.Z` is an immutable release tag. `SOURCE_COMMIT.txt` identifies the
build commit, while GitHub's generated source archive and the license ZIP
correspond to the same tag.

## Renewal

- Keep SideStore configured correctly.
- Open SideStore before the certificate expires and refresh the app.
- If automatic renewal fails, reselect the installed app's IPA and sign it
  again.
- A free Apple ID generally supports at most three self-signed apps at once.

## Build it yourself

Building requires macOS with Xcode, or GitHub Actions:

```bash
cd ios
brew install xcodegen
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

The app is generated at:

```text
ios/build/Build/Products/Release-iphoneos/SUESCampus.app
```

Place it at `Payload/SUESCampus.app`, then compress the `Payload` directory to
create an unsigned IPA.

## Security

- The repository does not store Apple IDs, passwords, certificates, or
  provisioning profiles.
- Do not use certificates from unknown sources.
- Obtain SideStore only from its official distribution channels.
- Review [LICENSE](../LICENSE), [LICENSES/](../LICENSES/), and
  [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md) before installation.
- Free signing does not remove risks related to third-party service terms.
