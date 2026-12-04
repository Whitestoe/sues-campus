# SUES Campus

[简体中文](README.zh-CN.md) | **English**

SUES Campus is an unofficial personal project for Shanghai University of
Engineering Science. It provides one place to view schedules, grades, exams,
campus card data, Chaoxing tasks, and U净 records.

> **Notice:** This project is not affiliated with or authorized by the
> university or any third-party service it connects to, and is provided “as is”.
> Generative AI assisted development; the publisher is responsible for feature
> decisions, data handling, and device verification. Open-source license
> compliance does not guarantee compliance with third-party terms of service.

## Versions

- **Android:** `1.1.2` stable.
- **iOS:** `0.1.0` test build. The source includes the current appearance and
  interaction refresh, and the unsigned IPA builds successfully in GitHub
  Actions. Real-device verification is pending.

## Download

- [Latest Android release](https://github.com/Whitestoe/sues-campus/releases/tag/android-v1.1.2)
- [Unsigned iOS IPA](https://github.com/Whitestoe/sues-campus/releases/tag/ios-v0.1.0)

The recommended iOS path is the official LiveContainer + SideStore package.
See the [iOS installation guide](docs/IOS_INSTALL_SIDESTORE_EN.md) for the
official download links and Agent-assisted setup checklist.

## Quick start

1. Install the Android APK or the signed iOS IPA.
2. Sign in to required services from **Account**; credentials and sessions stay
   on the device.
3. Refresh each data page independently after login or when cached data becomes
   stale.
4. Configure the home layout, themes, permissions, reminders, and test
   features from **Toolbox**.

## Features

| Area | Available features |
|---|---|
| Academic | Weekly/full-semester schedule, rotating overlaps, grades, GPA, and exams |
| Chaoxing | Assignments, exams, seven-day check-ins, and countdowns |
| Campus card | Balance and current-month transaction categories |
| U净 | Washing, drying, drinking-water records, and monthly spending |
| Home | Addable and reorderable widgets, six themes, image backgrounds, and glass controls |
| Quick links | Three-column website shortcuts with custom names, icons, ordering, and VPN markers |
| Reminders | Local notifications for courses, exams, Chaoxing tasks, and U净 orders |
| Data | Local cache, manual refresh, and local data clearing |

Android additionally provides parcel tracking, dormitory electricity, VPN
automation, in-app updates, and home-screen widgets. iOS omits cross-app
automation, SMS or notification monitoring, automatic VPN operation, and
WidgetKit widgets because of platform and free-signing limits.

## Tech stack

- **Android:** Kotlin, Jetpack Compose, WorkManager, WebView, and Room-free
  local caching.
- **iOS:** SwiftUI, WebKit, Keychain-backed local sessions, and GitHub Actions
  for unsigned IPA builds.
- **Backend:** no developer-operated data backend; requests go directly to the
  school or third-party service selected by the user.

## Build

Android requires JDK 17+ and Android SDK Platform 36:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

iOS requires macOS + Xcode or the GitHub Actions workflow. See [iOS release process](docs/IOS_RELEASES_EN.md).

## Data and security

- The app does not operate a developer-controlled business backend;
- Credentials are stored in platform secure storage on the device;
- Cookies, sessions, schedules, grades, and transaction caches are not uploaded to a developer server;
- Perfect Campus normally permits one active session, so signing in here may sign out the official app;
- Never publish credentials, cookies, tokens, room identifiers, or SMS content.

See [Privacy](docs/PRIVACY_EN.md) and [Security](SECURITY.md) for details.

## License

This project is licensed under GNU General Public License v3.0, SPDX
`GPL-3.0-only`. See [LICENSE](LICENSE) and [LICENSES/](LICENSES/). Third-party
sources are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Documents

- [Documentation index](docs/README_EN.md)
- [Changelog](CHANGELOG_EN.md)
- [Contributing](CONTRIBUTING.md)
- [Android release process](docs/ANDROID_RELEASES_EN.md)
- [iOS release process](docs/IOS_RELEASES_EN.md)
- [iOS installation](docs/IOS_INSTALL_SIDESTORE_EN.md)
- [Privacy](docs/PRIVACY_EN.md)
- [Security](SECURITY.md)
- [Code of Conduct](CODE_OF_CONDUCT.md)

## Credits

This project builds on interface research and open-source work from:

- [HsxMark/MySUES](https://github.com/HsxMark/MySUES), GPL-3.0:
  academic interface discovery and course, grade, and exam logic;
- [sweetcornna/university-helper](https://github.com/sweetcornna/university-helper),
  MIT: Chaoxing login isolation and read-only task parsing references;
- [baijuqi/ujing-mini](https://github.com/baijuqi/ujing-mini), MIT:
  U净 request fields, order data, and read-only parsing references;
- [Calvin-LL/Reorderable](https://github.com/Calvin-LL/Reorderable),
  Apache-2.0: Android drag-and-drop dependency;
- [CanHub/Android-Image-Cropper](https://github.com/CanHub/Android-Image-Cropper),
  Apache-2.0: Android background crop workflow.

The iOS implementation is native Swift and does not embed the MySUES Flutter
runtime or the Android-only drag-and-drop library. Exact upstream revisions,
copyright notices, and dependency versions are recorded in
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
