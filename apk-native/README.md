# local枭枭 · 纯 Kotlin 原生版（Android）

> 2027-01-01 构建。把原 WebView + HTML 的 local枭枭 APK，整体重写为 **Kotlin + 原生 View + Media3(ExoPlayer) + Glide** 的纯安卓客户端。
> 仓库：`https://github.com/seashell666/local-douyin`（本工程位于 `apk-native/`，与旧 WebView 版 `apk/` 并列）｜ Release：`apk-v0.0.2`（附 `local-xiaoxiao-native-v0.0.2.apk`）
> 后端不变：仍然连 107 策展中心 `http://192.168.0.107:8000`，所有数据/接口/行为上报走原服务。
> 交付 APK：**`dist/local枭枭-native-v0.0.2.apk`**（release 签名，10.5MB，2027-01-02 1:1 对齐轮）；`dist/local枭枭-native-v0.0.1.apk` 为 2027-01-01 初版（原 v1.0 改名归档）。
> **版本号口径（2027-01-02 贝壳拍板）**：1:1 复刻尚未完成，不配 1.0/2.0 这样的大版本号；按 0.0.x 起编——初版 = 0.0.1，本轮 = 0.0.2（原 v2.0 改名并按 0.0.2 重打包，包内 `versionName=0.0.2`、`versionCode=2`）。
> v0.0.2 按 `对齐清单-20270102.md` 把网页版 CSS/DOM 规格、7 项"没做到"、Linear 里等原生 APK 才做的待办一并落地，并做了 ≥10 轮真机截图对比修复。

---

## 一、工程结构

```
F:\D\40-LocalDouyin-Native\
├─ app\src\main\java\com\localdouyin\nativeapp\
│  ├─ Core.kt         数据模型 / Api(HTTP) / Prefs / Ui 工具
│  ├─ FeedPageView.kt 单页播放器：视频/图集/音频 + 右侧操作栏 + 底部信息 + 手势 + 进度
│  ├─ FeedAdapter.kt  ViewPager2 适配器
│  ├─ MenuOverlays.kt 长按菜单 / 跳转仪式三方案弹窗 / 分享面板（替代 menu.html + shareSheet）
│  ├─ ProfileOverlay.kt 博主主页浮层（资料/统计/简介/关注/作品九宫格）
│  ├─ MePage.kt       "我"页（头部资料 + 50 条作品九宫格）
│  ├─ MusicOverlay.kt 音乐页（大唱片/标题/收藏/使用该音乐的视频）
│  └─ MainActivity.kt 首页 feed、底部导航、我/朋友/消息页、我的播放器、设置与行为上报
├─ dist\local枭枭-native-v0.0.2.apk   交付安装包（v0.0.1 为初版归档）
├─ shots\                              真机测试截图（1080x2400）
├─ build_and_install.sh                构建 + 真机(root)安装脚本
└─ README.md
```

第三方依赖：`androidx.appcompat 1.6.1`、`viewpager2 1.0.0`、`recyclerview 1.3.2`、`material 1.11.0`、`kotlinx-coroutines-android 1.6.4`、`media3-exoplayer/ui 1.3.1`、`glide 4.16.0`。
构建：AGP 8.1.4 + Kotlin 1.9.22 + Gradle 8.7 + JDK 17（全部用 `F:\D` 内已有工具链）。

---

## 二、功能对照（旧 WebView 版 → 原生版）

