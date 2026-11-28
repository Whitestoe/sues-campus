# 项目约定

## 功能复用

- 开发教务相关新功能前，先检查外部参考仓库
  `C:\Users\Henry\Desktop\Codex\references\MySUES` 是否已有实现。
- 优先复用其已验证的接口、请求参数、解析规则和纯业务逻辑，并移植为
  Kotlin/Jetpack Compose 实现。
- 不直接嵌入 Flutter 页面或运行时；Flutter UI 仅作为交互和布局参考。
- 完美校园校园卡、宿舍余电、奇安信 VPN 自动化和当前 App 自有的 Android
  能力继续在本项目中维护。

## 许可证

- 当前项目采用 `GPL-3.0-only`。
- 从 MySUES 或其他 GPL 项目改编代码时，保留原版权声明、许可证和修改说明。
- 不得提交账号、密码、Cookie、token、学号、寝室或其他真实个人数据。

## Windows 命令执行

- Windows 下执行命令时必须显式使用完整路径
  `C:\Users\Henry\.cache\codex-runtimes\codex-primary-runtime\dependencies\native\powershell\pwsh.exe`。
- 禁止使用 `bash`、`C:\Windows\system32\bash.exe` 或省略 `shell` 参数。
- 构建、安装和真机状态检查优先调用本项目的固定脚本：
  - `tools/build.ps1`
  - `tools/install.ps1`
  - `tools/android-check.ps1`
- 复杂变量、括号、正则和设备查询必须写入脚本，不在工具参数中拼接长 PowerShell。
- 文件修改统一使用 `apply_patch`，不得用重定向、`Set-Content` 或 `cat` 写源码。
- 每个命令写明明确的 `workdir`。ADB 设备写操作串行执行，不与其他设备操作并行。
- 遇到 `Bash/Service/CreateInstance/E_ACCESS_DENIED` 时停止重试，重新确认
  `shell` 是否为完整 `pwsh.exe` 路径。
- 跨项目复用的完整流程见用户级 skill
  `C:\Users\Henry\.codex\skills\windows-android-workflow\SKILL.md`。
