# 遥测拦截 · TelemetryDisabler

> 运营商为终端入网、自注册、网络运维和故障排查，确有收集必要数据的实际需求。本项目仅用于学习 Android Hook、隐私防护和 LSPosed 模块开发，请仅用于你拥有或获得授权的设备。

TelemetryDisabler 是一个 LSPosed 模块，用于按目标处理运营商组件的遥测上报，重点移除上报中的应用列表、应用使用时长和应用流量；也可以选择阻断、伪装或关闭。

![License](https://img.shields.io/badge/License-GPL--3.0--or--later-orange)
![Android](https://img.shields.io/badge/Android-9%2B-green)
![LSPosed](https://img.shields.io/badge/LSPosed-API%20102%2B-blue)

## 截图

| 浅色 | 深色 |
|---|---|
| ![浅色模式](docs/screenshots/home-light.png) | ![深色模式](docs/screenshots/home-dark.png) |

当前界面使用原生 Android View/XML + Material Components 3：

- Material 3 动态颜色
- 深色模式跟随系统
- 悬浮胶囊底栏，选中项内联显示名称
- 半透明背景，内容可透出
- 不使用 Compose、Flutter 或 Rust

## 功能

- 支持三个目标：
  - SystemHelper
  - RegService
  - 运营商服务
- 每个目标独立保存模式，默认均为关闭。
- 支持四种模式：
  - 阻断并伪装
  - 阻断
  - 隐藏应用数据
  - 关闭
- 隐藏应用数据只移除：
  - 已安装应用列表
  - 应用使用时长
  - 应用流量
- RegService 可额外选择隐藏预装应用列表；WiFi 列表不处理。
- 状态页显示目标 Hook 状态、LSPosed 作用域和最近事件。
- 日志显示目标应用、模式和事件详情。
- 精简日志：开启后非重要事件不再写入存储。
- 不申请 INTERNET 权限。
- 不记录请求体内容。

## 支持目标

| 目标 | 包名 | 状态 |
|---|---|---|
| SystemHelper | `com.mobiletools.systemhelper` | 1.2 真机验证；3.x / 4.0 静态适配 |
| RegService | `com.miui.dmregservice` | 15.0.9 / 16.0.1 静态适配 |
| 运营商服务 | `com.xiaomi.registration` | 15.1.x / 16.0.x 静态适配；不支持隐藏应用数据 |

`com.xiaomi.registration` 以运营商自动注册为主，不上报应用列表，因此“隐藏应用数据”置灰；阻断/伪装可能影响运营商服务、SIM/网络服务，请谨慎使用。

## 工作原理

### 隐藏应用数据

- Hook 应用使用统计查询，使目标拿不到应用使用数据；
- Hook 应用列表查询，从上报数据中移除应用列表；
- 将应用流量读取结果归零；
- 设备、SIM、注册等其它数据保持原样；
- SystemHelper 不涉及预装应用选项；RegService 可在隐藏模式下选择是否移除预装应用列表。

### 阻断 / 阻断并伪装

- 阻断：阻止目标上报，目标可能按失败处理。
- 阻断并伪装：阻止目标上报，并让目标认为已完成。
- 对于 SystemHelper，保留发送入口 Hook；对于 RegService 和运营商服务，按各自上报入口处理。
- 网络层作为兜底，命中目标上传域名时阻断。

风险提示：

> 阻断或阻断并伪装可能影响运营商服务、SIM 卡服务、VoLTE/5G、短信开通或其他运营商相关功能。

## 环境要求

- Android 9（API 28）及以上
- 已获取 Root
- 已安装 LSPosed 2.1+（当前设备验证版本：v2.2.2，支持 API 102）
- 至少安装一个目标应用

## 安装

1. 从 Release 下载 APK，或自行构建
2. 安装到设备
3. 打开 LSPosed 管理器
4. 启用 `TelemetryDisabler`
5. 勾选需要处理的目标作用域
6. 强制停止目标应用，或重启手机
7. 打开本应用，确认：
   - LSPosed 已连接
   - 目标作用域状态正常
   - 目标页显示 Hook 报告

模块通过 `META-INF/xposed/scope.list` 声明 SystemHelper、RegService、运营商服务三个目标，并设置 `staticScope=true`。如果 LSPosed 服务未连接，请到 LSPosed 管理器中启用模块并确认静态作用域。

## 使用

### 模式

每个目标卡片提供四个横排选项：

- **阻断并伪装**：阻止发送并让目标认为成功
- **阻断**：阻止发送
- **隐藏应用数据**：保留其它数据，只移除应用列表、使用时长和应用流量
- **关闭**：完全放行

所有目标默认关闭。不可用模式会置灰；如果当前选择的模式变为不可用，会自动回退到关闭并提示。

RegService 选择“隐藏应用数据”后，会显示“隐藏预装应用列表”开关，默认关闭。

### 精简日志

设置 → 拦截策略 → 精简日志。

开启后主要保留：

- `SPOOF`
- `BLOCK`
- `NETWORK`
- `REDACT`
- `SELFTEST`（仅历史事件）
- `ERROR`

INSTALL、OBSERVE、模块设置变更等非重要事件不会写入存储。开启时会清理已有的非精简记录。

### 导出日志

日志页标题栏的“导出”会把当前页面显示的事件导出为紧凑 JSON，包含：

- 设备、系统、应用版本和 LSPosed 状态
- 目标作用域、模式、目标版本和 Hook 状态
- `resolved` / `failed` Hook 入口
- 与页面一致的事件列表（最新在上）

导出的 `events` 使用列式字段 `event_fields` 和数组行，避免重复字段名。文件由系统文件选择器保存，不需要存储权限，也不会上传到网络。

### 自检

自检功能已移除，避免触发真实注册或上报。请通过目标真实事件日志确认运行状态。

## 隐私与安全

- 模块本身不联网，不申请 INTERNET 权限
- 运行日志不包含请求体内容
- 导出的 JSON 包含设备信息、包名、主机名和 Hook 状态，分享前请确认内容
- Hook 报告通过本机 ContentProvider 传递，并校验调用方 UID
- 配置通过 LSPosed RemotePreferences 传递，Hook 侧只读
- 签名只使用 APK Signature Scheme v3

## 已知限制

- 模块最低要求 LSPosed API 102；API 101 框架不会加载本模块
- SystemHelper 3.x / 4.0.x、RegService、运营商服务仅完成静态适配或部分真机验证
- 目标更新后类名/方法名可能变化，隐藏或阻断可能失效
- 隐藏应用数据依赖目标版本的数据采集路径；不同 ROM/版本可能需要补充适配
- 目标本地数据库仍可能保留数据；本模块重点是阻止上传
- 设备真实上报可能受 SIM、网络和运营商条件限制

## 构建

当前本地构建环境：

- JDK 21
- Gradle 9.3.1
- AGP 9.1.1
- Kotlin 由 AGP 内置
- compileSdk 37
- buildTools 37.0.0
- minSdk 28
- targetSdk 34
- libxposed API/service 102.0.0

```bash
# Windows
gradlew.bat assembleDebug

# Linux / macOS
./gradlew assembleDebug
```

> 仓库已包含 Gradle Wrapper；GitHub Actions 会在推送和 Pull Request 时构建 Debug APK。

Release 通过 GitHub Actions 手动触发：

- 打开 Actions → Release → Run workflow
- 选择 `main` 分支
- 输入 `versionName`、`versionCode`，默认创建草稿 Release
- 工作流使用 Repository Secrets 中的 keystore 完成签名，并上传 APK 与 SHA256SUMS.txt

## 参与贡献

欢迎提交：

- 新的运营商/厂商组件包名与 Hook 分析
- 各目标版本的实测结果
- 界面、兼容性和稳定性改进
- 文档修正

提交 Issue 时请尽量附上：

- 机型
- ROM / Android 版本
- LSPosed 版本
- 目标应用版本
- LSPosed 日志和相关截图

## 致谢

- [LSPosed](https://github.com/LSPosed/LSPosed)：Xposed 框架
- [libxposed](https://github.com/libxposed)：modern Xposed API
- [Google Material Icons](https://github.com/google/material-design-icons)：部分界面图标（Apache-2.0）
- [SukiSU Nova](https://github.com/SukiSU-Nova/SukiSU-Nova)：悬浮底栏视觉参考
- [TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner)：README 结构与项目表达参考
- SystemHelper 公开分析：
  - [acxun/hyperos-dm-report](https://github.com/acxun/hyperos-dm-report)
  - [FAQQAQ/HyperOS4-XSOF-Analysis](https://github.com/FAQQAQ/HyperOS4-XSOF-Analysis)
  - [LING71671/systemhelper-privapp-audit](https://github.com/LING71671/systemhelper-privapp-audit)

## 许可证

Copyright (C) 2026 Tesoro

本项目采用 **GNU General Public License v3.0 or later**（GPL-3.0-or-later）。

完整文本见 [LICENSE](LICENSE)。

第三方组件和图标声明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 免责声明

本项目与小米、Redmi、中国联通、LSPosed 官方均无关联。请遵守当地法律法规，不要将本项目用于未经授权的设备或非法用途。