| 旧版功能 | 原生实现 | 状态 |
|---|---|---|
| 首页竖滑 feed（视频/图集/音频三态） | ViewPager2 竖滑 + 每页 ExoPlayer（Media3），三态各自布局 | ✅ 真机通过 |
| 视频居中裁切播放、封面占位 | PlayerView ZOOM + 封面图层，READY 撤封面 | ✅ |
| 图集：横滑/自动轮播/进度条/背景音乐 | 图片按 2s 自动轮播、左右 fling 切换、顶部分段进度条、音乐循环 | ✅ |
| 音频：旋转唱片/背景/标题/进度条 | 大唱片旋转 + 背景图 + 歌名/作者 + 00:00 进度 + 三级图兜底 | ✅ |
| 右侧栏：头像/关注角标/点赞/评论/收藏/分享/小唱片 | 原生控件 + 本地+服务端状态；点赞红心、收藏黄星、关注走 `/api/authors/{sec}/follow` | ✅ |
| 底部作者 @/标题/音乐行/进度线 | TextView 组 + 2dp 进度条 | ✅ |
| 单击暂停/继续、双击点赞 | GestureDetector 手势层 | ✅ |
| 长按菜单（下载/超级喜欢/迷惑/不静音/自动连播/跳转仪式/清屏/不感兴趣/偷偷喜欢） | 原生底部面板 + 点击整行生效 + 开关状态与 `/api/settings` 双向同步 | ✅ |
| 四种反馈 + 再点取消 + 反馈成功提示 + 跳转下一条 | 行为事件 `super_like/secret_like/puzzle/not_interested` 及 `*_cancel`，撤销逻辑同旧版 | ✅ |
| 跳转仪式三方案（s1 直切 / s2 0.7s 直接了当 / s3 0.7s 粘稠柔和） | ValueAnimator + PathInterpolator 驱动 ViewPager2 fakeDrag 实现；`各自专用自定义`分流同旧版 | ✅ |
| 启动时默认自动连播 | 播放结束按设置自动下一条 | ✅ |
| 开启时默认静音/不静音 | ExoPlayer volume 0/1 | ✅ |
| 开启时默认清屏播放 | 隐藏右侧栏/底部信息/进度条/底部导航 | ✅ |
| 分享面板（复制链接/复制口令/跳转散人同好/取消） | 原生底部面板，剪贴板 + `snssdk1128://user/profile/{sec_uid}` | ✅ |
| 博主主页浮层 | 头像/背景/昵称/抖音号/获赞关注粉丝/简介/IP/关注按钮/作品九宫格 | ✅ |
| 音乐页 | 唱片/背景/标题/收藏/使用该音乐的视频/空态 | ✅ |
| "我"页 | 头部资料 + 统计 + 简介 + 标签 + 功能入口 + tab + 私密入口 + 50 条九宫格 | ✅ |
| 我的播放器（点封面全屏竖滑、浏览计数、公开、退出） | ViewPager2 + 复用 FeedPageView，底部黑条"‹ 浏览 N 公开" | ✅ |
| 朋友页（列表/空态） | `/api/friends` 拉取，空态文案同旧版 | ✅（列表为空） |
| 消息页 | "消息功能开发中"占位 | ✅ |
| 底部 5 tab + 加号"清除本地数据并重启" | 原生导航栏，加号弹确认框→清 prefs→重启 | ✅ |
| 非首页白底导航栏 | 切换 tab 时导航栏黑/白两套样式 | ✅ |
| 行为上报（play_start/long_watch/play_end/skip/note_view/note_swipe/note_complete/audio_play/long_listen/audio_end/like/collect/feedback） | 已接入 `POST /api/behavior`，实测写入 107 生产库 | ✅ |
| 下载视频 | Android DownloadManager，保存到系统 Download 目录 `博主-标题_id.mp4` | ✅ 视频类型 |

### v0.0.2：v0.0.1 遗留 7 项 + Linear 待办的处理结果

