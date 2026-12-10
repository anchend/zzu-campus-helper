# 郑大助手（ZzuCampus）

![郑大助手 ZzuCampus Banner](docs/screenshots/banner.png)

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-2.3.20-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose%20%2B%20M3-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <a href="https://github.com/anchend/zzu-campus-helper/releases/latest"><img src="https://img.shields.io/github/v/release/anchend/zzu-campus-helper?color=0F6B75&label=Release" alt="Latest Release" /></a>
  <a href="https://github.com/anchend/zzu-campus-helper/stargazers"><img src="https://img.shields.io/github/stars/anchend/zzu-campus-helper?style=flat&color=9B1B30" alt="GitHub Stars" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue.svg" alt="MIT License" /></a>
</p>

> **非官方声明**：本项目为学生个人开发与维护的开源 Android 应用，仅用于学习交流与校园日常辅助，与郑州大学官方无任何隶属或合作关系。

一款面向郑州大学（主校区）学生的现代化校园助手 Android 应用，采用 **Kotlin + Jetpack Compose + Material 3** 构建，数据完全存储在本地设备，无需依赖自有后端服务。

## 主要功能

- **课表管理**
  - 按周次展示郑州大学主校区 1–10 节课程表，支持设置学期起始日期自动推算当前周次，支持单双周与手动增删改查。
  - 支持通过内置 WebView 登录后本地解析教务系统课表，或通过粘贴文本 / 导入本地 HTML、CSV、TXT 文件导入课程。
- **DDL 追踪**
  - 分类管理作业、实验、考试、竞赛/考证任务，自动计算倒计时并支持完成状态切换。
- **绩点（GPA）计算与模拟**
  - 内置**郑大 4.0 分段制**、**5.0 线性制**、**4.0 线性制**三种算法，支持结合历史已修学分与绩点计算累计 GPA。
  - 支持从本地课表一键同步课程，或从教务成绩页面 / 文本解析导入。
- **校园干饭抽签**
  - 内置郑州大学主校区各生活区（荷园、柳园、菊园、松园）、校内商业街与周边餐饮参考库，支持按区域随机抽签与自定义添加。
  - 支持通过公开的 OpenStreetMap Overpass API 拉取周边餐饮 POI、填写个人高德 Web 服务 Key 查询、内置地图网页提取或粘贴分享文本导入店铺。
- **个性化主题**
  - 提供 5 套校园灵感配色（郑大红、眉湖青、银杏金、荷韵粉、博雅蓝），支持浅色 / 深色 / 跟随系统，以及 Android 12+ Material You 动态取色。

## 界面预览

<table>
  <tr>
    <td align="center" width="20%">
      <img src="docs/screenshots/schedule.png" alt="课表视图" width="100%" /><br />
      <b>课表视图</b>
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
      <img src="docs/screenshots/canteen.png" alt="主校区干饭转盘" width="100%" /><br />
      <b>主校区干饭转盘</b>
    </td>
    <td align="center" width="20%">
      <img src="docs/screenshots/theme.png" alt="个性主题外观" width="100%" /><br />
      <b>个性主题外观</b>
    </td>
  </tr>
</table>

> 注：以上界面均为实机截图脱敏/示例数据展示。

## 技术栈

- **语言**：Kotlin (`2.3.20`)
- **UI 框架**：Jetpack Compose + Material 3 (`Compose BOM 2026.03.01`)
- **架构与持久化**：ViewModel + StateFlow + `kotlinx.serialization` 本地 JSON 持久化
- **构建工具**：Android Gradle Plugin `9.0.1` + Version Catalog (`gradle/libs.versions.toml`)
- **测试**：JUnit 4 + `kotlinx-coroutines-test`

## 下载与安装

