# SUES Campus Privacy and Data Handling

[简体中文](PRIVACY.md) | **English**

Last updated: 2026-12-03

This document describes the Android and iOS applications in this repository.
It is not a privacy policy published by the university or a third-party service
and is not legal advice.

## 1. General handling

The app does not operate a developer-controlled backend server. It contains no
advertising, user-profiling, or behavioral-analytics SDK and does not
proactively upload locally stored data to a developer-controlled server. To
provide its features, the app connects directly to the university and
third-party services selected by the user.

## 2. Data stored locally

Data remains in the app sandbox or the platform's secure storage:

- Academic credentials: encrypted in Android Keystore on Android and stored in
  iOS Keychain using `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly` on iOS.
  They are used only to fill the user's chosen academic login page.
- Perfect Campus, U净, and other service sessions: maintained locally using the
  platform secure store or in-memory session state. They are not uploaded to a
  developer-controlled server.
- Courses, grades, exams, Chaoxing tasks, campus-card summaries, and U净 orders:
  cached locally for display and offline use.
- Home-card layout, navigation order, reminder settings, feature switches,
  and website shortcuts: stored locally. Clearing app data also removes
  shortcut configuration and icon files.
- Cookies created by academic, Chaoxing, and other web pages: managed by Android
  WebView or iOS WebKit for the sessions established by the user.

Android additionally stores the dormitory query path, parcel-pickup metadata,
and downloaded GitHub update packages. Parcel parsing stores only pickup
metadata such as the pickup code, courier, location, and deadline on this
device. It does not retain the original SMS body or upload it to a
developer-controlled server, and the metadata is removed when local data is
cleared. Update packages are verified by SHA-256 and cleaned up when no longer
needed.

The iOS application does not implement parcel parsing, dormitory electricity
automation, Android update installation, or cross-app accessibility automation.

## 3. Permissions and platform access

Common uses:

- Network access: connect directly to services chosen by the user.
- Notifications: display local reminders for courses, exams, homework, and
  Chaoxing tasks. Android can additionally notify about parcels and U净 orders.

Android:

- SMS read and receive: enabled only when the user turns on the experimental
  parcel feature. Matching and parsing happen locally; unmatched messages are
  not stored.
- Accessibility service: used only for a user-initiated dormitory electricity
  query, recharge-page flow, or Qianxin VPN assistance. It operates the relevant
  interface to complete the requested action and is not used to collect
  passwords or messages from other apps.
- Boot broadcast and exact alarms: restore reminders enabled by the user.
- Install unknown apps: requested only for a user-confirmed APK update.

iOS does not read SMS, other apps' notifications, or other apps' accessibility
trees. It cannot automatically connect or disconnect Qianxin VPN.

## 4. Network requests

The app sends information required for a request directly to the selected
service, such as login credentials, session cookies, school identifiers,
user-configured room paths, and query parameters. Those services process the
information under their own privacy policies, terms, and security practices.
The developer does not control their server-side processing.

Before deciding whether a VPN-backed shortcut or an Android academic refresh can
use the current network directly, the app sends an unauthenticated `HEAD` or
`GET` request to `https://jxfw.sues.edu.cn/student/login`. This reachability
probe does not include cookies, credentials, room data, or other campus business
data.

The app does not intentionally write real accounts, passwords, cookies, tokens,
SMS bodies, or dormitory paths into the source repository. Android update
checks read public GitHub Releases metadata and SHA-256 values only and do not
upload campus data to GitHub. If a direct GitHub APK download fails, the app may
fall back to the fixed public Release proxies `gh-proxy.com` and `ghfast.top`.
Those fallback requests contain only the public APK URL, a Range header, and a
generic User-Agent; they do not contain cookies, Authorization headers, account
data, or campus business data. The proxy operators may log request IP addresses
and times. An APK from any source must still pass the expected size and the
SHA-256 value supplied by the GitHub Release, and the package name and signing
certificate checks before installation can begin.

## 5. Deletion

Users can remove locally stored data through the in-app clear-data action.
Android users may also clear app storage or uninstall the app; iOS users may
delete the app and remove saved Keychain items through the in-app clear-data
action before uninstalling. iOS Keychain behavior after uninstall can vary by
system version, so the in-app action is the most reliable way to remove saved
credentials and sessions.

## 6. Risks

Third-party integrations may stop working when interfaces, web pages, login
policies, or terms change. Use of an unofficial client, shared login state, or
platform automation may invalidate an official app session, limit features, or
affect account status. Use only your own account and comply with university and
service-provider rules.
