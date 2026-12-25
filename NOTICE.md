# 第三方素材与音频版权说明 (NOTICE)

本仓库**代码**以 [Apache License 2.0](LICENSE) 发布，但 `app/src/main/res/raw/` 下的地震预警语音/警报音频**不属于代码许可证覆盖范围**，版权归各自原权利人所有。这些音频提取自对应厂商公开提供的客户端安装包或对应预警发布机构，仅用于**学习、研究与个人非商业用途**；公开再分发或商业使用前请自行确认授权，或替换为自有/已授权素材。

> 若以代码开源为目的发布仓库，建议将 `app/src/main/res/raw/` 下的厂商音频（尤其是 vivo / 小米）排除在仓库之外，或确认符合各自许可后再随仓库分发。

## 1. vivo 天气 · 地震预警音频（18 个片段）

- 文件：`res/raw/vivo_eq_*.ogg`（`vivo_eq_alarm` `vivo_eq_countdown` `vivo_eq_second` `vivo_eq_one` ~ `vivo_eq_ten` `vivo_eq_hundred` `vivo_eq_level_red` `vivo_eq_level_orange` `vivo_eq_level_yellow` `vivo_eq_level_blue`）
- 来源：vivo 手机系统「vivo 天气」App 内置地震预警音频资源（原始资源名 `eq_*`，本仓库加 `vivo_` 前缀以区分）
- 版权：归 **vivo** 及其关联公司所有
- 播放逻辑参考：vivo 天气 APK 中 `e8.i`（PlaySound）、`e8.a`（片段时长）、`e8.f`（EarthquakeVoiceConductor）、`t4.e.m`（NumberClipBuilder）、`EarthquakeLevel`，在本仓库 `VivoSound.java` 中重写实现，未复制其代码

## 2. 小米 MIUI 安全中心 · 地震预警音频（19 个片段）

- 文件：`res/raw/mi_eq_*.mp3`
- 来源：小米 MIUI「安全中心」App（地震预警功能）内置音频资源

| 本仓库文件 | 原始资源 |
|---|---|
| `mi_eq_one.mp3` ~ `mi_eq_ten.mp3` | `res/CBt.mp3` `7CK.mp3` `XDE.mp3` `VUy.mp3` `pKy.mp3` `ZNu.mp3` `MIa.mp3` `dmv.mp3` `JGF.mp3` `XPH.mp3` |
| `mi_eq_non.mp3` | `res/kj_.mp3`（`R.raw.non`） |
| `mi_eq_di.mp3` | `res/caY.mp3`（`R.raw.f24109di`，资源名 `di`） |
| `mi_eq_didi.mp3` | `res/Gtf.mp3` |
| `mi_eq_wu.mp3` | `res/spA.mp3` |
| `mi_eq_alert_0.mp3` ~ `mi_eq_alert_4.mp3` | `R.raw.v4_tag_0` ~ `v4_tag_4` |

- 版权：归 **小米科技（Xiaomi）** 及其关联公司所有
- 播放逻辑参考：MIUI 安全中心 `com.miui.earthquakewarning.soundplay.PlaySound` / `GuidePlaySound`，在本仓库 `XiaomiSound.java` 中重写实现，未复制其代码

## 3. 中国地震预警网（CEA）预警音频

- 文件：`ceaearthquke.wav`、`cea_cue.mp3`、`second001.wav` ~ `second100.wav`、`warn1.wav` ~ `warn4.wav`、`weather_alert.wav`
- 来源：中国地震预警网 / 中国地震台网（CENC）预警客户端提示音
- 版权：归原发布机构及权利人所有，仅作学习研究展示用途

## 4. 成都高新减灾研究所（ICL / MCL）预警音频

- 文件：`icl_cue.mp3`、`icl_int0.wav`、`icl_int1.wav`、`icl_int2.wav`、`icl_received.wav`、`icl_update.wav`
- 来源：成都高新减灾研究所（ICL）大陆地震预警网客户端音频
- 版权：归成都高新减灾研究所所有，仅作学习研究展示用途

## 5. 其他第三方

- 天气预警图标（`res/drawable-nodpi/wi_*.jpg` 等）：来自公开天气预警图标的原始素材，版权归原权利人所有
- 应用 Logo / 图标：来自项目作者自有的 **Krnnoquake / wenTquake** 图标（`app.ico`）

## 免责声明

- 本项目为个人学习研究性质的第三方客户端，**不是**任何地震/气象主管部门的官方预警渠道。
- 真实地震/气象预警信息请以中国地震台网、各地地震局、中国气象局等官方渠道发布为准。
- 若权利人认为本仓库中的素材侵犯了您的权益，或对素材使用有疑问，请联系：**cnxiaoprince@outlook.com**（我们会在核实后尽快处理）。