| 项 | v0.0.2 落地方式 |
|---|---|
| 前端热更新 | `native_config.json`（配色/字号/文案/开关/splash 时长）打包进 assets，并支持启动时拉 107 静态目录 `/native_config.json` 覆盖；配置源降级到 assets。107 静态目录暂未部署，客户端保持 assets 默认。 |
| 长按"我"tab 自定义图标 | 450ms 长按 → `IconPickerOverlay`：大正方形预览 + 两行三列 6 槽、第 1 个默认 2px 粉框高亮、后 5 个带加号从相册选图、只留【取消】【确认使用】；确认后「我」tab 换成圆形自定义图标。 |
| APK 动态桌面图标（P-60/#44/#49/#50） | `AndroidManifest.xml` 6 个 `activity-alias`（`Icon0`~`Icon5`，各一套 mipmap 图标），`PackageManager.setComponentEnabledSetting` 真正切换桌面图标；槽位与图标选择联动。 |
| 朋友页"长按首页 2 秒输入抖音号加朋友" | Activity 层 `dispatchTouchEvent` 2s 长按（与 500ms 菜单长按区分，触发时先关菜单）→ 输入弹窗 → `POST /api/friends {"douyin_id":...}`；服务端只认 authors 表，另用打包全库数据本地兜底，朋友列表合并本地朋友。 |
| 评论页 | 新增 `CommentsOverlay`；从火枭 `comment_cache`（704 aid）生成 **629 个视频 / 8853 条真实评论** 打包进 `native_comments.json`，支持展示、本地发表、行为上报。 |
| 博主主页喜欢/收藏 tab | `NativeData.likedOf()/collectedOf()` 按本地行为表切换；作品列表合并打包全库数据；统计用本地作品 like 之和推导（不再显示 0 获赞）。 |
| 音乐页"使用该音乐的视频" | `NativeData.byMusicSmart()` 先按 `music_title` 全库精确检索，0 命中时降级到同音乐作者/同视频作者/相近音乐名；grid 封面用打包的 114 张 107 本地封面（HEIC，ImageDecoder 解码）+ 标题占位，不再空白/暂无相关视频。 |
| 开屏 splash | `showSplash()` 用同一张开屏 PNG 盖住加载过程，400ms 淡出，时长可由 `splash_ms` 配置。 |
| 边缘横滑退出我的播放器（P-58） | `dispatchTouchEvent` 只在屏幕左右 60dp 带状区判定水平滑动（>90dp 且横向占优）→ `closeMyPlayer()`，避开系统手势条。 |
| 震动"水滴咚"（P-55/巨坑 9/10） | `NativeHaptics` 用 `VibratorManager` + `VibrationEffect.createWaveform` 控振幅，onCreate 预热，长按 300ms / 2s 长按 80ms / 选图标 30ms。 |
| 网页版 `.toast` | 自定义浮层：top 18%、黑底圆角 18、14sp、上浮入场，替换系统 Toast。 |
| UI 1:1 | 底栏 18sp/黑底白字/48×34 加号方块/99+ 角标、右侧栏 36dp 图标 15sp 数字 gap28、底部信息 17sp/15sp、进度条平时隐藏、图集分段条、唱片 48dp、菜单/仪式/分享面板按 CSS 分组与线性描边图标、数字 `w`/`万`。 |

### 仍存在的限制（如实记录）

- 107 静态目录 `/native_config.json` 未部署（WinRS/SMB 路径探查失败），热更新目前走 assets 默认；`dist/native_config.json` 已备好，放到 107 静态目录即生效。
- 打包封面只覆盖 114/629 个视频（107 本地只有这么多 music-cover），其余九宫格条目用 107 本地图片或黑底+标题占位；网页版 `cover_url` 是带签名的抖音外链，2026-10 已过期。
- 博主主页"关注/粉丝"无数据源，保持 0；桌面图标切换用 6 套预置色图标，用户从相册选的图只应用到「我」tab。
- 我页头像/背景全屏查看（P-57）、5 个 features 入口、朋友页 topbar 三图标仍是壳 UI。

---

## 三、后端接口使用清单（107，未改动服务端）

- `GET /api/videos?offset=&limit=&mode=customer1` 首页 feed（固定顺序表）
- `GET /my_posts.json`、`GET /api/my/works/{aweme_id}/stream` 我的作品
- `GET /api/videos/{id}/stream`、`/api/music-file/{name}`、`/api/note-image/{path}`、`/api/avatar/{file}`、`/api/music-cover/{file}`
- `GET /api/authors/{sec_uid}`、`GET /api/authors/{sec_uid}/videos`、`POST /api/authors/{sec_uid}/follow`
- `GET /api/videos/{vid}/peers`（分享→跳转散人同好）
- `POST /api/behavior`（行为遥测）
- `GET /api/settings`、`POST /api/settings`（5 个开关/方案键）
- `GET /api/friends`（朋友页）

---

## 四、构建与安装

```bash
# 构建 debug + 安装到真机（32ae2fcf，root 通道 pm install）
bash build_and_install.sh launch

# 仅构建 release
export JAVA_HOME="F:/D/30-LocalDouyin/jdk-17.0.20.1+1"
cmd //c "F:\\D\\30-LocalDouyin\\gradle-dist\\gradle-8.7\\bin\\gradle.bat -p F:\\D\\40-LocalDouyin-Native assembleRelease --console=plain -q"
# 产物：app/build/outputs/apk/release/app-release.apk
```

