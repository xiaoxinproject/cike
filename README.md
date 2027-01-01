# 词刻 Cike

**把单词刻进记忆。**

词刻是一款原生 Android 纯本地背单词应用（Kotlin + Jetpack Compose），用 FSRS 算法按遗忘曲线安排复习，词书、进度与学习记录全部存在自己手机里——无账号、无云端，装上就能背。

- 🌐 官网：<https://cike-app.pages.dev>
- ⬇️ 下载最新版：<https://github.com/xiaoxinproject/cike/releases/latest>
- 📦 包名：`com.xiaoxin.cike` · Android 8.0+ · 正式签名发布，可覆盖升级

## 学习模式

| 模式 | 说明 |
| --- | --- |
| 🃏 闪卡 | 3D 翻面看释义，左右滑动评分，支持蓝牙键盘快捷键 |
| ⚡ 四选一速刷 | 从同词库自动抽取干扰释义，即时反馈对错 |
| ⌨️ 看义拼写 | 编辑距离容错校验：完全正确 / 接近正确 / 错误分级判定，带提示揭字母 |

## 核心功能

- **FSRS 复习调度**：按遗忘曲线安排每张词卡的下次复习；首次启动自带示例核心词库
- **多词书管理**：书架轮播、双 Tab 主页、词表页搜索/多选/批量标星与删除、手动加词与助记笔记
- **全面兼容小新题库 `.xxt`**：导入单库与 `xxtk-bundle`；薄弱词、错词可导出为标准 `.xxt`，词表还可导出 CSV / TXT
- **学情统计**：学习热力图、节奏曲线、正确率与反应速度分档、最近学习记录
- **专项特训**：易混词谱、同义簇分析、拼写易错键位、错词/收藏专项练习
- **考前冲刺**：设定考试日期，按剩余天数规划每日冲刺量
- **听力循环**：音频循环播放单词发音，TTS 朗读语速与口音可调，切词自动发音
- **系统收词**：在其他应用选中英文单词即可「添加到词刻」
- **桌面小部件 + 每日提醒**：桌面一眼看待复习，定时提醒不落课
- **备份与恢复**：本地导出/恢复备份，换机不丢进度
- **单词卡分享**：一键生成单词卡图片分享

## 外观

- 6 套配色：青柠翠 / 钴蓝 / 曜石极简 / 暖珀 / 暮光紫 / 绯红
- 3 种材质：柔和色块 / 液态毛玻璃 / 极简线框，全局生效
- 深色 / 浅色外观，桌面图标随主题同步切换
- 启动屏、滑动气泡底栏、卡片切换动画

## 技术栈

- Kotlin + Jetpack Compose（原生，无 WebView 套壳）
- Room (SQLite) 持久化词书、词卡、FSRS 进度与复习日志
- DataStore 持久化主题、材质与外观设置
- 纯本地运行，数据不出设备

## 本地构建

1. Android Studio（JDK 17）打开根目录并 Sync
2. 连接手机/平板直接 Run，或运行单元测试 `./gradlew test`
3. 推送 `main` 会经 GitHub Actions 自动构建正式签名 APK 并发布 Release

## 反馈

问题与建议欢迎提 [GitHub Issues](https://github.com/xiaoxinproject/cike/issues)。

## 友情链接

- [小新题库](https://xiaoxintiku.pages.dev) — AI 刷题
- [萍苑通](https://pingyuantong.pages.dev) — 校园 App
- [Oasis-Next](https://oasis-next.pages.dev) — 生活用水管理

## 许可证

本项目采用 [MIT License](LICENSE) 开源。

---

by xiaoxin · 独立开发者
