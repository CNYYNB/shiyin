<div align="center">

# 拾音

**干净的本地音乐播放器 · Android + Windows**

听你自己存的歌：自动找歌词、修乱码歌名和封面，手机和电脑局域网互传。<br>
免费 · 开源 · 无广告 · 不用登录

[![Release](https://img.shields.io/github/v/release/CNYYNB/shiyin?label=%E4%B8%8B%E8%BD%BD)](https://github.com/CNYYNB/shiyin/releases/latest)
[![License](https://img.shields.io/github/license/CNYYNB/shiyin)](LICENSE)
[![Stars](https://img.shields.io/github/stars/CNYYNB/shiyin?style=social)](https://github.com/CNYYNB/shiyin/stargazers)

<img src="docs/screenshots/preview.jpg" alt="拾音截图：歌曲列表、播放页、歌词页" width="100%">

</div>

## 下载

到右边的 **Releases** 下载最新版，下载就能用，不需要服务器：

- 手机：`Shiyin-Android-2.4.4.apk`（Android 7 及以上，直接安装）
- 电脑：`Shiyin-Windows-Setup-0.3.0.exe`（Windows 10/11，双击安装；在 [v2.3.2](https://github.com/CNYYNB/shiyin/releases/tag/v2.3.2) 里）

安装后「设置 → 检查更新」可以手动更新到作者发布的新版本，不会自己弹窗。

## 电脑版截图

| 歌曲列表 | 歌词 |
|---|---|
| <img src="docs/screenshots/pc-songs.jpg" alt="电脑版歌曲列表"> | <img src="docs/screenshots/pc-lyrics.jpg" alt="电脑版歌词"> |
| **从手机导入（局域网配对）** | **设置** |
| <img src="docs/screenshots/pc-import.jpg" alt="从手机导入"> | <img src="docs/screenshots/pc-settings.jpg" alt="设置"> |

## 能做什么

- 播放本地歌曲：mp3、flac、wav、m4a、ogg/opus 等，自动读取标签和封面
- 歌词：先找歌曲旁边的 .lrc，再找内嵌歌词，最后在线搜（QQ音乐、酷狗、网易云、LRCLIB），可以调歌词快慢
- 歌名修正：乱码自动修复，「歌手 - 歌名」文件名自动识别，可以联网识别中文歌名和封面，也能手动改
- 歌单、播放队列、排序、深色/浅色主题
- 电脑版有桌面歌词（可锁定，锁定后鼠标悬停解锁，快捷键 Ctrl+Alt+L）
- 手机 ↔ 电脑同步：局域网自动发现，输入 6 位配对码，断点续传
- 整理文件夹：把散落在各处的歌移到拾音文件夹，同名同大小的自动跳过

## 怎么用

!!!重中之重:
拾音播放的是你自己下载的 mp3、flac 等音频文件。

还没有歌的话，可以搜这两个网站名试试：
• 1Music（搜「1Music 音乐下载」）
• FlacDownloader（默认西班牙语，右上角可以切换语言）

推荐用谷歌浏览器搜，Edge 容易搜到同名的其他网站。两个网站基本覆盖中外歌曲音频文件，热歌，小众都可找到

仅限个人使用，不可商用。请尊重版权和创作者的劳动成果。
警告！！！不可商用，尊重版权拥有者，私人使用，面向手里比较紧的学生党和刚毕业大学生
请尊重别人的劳动成果，望君自重！！！

### 手机版
1. 从 Releases 下载 APK 安装（手机可能提示「未知来源」，允许即可）。
2. 第一次打开会请求读取音乐的权限，允许后自动扫描手机里的歌。
3. 点歌就能播放；长按或点「⋯」可以加入歌单、改歌名、找歌词。

### 电脑版
1. 从 Releases 下载 `Shiyin-Windows-Setup-版本号.exe` 安装，装在当前用户目录，不需要管理员权限。
2. 第一次打开选择音乐文件夹，等扫描完成。
3. 需要 Windows 10/11 和 WebView2（Win11 自带；没有的话安装程序会提示）。

### 手机和电脑互传
1. 手机和电脑连同一个 Wi-Fi。
2. 电脑版点「从手机导入」，手机版打开同步页面，选中电脑，输入电脑上显示的 6 位码。
3. 选歌开始传，传到一半断了重新连上会接着传。

## 遇到问题怎么办

| 情况 | 处理 |
|---|---|
| 同一个 Wi-Fi 却找不到对方 | 多半是路由器开了「AP 隔离」。最稳的办法：手机开热点、电脑连手机热点（关掉手机移动数据就不耗流量）。电脑版「从手机导入」里有「网络诊断」，会告诉你卡在哪一步 |
| 连上了但传输很慢 | 走电脑热点时会限速约 6 MB/s（防止部分 Intel 网卡卡死），换成手机热点或同一路由器即可 |
| 开电脑热点后电脑断网 / 代理失效 | 设置 → 手机 → 「网络修复」 |
| 找不到歌词 | 把同名 .lrc 放在歌曲旁边最准；在线搜不到时可以在歌词面板手动搜索 |
| 歌名是乱码或英文 | 歌曲菜单里「联网识别」或手动改名；改错了可以「撤销自动识别」 |
| 封面不对 | 歌曲菜单里换封面（本地图片或网址），或设置里「清除封面缓存」 |
| 电脑版打不开 / 白屏 | 安装或修复 Microsoft Edge WebView2 Runtime |
| 桌面歌词点不动 | 它被锁定了：鼠标停在歌词上会出现解锁按钮，或按 Ctrl+Alt+L |
| 联网功能失败 | 电脑版会先用系统代理，代理挂了会自动改直连；检查代理软件是否正常 |

## 自己编译（可选）

只是想用的话不需要这一节。


- **手机版** `手机版/`：Android Studio 或 `gradle :app:assembleRelease`。
  签名密钥不在仓库里，请自己生成 keystore，放到 `手机版/keystore/`，并修改 `app/build.gradle.kts` 里的签名配置。以后升级必须一直用同一个密钥，否则手机无法覆盖安装。
- **电脑版** `电脑版/`：需要 Go 和 NSIS，运行 `bash build.sh`，产物在 `dist/`。`build.sh` 里的工具路径按你自己的环境改。
- **自动更新**（可选）：默认地址是占位的 `https://shiyin.example.com`。手机版用 `gradle -PupdateBaseUrl=https://你的地址`，电脑版改 `电脑版/update.go` 里的 `defaultUpdateBase`。更新只在「设置 → 检查更新」里手动触发。不需要的话不用管，播放和同步都不依赖服务器。

更多实现细节在 `手机版/开发笔记.md`、`电脑版/开发笔记.md`、`同步协议.md`（开发记录，里面的路径是作者自己的环境）。

## 许可证

MIT

---

觉得好用的话，点右上角 ⭐ Star 支持一下，这是我继续更新的最大动力。有问题或想要的功能，欢迎提 [Issue](https://github.com/CNYYNB/shiyin/issues)。
