# 郑大助手（ZzuCampus）

![郑大助手 ZzuCampus Banner](docs/screenshots/banner.png)

<p align="center">
  <img src="https://img.shields.io/badge/Version-v2.1.0-9B1B30?style=flat" alt="v2.1.0" />
  <img src="https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-2.3.20-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/UI-Compose%20%2B%20Liquid%20Glass-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <a href="https://github.com/anchend/zzu-campus-helper/releases/latest"><img src="https://img.shields.io/github/v/release/anchend/zzu-campus-helper?color=0F6B75&label=Release" alt="Latest Release" /></a>
  <a href="https://github.com/anchend/zzu-campus-helper/stargazers"><img src="https://img.shields.io/github/stars/anchend/zzu-campus-helper?style=flat&color=9B1B30" alt="GitHub Stars" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue.svg" alt="MIT License" /></a>
</p>

> **非官方声明**：本项目为学生个人开发与维护的开源 Android 应用，仅用于学习交流与校园日常辅助，与郑州大学官方无任何隶属或合作关系。

一款面向郑州大学（**主校区、南校区、北校区、东校区**）学生的现代化校园助手 Android 应用，采用 **Kotlin + Jetpack Compose + Material 3** 与纯原生 **Apple Liquid Glass** 视觉体系构建，零第三方 UI 依赖、无广告、100% 本地存储。

### ✨ v2.1.0 更新亮点

| 模块 | v2.1.0 升级与修复内容 |
| :--- | :--- |
| **郑大 2024 官方绩点标准** | 严格对齐郑州大学教务部 2024 年普通本科百分制/五级制/三级制绩点对照表（`90+=4.0 · 85+=3.7 · 80+=3.2 · 75+=2.7 · 70+=2.2 · 65+=1.7 · 60+=1.2 · <60=0`），同步更新提分冲档提示与 `0.25~20.0` 学分精度支持 |
| **导入成绩固定防误滑** | 教务系统/文本导入的真实成绩默认锁定固定并隐藏滑块，防止列表滚动误改成绩；支持按需解锁模拟、点击卡片编辑及五级/三级制快速填入 |
| **选修课「不计绩点」** | 自动识别公选/通识选修/无绩点课程，导入预览弹窗与课程卡片均支持一键切换「计入绩点 / 不计绩点」，计算本学期与累计 GPA 时精准排除 |
| **可靠性与细节自检修复** | 修复教务成绩抓取脚本「不及格/不合格」误判与绩点列误读问题；课表开学日期自动对齐周一；本地 JSON 改用临时文件原子写入防异常截断 |

## 主要功能（v2.1.0）

- **全新 Apple 风格液态玻璃界面与桌面图标**
  - 纯原生 Compose 零第三方依赖实现悬浮胶囊导航栏、Liquid Glass 定向镜面高光与 API 31+ `RenderEffect` 硬件模糊（API 26–30 平滑渐变降级）、流体弹簧动效、分级原生触感与全屏 Edge-to-Edge 沉浸滚动。
  - 全新珍珠白轻拟物 + 郑大红 `ZZU` 徽章自适应桌面图标。
- **课表管理（高精度教务抓取）**
  - 按周次展示 1–10 节自适应全屏课表，支持 5 天 / 7 天视图切换、开学日期自动算周次与表头日期展示、精确断续周 / 单双混合周与同格多课排版。
  - 内置 WebView 登录直抓郑大新版教务官方实时排课 JSON，自动过滤隐藏表格并无损补全实验课教室名，保证「课表」与「全部课程」页签导入严格一致、不漏课不加课；同时支持本地 HTML / CSV / TXT 文件与文本粘贴导入。
- **DDL 追踪**
  - 分类管理作业、实验、考试、竞赛/考证任务，自动计算倒计时、3 天内紧急预警并支持完成状态切换与撤销删除。
