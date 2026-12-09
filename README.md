# 遥测拦截 · TelemetryDisabler

> 运营商为终端入网、自注册、网络运维和故障排查，确有收集必要数据的实际需求。本项目仅用于学习 Android Hook、隐私防护和 LSPosed 模块开发，请仅用于你拥有或获得授权的设备。

TelemetryDisabler 是一个 LSPosed 模块，可按目标处理运营商组件的遥测上报，重点移除应用列表、应用使用时长和应用流量，也可以选择阻断、伪装或关闭。

![License](https://img.shields.io/badge/License-GPL--3.0--or--later-orange)
![Android](https://img.shields.io/badge/Android-9%2B-green)
![LSPosed](https://img.shields.io/badge/LSPosed-API%20102%2B-blue)

## 截图

| 浅色 | 深色 |
|---|---|
| ![浅色模式](docs/screenshots/home-light.png) | ![深色模式](docs/screenshots/home-dark.png) |

## 功能

- 三个目标独立配置，默认全部关闭。
- 支持阻断并伪装、阻断、隐藏应用数据、关闭四种模式。
- 隐藏应用数据只移除应用列表、使用时长和应用流量，设备、SIM 和注册数据保持原样。
- 日志页支持导出当前可见事件的 JSON 诊断文件。
- 不申请 `INTERNET` 权限，不记录请求体内容。

## 支持目标

| 目标 | 包名 | 状态 |
|---|---|---|
| SystemHelper | `com.mobiletools.systemhelper` | 1.2 真机验证；3.x / 4.0 静态适配 |
| RegService | `com.miui.dmregservice` | 15.0.9 / 16.0.1 静态适配 |
| 运营商服务 | `com.xiaomi.registration` | 15.1.x / 16.0.x 静态适配；不支持隐藏应用数据 |

RegService 在隐藏模式下可额外选择移除预装应用列表；WiFi 列表不处理。运营商服务以自动注册为主，不上报应用列表，因此“隐藏应用数据”置灰。

## 环境要求

- Android 9（API 28）及以上
- 已获取 Root
- LSPosed 2.1+，API 102 及以上
- 至少安装一个目标应用

## 安装

1. 从 Release 下载 APK，或自行构建。
2. 安装并在 LSPosed 管理器中启用模块。
3. 勾选需要处理的目标作用域。
4. 强制停止目标应用，或重启手机。
5. 打开本应用，确认 LSPosed 已连接、作用域正常，并在目标页看到 Hook 报告。

模块通过 `META-INF/xposed/scope.list` 声明三个目标，并设置 `staticScope=true`。如果 LSPosed 服务未连接，请检查模块是否启用及静态作用域配置。

## 使用

每个目标卡片提供四种模式：

| 模式 | 行为 |
|---|---|
| 阻断并伪装 | 阻止发送，并让目标认为已完成 |
| 阻断 | 阻止发送，目标可能按失败处理 |
| 隐藏应用数据 | 保留其它数据，只移除应用列表、使用时长和应用流量 |
| 关闭 | 完全放行 |

不可用模式会置灰；当前模式变为不可用时会自动回退到关闭并提示。

### 日志

设置 → 拦截策略 → 精简日志：只保留重要事件，减少存储占用。

日志页“导出”按钮会把当前页面可见事件导出为紧凑 JSON，同时包含设备、LSPosed、作用域、目标模式和 Hook 状态等诊断信息。导出使用系统文件选择器，不需要存储权限，也不会联网。

## 风险提示

阻断或阻断并伪装可能影响运营商注册、SIM 服务、VoLTE/5G、短信开通或其他运营商相关功能，请确认了解影响后再使用。

## 已知限制

- 最低要求 LSPosed API 102，API 101 框架不会加载本模块。
- SystemHelper 3.x / 4.0.x、RegService、运营商服务仅完成静态适配或部分真机验证。
- 目标更新后类名或方法名可能变化，隐藏或阻断可能失效。
- 不同 ROM 或目标版本可能需要补充适配。
- 目标本地数据库仍可能保留数据；本模块重点是阻止上传。
- 真实上报验证可能受 SIM、网络和运营商条件限制。

## 隐私与安全

- 模块本身不联网，不申请 `INTERNET` 权限。
- 运行日志不包含请求体内容。
- 导出的 JSON 包含设备信息、包名、主机名和 Hook 状态，分享前请确认内容。
- Hook 报告通过本机 ContentProvider 传递，并校验调用方 UID。
- 配置通过 LSPosed RemotePreferences 传递，Hook 侧只读。
- 签名只使用 APK Signature Scheme v3。

## 构建与发布

构建环境：JDK 21、Gradle 9.3.1、AGP 9.1.1、AGP 内置 Kotlin、compileSdk 37、buildTools 37.0.0、libxposed API/service 102.0.0。

```bash
# Windows
gradlew.bat assembleDebug

# Linux / macOS
./gradlew assembleDebug
```

GitHub Actions 会在推送和 Pull Request 时构建 Debug APK。Release 需要手动运行 **Actions → Release → Run workflow**，输入 `versionName` 和 `versionCode`；默认生成草稿 Release，使用 Repository Secrets 完成签名，并上传 APK 和 `SHA256SUMS.txt`。

## 参与贡献

欢迎提交新的目标包名与 Hook 分析、各版本实测结果、界面改进和文档修正。

提交 Issue 时请附上机型、ROM / Android 版本、LSPosed 版本、目标应用版本、相关日志或截图。

## 致谢

- [LSPosed](https://github.com/LSPosed/LSPosed)：Xposed 框架
- [libxposed](https://github.com/libxposed)：modern Xposed API
- [Google Material Icons](https://github.com/google/material-design-icons)：部分界面图标（Apache-2.0）
- [SukiSU Nova](https://github.com/SukiSU-Nova/SukiSU-Nova)：悬浮底栏视觉参考
- [TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner)：README 结构与项目表达参考
- SystemHelper 公开分析：[acxun/hyperos-dm-report](https://github.com/acxun/hyperos-dm-report)、[FAQQAQ/HyperOS4-XSOF-Analysis](https://github.com/FAQQAQ/HyperOS4-XSOF-Analysis)、[LING71671/systemhelper-privapp-audit](https://github.com/LING71671/systemhelper-privapp-audit)

## 许可证

Copyright (C) 2026 Tesoro

本项目采用 **GNU General Public License v3.0 or later**（GPL-3.0-or-later）。完整文本见 [LICENSE](LICENSE)，第三方组件声明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

本项目与小米、Redmi、中国联通、LSPosed 官方均无关联。请遵守当地法律法规，不要将本项目用于未经授权的设备或非法用途。