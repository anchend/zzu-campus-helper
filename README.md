# 郑大助手（ZzuCampus）

![郑大助手 ZzuCampus v2.5.0 AI 校园助手](docs/screenshots/banner.png)

<p align="center">
  <img src="https://img.shields.io/badge/Version-v2.5.0-0F6B75?style=flat" alt="v2.5.0" />
  <img src="https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-2.3.20-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/UI-Compose%20%2B%20Liquid%20Glass-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/AI-Multi--Provider%20BYOK-9B1B30?style=flat" alt="Multi-Provider BYOK" />
  <a href="https://github.com/anchend/zzu-campus-helper/releases/latest"><img src="https://img.shields.io/github/v/release/anchend/zzu-campus-helper?color=0F6B75&label=Release" alt="Latest Release" /></a>
  <a href="https://github.com/anchend/zzu-campus-helper/stargazers"><img src="https://img.shields.io/github/stars/anchend/zzu-campus-helper?style=flat&color=9B1B30" alt="GitHub Stars" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue.svg" alt="MIT License" /></a>
</p>

> **非官方声明**：本项目为学生个人开发与维护的开源 Android 应用，仅用于学习交流与校园日常辅助，与郑州大学官方无任何隶属或合作关系。

一款面向郑州大学（**主校区、南校区、北校区、东校区**）学生的开源校园助手 Android 应用，采用 **Kotlin + Jetpack Compose + Material 3** 与纯原生 **Apple Liquid Glass** 视觉体系构建。项目以 **私密型校园 AI 助手（多模型 BYOK + 本机隐私工具 + 硬件加密历史）** 为核心，同时一站式整合 **教务课表与考试日程、DDL 倒计时墙、郑大官方 2024 绩点模拟、四校区干饭转盘、桌面小组件与纯本地提醒**，无广告、零自有后端、校园数据 100% 本地优先。

---

## 🤖 核心亮点：私密型校园 AI 助手

不同于将个人数据托管在第三方中转服务器的校园 Bot，郑大助手采用 **「BYOK 直连 + 本机计算 + 硬件加密」** 架构——你只需填入自己的 API Key，即可自由切换主流大模型，而个人课表、考试、成绩与食堂数据始终留在手机本地运算。

<table>
  <tr>
    <td align="center" width="25%">
      <img src="docs/screenshots/ai_notice_ddl.png" alt="群消息一键提取 DDL 倒计时墙" width="100%" /><br />
      <b>群消息一键提 DDL</b><br />
      <sub>粘贴群/学习通通知 · 自动拆解草稿 · 一键入库</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/ai_chat.png" alt="AI 自由询问与深度思考" width="100%" /><br />
      <b>自由询问 &amp; 深度思考</b><br />
      <sub>流式输出 · 思考折叠 · 原生 Markdown · 追问胶囊</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/ai_tools.png" alt="6 大本机隐私校园工具" width="100%" /><br />
      <b>6 大本机隐私工具</b><br />
      <sub>群消息 · 记待办 · 查课表 · 排复习 · 绩点 · 吃什么</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/ai_settings.png" alt="多模型自定义与硬件加密" width="100%" /><br />
      <b>多模型 BYOK &amp; 硬件加密</b><br />
      <sub>DeepSeek / OpenAI / 硅基流动 / 自定义接口</sub>
    </td>
  </tr>
</table>

> **高频刚需闭环 · 群消息直接变 DDL**：把班级群、学习通或教务通知整段粘贴给 AI（或在「自由询问」直接发送通知文本/截图），AI 会自动按任务拆解出**标题、关联课程、分类（作业/实验/考试/竞赛）、精确截止日期与时刻（`HH:mm`）以及提交渠道/附件要求**（原文缺日期时严格留空不编造），生成可微调的液态玻璃草稿卡片；核对无误后点击 **「确认加入 DDL 倒计时墙」**，同步联动桌面倒计时小组件与每日本地提醒，彻底告别复制粘贴手动建待办。

### 为什么更私密？数据边界一目了然

| 数据类型 | 存放与运算位置 | 安全保障机制 |
| :--- | :--- | :--- |
| **API Key** | 仅存手机本地 | `AndroidKeyStore`（AES-256-GCM）硬件加密存 `noBackupFilesDir`，不参与系统云备份，可一键清除 |
| **聊天历史（最多 50 轮）** | 仅存手机本地（可开关） | 独立 Keystore 硬件密钥加密落盘，写入前自动脱敏，不保存原始图片与附件体，支持随时关闭或一键清空 |
| **课表 / 考试 / 成绩 / 食堂数据** | **100% 手机本机计算** | Function Calling 仅让模型解析查询意图参数（如日期、预算、忌口），真实数据永不上传云端 |
| **当前提问与附件** | 仅点击发送时 HTTPS 直连 | 强制 HTTPS、零中转服务器；发送前自动拦截 `sk-` / `AIza` / `gsk_` / `hf_` / `pplx-` / `xai-` / `gh*_` 等疑似密钥防误发 |

