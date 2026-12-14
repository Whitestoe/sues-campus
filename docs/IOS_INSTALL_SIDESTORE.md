# iOS 免费安装：LiveContainer + SideStore

**简体中文** | [English](IOS_INSTALL_SIDESTORE_EN.md)

本教程只提供官方入口和本项目的安装顺序，不重复编写 LiveContainer、SideStore
或签名工具的下载与配置步骤。相关步骤可能变化，请始终以官方文档为准。

> [!IMPORTANT]
> LiveContainer 不会取消 Apple 对宿主 App 的签名限制。首次安装仍需一次电脑引导；
> 后续刷新无需电脑，但要求 Wi-Fi、LocalDevVPN 和 SideStore 正常工作。

## 推荐组合

请选择 **LiveContainer + SideStore** 官方组合包。该版本内置 SideStore，只需一个
免费 Apple ID 签名槽位，可在 LiveContainer 内运行本项目和其他 IPA。

- [LiveContainer 官方安装指南][lc-guide]
- [LiveContainer 官方项目与发布页][lc-project]
- [LiveContainer + SideStore 官方最新 IPA][lc-ipa]
- [SideStore 官方安装前置条件][sidestore-prerequisites]

> [!CAUTION]
> 只使用官方开源构建。闭源重打包版本、共享证书和在线代签服务可能接触
> LiveContainer 内的登录凭据和应用数据。

## 安装流程

1. 打开 [LiveContainer 官方安装指南][lc-guide]。
2. 选择 **LiveContainer + SideStore**，按官方页面完成首次安装。
3. 首次安装通常需要一台电脑、Wi-Fi 和用户自己的 Apple ID；完成后不再需要每次
   连接电脑。
4. 打开本项目的 [iOS 0.3.11 Release][sues-ios-release]，
   下载 `SUESCampus-0.3.11-unsigned.ipa`。
5. 在 LiveContainer 中点击右上角加号导入该 IPA，然后启动。
6. 在 LiveContainer 的项目专属设置中开启 **Fix Local Notifications**；如果文件
   选择器异常，再开启 **Fix File Picker**。
7. 保持 Wi-Fi；安装、更新或刷新时按 SideStore 官方要求开启 LocalDevVPN。

免费 Apple ID 证书通常约 7 天有效，LiveContainer 内置的 SideStore 会在后台尝试
刷新宿主 App。刷新失败时打开 SideStore 手动刷新，不要重新安装并覆盖应用数据。

## 使用 Agent 助手安装

可以在明确授权后让 Agent 协助：

- 打开并核对上述官方页面和项目 Release；
- 下载 `LiveContainer+SideStore.ipa` 与本项目 IPA；
- 核对文件名、下载域名和 SHA-256；
- 在已授权的设备连接环境中执行可自动化的安装步骤。

Apple ID 登录、双重认证、密码和验证码必须由用户本人完成。不要把这些凭据发送给
Agent、写入对话或提交到仓库。

## 兼容性与限制

- LiveContainer 不能取消 Apple 对宿主 App 的签名和有效期限制；
- 免费账号仍为约 7 天，付费 Apple Developer 账号通常为约 365 天；
- 首次安装 SideStore/LiveContainer 仍需要一次电脑引导；
- App Extension、远程推送等能力不受支持；本项目使用本地通知，需开启官方修复项；
- 内部 App 之间的文件隔离有限，不要加入来源不明的 IPA；
- 兼容性以 [LiveContainer 官方指南][lc-guide]
  和官方兼容性列表为准。

## 安全说明

- 仓库不会保存 Apple ID、密码、验证码、证书或 Provisioning Profile；
- 只从 LiveContainer、SideStore 和本项目 GitHub Releases 下载文件；
- 安装前可审阅 [LICENSE](../LICENSE)、[LICENSES/](../LICENSES/) 和
  [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md)；
- 免费签名不会消除学校或第三方服务条款风险。

[lc-guide]: https://livecontainer.github.io/docs/installation
[lc-project]: https://github.com/LiveContainer/LiveContainer
[lc-ipa]: https://github.com/LiveContainer/LiveContainer/releases/latest/download/LiveContainer+SideStore.ipa
[sidestore-prerequisites]: https://docs.sidestore.io/docs/installation/prerequisites
[sues-ios-release]: https://github.com/Whitestoe/sues-campus/releases/tag/ios-v0.3.11
