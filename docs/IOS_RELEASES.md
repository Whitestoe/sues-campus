# iOS 构建与发布规范

**简体中文** | [English](IOS_RELEASES_EN.md)

## 版本来源

iOS 版本号定义在 `ios/project.yml`：

- `MARKETING_VERSION`：用户可见版本；
- `CURRENT_PROJECT_VERSION`：构建号。

在未完成真机验证前，应用继续标记为 `0.1.0` 测试版本，不得描述为稳定版。

## 构建

需要 macOS、Xcode 和 XcodeGen，或使用仓库中的
`.github/workflows/ios-unsigned-ipa.yml`。

```bash
cd ios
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

生成未签名 IPA 的过程见 [iOS 安装与首次配置](IOS_INSTALL_SIDESTORE.md)。
iOS 安装入口推荐使用 LiveContainer + SideStore 官方组合包。

## 正式资产

版本化发布应使用不可变标签：

```text
Tag:   ios-v<MARKETING_VERSION>
Asset: SUESCampus-<MARKETING_VERSION>-unsigned.ipa
```

每个版本化 Release 应包含：

- 未签名 IPA；
- IPA 的 SHA-256 校验文件；
- `LICENSE`、`LICENSES/` 和 `THIRD_PARTY_NOTICES.md`；
- 对应构建提交 SHA；
- 与标签一致的 GitHub 自动源码归档。

## 发布规则

1. 先更新 `MARKETING_VERSION`、CHANGELOG 和必要的隐私说明；
2. 提交并推送 `main`；
3. 创建 `ios-vX.Y.Z` 标签；
4. 从该标签构建 IPA；
5. 验证 IPA、源码提交和许可证文件属于同一版本；
6. 发布后不得用另一提交构建的 IPA 覆盖该 Release 资产。

工作流手动运行只生成 Actions 构建产物，不发布 Release。只有推送 `ios-v*`
标签时才创建版本化 Release；禁止用另一提交的 IPA 覆盖既有版本资产。
