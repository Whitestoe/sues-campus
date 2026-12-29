# Third-party sources, dependencies, and licenses

This project is distributed under GNU General Public License v3.0 using the
SPDX identifier `GPL-3.0-only`. The complete license texts are available in
[LICENSES/](LICENSES/). This document records the upstream projects and
dependencies used by the Android and iOS implementations. It is not legal
advice.

## Referenced or adapted projects

### HsxMark/MySUES

- Project: <https://github.com/HsxMark/MySUES>
- Reviewed revision: `69d66f3beb8075f2b6cbca3dbfad99a9cdc47ffd`
- License: `GPL-3.0`
- Use: academic interface discovery, data structures, and course, grade, and
  exam logic. Parts were reimplemented in Kotlin and translated to Swift.

### sweetcornna/university-helper

- Project: <https://github.com/sweetcornna/university-helper>
- Reviewed revision: `78be73bd93f606b089447463868b320c9d9dde8b`
- License: `MIT`
- Use: Chaoxing login isolation, read-only endpoint behavior, and task parsing.

### baijuqi/ujing-mini

- Project: <https://github.com/baijuqi/ujing-mini>
- Reviewed revision: `80c940eeeb5aec4b2434a43b17e715a1ac996791`
- License: `MIT`
- Use: U净 request headers, order fields, and read-only response parsing.

### Calvin-LL/Reorderable

- Project: <https://github.com/Calvin-LL/Reorderable>
- Reviewed revision: `66de5751227c440bcdbd63acc94999231ed67487`
- License: `Apache-2.0`
- Use: Android drag-and-drop dependency version `3.1.0`; not linked on iOS.

The iOS application is a platform-specific Swift implementation of the same
product behavior as the Android application. It does not embed the Flutter UI
or runtime from MySUES and does not link the Android-only Reorderable library.

## UI design and interaction references

The 2026 Android and iOS interface refresh consulted the projects below for
layout, navigation, typography, accessibility, and interaction patterns. No
source code, assets, or other files from these projects were copied or adapted;
they are not runtime or build dependencies. Material Design 3 guidance and the
Apple Human Interface Guidelines were consulted as design specifications.

- [android/nowinandroid](https://github.com/android/nowinandroid) (`Apache-2.0`):
  design-token structure, typography roles, adaptive navigation, and empty
  states.
- [android/compose-samples](https://github.com/android/compose-samples)
  (`Apache-2.0`): responsive layout, list-item hierarchy, and accessibility
  semantics.
- [Dimillian/IceCubesApp](https://github.com/Dimillian/IceCubesApp)
  (`AGPL-3.0`): Dynamic Type text-style roles, shared card styling, grouped
  settings, and placeholder-view structure. Patterns only; no code was reused.
- [ejbills/DockDoor](https://github.com/ejbills/DockDoor) (license not
  verified at review time): grouped settings sections, footnotes beside
  controls, and accessible icon buttons. Patterns only; no code was reused.
- [CodeEditApp/CodeEdit](https://github.com/CodeEditApp/CodeEdit) (`MIT`):
  content-unavailable empty-state structure and icon-based settings
  categories. Patterns only; no code was reused.

## MIT copyright notices

- `Copyright (c) 2024 Unified Sign-In Platform Contributors`
- `Copyright (c) 2026 baijuqi`

The complete MIT permission notice is in [LICENSES/MIT.txt](LICENSES/MIT.txt)
and must remain with copies or substantial portions of the MIT-licensed work.

## Android runtime dependencies

| Component | Version | SPDX license |
| --- | --- | --- |
| AndroidX Core KTX | `1.15.0` | `Apache-2.0` |
| AndroidX ExifInterface | `1.4.2` | `Apache-2.0` |
| AndroidX Activity Compose | `1.9.3` | `Apache-2.0` |
| AndroidX Lifecycle ViewModel Compose | `2.8.7` | `Apache-2.0` |
| AndroidX WorkManager | `2.9.1` | `Apache-2.0` |
| Jetpack Compose BOM | `2024.12.01` | `Apache-2.0` |
| Material 3 | Managed by the Compose BOM | `Apache-2.0` |
| OkHttp | `4.12.0` | `Apache-2.0` |
| Calvin-LL/Reorderable | `3.1.0` | `Apache-2.0` |

The complete Apache License 2.0 text is in
[LICENSES/Apache-2.0.txt](LICENSES/Apache-2.0.txt).

## iOS platform dependencies

The iOS target is built with Apple-provided SwiftUI, WebKit, Security,
CommonCrypto, CryptoKit, Foundation, and UserNotifications frameworks. The
repository does not currently declare external Swift Package Manager,
CocoaPods, or Carthage dependencies. Apple SDK terms remain separate from the
open-source licenses listed in this document.

## Distribution requirements

When distributing an APK, IPA, or modified source archive:

- provide the corresponding complete source for the exact binary revision;
- retain [LICENSE](LICENSE), [LICENSES/](LICENSES/), and this document;
- preserve the upstream copyright and attribution notices listed above;
- identify any modified files and the commit or tag used to build the binary.

Original project code is Copyright (C) 2026 Whitestoe and is licensed under
`GPL-3.0-only`. Third-party product names and services remain the property of
their respective owners.
