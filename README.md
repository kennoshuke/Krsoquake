<p align="center">
  <img src="app/src/main/res/drawable-xxxhdpi/ic_launcher.png" alt="卡诺数科预警" width="128" />
</p>

<h1 align="center">卡诺数科预警 · 电视版</h1>

<p align="center">
  <strong>Android TV 地震预警 / 地震情报 / 国家应急警报客户端</strong><br />
  Java 原生实现 · 多源实时预警 · 全屏预警与语音读秒 · 遥控虚拟按键唤醒
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android_TV-3DDC84.svg" alt="Android TV" />
  <img src="https://img.shields.io/badge/Language-Java-orange.svg" alt="Java" />
  <img src="https://img.shields.io/badge/minSdk-26-blue.svg" alt="minSdk 26" />
  <img src="https://img.shields.io/badge/Release-v1.0.0-informational.svg" alt="Release v1.0.0" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache_2.0-blue.svg" alt="License" /></a>
</p>

> [!WARNING]
> 本项目为个人学习研究性质的第三方客户端，**不是**任何地震 / 气象主管部门的官方预警渠道。
> 真实预警请以中国地震台网、各地地震局、中国气象局等官方发布为准。

---

## 简介

**卡诺数科预警（电视版）** 是一款运行在 Android TV 上的地震预警与综合预警客户端，包名 `com.kano.tv.quake`。
实时接收多源地震预警、地震情报与气象 / 国家应急警报，按本地预估烈度判定是否全屏弹窗，并支持语音读秒播报与小米电视虚拟遥控唤醒。

---

## 主要功能

- **多源地震预警**：中国地震预警网（CEA）、成都高新减灾研究所（ICL）、芒旭、台湾中央气象署（CWA）、WolfX `all_eew`（四川 / 福建 / 重庆 / 中国地震台网预警）
- **地震情报**：中国地震台网地震信息（`cenc_eqlist`）→ 独立「地震情报」页，仅展示不触发预警
- **国家应急警报 / 气象预警**：WHEWS 气象预警推送 + 中央气象台（nmc.cn）补充轮询，按发布机构层级与关注地匹配，自动识别「更新 / 解除」
- **本地烈度与倒计时**：按震级 / 深度 / 震中距与 Vs30 场地分类估算本地烈度与 S 波倒计时
- **全屏预警弹窗**：本地预估烈度达阈值（昼 / 夜可分别设置）时全屏弹出，支持多报就地刷新、地震波到达后显示「您的预警时间」
- **音频包可切换**：CEA 标准音 / ICL MCL 读秒 / vivo 天气音 / 小米 MIUI 音，四套预警音效
- **音量策略**：本地预估烈度 > 3 时系统媒体音量拉满 + 播放器 100%，≤ 3 维持 25%，预警结束恢复原音量
- **夜间自动熄屏**：夜间预警结束后 10 分钟内无人操作电视，自动发送电源键熄屏
- **小米电视虚拟遥控**：通过电视 6095 遥控服务唤醒屏幕、弹窗，预警结束返回原先应用
- **记录查看**：地震预警记录（收到的预警 / 全部预警）、国家应急警报记录、地震情报
- **参数设置 / 软件参数**：提供 HTTP 远程配置页（默认端口 8421）与现场设置页
- **IP 自动定位**：每 15 天定位一次自动填入省市区与经纬度，支持手动修改
- **保活与自愈**：前台服务 + 开机自启 + 看门狗 + 无障碍服务 + 通知监听

---

## 数据来源

本项目聚合以下公开发布的预警信息源（具体接口地址不在文档中列出）：

- 中国地震预警网（CEA）综合预警通道
- 芒旭 CEA / CEA-PR 预警通道
- 成都高新减灾研究所（ICL）大陆地震预警
- 台湾中央气象署（CWA）地震预警
- WolfX 开放 API 聚合源（四川/福建/重庆/中国地震台网预警、中国地震台网地震信息）
- 气象预警推送通道（WHEWS）
- 中央气象台（nmc.cn）气象预警
- 自然灾害动态风险预警平台
- IP 归属地定位服务

> [!NOTE]
> 数据接口可能随时变化，本项目不保证其长期可用性与数据准确性。

---

## 反馈

遇到问题或有功能建议，欢迎发邮件反馈：**cnxiaoprince@outlook.com**

建议按以下格式填写，便于定位问题：

```
【问题 / 建议】
问题描述：
出现时间：
电视型号 / Android 版本：
软件版本：
现象（发生了什么 / 期望是什么）：
复现步骤：
截图 / 日志（可选）：
```

---

## 目录结构

```
app/src/main/
├── AndroidManifest.xml
├── java/com/kano/tv/quake/        # 45 个 Java 源文件
│   ├── MainActivity.java          # 主界面（首页/预警记录/地震情报/国家应急警报/参数/软件参数）
│   ├── AlertActivity.java         # 全屏地震预警页
│   ├── AlertViewFactory.java      # 预警页 UI 构建与倒计时
│   ├── WeatherAlertActivity.java  # 气象 / 国家应急警报弹窗页
│   ├── AlertSound.java            # 预警音效调度（四套音频包）
│   ├── VivoSound.java             # vivo 音频包播放逻辑
│   ├── XiaomiSound.java           # 小米音频包播放逻辑
│   ├── NightAutoSleep.java        # 夜间预警结束后 10 分钟无人操作自动熄屏
│   ├── QuakeEngine.java           # 前台预警服务
│   ├── ReadySignal.java           # 多源去重与弹窗判定
│   ├── QuakeMath.java             # 烈度 / 走时 / 倒计时计算
│   ├── CeaConnection.java / WolfxSource.java / NmcSource.java / ...
│   ├── TvRemote.java              # 小米电视 6095 虚拟遥控
│   └── HttpSettingsServer.java    # 远程配置 HTTP 服务（8421）
├── res/                           # 布局、图标、音频资源
└── assets/                        # 图标与灾害素材
```

---

## 构建

项目附带手工构建脚本 `build-app.ps1`（Windows PowerShell，需 JDK + Android build-tools `aapt` / `dx` / `apksigner` 与 `android.jar`）：

```powershell
powershell -ExecutionPolicy Bypass -File .\build-app.ps1
```

也可用 Android Studio 以 Gradle 方式打开工程。

---

## 音频与素材版权

本仓库代码以 Apache-2.0 发布；但 `res/raw/` 下的预警音频（**vivo 天气**、**小米 MIUI 安全中心**、CEA、ICL 等）版权归各自原权利人所有，**不随代码许可证授权**。
详见 [NOTICE.md](NOTICE.md)。

---

## 特别鸣谢

- 所有公开地震预警 / 气象数据源及其提供者
- 开源社区与各位 EEW 爱好者

## 免责声明

1. 本软件仅供信息展示与学习研究使用，不构成官方预警渠道。
2. 不保证上游数据的实时性、完整性与准确性。
3. 若权利人认为本仓库中的素材侵犯了您的权益，请联系维护者删除。