### AI 助手核心能力

- **多服务商自定义（BYOK）**：内置 **DeepSeek**（`deepseek-flash` 多模态 / `deepseek-v4-pro` 旗舰深度思考）、**OpenAI**、**硅基流动**、**OpenRouter** 一键预设，并支持任意 **OpenAI 兼容 HTTPS 接口**（支持自定义 Base URL / 查询参数、自定义模型名、按需开关 `thinking` 请求参数与一键连通性自检）。
- **6 大本机校园工具 + 零流量本机追问**：
  1. **群消息提待办**：粘贴班级群 / 学习通长通知，自动提取多条结构化 DDL 草稿，核对后一键入库；
  2. **一句话记待办**：自然语言快速解析时间、科目与备注；
  3. **查课表与考试**：自然语言查询任意日期课程与考场，并支持「那明天呢」「后天呢」**零流量本机即时追问**；
  4. **课表空档排复习**：结合本机课表与考试空隙生成可执行复习节奏；
  5. **绩点提分收益排序**：基于郑大官方绩点梯度在本机测算「哪门课多考几分最划算」；
  6. **四校区食堂忌口推荐**：按预算、校区、口味与排除近期记录本机筛选档口。
- **多模态看图 & 离线文档解析**：支持选择图片直接提问；内置 **Android 8.0+ 离线中文 OCR**（可读取课件截图、扫描件 PDF），以及 **DOCX / PPTX / TXT / 代码文件**本机正文抽取。
- **沉浸式液态玻璃对话体验**：支持 SSE 流式输出与随时中断、可折叠深度思考过程卡片、原生 Markdown 渲染（标题、列表、代码块、加粗与复制）及智能追问建议。

---

## 📱 全场景校园功能一览（v2.5.0）

| 模块 | 核心特性 |
| :--- | :--- |
| **课表与考试日程** | 1–12 节自适应全屏周课表（5 天 / 7 天视图与含周末考试自动展开）、真实本周识别与「一键回本周」、非本周灰底课程占位、四校区常用教学楼快选、课程详情一键建 DDL；**新增考试日程系统**：支持教务 WebView 直抓考试、HTML/文本粘贴导入与手动管理，在课表内按**精确起止时刻**渲染红色考试卡片并自动延伸周次上限，支持整学期课表 + 考试 + DDL 一键导出标准 `.ics` 系统日历 |
| **DDL 倒计时墙 & 本地提醒** | 统一追踪作业、实验、考试、竞赛/考证，支持精确截止时刻（`HH:mm`）、考场/平台记录、课表科目快选与已完成折叠清理；提供零后台联网的纯本地通知提醒（每日 08:30 临期早报、课前 20 分钟教室提醒、考前一晚 20:00 与考前 1 小时提醒） |
| **GPA 绩点模拟与目标反推** | 内置**郑州大学 2024 官方 4.0 分段制**（`90+=4.0 / 85+=3.7 / 80+=3.2 / 75+=2.7 / 70+=2.2 / 65+=1.7 / 60+=1.2 / <60=0`）、**5.0 线性制**与**4.0 线性制**；支持教务成绩自动按学年学期分组、导入成绩默认锁定防误滑、公选课「不计绩点」一键排除以及纯本地「目标 GPA 冲刺反推器」 |
| **四校区校园干饭转盘** | 覆盖郑州大学**主校区、南校区、北校区、东校区** 58 个真实食堂档口与周边商圈，支持点击编辑自定义、防吃腻自动排除近 3 次抽中、中奖卡片一键唤起地图导航，以及 OSM / 高德 / 分享文案搜店导入 |
| **桌面微件 & 工具中心** | 提供深浅色自适应的「郑大 · 今日课表与考试」与「郑大 · DDL 倒计时」两款主屏幕小组件；液态玻璃「偏好与工具中心」支持全量 JSON 备份恢复（换机零丢失）、启动页自定义、5 套郑大校园主题色与 Material You 动态取色，以及隐藏 7 连击脱敏诊断日志导出 |

<table>
  <tr>
    <td align="center" width="20%">
      <img src="docs/screenshots/schedule.png" alt="课表与考试日程" width="100%" /><br />
      <b>课表 &amp; 考试日程</b>
    </td>
    <td align="center" width="20%">
      <img src="docs/screenshots/ddl.png" alt="DDL 倒计时墙" width="100%" /><br />
      <b>DDL 倒计时墙</b>
    </td>
    <td align="center" width="20%">
      <img src="docs/screenshots/gpa.png" alt="GPA 绩点模拟" width="100%" /><br />
      <b>GPA 绩点模拟</b>
    </td>
    <td align="center" width="20%">
      <img src="docs/screenshots/canteen.png" alt="四校区干饭转盘" width="100%" /><br />
      <b>四校区干饭转盘</b>
    </td>
    <td align="center" width="20%">
      <img src="docs/screenshots/settings.png" alt="偏好与工具中心" width="100%" /><br />
      <b>偏好与工具中心</b>
    </td>
  </tr>
