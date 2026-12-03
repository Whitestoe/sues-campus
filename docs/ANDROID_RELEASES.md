# Android 发布与自动更新

**简体中文** | [English](ANDROID_RELEASES_EN.md)

Android App 最多每 24 小时读取一次 GitHub Releases，只接受以下格式的正式版本：

```text
Tag:   android-v<versionName>
Asset: SUES-Campus-<versionName>.apk
```

Release 必须由 GitHub 为 APK 生成 `sha256` digest。App 下载后会在本机重新计算
SHA-256，校验成功后通过 `FileProvider` 打开 Android 系统安装器。安装过程始终需要
用户确认，并且 Android 会拒绝与当前 App 签名不一致的更新包。

下载任务由 WorkManager 执行并显示进度通知。关闭更新对话框或退到后台不会取消
下载；需要停止时应在通知或更新对话框中使用“取消下载”。

## 发布步骤

1. 在 `app/build.gradle.kts` 同时提高 `versionCode` 和 `versionName`。
2. 提交代码并推送 `main`。
3. 创建与 `versionName` 一致的标签：

   ```bash
   git tag android-v1.1.1
   git push origin android-v1.1.1
   ```

4. `android-release.yml` 会构建签名 APK、运行测试和 lint、验证签名，并在
   GitHub Releases 创建正式版本。工作流同时上传 APK 校验文件、许可证归档和构建
   提交信息，并在 Release 正文中链接对应源码。

版本日志必须使用以下 Android 专用标记包围 App 内更新说明。工作流只提取这段内容，
缺少标记时会拒绝发布，避免 Android 更新详情混入 iOS 事项。

该标记区段只写用户可感知的新增、优化和修复结果，不写构建方法、仓库配置、
Secret 迁移、Actions 版本、签名流程等实现细节。

```markdown
<!-- android-release-notes:start -->
### 修复

- Android 用户可见的更新内容
<!-- android-release-notes:end -->
```

## 发布前检查

- `versionCode`、`versionName`、README 和 CHANGELOG 保持一致；
- 标签创建后不得删除并重新指向另一提交；
- Release 必须可从同一标签获取完整源码；
- Release 或附带归档必须包含 `LICENSE`、`LICENSES/` 和
  `THIRD_PARTY_NOTICES.md`；
- APK、SHA-256 文件和许可证归档均使用正式文件名；
- 不使用个人账号、Cookie、token、真实寝室或短信内容作测试数据。

GitHub 会为 Release 标签自动生成源码归档。发布者仍应在 Release 说明中提供源码、
许可证和隐私说明入口。

## GitHub Actions Secrets

签名相关值应存放在名为 `android-release` 的受保护 Environment Secrets 中，
不建议继续使用 Repository Secrets：

- `ANDROID_RELEASE_KEYSTORE_BASE64`
- `ANDROID_RELEASE_KEYSTORE_PASSWORD`
- `ANDROID_RELEASE_KEY_ALIAS`
- `ANDROID_RELEASE_KEY_PASSWORD`

发布工作流只允许 `android-v*` 标签使用该 Environment。仓库管理员还应在
GitHub 设置中配置：

- `main` 分支规则集：禁止删除和强制推送；
- `android-v*` 标签规则集：禁止删除和移动已有标签；
- 默认 `GITHUB_TOKEN` 只读，仅发布 Job 临时拥有 `contents: write`；
- 所有 Actions 固定到完整提交 SHA；
- 对工作流和签名配置启用 CODEOWNERS 审查；
- GitHub 账号启用 Passkey 或硬件安全密钥。

工作流会校验正式 APK 的签名证书 SHA-256 指纹：

```text
f3ae73d8068d20a80c48875d5c11775fdc79953241605705ec5c1e2d1e26f788
```

长期更新必须持续使用同一个签名密钥。丢失密钥后，已安装版本只能卸载后重新安装。
至少保留两份离线加密备份，且不要把备份与密码存放在同一位置。