前往 [**Releases 页面**](https://github.com/anchend/zzu-campus-helper/releases/latest) 下载最新版本的 `ZzuCampus-v1.0.0.apk`，支持 **Android 8.0 及以上**设备直接安装。

> 如系统提示“未知来源应用”，请在系统安装提示中选择允许安装（本项目完全开源、无广告、不联网上传任何个人凭证）。

## 环境要求与构建

- **Android Studio**：支持 AGP `9.0.1` 的版本
- **JDK**：JDK 17 或 JDK 21（推荐 JDK 21；若系统默认 JDK 为更高版本导致 `jlink` 报错，可在 Android Studio 的 Gradle JDK 设置中指定 JDK 21，或通过 `-Dorg.gradle.java.home=<JDK21路径>` / 用户目录 `~/.gradle/gradle.properties` 配置）
- **Android SDK**：`compileSdk = 37`、`minSdk = 26`（Android 8.0+）

### 克隆并运行

```bash
git clone https://github.com/anchend/zzu-campus-helper.git
cd zzu-campus-helper

# 运行单元测试
./gradlew testDebugUnitTest

# 构建 Debug APK
./gradlew assembleDebug
```

Windows PowerShell 下请使用 `.\gradlew.bat`：

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

## 项目结构

```text
app/src/
├── main/kotlin/edu/zzu/campushelper/
│   ├── MainActivity.kt              # 应用入口
│   ├── ZzuCampusApp.kt              # 根 Composable 与底部导航
│   ├── model/CampusModels.kt        # 数据模型、GPA 算法与主校区作息元数据
│   ├── data/
│   │   ├── CampusDefaults.kt        # 默认示例数据与食堂窗口目录
│   │   ├── CampusLocalStore.kt      # 本地 JSON 读写与版本迁移
│   │   ├── ZzuPortalImporter.kt     # 教务课表/成绩解析器
│   │   └── MapShopImporter.kt       # 地图与分享文本店铺导入器
│   └── ui/
│       ├── CampusViewModel.kt       # 状态管理
│       ├── schedule/                # 课表页面
│       ├── ddl/                     # DDL 页面
│       ├── gpa/                     # 绩点计算页面
│       ├── canteen/                 # 干饭抽签与地图导入界面
│       ├── importer/                # 教务导入 WebView / 文本导入界面
│       └── theme/                   # 主题与配色选择器
└── test/kotlin/edu/zzu/campushelper/
    ├── GpaCalculatorTest.kt         # 绩点算法单元测试
    └── ImporterParserTest.kt        # 课表/成绩/店铺解析单元测试
```

## 隐私与免责声明

1. **纯本地存储**：课表、成绩、DDL、食堂收藏等用户数据仅保存在应用私有目录的本地 JSON 文件中，应用不包含任何自有后端服务器，也不会收集或上传用户的学号、密码、Cookie 或个人隐私信息。
2. **第三方页面与服务说明**：
   - 教务导入功能仅在用户自主打开并登录后，于本地解析当前页面数据以辅助录入课表/成绩；请合理使用并遵守学校信息系统管理规定。
   - 周边店铺查询默认使用公开的 OpenStreetMap Overpass API，高德 Web 服务接口需用户自行申请并填写个人 API Key，不会在源码中内置任何第三方密钥。
3. **数据准确性**：内置食堂窗口、价格、作息时间及绩点换算规则仅供参考，具体请以学校教务处最新通知与实际情况为准。

## 反馈与共建

如果你也是郑州大学同学或 Android 开发者，欢迎通过以下方式一起完善本项目：

- 觉得好用欢迎点一颗 **Star ⭐** 支持一下；
- 教务导入适配问题、Bug 反馈或功能建议，欢迎提交 [Issue](https://github.com/anchend/zzu-campus-helper/issues)；
- 欢迎提 Pull Request 补充更多食堂宝藏窗口或周边好店！

## 请作者喝杯咖啡

本项目完全免费开源且无广告。如果它帮你省下了查课表、算绩点或纠结吃什么的时间，欢迎请作者喝杯咖啡或蜜雪冰城，支持项目持续维护与新学期适配 ☕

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

> 赞赏完全自愿，点一颗 **Star ⭐** 同样是最大的鼓励！

## 开源协议

本项目基于 [MIT License](LICENSE) 开源。
