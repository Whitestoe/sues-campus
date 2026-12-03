# iOS 免费安装说明

**简体中文** | [English](IOS_INSTALL_SIDESTORE_EN.md)

## 适用范围

本仓库的 `ios/` 使用 SwiftUI 开发，通过 GitHub Actions 生成未签名 IPA。用户使用
SideStore 和自己的免费 Apple ID 完成签名和安装，不需要付费 Apple Developer
Program，也不需要 Mac。

免费签名不是永久签名。证书通常约 7 天到期，SideStore 必须在过期前完成续签。

## 安装前准备

- 一台运行 Windows 或 macOS 的电脑，仅用于首次配置 SideStore；
- iPhone 或 iPad；
- 用户自己的免费 Apple ID；
- 从 SideStore 官方渠道下载工具。

不要使用共享企业证书、破解签名或其他来源不明的 IPA 签名服务。

## 首次配置

1. 按 SideStore 官方文档在电脑上生成配对文件。
2. 将配对文件导入 iPhone 上的 SideStore。
3. 在 SideStore 中使用自己的 Apple ID 完成首次登录和签名。
4. 打开 [iOS `ios-v0.1.0` Release](https://github.com/Whitestoe/sues-campus/releases/tag/ios-v0.1.0)。
5. 下载 `SUESCampus-0.1.0-unsigned.ipa` 和
   `SUESCampus-0.1.0-licenses.zip`；也可以在对应 GitHub Actions 运行记录中下载
   `SUESCampus-unsigned-ipa` 构建产物。
6. 在 iPhone 上通过 SideStore 导入 `SUESCampus-unsigned.ipa`。
7. 选择该 IPA，使用免费 Apple ID 签名并安装。

`ios-vX.Y.Z` 是不可变版本标签。Release 附带的 `SOURCE_COMMIT.txt` 记录构建提交，
GitHub 自动生成的源码归档和许可证 ZIP 对应同一标签。

## 后续续签

- 保持 SideStore 正常配置；
- 在证书到期前打开 SideStore 完成刷新；
- 自动续签失败时，重新选择已安装 App 的 IPA 完成签名；
- 免费 Apple ID 通常最多同时使用 3 个自签 App。

## 用户自行构建

必须使用 macOS 和 Xcode，或者 GitHub Actions：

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

生成的应用位于：

```text
ios/build/Build/Products/Release-iphoneos/SUESCampus.app
```

将其放入 `Payload/SUESCampus.app` 后压缩 `Payload` 目录即可得到未签名 IPA。

## 安全说明

- 仓库不会保存 Apple ID、密码、证书或 Provisioning Profile；
- 不使用来路不明的签名证书；
- SideStore 只能从官方发布渠道获取；
- 安装前可审阅 [LICENSE](../LICENSE)、[LICENSES/](../LICENSES/) 和
  [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md)；
- 第三方平台服务条款风险不会因免费签名而消失。
