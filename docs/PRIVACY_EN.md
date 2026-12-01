# SUES Campus Privacy and Data Handling

[简体中文](PRIVACY.md) | **English**

Last updated: 2026-11-29

This document describes the SUES Campus Android application in this repository.
It is not a privacy policy published by the university or a third-party service,
and it is not legal advice.

## 1. General handling

The app does not operate a developer-controlled backend server. It contains no
advertising, user-profiling, or behavioral-analytics SDK, and it does not
proactively upload locally stored data to a developer-controlled server. To
provide its features, the app connects directly to the university and
third-party services that the user chooses to access.

## 2. Data stored locally

The following data is stored only in the app sandbox or Android system
components:

- Academic username and password: encrypted with Android Keystore and stored in
  the app's private directory for automatic school login form filling. Whether
  to connect the Qianxin VPN is left to the user based on the university's
  current network policy.
- Perfect Campus sessions, U净 session tokens, and related account information:
  encrypted with Android Keystore and used to maintain sessions established by
  the user.
- Courses, grades, exams, Chaoxing assignments and check-ins, campus-card
  summaries, and U净 orders: cached locally for display and offline use.
- Dormitory query path, home-widget layout, navigation order, reminder settings,
  and feature switches: stored locally.
- Website shortcuts: names, URLs, per-item VPN requirements, and user-selected
  icons are stored in the app's private directory. Clearing local data removes
  both the configuration and icon files.
- GitHub Release update packages: downloaded from this project's official
  releases into the app's private directory, verified with SHA-256, and handed
  to the Android system installer. WorkManager continues the download in the
  background and displays progress notifications. Expired update packages are
  cleaned up on a later launch.
- Parcel-pickup information: only the courier, pickup location, shelf code, and
  timestamp parsed from a matching school pickup SMS are retained. Original SMS
  bodies are not stored.
- Cookies created by academic and Chaoxing web pages: managed by Android WebView
  to maintain sessions established by the user.

## 3. Permissions

- Network and network state: access university, Perfect Campus, Chaoxing, and
  U净 services.
- Notifications: display local reminders for classes, exams, assignments,
  parcels, and U净 orders.
- Boot broadcast and exact alarms: restore enabled reminders after a device
  restart.
- SMS read and receive: used only after the user enables the experimental parcel
  feature and grants permission. Matching and parsing happen locally; messages
  that do not match the parser are not stored.
- Accessibility service "SUES Campus Automation": used only when the user
  initiates an electricity query, recharge flow, or accessibility-assisted
  Qianxin VPN connection. It reads and operates the Perfect Campus or VPN
  interface to complete that user-initiated action. It is not used to collect
  passwords or messages from other apps.
- Install unknown apps: requested only when the user chooses to download and
  install an APK update for this project. Android always requires confirmation
  and checks whether the old and new APKs have the same signing identity.

## 4. Network requests

The app sends information required for a request directly to the service chosen
by the user, such as login credentials, session cookies, school identifiers,
user-configured room paths, and query parameters. Those requests are subject to
the privacy policies, terms, and security practices of the university and the
relevant third-party services. The developer does not control server-side
processing by those services.

The app does not intentionally write real accounts, passwords, cookies, tokens,
SMS bodies, or dormitory paths into the source repository.

The automatic update checker reads only public GitHub Releases metadata. It does
not upload accounts, cookies, tokens, student IDs, room identifiers, or campus
business data to GitHub.

## 5. Deletion

Users can remove locally stored app data through the in-app local-data clearing
feature, Android app settings, or by uninstalling the app. WebView cookies,
private app caches, settings, and session files are removed when app data is
cleared. Android also removes Keystore keys associated with the app when it is
uninstalled. Exact behavior depends on the Android platform implementation on
the device.

## 6. Risks

Third-party integrations may stop working when interfaces, web pages, login
policies, or terms change. Use of an unofficial client, shared login state, or
accessibility automation may invalidate an official app session, limit features,
or affect account status. Use only your own account and comply with university
and service-provider rules.
