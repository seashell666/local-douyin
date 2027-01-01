# local枭枭 原生版 v0.0.2 · 1:1 对齐首轮（未完成复刻）

> 2027-01-02 ｜ versionName `0.0.2` ｜ versionCode `2` ｜ 10,972,873 字节
> SHA256：`5610442428433eb0ddffd56687a08edab8680dbf28810a81b20d30b328f9356e`

## 版本号说明

1:1 复刻尚未完成，按贝壳口径不配 1.0 / 2.0 这样的大版本号，统一从 `0.0.x` 起编：

- `v0.0.1` = 2027-01-01 初版（原 v1.0 改名归档）
- `v0.0.2` = 本轮 1:1 对齐轮（原 v2.0 改名并按 `0.0.2` 重打包，`versionName=0.0.2` / `versionCode=2`）

## 这一版做了什么

- **纯 Kotlin 原生**：Kotlin + 原生 View + Media3(ExoPlayer) + Glide，无 WebView / HTML；后端仍是 107 `http://192.168.0.107:8000`，未改动服务端现有接口。
- **UI 1:1**（按 `index.html` CSS 规格）：底栏 18sp / 黑底白字 / 48×34 加号方块 / 99+ 角标、右侧栏 36dp 图标 15sp 数字 gap28、底部信息 17sp/15sp、进度条平时隐藏、图集分段进度条、唱片 48dp、长按菜单 3 组 10 项、跳转仪式、分享面板、自定义 toast 浮层、数字 `w` 与 `万`。
- **原遗留 7 项**：
  1. 热更新配置：`native_config.json` 打包进 assets，启动时拉 107 静态目录 `/native_config.json` 覆盖（失败降级 assets）。
  2. 长按「我」tab 自定义图标：450ms → 6 槽 `IconPickerOverlay`；桌面图标用 6 个 `activity-alias` + `setComponentEnabledSetting` 真切换。
  3. 朋友页「长按首页 2 秒输入抖音号加朋友」：Activity 层 2s 长按 → 输入弹窗 → `POST /api/friends`，本地全库兜底。
  4. 评论页：新增 `CommentsOverlay`，打包 629 个视频 / 8853 条真实评论，支持本地发表与行为上报。
  5. 博主主页「喜欢/收藏」tab：接 `NativeData.likedOf()/collectedOf()`，作品合并打包全库，获赞由本地 like 推导。
  6. 音乐页「使用该音乐的视频」：`byMusicSmart()` 全库检索 + 三级降级；grid 用 114 张本地封面（HEIC 经 `ImageDecoder` 解码）+ 标题占位。
  7. 开屏 splash（同开屏 PNG + 400ms 淡出）。
- **Linear 原生待办**：P-58 边缘横滑退出我的播放器、P-60/#44/#49/#50 动态桌面图标、P-55 震动波形（`VibrationEffect.createWaveform`）、task #27 唱片旋转、#46/#47/#48 播放守卫。
- **打包数据**：629 条视频元数据（616KB）、8853 条评论（1.7MB）、114 张封面（2.4MB）、默认配置。
- **验证**：真机 32ae2fcf（小米11）≥10 轮「编译 → root 安装 → 截图 → 对比 → 自动修复」（`shots/round1~round10` 留在本地）；release 安装后 `versionName=0.0.2`，logcat 0 条 `FATAL EXCEPTION`。

## 如实未完成（这就是 0.0.x 的原因）

- 107 静态目录 `/native_config.json` 未部署，热更新目前走 assets 默认。
- 打包封面 114/629，其余九宫格条目用 107 本地图或黑底+标题占位。
- 桌面图标用 6 套预置色图标；相册选的自定义图只应用到「我」tab。
- 博主主页「关注/粉丝」无数据源保持 0；我页头像/背景全屏查看（P-57）、5 features、朋友页 topbar 三图标仍是壳 UI。

## 安装

- 直接安装本 Release 附件 `local-xiaoxiao-native-v0.0.2.apk`（GitHub 资产名只支持 ASCII，内容即本地 `dist/local枭枭-native-v0.0.2.apk`；覆盖安装即可，versionCode 2）。
- 或用 `F:\D` 内 JDK 17 + Gradle 8.7 按 README 第四节自建。
- 真机首次 `adb install` 若被 MIUI 安装确认拦截，走 root 通道：`adb push` 到 `/data/local/tmp/` 后 `su -c 'pm install -r ...'`。

## 文档

- 仓库位置：`seashell666/local-douyin` → `apk-native/`（旧 WebView 版在 `apk/`，保留未动）
- [README.md](../README.md)：工程结构、功能对照、构建方式、轮次记录
- [交付说明-20270102.md](交付说明-20270102.md)：本轮完整交付说明
- 对齐清单：`apk-native/对齐清单-20270102.md`（CSS/DOM 规格、待办、约束）
