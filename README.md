# 词刻 (com.xiaoxin.cike) v1.0.0

原生 Android（Kotlin + Jetpack Compose Foundation，零 Material 3 Expressive）纯本地背单词应用，全面兼容 **小新题库 `.xxt`** 格式（单库与 `xxtk-bundle`）。

## v1.0.0 核心特性
- **完整 Room SQLite 持久化**（`VocabDatabase.kt` + `CikeViewModel.kt`）：首次启动自动初始化示例核心词库，持久化导入词书、词卡、FSRS 复习进度与每日复习日志（`review_logs`）
- **DataStore 主题与材质记忆**（`ThemePreferences.kt`）：持久化 6 套主题色、3 种材质（`TONAL / GLASS / HAIRLINE`）与外观模式，并联动 `AppIconManager` 同步切换桌面 Logo
- **6 套同步配色与动态桌面图标**：青柠翠（FlClash）/ 钴蓝（Linear）/ 曜石极简（Apple）/ 暖珀 / 暮光紫 / 绯红
- **三种学习模式**（`StudyScreen.kt`）：
  1. **闪卡模式**：临界阻尼 3D 翻面 + 左右滑评分 + 蓝牙键盘快捷键
  2. **四选一速刷**：自动从同词库抽取 3 个干扰释义，即时绿/琥珀色反馈
  3. **看义拼写**：Levenshtein 编辑距离容错校验（完全正确 / 接近正确 / 错误分级）
- **`.xxt` 双向兼容**：支持导入单库与 `xxtk-bundle`，并支持导出薄弱/错词为标准 `.xxt`

## 本地构建与测试
1. Android Studio（JDK 17）打开根目录并 Sync
2. 运行单元测试：`./gradlew test`
3. 连接手机/平板直接 Run