- **绩点（GPA）计算与模拟**
  - 内置**郑州大学 2024 官方 4.0 分段制**（`90+=4.0 / 85+=3.7 / 80+=3.2 / 75+=2.7 / 70+=2.2 / 65+=1.7 / 60+=1.2 / <60=0`，兼容五级制与三级制）、**5.0 线性制**、**4.0 线性制**三种算法，支持结合历史已修学分与绩点计算累计 GPA。
  - 教务导入的真实成绩默认锁定固定防误滑；支持公选/无绩点选修课一键切换「不计绩点」精准排除 GPA 计算；模拟课程支持滑块实时调分、整数分档触感、冲档提示与点击编辑。
- **四校区校园干饭转盘**
  - 完整覆盖郑州大学**主校区（科学大道 100 号）、南校区（大学北路 75 号）、北校区（文化路 97 号）、东校区（大学北路 40 号）**四校区 58 个真实食堂档口与周边商圈，支持顶部滑动切换栏持久化切换与按校区恢复默认。
  - 支持四校区 OpenStreetMap Overpass API 实时搜店、个人高德 Web 服务 Key 拉取、内置高德/百度网页抓店与自动识别校区的分享文案导入。
- **个性化主题**
  - 提供 5 套校园灵感配色（郑大红、眉湖青、银杏金、荷韵粉、博雅蓝），支持浅色 / 深色 / 跟随系统，以及 Android 12+ Material You 动态取色，配合应用内弹簧下拉主题面板。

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
      <img src="docs/screenshots/canteen.png" alt="四校区干饭转盘" width="100%" /><br />
      <b>干饭转盘（四校区）</b>
    </td>
    <td align="center" width="20%">
      <img src="docs/screenshots/theme.png" alt="个性主题外观" width="100%" /><br />
      <b>个性主题外观</b>
    </td>
  </tr>
</table>

> 注：以上全部 5 张界面截图与顶部横幅均为 **v2.0.0** Liquid Glass 实机脱敏示例数据展示（分别展示眉湖青、银杏金、博雅蓝、郑大红等配色），老版本用户可直接覆盖安装无损升级数据。

## 更新日志

- **v2.1.0**（最新）：校准郑州大学教务部 2024 年官方百分制/五级制/三级制绩点对照表与提分提示；新增教务导入成绩默认固定防误滑（隐藏滑块）与选修课「不计绩点」自动识别及一键切换；支持点击编辑绩点课程与 `0.25~20.0` 学分精度；修复成绩抓取脚本「不及格/不合格」误判、课表开学日期非周一错位、本地 JSON 原子写入保护与多档口转盘字号自适应。
- **v2.0.0**：全面升级 Apple Liquid Glass 视觉与弹簧触感体系；新增郑州大学南/北/东三校区共 58 个真实食堂档口与切换栏；重构新版教务抓课引擎（支持断续周/单双混合周与无损实验补全，零漏课零加课）；更换新版 `ZZU` 轻拟物桌面图标；修复全面屏底部导航安全区、转盘筛选竞态等细节问题。
- **v1.0.0**：首个开源版本，提供周课表、教务导入、DDL 倒计时墙、三制式 GPA 模拟器、主校区干饭转盘与 5 套校园配色主题。

## 技术栈

- **语言**：Kotlin (`2.3.20`)
- **UI 框架**：Jetpack Compose + Material 3 (`Compose BOM 2026.03.01`)
- **架构与持久化**：ViewModel + StateFlow + `kotlinx.serialization` 本地 JSON 持久化
- **构建工具**：Android Gradle Plugin `9.0.1` + Version Catalog (`gradle/libs.versions.toml`)
- **测试**：JUnit 4 + `kotlinx-coroutines-test`

## 下载与安装

前往 [**Releases 页面**](https://github.com/anchend/zzu-campus-helper/releases/latest) 下载最新版本的 `ZzuCampus-v2.1.0.apk`，支持 **Android 8.0 及以上**设备直接安装。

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
│       ├── apple/                   # Apple 液态玻璃、弹簧动效与分级触感组件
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