</table>

---

## 🛡️ 工程化与安全架构

- **纯原生零第三方 UI 依赖**：液态玻璃（API 31+ `RenderEffect` 硬件模糊 + API 26–30 平滑降级）、弹簧动效与分级触感均基于原生 Jetpack Compose 实现。
- **异步防抖与极致包体**：`CampusViewModel` 采用 `Dispatchers.IO` 防抖原子落盘；开启 R8 代码与资源收缩及 Release `arm64-v8a` 精简打包，Release 安装包仅约 **16 MB**。
- **网络安全与 WebView 加固**：`network_security_config` 将明文放行严格收紧至 `*.zzu.edu.cn`；教务与地图 WebView 拦截非 `http(s)` Scheme、严格校验 SSL 域名并提供一键清除登录 Cookie。
- **自动化质量门禁**：配置 GitHub Actions CI（[`.github/workflows/ci.yml`](.github/workflows/ci.yml)）、分层依赖与脱敏日志静态门禁（[`tools/check-architecture.sh`](tools/check-architecture.sh)）、Detekt 静态分析配置及 **60 项本地单元测试**（覆盖 GPA、教务/考试解析、ICS 导出、AI 多模型/加密历史/工具调用与隐私防泄漏）。

---

## 更新日志

- **v2.5.0**（最新）：
  - **私密型校园 AI 助手全面升级**：支持 DeepSeek（Flash / V4 Pro + 深度思考）及 OpenAI / 硅基流动 / OpenRouter / 任意自定义 OpenAI 兼容 HTTPS 接口；内置 6 大本机隐私校园工具、零流量课表追问、原生 Markdown 渲染、离线中文 OCR 与 Office 文档解析；新增 `AndroidKeyStore` 硬件加密的本地聊天历史持久化（最多 50 轮，可开关/一键清空）与多平台密钥防泄漏拦截。
  - **考试日程与导入**：支持教务 WebView 一键抓考、HTML/文本粘贴导入与手动管理；课表内按精确时间渲染考试块、周末考试与晚间考试自动扩栏、考前本地双提醒及 `.ics` 考试日历导出。
  - **微件、提醒与全量备份**：新增「今日课表/考试」「DDL 倒计时」桌面小组件、纯本地通知提醒与全量 JSON 备份恢复；四大核心模块深度体验打磨。
  - **工程化与安全加固**：新增脱敏滚动诊断日志（设置页 7 连击开启）、CI 自动化测试与架构门禁、统一 debug/release 签名配置及 R8 安装包瘦身。
- **v2.1.0**：校准郑州大学教务部 2024 年官方百分制/五级制/三级制绩点对照表与提分提示；新增教务导入成绩默认固定防误滑与选修课「不计绩点」自动识别及一键切换。
- **v2.0.0**：全面升级 Apple Liquid Glass 视觉与弹簧触感体系；新增郑州大学南/北/东三校区共 58 个真实食堂档口与切换栏；重构新版教务抓课引擎。
- **v1.0.0**：首个开源版本，提供周课表、教务导入、DDL 倒计时墙、三制式 GPA 模拟器、主校区干饭转盘与 5 套校园配色主题。

---

## 环境要求与构建

- **Android Studio**：支持 AGP `9.0.1` 的版本
- **JDK**：JDK 17 或 JDK 21（推荐 JDK 17 / 21）
- **Android SDK**：`compileSdk = 37`、`minSdk = 26`（Android 8.0+）

Windows PowerShell 下运行单元测试与打包（如当前系统用户目录含中文字符，可附加 `-I tools/windows-test-paths.gradle` 规避 JDK Worker 编码限制）：

```powershell
.\gradlew.bat --no-configuration-cache -I tools/windows-test-paths.gradle :app:testDebugUnitTest
.\gradlew.bat assembleDebug
```

Linux / macOS 下运行架构门禁与单元测试：

```bash
bash tools/check-architecture.sh
./gradlew :app:testDebugUnitTest
```

---

## 项目结构