> 真机首次 `adb install` 会报 `INSTALL_FAILED_USER_RESTRICTED`（MIUI 安装确认）；开发时用 root 通道：`adb push` 到 `/data/local/tmp/` 后 `su -c 'pm install -r ...'`。

---

## 五、真机验收记录（2027-01-01 23:40 ~ 23:57，shots/ 有截图）

- 启动 → 首页视频自动播放、全屏无黑边（`final_home2.png`）
- 上滑切页 / 自动连播正常；切页后旧页停止、新页激活（修复了"编程跳转后未激活导致图集不轮播"）
- 长按菜单全项显示、开关同步（`g2_clean.png`）：不静音/自动连播/跳转仪式/清屏四开关读写 `/api/settings` 成功
- 跳转仪式选择 → 服务端 `dy_jump_ritual` 改为 s2；反馈"超级喜欢"后自动跳下一条并弹提示（`f4_mid.png`）
- 图集自动轮播 + 横滑手动切图（`c1_album.png` / `c2_album.png` 帧不同）
- 音频页唱片/背景/进度正常（`c3_audio.png`）
- 博主主页打开 / 关注→"已关注"（`h3_crop.png`，测试后已取关复原）
- 分享面板打开（`s8_share.png`）
- 我的页 50 条 grid（`d1_me.png`）→ 点封面进我的播放器（`d2_myplayer.png`）→ 滑动/自动连播 → 返回
- 朋友页空态（`d4_friends.png`）、消息页（`d5_msg.png`）、加号清除数据确认框（`d6_plus.png`）
- 音乐页（`i1_music2.png`）唱片居中
- 下载视频：`/sdcard/Download/巫令儿-黑皮辣妹是好文明！！ _..._2260.mp4` 6,306,893 字节完整（测试后已删除）
- 行为上报：`/api/behavior/video/2317` 可查到本次 native 写入的 `play_start / long_watch / play_end / skip / super_like`
- 全程 logcat 无 `FATAL EXCEPTION`

> 测试结束后已将 107 的 `dy_jump_ritual` 恢复为原值 `s1`，其余设置键未改变；107 数据未被修改（仅新增正常使用产生的 behavior_events）。

---

## 六、v0.0.2 对齐轮次记录（2027-01-02，shots/round1 ~ round10）

| 轮次 | 改动与验证 |
|---|---|
| 1 | 底栏黑底/白字/加号初始化（`switchTab("home")` 同 tab return 导致样式不执行）；去掉分享位多余「—」。 |
| 2 | 复测底栏与右侧栏，确认 `w` 数字格式。 |
| 3/4 | 真实 PNG 图标洗白后仍有黑色噪点 → 改用网页版 `ICON_HEART/COMMENT/STAR` 原 SVG path 生成 vector。 |
| 5 | SVG vector 后确认首页 UI 1:1；菜单/仪式/分享面板按 CSS 分组重写。 |
| 6 | 菜单 3 组 10 项、跳转仪式、分享面板截图对齐。 |
| 7 | splash、评论页、音乐页、主页截图；发现评论页空、音乐页灰片、主页 stats 全 0。 |
| 8 | 打包 629 视频/8853 真评论、`byMusicSmart`、6 槽图标选择/桌面 alias、2s 长按加朋友、P-58 边缘横滑、自定义 toast；修正真机点击坐标后复测。 |
| 9 | 评论页真评论、音乐页 3 列真封面、图标选择弹窗、加朋友弹窗、我页、我的播放器、边缘横滑退出、长按菜单全套截图通过。 |
| 10 | release 版最终完整一轮：splash / 首页 / 评论 / 音乐 / 主页(13.9万获赞) / 菜单 / 图标选择 / 加朋友 / 朋友 / 我 / 播放器 / 横滑 / 分享+toast，无 `FATAL EXCEPTION`。 |

交付：`dist/local枭枭-native-v0.0.2.apk`（已 root 安装到真机 32ae2fcf 冒烟通过；`versionName=0.0.2` / `versionCode=2`）。
