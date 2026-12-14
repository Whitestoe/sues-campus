# Free iOS Installation: LiveContainer + SideStore

[简体中文](IOS_INSTALL_SIDESTORE.md) | **English**

This guide links to the official setup instructions and explains only the order
required for this project. LiveContainer, SideStore, and signing-tool setup are
not duplicated here because they may change. Always use the official guides.

> [!IMPORTANT]
> LiveContainer does not remove Apple's signing requirements for the host app.
> The first installation still needs a one-time computer bootstrap. Later
> refreshes do not need a computer, but require Wi-Fi, LocalDevVPN, and a working
> SideStore setup.

## Recommended package

Choose the official **LiveContainer + SideStore** package. It includes SideStore
and uses one free Apple ID signing slot to run this project and other IPAs inside
LiveContainer.

- [Official LiveContainer installation guide][lc-guide]
- [Official LiveContainer project and releases][lc-project]
- [Official latest LiveContainer + SideStore IPA][lc-ipa]
- [Official SideStore prerequisites][sidestore-prerequisites]

> [!CAUTION]
> Use official open-source builds only. Closed-source repackages, shared
> certificates, and online signing services may access credentials and app data
> inside LiveContainer.

## Installation order

1. Open the [official LiveContainer installation guide][lc-guide].
2. Choose **LiveContainer + SideStore** and complete the official first-time
   installation.
3. The first installation generally requires a computer, Wi-Fi, and the user's
   own Apple ID. A computer connection is not required for every refresh.
4. Open this project's
   [iOS 0.3.10 release][sues-ios-release]
   and download `SUESCampus-0.3.10-unsigned.ipa`.
5. In LiveContainer, tap the add button in the upper-right corner, import the
   IPA, and launch it.
6. Enable **Fix Local Notifications** in the app-specific settings. Enable
   **Fix File Picker** only if the system file picker does not work.
7. Keep Wi-Fi available. Follow SideStore's official instructions and enable
   LocalDevVPN while installing, updating, or refreshing apps.

Free Apple ID certificates usually last about seven days. The built-in SideStore
will try to refresh the LiveContainer host in the background. If that fails,
open SideStore and refresh manually instead of reinstalling over app data.

## Agent-assisted installation

With explicit permission, an Agent can help to:

- open and verify the official pages and this project's release;
- download `LiveContainer+SideStore.ipa` and the project IPA;
- verify filenames, download domains, and SHA-256 values;
- perform automatable steps when an authorized device connection is available.

Apple ID sign-in, two-factor authentication, passwords, and verification codes
must be completed by the user. Never send these credentials to an Agent, place
them in chat, or commit them to the repository.

## Compatibility and limits

- LiveContainer does not remove Apple's signing or expiration requirements for
  the host app;
- free accounts usually expire after about seven days; paid Apple Developer
  accounts usually last about 365 days;
- SideStore/LiveContainer first-time installation still requires a one-time
  computer bootstrap;
- App Extensions and remote push notifications are unsupported; this project
  uses local notifications and may require the official compatibility fix;
- file isolation between guest apps is limited, so do not import untrusted IPAs;
- follow the [official LiveContainer guide][lc-guide]
  and its compatibility list.

## Security

- The repository never stores Apple IDs, passwords, verification codes,
  certificates, or provisioning profiles;
- Download only from LiveContainer, SideStore, and this project's GitHub
  Releases;
- Review [LICENSE](../LICENSE), [LICENSES/](../LICENSES/), and
  [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md) before installation;
- Free signing does not remove university or third-party service-term risks.

[lc-guide]: https://livecontainer.github.io/docs/installation
[lc-project]: https://github.com/LiveContainer/LiveContainer
[lc-ipa]: https://github.com/LiveContainer/LiveContainer/releases/latest/download/LiveContainer+SideStore.ipa
[sidestore-prerequisites]: https://docs.sidestore.io/docs/installation/prerequisites
[sues-ios-release]: https://github.com/Whitestoe/sues-campus/releases/tag/ios-v0.3.10
