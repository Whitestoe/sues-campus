# SUES Campus

[简体中文](README.zh-CN.md) | **English**

[![Android release][android-badge]][android-release]
[![iOS build][ios-badge]][ios-release]
[![License][license-badge]][license]
[![Platform][platform-badge]][docs]

An unofficial cross-platform campus assistant for Shanghai University of
Engineering Science. It brings schedules, grades, exams, campus-card activity,
Chaoxing tasks, U净 records, reminders, and configurable home cards into one
local-first app.

[Download](#download) • [Documentation][docs] • [iOS installation][ios-install]
• [Changelog][changelog] • [Contributing][contributing] • [Security][security]

> [!WARNING]
> This project is not affiliated with or authorized by the university or any
> connected third-party service. It is provided “as is”. Open-source license
> compliance does not replace compliance with university or service terms.
> Generative AI assisted development; the publisher remains responsible for
> feature decisions, data handling, and device verification.

## Platform support

| Platform | Status | Requirements |
| --- | --- | --- |
| Android | `1.3.1` stable | Android 8.0+ (API 26) |
| iOS / iPadOS | `0.5.1` test | iOS 17+; LiveContainer + SideStore or Xcode signing |

iOS remains a test release until real-device verification is complete.
WidgetKit is not included because the current free-signing distribution cannot
guarantee the required App Group entitlement.

## Download

| Platform | Package | Installation |
| --- | --- | --- |
| Android | [APK][android-release] | Install the signed APK and confirm the system prompt |
| iOS | [Unsigned IPA][ios-release] | Follow the [LiveContainer + SideStore guide][ios-install] |

Android packages are signed with the project’s stable release key. iOS packages
must be signed on the user’s device with their own Apple ID; never share an
Apple ID, password, verification code, or provisioning profile.

## Features

| Area | What it provides |
| --- | --- |
| Academic | Current-week schedule by default, whole-semester view, side-by-side overlap display, grades, GPA, and exams |
| Chaoxing | Assignments, exams, seven-day check-ins, deadlines, and countdowns |
| Campus card | Balance and current-month transaction categories |
| U净 | Washing, drying, and drinking-water records with monthly spending |
| Home | Reorderable information cards, six themes, image backgrounds, and glass controls |
| Quick links | Three-column shortcut grid with custom names, icons, ordering, and VPN markers |
| Reminders | Local notifications for courses, exams, Chaoxing tasks, and U净 orders |
| Data | Local cache, independent page refreshes, and local data clearing |
| Language | Simplified Chinese and English; Android supports in-app switching, and iOS follows the system language |

Android additionally supports parcel pickup parsing, dormitory electricity,
assisted VPN connection, and in-app APK updates.

## Quick start

1. Install the Android APK or follow the iOS installation guide.
2. Open **Account** and sign in only to the services you need.
3. Refresh each page when its cached data becomes stale.
4. Use **Toolbox** to configure appearance, language, reminders, permissions,
   navigation, test features, and updates.

## Technology

| Layer | Stack |
| --- | --- |
| Android | Kotlin, Jetpack Compose, WorkManager, WebView, and local JSON caching |
| iOS | SwiftUI, WebKit, Keychain, UIKit image processing, and GitHub Actions |
| Backend | None operated by the developer; requests go directly to selected services |

## Build and test

Android requires JDK 17+ and Android SDK Platform 36:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

To produce a release-signed test APK that can replace an installed release build, set
`ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and
`ANDROID_KEY_PASSWORD`, then run:

```powershell
.\tools\build.ps1 -ReleaseSigned
```

iOS builds require macOS/Xcode or the repository’s GitHub Actions workflow.
See the [iOS release policy][ios-releases].

## Privacy and security

- Credentials are stored in Android Keystore or iOS Keychain.
- Cookies and sessions remain in platform-managed WebView/WebKit stores.
- Campus data and transactions are cached locally, not uploaded to a
  developer-controlled backend.
- Perfect Campus normally allows one active session; signing in here may sign
  out the official app.
- Never publish credentials, cookies, tokens, room identifiers, or SMS content.

Read the [privacy notice][privacy] and [security policy][security] before use.

## Contributing

Issues and focused pull requests are welcome. Read [CONTRIBUTING.md][contributing]
before changing code or documentation. Security problems must use the private
reporting process described in [SECURITY.md][security].

## License

Licensed under GNU GPL v3.0 using SPDX `GPL-3.0-only`. See [LICENSE][license],
[LICENSES/](LICENSES/), and [THIRD_PARTY_NOTICES.md][third-party].

## Acknowledgments

- [HsxMark/MySUES](https://github.com/HsxMark/MySUES), GPL-3.0: academic
  interface discovery and course, grade, and exam logic.
- [sweetcornna/university-helper](https://github.com/sweetcornna/university-helper),
  MIT: Chaoxing login isolation and read-only parsing references.
- [baijuqi/ujing-mini](https://github.com/baijuqi/ujing-mini), MIT: U净 request
  fields and order parsing references.
- [Calvin-LL/Reorderable](https://github.com/Calvin-LL/Reorderable),
  Apache-2.0: Android drag-and-drop.

UI layout and interaction patterns were also informed by
[Now in Android](https://github.com/android/nowinandroid),
[Compose Samples](https://github.com/android/compose-samples),
[IceCubesApp](https://github.com/Dimillian/IceCubesApp),
[DockDoor](https://github.com/ejbills/DockDoor), and
[CodeEdit](https://github.com/CodeEditApp/CodeEdit). No source code was copied
from these projects; see [THIRD_PARTY_NOTICES.md][third-party] for details.

Exact revisions, dependency versions, and copyright notices are recorded in
[THIRD_PARTY_NOTICES.md][third-party].

[docs]: docs/README_EN.md
[ios-install]: docs/IOS_INSTALL_SIDESTORE_EN.md
[ios-releases]: docs/IOS_RELEASES_EN.md
[privacy]: docs/PRIVACY_EN.md
[security]: SECURITY.md
[contributing]: CONTRIBUTING.md
[changelog]: CHANGELOG_EN.md
[third-party]: THIRD_PARTY_NOTICES.md
[license]: LICENSE
[android-release]: https://github.com/Whitestoe/sues-campus/releases/tag/android-v1.3.1
[ios-release]: https://github.com/Whitestoe/sues-campus/releases/tag/ios-v0.5.1
[android-badge]: https://img.shields.io/badge/Android-1.3.1-3DDC84?logo=android&logoColor=white
[ios-badge]: https://img.shields.io/badge/iOS-0.5.1%20test-000000?logo=apple&logoColor=white
[license-badge]: https://img.shields.io/badge/license-GPL--3.0--only-blue
[platform-badge]: https://img.shields.io/badge/platform-Android%20%7C%20iOS-4C8BF5
