<h3 align="center"><img align="right" hspace="16" width="92" src="https://reiqr.github.io/shiroha-quiz/readme/illus_me_settings.webp" alt="白羽">&emsp;&emsp;&emsp;&emsp;&emsp;&emsp;&emsp;&thinsp;Shiroha Quiz · 轻量、开源的个人刷题工具</h3>

<p align="center">
  &emsp;&emsp;&emsp;&emsp;&emsp;&emsp;&emsp;&emsp;&emsp;把手头的学习资料整理成个人题库，按自己的节奏练习、备考和复盘。<br>
  &emsp;&emsp;&emsp;&emsp;&emsp;&emsp;&emsp;&emsp;&emsp;支持 Android 原生版和桌面 Web 版，题库与学习记录保存在本地。<br clear="right">
</p>

<p align="center">
  <img src="https://reiqr.github.io/shiroha-quiz/readme/promo4.jpg" width="800" alt="Shiroha Quiz">
</p>

<a name="下载与更新"></a>

## 快速开始

| 平台 | 使用方式 | 入口 |
| :--- | :--- | :--- |
| **Android** | 在 Android 8.0 及以上的手机或平板上安装 APK | [下载 APK](https://github.com/reiqr/shiroha-quiz/releases/latest) |
| **Windows** | 解压后双击 `打开Shiroha Quiz.cmd`，在浏览器中使用 | [下载 ZIP](https://github.com/reiqr/shiroha-quiz/releases/latest) |
| **在线版** | 在电脑浏览器中直接打开，免安装 | [在线使用](https://reiqr.github.io/shiroha-quiz/) |

1. **导入题库**　上传文件或粘贴题目，核对预览中的题量、选项和答案后保存。

2. **练习与考试**　在首页选择练习范围，再开始练习、背题或模拟考试。

3. **复习与回顾**　从学习记录回看作答和解析，在错题本里重练，结合学习分析安排复习。

> **更新、卸载或换设备前，请导出完整备份。** 在线版和 Windows 本地版的浏览器数据各自独立。

## 使用说明

<a name="导入格式与策略"></a>

<details>
<summary><strong>题库与导入</strong>　导入资料、核对题目与管理章节</summary>

<br>

可以先按[标准题库格式示例](docs/标准题库格式示例/标准题库格式示例.md)试导几道题。题目与答案分开时，保留两边的题号并选择双文件导入。

| 资料 | 整理方法 | 参考 |
| --- | --- | --- |
| Word 或纯文本 | 每题保留题号，选项、答案和解析分行 | [文本示例](docs/标准题库格式示例/标准题库格式示例.md#std-04) |
| Excel 或 CSV | 每行一题，章节与分类分列 | [Excel 通用模板](docs/标准题库格式示例/Shiroha_Quiz_Excel题库导入通用模板.xlsx) |
| 含图表格 | 在 XLSX 中嵌入图片，或将表格与配图打包成 ZIP | [图片题模板](apps/web/data/excel-pictures.xlsx) |
| JSON | 按字段保存题目，可选择多个题库分别新建或合并 | [JSON 示例](docs/标准题库格式示例/标准题库格式示例.md#std-16) |
| PDF 或扫描件 | 有文字层时可在 Web 提取文字，扫描件先用 OCR 识别 | [识别说明](docs/题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#扫描版-pdf使用在线文档识别) |

导入后，在题库管理中编辑题目、核对答案、划分章节。需要排查漏题、图片错位或答案错配时，可查阅[导入解析说明](docs/题目导入解析方法说明/Shiroha%20Quiz%20题目导入解析方法说明.md)。

原生 Android 和桌面 Web 都支持用修订版[更新已有题库](docs/题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#用修订版更新题库)。在写入前检查匹配结果，对存疑题逐道确认。最近一次更新可以撤销。

</details>
<br>

<details>
<summary><strong>练习与考试</strong>　选择范围、安排练习与模拟考试</summary>

<br>

在首页选择一个或多个题库，也可以在单个题库中按章节练习。

- **练习**　按顺序或随机出题，作答后查看结果与解析。简答题提交后可自行给分或获取 AI 评分建议。

- **背题**　可直接查看、逐空揭晓或手动遮罩。开启记忆复习后按熟练度自评，到期再复习，背题不计入作答成绩。可从「学习分析 → 管理背诵」移出和恢复复习。

- **模拟考试**　设置题量和时长，跨库组卷可按题数或比例分配。交卷后查看成绩，逐题回顾作答过程。

顺序练习选择全部题量和全部进度后，可按范围保留完整答题卡。Android 选即时反馈，Web 选全部题目。中途「保存退出」后，回到原范围选「继续上次」，也能回看前面做过的题。其他模式可用「继续本轮」恢复最近保存的练习。

</details>
<br>

<details>
<summary><strong>复习与分析</strong>　错题、收藏、笔记与学习记录</summary>

<br>

- **错题与收藏**　集中重练做错的题，收藏值得回看的题目。

- **学习笔记**　记录错因、解题思路和复习时的新理解。

- **记录与分析**　可合并显示相同配置的练习，展开后逐场回看，也可按题库、章节查看单题历次作答。删库后已提交的记录仍可回看，需要时可单独删除。

</details>
<br>

<details>
<summary><strong>AI 与学习</strong>　题库整理、答疑与阅卷</summary>

<br>

日常刷题无需配置 AI。需要时，在「AI 设置」中选择服务和模型，即可辅助整理题库、解释题目和评阅简答题。

**使用外部 AI 整理题库**时，将 [Markdown 指南](docs/标准题库格式示例/AI题库整理指南.md) 或 [Word 指南](docs/标准题库格式示例/AI题库整理指南.docx) 与原题、已有答案一起发给 AI。将返回的普通题库 JSON 导入，先核对预览再保存。

使用在线 AI 或文档识别时，相关题目、作答内容或原始文件会发送给所选服务，可能产生费用。请核对生成的答案、解析和评分建议。

<details>
<summary>本地与内网模型接入</summary>

<br>

- 原生版支持回环和内网 HTTP 模型，HTTP 模型未启用鉴权时可留空 API Key；公网接口仍使用 HTTPS 并填写 Key。Web 可选择 Ollama、LM Studio 或“内网本地模型”（用于内网域名）。
- 例如填写 `http://192.168.1.10:11434/v1`（Web 也可填写完整 `/v1/chat/completions` 地址）。手机上的 `127.0.0.1` 指向手机本身；连接电脑模型请填写电脑内网 IP，允许服务监听内网，并检查防火墙。
- HTTP 明文传输题目和密钥，仅用于可信网络。原生端会校验实际解析出的地址并拒绝公网 HTTP、代理绕过和自动跳转；MinerU / WebDAV 仍要求 HTTPS。
- Web 仍受浏览器本地网络权限、CORS 和混合内容规则限制。允许当前网页 Origin 的跨域请求及浏览器本地网络访问；浏览器不支持 HTTPS 网页访问 HTTP 内网时，请用项目的本地启动脚本或为模型配置可信 HTTPS。内网域名选项是访问意图声明，浏览器不支持地址空间约束时不能替代 DNS 安全校验。

</details>

</details>
<br>

<details>
<summary><strong>备份与迁移</strong>　分享题库、恢复记录与配置 WebDAV</summary>

<br>

<a name="数据备份建议"></a>

| 目的 | 选哪种方式 |
| --- | --- |
| 分享题库 | 导出题库文件。含图片时优先用 ZIP，接收方通过普通导入添加题目。单独分享题库不包含个人笔记。 |
| 电脑整理题库，手机接收更新 | 两端使用同一个 WebDAV 账号，在云端备份中开启「题库同步」，点「立即同步」预览后勾选要传的库。只同步题库内容和图片，学习记录留在本机。[使用步骤与冲突处理](docs/WebDAV云备份使用指南/Shiroha%20Quiz%20WebDAV%20云备份使用指南.md#手动同步选中的题库) |
| 连同错题、收藏、笔记和学习记录一起迁移 | 在原设备导出**完整备份**。Web 在「设置/导出 → 导入备份 JSON/ZIP」恢复，Android 从「我的 → 数据管理 → 导入题库」选择备份文件。[合并与覆盖的区别](docs/题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#合并导入与覆盖恢复) |
| 定期保留可恢复的副本 | 在两端配置 WebDAV，Android 还可设置自动备份。两端默认远端目录不同，备份不会自动合并另一台设备的进度。[WebDAV 配置与恢复](docs/WebDAV云备份使用指南/Shiroha%20Quiz%20WebDAV%20云备份使用指南.md) |

**覆盖恢复会替换目标设备上的本地数据。** 操作前先备份目标设备，恢复后抽查图片、错题和最近的学习记录。Web 在线版和本地启动器使用不同的浏览器存储，切换访问方式也需要迁移数据。

Android 可设置每天或每周自动备份，并指定网络、充电和旧备份保留条件。Windows 下载版通过本机启动器转发 WebDAV 请求，在线版由浏览器直连。

</details>
<br>

<details>
<summary><strong>平台与设备</strong>　Android 与桌面 Web</summary>

<br>

<a name="原生版与-web-版区别"></a>

两端都能管理题库、刷题、考试和复习。Android 适合在手机或平板上使用，桌面 Web 适合在电脑上处理文档和批量整理题目。题库可通过文件在两端迁移。

Windows 版请通过启动脚本打开。PDF、公式和 OCR 的离线资源可按[下载说明](./apps/web/离线资源下载速查.txt)补齐。

</details>

更多操作、题型说明和离线手册见[文档中心](docs/README.md#docs-user)。

## 开发与反馈

遇到问题时，请在 [Issue](https://github.com/reiqr/shiroha-quiz/issues/new/choose) 中注明平台、版本和复现步骤。导入异常可附上脱敏后的题目样例。

准备参与开发前，可先阅读[贡献指南](CONTRIBUTING.md)和[更新日志](CHANGELOG.md)。

<details>
<summary>仓库结构、本地运行与测试</summary>

<br>

### 仓库结构

```text
shiroha-quiz/
├── apps/
│   ├── web/                        # Web 版
│   └── android/app/src/            # Android 工程的主要源集
│       ├── native/                 # 原生 Compose、导入解析、AI、WebDAV
│       ├── katex/                  # 正式版公式排版与本地资源
│       ├── ratex/、lite/           # 开发对照与纯文本构建
│       ├── latexComparison/        # 仅用于对照 APK 的内置题库
│       └── web/                    # 历史 WebView 壳
├── docs/                           # 文档索引见 docs/README.md
├── test/                           # 原生解析、公式对照与 Web 专项测试
├── assets/                         # 宣传素材
├── CHANGELOG.md
├── CONTRIBUTING.md
├── LICENSE
└── README.md
```

Android 工程仍保留两个 flavor：

| Flavor | 包名 | 技术路线 |
| --- | --- | --- |
| `web` | `com.yiqiu.shirohaquiz` | 历史 WebView 壳 |
| `native` | `com.reqir.shirohaquiz` | Kotlin + Jetpack Compose + Material3 |

---

### 本地运行

#### Web

```powershell
& '.\apps\web\打开Shiroha Quiz.cmd'
```

也可以使用任意静态服务器：

```bash
npx serve apps/web
```

在线版：[https://reiqr.github.io/shiroha-quiz](https://reiqr.github.io/shiroha-quiz)

#### Android

```bash
cd apps/android
./gradlew assembleNativeRelease              # 正式版（离线 KaTeX）
```

Windows PowerShell：

```powershell
cd apps/android
.\gradlew.bat assembleNativeRelease              # 正式版（离线 KaTeX）
```

RaTeX 对照包和纯文本 Lite 保留为开发构建，见 [公式引擎测试说明](./test/android-katex/README.md)。

---

### 测试与回归

解析器外部回归：

```powershell
.\run-regression.ps1
```

原生 JVM 单元测试：

```powershell
cd apps/android
.\gradlew.bat :app:testNativeDebugUnitTest
```

WebDAV 请求测试：

```powershell
node --test test/web-webdav/request.test.cjs
```

AI 练习回归位于 `test/web-ai-practice/`，需要 Node、Playwright 和可用的 Chromium / Edge。

相关说明：

- [测试体系整理说明](docs/native/测试体系整理说明.md)
- [解析器回归测试说明](docs/native/解析器回归测试说明.md)
- [外部回归测试包说明](test/native-parser-regression/README.md)
- [LaTeX 引擎对照与内置题库](test/android-katex/README.md)

---

### 开发状态与文档

历史开发计划已归档到 `docs/archive/`。当前功能状态以 README、CHANGELOG、Releases 和原生开发进度为准。

- 文档索引：[Markdown](docs/README.md) / [Word](docs/文档索引/README.docx)
- [原生 Android 开发进度](docs/native/原生开发进度.md)
- [架构说明](docs/universal/架构说明.md)
- [解析器回归测试说明](docs/native/解析器回归测试说明.md)

</details>

## 贡献者

感谢每一位[代码贡献者](https://github.com/reiqr/shiroha-quiz/graphs/contributors)，也感谢提供题库样例、参与测试和反馈问题的朋友。

<p>
  <a href="https://github.com/reiqr"><img src="https://avatars.githubusercontent.com/u/93467189?s=120" width="44" height="44" alt="@reiqr" title="@reiqr" /></a>
  <a href="https://github.com/lyoualker-sudo"><img src="https://avatars.githubusercontent.com/u/326272956?s=120" width="44" height="44" alt="@lyoualker-sudo" title="@lyoualker-sudo" /></a>
  <a href="https://github.com/jiesou"><img src="https://avatars.githubusercontent.com/u/84175239?s=120" width="44" height="44" alt="@jiesou" title="@jiesou" /></a>
  <a href="https://github.com/suiren0219"><img src="https://avatars.githubusercontent.com/u/244131495?s=120" width="44" height="44" alt="@suiren0219" title="@suiren0219" /></a>
  <a href="https://github.com/Anyeling0620"><img src="https://avatars.githubusercontent.com/u/154720088?s=120" width="44" height="44" alt="@Anyeling0620" title="@Anyeling0620" /></a>
  <a href="https://github.com/anupamme"><img src="https://avatars.githubusercontent.com/u/667857?s=120" width="44" height="44" alt="@anupamme" title="@anupamme" /></a>
  <a href="https://github.com/HHL-IO"><img src="https://avatars.githubusercontent.com/u/142775966?s=120" width="44" height="44" alt="@HHL-IO" title="@HHL-IO" /></a>
  <a href="https://github.com/Lemon-lyk"><img src="https://avatars.githubusercontent.com/u/128297431?s=120" width="44" height="44" alt="@Lemon-lyk" title="@Lemon-lyk" /></a>
</p>

<details>
<summary>社区贡献与相关 PR</summary>

<br>

- [@jiesou](https://github.com/jiesou) —— Web 练习页单题 AI 解析/追问与 WebDAV 同步相关贡献
- [@anupamme](https://github.com/anupamme) —— 指出 AI API Key 明文存储问题并提供最小修复思路
- [@lyoualker-sudo](https://github.com/lyoualker-sudo) —— 为原生 Android 版实现离线 KaTeX 公式排版，并补充渲染回退、无障碍与测试题库（[PR #147](https://github.com/reiqr/shiroha-quiz/pull/147)）
- [@suiren0219](https://github.com/suiren0219) —— 实现 Web 和原生 Android 获取与选择 AI 模型列表、Web 多题库 JSON 识别与拆分导入（[PR #163](https://github.com/reiqr/shiroha-quiz/pull/163)）
- [@Anyeling0620](https://github.com/Anyeling0620) —— 补充 Web AI 辅助整理超限提示与边界测试，实现大文本自动分段和结果合并（[PR #162](https://github.com/reiqr/shiroha-quiz/pull/162)、[PR #165](https://github.com/reiqr/shiroha-quiz/pull/165)）
- [@Lemon-lyk](https://github.com/Lemon-lyk)
  - 建议为 Android 练习增加可选的底部固定操作栏和切题过渡（[#184](https://github.com/reiqr/shiroha-quiz/issues/184)）。
- [@HHL-IO](https://github.com/HHL-IO)
  - 报告 Android 导入同名图片时跨题覆盖的问题，提供红蓝 PNG 复现样例（[#183](https://github.com/reiqr/shiroha-quiz/issues/183)）。
  - 提出用修订版更新已有题库的需求（[#174](https://github.com/reiqr/shiroha-quiz/issues/174)），并为 [Android（PR #175）](https://github.com/reiqr/shiroha-quiz/pull/175) 和 [桌面 Web（PR #179）](https://github.com/reiqr/shiroha-quiz/pull/179) 贡献新旧题目匹配、存疑题逐道确认、学习进度保留、撤销与回归测试。
  - 修复 Android 练习和考试滑动切题时的回弹和页面未回顶问题（[PR #173](https://github.com/reiqr/shiroha-quiz/pull/173)），反馈「继续本轮」误计离开时长的问题（[#172](https://github.com/reiqr/shiroha-quiz/issues/172)）。
  - 贡献 [Web #181](https://github.com/reiqr/shiroha-quiz/pull/181) 和 [Android #182](https://github.com/reiqr/shiroha-quiz/pull/182) 的代码识别、语法高亮与测试，分享平板试用经验（[讨论 #180](https://github.com/reiqr/shiroha-quiz/issues/180)）。

**近期建议与问题反馈**

- [@jiuz-z](https://github.com/jiuz-z) 提出通过 WebDAV 在多端同步题库并提示冲突（[#158](https://github.com/reiqr/shiroha-quiz/issues/158)）。
- [@hateberd](https://github.com/hateberd) 建议删除题库后保留历史作答记录（[#176](https://github.com/reiqr/shiroha-quiz/issues/176)）。
- [@jiuyuanzzz](https://github.com/jiuyuanzzz) 反馈导入时题干括号内的数字丢失（[#177](https://github.com/reiqr/shiroha-quiz/issues/177)）。
- [@zc9277002-alt](https://github.com/zc9277002-alt) 建议批量练习各组沿用「只看错题」的选择（[#178](https://github.com/reiqr/shiroha-quiz/issues/178)）。

</details>

---

## 许可证

本项目采用 `GPL-3.0` 开源。

<details>
<summary>点击展开第三方组件与许可声明</summary>

<br>

本项目包含以下第三方开源组件；完整清单、版权信息与许可原文见 [THIRD_PARTY_NOTICES.md](./THIRD_PARTY_NOTICES.md)。

| 平台 | 组件 | 许可 |
|------|------|------|
| Android | AndroidX / Jetpack Compose / Material Components / OkHttp / WorkManager / Kotlin | Apache-2.0 |
| Android | KaTeX；RaTeX（开发对照） | MIT |
| Web | MathJax / PDF.js / Tesseract.js | Apache-2.0 |
| 测试 | JUnit / Robolectric / kxml2 | EPL-1.0 / MIT / BSD-style |

</details>

## Star History

<a href="https://star-history.com/#reiqr/shiroha-quiz&Date">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=reiqr/shiroha-quiz&type=Date&theme=dark" />
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/svg?repos=reiqr/shiroha-quiz&type=Date" />
    <img alt="Star History Chart" src="https://api.star-history.com/svg?repos=reiqr/shiroha-quiz&type=Date" />
  </picture>
</a>
