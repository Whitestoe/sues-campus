# SUES Campus

[简体中文](README.md) | **English**

> **Unofficial project.** This app is independently developed and maintained for
> personal learning, research, and private use. It is not affiliated with,
> endorsed by, commissioned by, or operated in cooperation with Shanghai
> University of Engineering Science or any third-party service mentioned in
> this repository. It is provided “as is”, without guarantees of real-time
> availability, completeness, accuracy, or continued operation.
>
> The project includes official web-page interaction, unofficial interfaces,
> and optional Android accessibility automation. These features may be subject
> to university rules and third-party terms of service, and may cause an
> official app session to be invalidated, an account or feature to become
> unavailable, or a related integration to stop working. Users are responsible
> for complying with applicable rules and accepting these risks. Open-source
> license compliance does not guarantee compliance with third-party terms.
>
> See [PRIVACY_EN.md](PRIVACY_EN.md) for data handling and
> [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for upstream projects and
> licenses.

SUES Campus is a personal Android client for Shanghai University of Engineering
Science. It provides a configurable home dashboard and a collapsible side
navigation drawer. Current modules include schedules, grades, exams, parcel
pickup notices, Chaoxing tasks, U净 usage records, campus card information,
dormitory electricity queries, reminders, and a toolbox.

## Features

- Weekly schedule grid with current-week calculation, room-specific class times,
  cached data, and a desktop widget for the next class.
- Current-semester grades and exam information with configurable reminders.
- Configurable atomic home widgets with compact and wide variants, reorderable
  layouts, cached data, and next-event countdowns.
- Campus card balance and transaction summary stored locally.
- Optional dormitory electricity query through the official Perfect Campus app
  and an Android accessibility service.
- Optional parcel-notice parsing from school pickup SMS messages. Only parsed
  pickup metadata is retained; full SMS bodies are not stored.
- Read-only Chaoxing task, exam, and check-in information from an independent
  WebView session.
- Read-only U净 washing, drying, and water-usage history with optional completion
  reminders.
- Local notifications for classes, exams, assignments, and U净 orders.

## Build

Requirements:

- JDK 17 or newer
- Android SDK Platform 36

Run from the repository root:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

The debug APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Data and privacy

The app does not operate a developer-controlled backend. Credentials, sessions,
cached academic data, settings, room paths, and parsed parcel metadata are
stored locally on the device. Academic credentials and selected session tokens
are encrypted with Android Keystore. Optional SMS and accessibility permissions
are used only for their documented features.

The complete disclosure is available in [PRIVACY_EN.md](PRIVACY_EN.md).

## License

This project is licensed under `GPL-3.0-only`. The complete license text is in
[LICENSE](LICENSE). If you distribute a modified version or APK, provide the
corresponding complete source code, build instructions, license text, and
existing copyright notices.

Upstream projects, direct dependencies, and their licenses are listed in
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