```text
app/src/
├── main/kotlin/edu/zzu/campushelper/
│   ├── MainActivity.kt                    # 应用入口、深链跳转与后台安全落盘
│   ├── ZzuCampusApp.kt                    # 根容器与 5 栏悬浮液态玻璃导航
│   ├── core/AppLog.kt                     # 脱敏滚动诊断日志（512 KB × 2，7 天自动清理）
│   ├── model/CampusModels.kt              # 课表/考试/DDL/GPA 数据模型与四校区元数据
│   ├── ai/                                # 私密型 BYOK 多模型 AI 助手
│   │   ├── DeepSeek.kt                    # 多服务商配置、OpenAI 兼容直连与 Keystore 密钥库
│   │   ├── ChatHistoryStore.kt            # AndroidKeyStore 硬件加密本地聊天历史（最多 50 轮）
│   │   ├── CampusTools.kt / AssistantLogic.kt # 6 大本机隐私校园工具与意图调度
│   │   ├── ScheduleFollowUp.kt            # 零流量本机课表与考试追问引擎
│   │   ├── AttachmentReader.kt / DocumentText.kt # 离线中文 OCR 与 PDF/DOCX/PPTX 解析
│   │   └── AssistantScreen.kt / ChatPane.kt / MarkdownText.kt # 液态玻璃对话与配置界面
│   ├── data/
│   │   ├── CampusDefaults.kt              # 默认示例数据与四校区 58 个真实食堂目录
│   │   ├── CampusLocalStore.kt            # 本地原子 JSON 存储、版本迁移与备份编解码
│   │   ├── CampusIcsExporter.kt           # RFC 5545 (.ics) 课表、考试与 DDL 日历导出
│   │   ├── ZzuPortalImporter.kt           # 郑大教务课表 / 考试 / 多学期成绩解析器
│   │   └── MapShopImporter.kt             # OSM / 高德 / 分享文本店铺导入器
│   ├── reminder/CampusReminderReceiver.kt # 纯本地 DDL / 课前 / 考前通知调度
│   ├── widget/CampusAppWidgets.kt         # 桌面「今日课表与考试」「DDL 倒计时」微件
│   └── ui/
│       ├── CampusViewModel.kt             # 状态管理与 IO 防抖持久化
│       ├── AppSettings.kt                 # 液态玻璃「偏好与工具中心」与开发者诊断入口
│       ├── apple/                         # Apple 液态玻璃、弹簧动效与分级触感组件
│       ├── schedule/                      # 课表页面与考试管理/编辑弹窗（ExamDialogs.kt）
│       ├── ddl/                           # DDL 倒计时墙
│       ├── gpa/                           # 绩点计算与多学期/目标反推页面
│       ├── canteen/                       # 四校区干饭转盘与搜店导入界面
│       ├── importer/                      # 教务 WebView / 文件 / 文本导入界面
│       └── theme/                         # 主题与配色选择器
├── debug/kotlin/edu/zzu/campushelper/debug/DebugHooks.kt # Debug 专属演示数据注入
└── test/kotlin/edu/zzu/campushelper/      # 8 个测试套件 / 60 项单元测试
```

---

## 隐私与免责声明

1. **本地优先与可选在线 AI**：课表、考试、成绩、DDL 与食堂记录默认 100% 保存在手机本地沙盒中，无任何自有后端服务器。仅当用户主动填写个人 API Key 并在「助手」页点击发送时，所输入的文字、附件及不含个人数据的工具声明才会通过 HTTPS 直连发送至用户自行选择的 AI 服务商（如 DeepSeek、OpenAI、硅基流动、OpenRouter 或自定义端点），请勿在消息中输入学号、密码等敏感信息；API Key 与本地聊天记录均经 Android Keystore 硬件加密存放于不参与云备份的私有目录，可随时一键清除。
2. **第三方页面与服务说明**：教务导入仅在用户自主登录后于本地 WebView 解析当前页面，支持一键清除登录 Cookie；周边店铺查询默认使用公开的 OpenStreetMap Overpass API。
3. **数据准确性**：内置食堂窗口、价格、作息时间及绩点换算规则仅供参考，具体请以郑州大学教务部最新通知与实际情况为准。

## 开源致谢

本项目在工程化实践（诊断日志、架构门禁、CI 工作流）与考试日程等交互思路上受到了高校开源社区优秀项目（如 MIT 开源的校园课表/日程应用）的启发，全部代码、视觉体系与 AI 隐私架构均为独立原创实现。

## 请作者喝杯咖啡

本项目完全免费开源且无广告。如果它帮你省下了问 AI、查课表、算绩点或纠结吃什么的时间，欢迎点一颗 **Star ⭐** 或在应用「设置 → 请作者喝杯咖啡」中支持项目持续维护 ☕

<table>
  <tr>
    <td align="center" width="240">
      <img src="docs/sponsor/wechat.png" alt="微信赞赏" width="200" /><br />
      <b>微信支付</b>
    </td>
    <td align="center" width="240">
      <img src="docs/sponsor/alipay.png" alt="支付宝赞赏" width="200" /><br />
      <b>支付宝</b>
    </td>
  </tr>
</table>

## 开源协议

本项目基于 [MIT License](LICENSE) 开源。
