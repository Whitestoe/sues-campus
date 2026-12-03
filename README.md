# SUES Campus

[简体中文](README.zh-CN.md) | **English**

> **Unofficial project.** This app is independently developed and maintained for
> personal learning, research, and private use. It is not affiliated with,
> endorsed by, commissioned by, or operated in cooperation with Shanghai
> University of Engineering Science or any third-party service mentioned in this
> repository. The project is provided “as is”, without guarantees of real-time
> availability, completeness, accuracy, or continued operation. Open-source
> license compliance does not guarantee compliance with university or
> third-party terms of service. Rights granted by this project are governed by
> GNU General Public License v3.0 (GPL-3.0).

> **AI-assisted development disclosure.** Generative AI tools were used for
> requirements analysis, code generation, refactoring, test cases, and
> documentation. The publisher is responsible for feature decisions, account
> and data handling rules, build and release decisions, and real-device
> verification. AI output may contain errors, omissions, or security risks.
> Review the source code and verify it independently before use. This
> disclosure does not alter the project's GPL-3.0 license, third-party copyright
> notices, or the user's responsibility to comply with university and
> third-party terms of service.

## Platform support

- Android: `1.1.1` stable release with the full feature set;
- iOS: `0.1.0`; core feature migration is present, but the latest Android
  `1.1.1` visual redesign, in-app background/icon crop workflow, and
  home-screen WidgetKit extension are not yet fully synchronized. Real-device
  verification has not been performed.

See [docs/IOS_INSTALL_SIDESTORE_EN.md](docs/IOS_INSTALL_SIDESTORE_EN.md) for free iOS
signing and installation.

## Downloads

- [Latest Android release](https://github.com/Whitestoe/sues-campus/releases/tag/android-v1.1.1)
- [Latest versioned unsigned iOS IPA](https://github.com/Whitestoe/sues-campus/releases/tag/ios-v0.1.0)

The iOS build is unsigned and requires SideStore or Xcode signing. See the
[iOS installation guide](docs/IOS_INSTALL_SIDESTORE_EN.md) before installing.

## Shared features

- Collapsible side navigation and configurable home widgets;
- Current and upcoming schedule with building-specific class times;
- Current-semester grades, GPA, credits, and exam arrangements;
- Perfect Campus card balance and current-month transactions;
- Chaoxing assignments, exams, and the most recent seven days of check-ins,
  with continuously updating remaining-time labels;
- Both platforms provide a three-column custom website shortcut page with
  names, uploaded images, first-character fallback icons, per-item VPN
  requirements, managed drag sorting, and deletion;
- Read-only U净 washing, drying, and water-use records with monthly spending;
- Local reminders for courses, exams, and tasks;
- Local caching, manual refresh, and local data clearing;
- Responsive widget columns, widget heights, and sidebar behavior based on
  available window width.

The compact Chaoxing home widget rotates through the nearest homework, active
check-in, and nearest exam. It shows a numeric countdown and exact deadline,
and removes expired items from the home dashboard immediately.

## Android-only features

- Experimental parcel pickup parsing from matching school SMS messages;
- Dormitory electricity query through the official Perfect Campus app and an
  Android accessibility service;
- Qianxin VPN launch and accessibility-assisted connection;
- Built-in Perfect Campus, VPN, and U净 app shortcuts; website entries that need
  campus access first test direct campus-network availability, then fall back
  to automatic VPN connection;
- Optional “Chaoxing event monitor · test” switch, disabled by default;
- In-app GitHub Release checks with accumulated notes across skipped versions;
  APK updates support resumable background downloads, fixed mirror fallback,
  notification progress, SHA-256 verification, and the Android system installer;
- Android home-screen widget.

When the monitor test is enabled, the app attempts to observe
`com.chaoxing.mobile` system notifications and SMS messages containing
Chaoxing-related keywords, then schedules one read-only background sync. It
requires SMS permission and notification access, and does not store notification
or SMS bodies. The feature may fail because notification formats, SMS sources,
cookies, and page structures can change. It does not perform fixed-interval
polling.

Background refresh reuses course routes and assignment entry URLs saved by the
foreground WebView sync. After installation or re-login, complete one foreground
Chaoxing sync first. Expired cookies, CAPTCHAs, and anti-spider verification
still require user interaction.

## iOS scope

- Core account, academic, Chaoxing, U净, quick-link, home-module, and reminder
  features shared with Android;
- An unsigned IPA can be built by GitHub Actions and signed for free with
  SideStore;
- Website shortcuts first test whether the campus academic endpoint is directly
  reachable. Entries requiring VPN prompt the user to connect manually because
  iOS cannot automatically operate Qianxin VPN;
- No parcel parsing, dormitory electricity, accessibility automation, or VPN
  automation;
- No WidgetKit home-screen extension yet;
- The Android 1.1.1 six-theme redesign and custom image/icon crop page are not
  yet fully synchronized; iOS still uses the earlier appearance implementation;
- iOS does not allow third-party apps to read other apps’ notifications or SMS,
  so there is no Android-equivalent notification monitor or instant background
  trigger;
- iOS background refresh is scheduled by the operating system and cannot
  guarantee real-time updates.

## Data and security

- The app does not operate a developer-controlled business backend;
- Academic credentials are encrypted using platform secure storage;
- Campus card, U净, and Chaoxing sessions remain on the device;
- Courses, grades, exams, and transaction records are cached locally and are not
  uploaded to a developer server;
- Parcel parsing stores only extracted pickup metadata, never original SMS
  bodies;
- The Chaoxing monitor test does not store notification or SMS bodies;
- Perfect Campus usually allows only one active session, so third-party login may
  sign out the official app;
- Third-party interfaces may require updates when their fields change.

See [docs/PRIVACY_EN.md](docs/PRIVACY_EN.md) for the complete disclosure. For
security issues, follow [SECURITY.md](SECURITY.md) and use
private vulnerability reporting. Never post credentials, cookies, tokens, or
sensitive reproduction data publicly.

## Build

Android requirements: JDK 17+ and Android SDK Platform 36.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

The APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

iOS requires macOS + Xcode, or the repository’s GitHub Actions workflow:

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
  build
```

## License

This project is licensed under GNU General Public License v3.0 (GPL-3.0). The
SPDX license identifier is `GPL-3.0-only`. The complete text is in
[LICENSE](LICENSE) and [LICENSES/](LICENSES/). If you distribute a modified
version or binary, provide the
corresponding complete source code, build instructions, license text, and
existing copyright notices. Third-party sources and dependencies are listed in
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Project documents

- [Changelog](CHANGELOG_EN.md)
- [Android release process](docs/ANDROID_RELEASES_EN.md)
- [iOS release process](docs/IOS_RELEASES_EN.md)
- [Adaptive layout](docs/ADAPTIVE_LAYOUT_EN.md)
- [Home atomic widget specification](docs/HOME_ATOMIC_WIDGET_SPEC_EN.md)
- [Privacy and data handling](docs/PRIVACY_EN.md)
- [Security policy](SECURITY.md)
- [Contributing](CONTRIBUTING.md)

## Credits

- [HsxMark/MySUES](https://github.com/HsxMark/MySUES): GPL-3.0, academic
  interfaces and business design;
- [sweetcornna/university-helper](https://github.com/sweetcornna/university-helper):
  MIT, Chaoxing read-only interfaces and field parsing design reference;
- [baijuqi/ujing-mini](https://github.com/baijuqi/ujing-mini): MIT, U净 request
  field reference;
- [Calvin-LL/Reorderable](https://github.com/Calvin-LL/Reorderable):
  Apache-2.0, Compose drag-and-drop component.
