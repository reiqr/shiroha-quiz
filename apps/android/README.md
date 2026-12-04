# Shiroha Quiz — Android 工程

## Android 构建入口

原生 Compose 是 Android 的主要开发线。工程同时保留历史 WebView 壳的构建入口。

| Flavor | 入口 Activity | 技术栈 | 图标 |
|--------|-------------|--------|------|
| `web` | WebShellActivity | WebView 加载本地 HTML/CSS/JS | `app-icon.png` |
| `native` | MainActivity | Kotlin + Jetpack Compose + Material3 | 原生图标 |

## 调试构建

```bash
bash ./gradlew assembleWebDebug      # Web 壳子
bash ./gradlew assembleNativeDebug   # 原生 Compose
```

在 Windows 的 PowerShell 下用 `.\gradlew.bat` 调用相同任务。Debug APK 位于 `app/build/outputs/apk/<flavor>/debug/`。

## 原生发布与公式对照

```powershell
.\gradlew.bat :app:testNativeDebugUnitTest
.\gradlew.bat :app:assembleNativeRelease
```

正式构建默认使用离线 KaTeX，需要配置 Release 签名。构建成功后，命名后的 APK 导出到 `app/build/outputs/shiroha-quiz/`。RaTeX、KaTeX 对照包和 Lite 参数见 [公式引擎对照测试说明](../../test/android-katex/README.md)，签名和发布说明见 [根目录 README](../../README.md)。

功能、页面状态和构建与公开下载版本的区别见 [原生开发进度](../../docs/native/原生开发进度.md)。

## 目录说明

- `app/`：Android 应用模块
- `app/src/native/`：原生 Compose、题库解析和 Android 本地数据
- `app/src/katex/`：默认公式显示实现与离线资源
- `app/src/main/assets/web/`：WebView 加载的 Web 资源
- `app/src/web/res/`：Web flavor 专属图标资源
- `gradle/`：Gradle Wrapper
