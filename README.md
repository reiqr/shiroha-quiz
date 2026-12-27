<div align="center">

<img src="assets/promo4.jpg" width="800" alt="Shiroha Quiz">
</div>

<br>

# Shiroha Quiz

Shiroha Quiz 是一款开源刷题工具。把手里的 Word、Excel、TXT 或 JSON 导入成个人题库，按章节练习、背题、模拟考试，再从错题和学习记录里找出需要复习的内容。

- **Android 手机和平板**适合日常刷题。可以搜一组相关题目直接练习，在平板上对照题干与解析，也可以离线查看公式。
- **桌面 Web** 适合整理题库。在电脑上核对识别结果、批量修改题目、划分章节，也能直接练习和考试。

<img src="assets/shiroha_quiz_ui_assets_v2_cutout/illus_me_settings.webp" width="150" align="right" alt="看板娘" />

[快速开始](#快速开始) · [使用说明](#使用说明) · [全部手册](docs/README.md#docs-user) · [更新记录](CHANGELOG.md)

<br clear="right">

<a name="下载与更新"></a>

## 快速开始

| 设备 | 使用方式 | 入口 |
| --- | --- | --- |
| Android 手机或平板 | 安装 APK，支持 Android 8.0 及以上 | [下载原生 APK](https://github.com/reiqr/shiroha-quiz/releases/latest) |
| Windows 电脑 | 下载 Web ZIP，解压后双击 `打开Shiroha Quiz.cmd` | [下载 Windows Web ZIP](https://github.com/reiqr/shiroha-quiz/releases/latest) |
| 先体验一下 | 在线版，免安装 | [打开在线版](https://reiqr.github.io/shiroha-quiz) |

1. **导入题库**　上传文件或粘贴文本。题目和答案分开时选双文件导入。预览时核对题量、选项和答案，再保存。
2. **开始练习**　在首页点「练习范围」选择题库，再进入练习或模拟考试。只想练一套题，可在题库详情点「单独练习」。
3. **复习与续练**　在错题本复习做错的题，或用背题模式直接看答案和解析。中途离开时选「保存退出」，下次点「继续本轮」。

[Excel 通用模板](docs/标准题库格式示例/Shiroha_Quiz_Excel题库导入通用模板.xlsx) · [图片题模板](apps/web/data/excel-pictures.xlsx) · [JSON 示例](docs/标准题库格式示例/标准题库格式示例.md#std-16) · [更多格式与示例](docs/标准题库格式示例/标准题库格式示例.md)

> **更新、卸载或换设备前，请导出完整备份。** 题库和学习记录保存在本机。在线版和 Windows 本地版使用各自的浏览器存储。

## 使用说明

[完整使用指南](docs/题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md) · [按文件类型选择导入方式](docs/README.md#docs-user) · [WebDAV 云备份手册](docs/WebDAV云备份使用指南/Shiroha%20Quiz%20WebDAV%20云备份使用指南.md)

<details>
<summary>首次安装与导入 · Android 和 Windows 操作步骤</summary>

Android 和 Web 使用独立版本号，安装包见[全部发布记录](https://github.com/reiqr/shiroha-quiz/releases)。在线版从主分支部署。项目仍在测试中，建议用于日常练习和模拟考试。

### Web 版

1. 从 [Web 下载页](https://github.com/reiqr/shiroha-quiz/releases/latest) 下载 Web ZIP 并解压。
2. 双击 `打开Shiroha Quiz.cmd`，脚本会启动本地服务并打开浏览器，无需预装 Python。
3. 在 **导入题库** 中粘贴文本或上传文件。
4. 在 **识别预览** 中核对题型、答案和解析后导入。
5. 在首页点**练习范围**，确认题库后进入**刷题练习**或**考试模式**。
6. 在**题库管理**左侧选库，右侧可搜索题目、筛选题型或编辑题库。批量导出和删除请使用**批量管理**。

> 不建议直接双击 `index.html`。PDF/OCR 依赖 Web Worker 和 ES module，`file://` 下部分能力会失效，而且数据来源与启动器模式不同。

### Android 原生版

1. 从 [Android 下载页](https://github.com/reiqr/shiroha-quiz/releases/latest) 下载并安装 `*-native-release.apk`。
2. 在 **导入** 页面选择文件或粘贴文本。
3. 在 **核对页** 检查识别结果，必要时手动修正或使用 AI 辅助。选「新建题库」后，可在「一级分组」选择已有分组。
4. 点首页的**练习范围**选库，再进入**练习**或**模拟考试**。单独练习有章节的题库时，可在「章节范围」勾选多个章节，也可选「全部章节」练整库。背题模式在答题方式中开启。
5. 错题、收藏、学习记录和智能复习会保存在本机。

Web ZIP 不捆绑完整 PDF.js、MathJax 和 Tesseract 离线扩展，可按 [离线资源下载速查](./apps/web/离线资源下载速查.txt) 补齐；联网时可使用 CDN 兜底。

</details>

<details>
<summary>导入格式与策略 · 双文件、图片、PDF、多题库 JSON 和共用题组</summary>

<a name="导入格式与策略"></a>

已有结构清晰的 DOCX、XLSX、CSV 或 TXT 可以直接导入。旧版 DOC、XLS 和启用宏的 XLSM 建议先另存为 DOCX 或 XLSX。识别后先检查预览，遇到漏题、串题或答案错位，可查[解析问题排查手册](docs/题目导入解析方法说明/Shiroha%20Quiz%20题目导入解析方法说明.md)。

| 手里的材料 | 整理和核对要点 | 示例与说明 |
| --- | --- | --- |
| Word、TXT 或粘贴的文字 | 每题保留题号，选项、答案和解析分行。题目与答案分成两个文件时，保留对应题号，选择双文件导入。 | [标准写法](docs/标准题库格式示例/标准题库格式示例.md#std-04) · [双文件对号](docs/标准题库格式示例/标准题库格式示例.md#std-12) |
| Excel 或 CSV | 每行一题，章节和分类分列。 | [通用模板](docs/标准题库格式示例/Shiroha_Quiz_Excel题库导入通用模板.xlsx) |
| 含图表格或图片文件夹 | 可用内嵌图片的 XLSX，或将一份 XLSX 和图片打成 ZIP。导入预览中逐项核对题干图、选项图和解析图，避免作答前看到解析。 | [图片题模板](apps/web/data/excel-pictures.xlsx) · [文件名与图片归属](docs/标准题库格式示例/标准题库格式示例.md#excel-图片与-zip-图片包) |
| PDF 或扫描卷 | Web 先尝试提取文字，扫描件再用 OCR。Android 使用在线文档识别时会上传原文件。 | [扫描件识别](docs/题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#扫描版-pdf使用在线文档识别) |
| 一份 JSON 里有多个题库 | 在预览中勾选需要的题库，再选择分别新建或合并。勾选范围也决定哪些题库参与 AI 处理。 | [多题库 JSON 示例](docs/标准题库格式示例/标准题库格式示例.md#std-16) |
| 多题共用材料或选项 | 共用材料时，在材料前单独写一行「根据以下材料回答 1～3 题」。共用选项时，Android 可将选项集中写在第一道小题前。 | [共用材料](docs/题库导入格式支持说明/Shiroha_Quiz_题库导入格式支持说明.md#format-14) · [共用选项](docs/标准题库格式示例/标准题库格式示例.md#std-18) |

**医学题库**可按题目结构整理。A1/A2 按独立单选题导入。A3/A4 共用病例，识别后材料会补入各小题，递进病例建议顺序练习。B/B1 共用备选答案，Android 支持整组抽取、组内乱序和逐小题判分。Web 按单选题逐题练习，导入和导出题库时保留配伍分组与公共解析。

[查看全部导入格式](docs/题库导入格式支持说明/Shiroha_Quiz_题库导入格式支持说明.md) · [下载 Word 和 PDF 手册](docs/README.md#docs-user)

</details>

<details>
<summary>练习与复习 · 章节、搜索练习、错题乱序、平板双栏和简答题评分</summary>

单个题库可以勾选多个章节，整库、单章和不同章节组合分别记录顺序练习进度。

| 想做什么 | 操作方法 |
| --- | --- |
| 跨题库练同一个知识点（Android） | 在「题库管理 → 题目搜索」选择范围、输入关键词，直接点「练习」或「背题」。只练部分结果时先点「选择」。错题、笔记和收藏仍归原题库。[搜索练习说明](docs/题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#android-搜索练习与背题) |
| 只背答案为“错”的判断题（Android） | 在背题模式打开「选择题型」，勾选判断题，再选「错误」。这里按标准答案筛选。要复习自己做错的题，请打开错题本。 |
| 打乱错题顺序 | Android 在错题本选好章节后，排序选「随机」，再点一次可重新洗牌。Web 在错题本开始复习时随机抽取当前范围内的未掌握题。 |
| 调整切题速度（Android） | 在「我的 → 刷题偏好」调整即时练习答对后的切题延迟，也可开启音效和振动。等待时轻点页面可取消本题自动切换。 |
| 在平板上对照题目和解析（Android） | 宽屏练习和背题时，左侧看材料与选项，右侧看解析和进度，两边可分别滚动。空间不足时恢复单栏。侧栏位置在「我的 → 外观偏好 → 平板导航」调整。[平板与分屏说明](docs/题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#android-平板与分屏) |
| 处理考试中的待评简答题 | 在考试结果或记录详情中自评，或按评分点核对 AI 建议分和扣分原因。待评题在确认前不计作错题。[简答题与考试成绩](docs/题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#简答题与考试成绩) |

练习中使用**快速编辑**时，只改解析会保留作答、草稿和判题结果。修改题干、选项或正确答案后，需要重新作答。保存退出后如果改了这些内容，续练时可能需要重新选题。

**用时统计**按已作答题目的有效计时累计。没有逐题计时的旧记录沿用原用时。考试按交卷用时统计，Android 切换到其他页面时倒计时仍会继续。

</details>

<details>
<summary>AI 辅助 · 整理长文档、补解析、阅卷和接入本地模型</summary>

### 用 AI 整理题库

**在应用内整理**时，先用普通识别检查题量和答案。原文排版混乱、需要 AI 重构时，确认发送范围和预计分段数后再开始。长材料要核对首尾小题和独立答案区，避免遗漏或错配。[AI 辅助导入与分段说明](docs/题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#七ai-辅助导入怎么用)

**在外部用 AI 整理**时，任选一份指南与原题一起发给 AI。答案另有文件时一并上传。两版内容相同，默认生成 Android 和 Web 都能导入的普通题库 JSON。

**AI 题库整理指南**　[Markdown 版](docs/标准题库格式示例/AI题库整理指南.md) · [Word 版](docs/标准题库格式示例/AI题库整理指南.docx)

> 请按附件《AI 题库整理指南》整理原题，保留题目顺序和已有答案，不要解题。先处理前 10 道小题，遇到共用材料或选项时保留完整题组。

把结果保存为 UTF-8 编码的 `.json`，在「导入题库」预览，核对题量、原题号、选项、各空答案和缺答案的题目。确认无误后再处理其余部分。若只在 Android 使用且希望保留共用选项，补充一句「Android 保留配伍分组」。更多写法见[标准题库格式示例](docs/标准题库格式示例/标准题库格式示例.md#std-16)。

### AI 功能

考试支持简答题自评、AI 建议和 AI 自动评分。默认自评。AI 模式会将题干、参考答案、评分点及本题作答发送至已配置的模型，可能产生费用。待评题在考试结果或记录详情中继续处理，未确认前不计作错题。

**双端都有**

- AI 导入核对、补解析和结构化结果优先。
- 练习页支持单题 AI 解析与连续追问。
- 确认后的 AI 解析可以保存回题库。
- 支持 DeepSeek、OpenAI 兼容接口和自定义接口。
- 可连接 **Ollama / LM Studio** 等本机或内网 OpenAI 兼容服务。

> AI 只作辅助。使用外部 AI 服务时，题目文本会发送给你配置的服务商；API Key 不写入题库备份。

**Android 原生版额外支持**

- **存量题库批量补解析**：在题库详情选择题目，生成后核对本机草稿，再应用选中的解析。可以撤销上次应用。
- **无答案题 AI 临时参考答案**：默认关闭，只用于本次判题，不写回题库，也不进入错题本。
- API Key 使用 Android Keystore 加密保存。服务商要求额外请求头时，在「我的 → AI 设置」展开「高级配置」，填写后先测试连接。更换接口地址后需重新配置密钥和请求头。[请求头变量与示例](docs/native/原生版更新说明-快速编辑与AI请求头及B型题.md#自定义-ai-请求头)

**Web 版额外支持**

- 单题追问可产出可独立保存的完整解析草稿。

### 本地 / 内网 AI 接入

- 原生版支持回环和内网 HTTP 模型，HTTP 模型未启用鉴权时可留空 API Key；公网接口仍使用 HTTPS 并填写 Key。Web 可选择 Ollama、LM Studio 或“内网本地模型”（用于内网域名）。
- 例如填写 `http://192.168.1.10:11434/v1`（Web 也可填写完整 `/v1/chat/completions` 地址）。手机上的 `127.0.0.1` 指向手机本身；连接电脑模型请填写电脑内网 IP，允许服务监听内网，并检查防火墙。
- HTTP 明文传输题目和密钥，仅用于可信网络。原生端会校验实际解析出的地址并拒绝公网 HTTP、代理绕过和自动跳转；MinerU / WebDAV 仍要求 HTTPS。
- Web 仍受浏览器本地网络权限、CORS 和混合内容规则限制。允许当前网页 Origin 的跨域请求及浏览器本地网络访问；浏览器不支持 HTTPS 网页访问 HTTP 内网时，请用项目的本地启动脚本或为模型配置可信 HTTPS。内网域名选项是访问意图声明，浏览器不支持地址空间约束时不能替代 DNS 安全校验。

</details>

<details>
<summary>备份与换设备 · 分享题库、恢复学习记录和配置 WebDAV</summary>

<a name="数据备份建议"></a>

| 目的 | 选哪种方式 |
| --- | --- |
| 分享题库 | 导出题库文件。含图片时优先用 ZIP，接收方通过普通导入添加题目。单独分享题库不包含个人笔记。 |
| 连同错题、收藏、笔记和学习记录一起迁移 | 在原设备导出**完整备份**。Web 在「设置/导出 → 导入备份 JSON/ZIP」恢复，Android 从「我的 → 数据管理 → 导入题库」选择备份文件。[合并与覆盖的区别](docs/题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#合并导入与覆盖恢复) |
| 定期保留可恢复的副本 | 在两端配置 WebDAV，Android 还可设置自动备份。两端默认远端目录不同，备份不会自动合并另一台设备的进度。[WebDAV 配置与恢复](docs/WebDAV云备份使用指南/Shiroha%20Quiz%20WebDAV%20云备份使用指南.md) |

**覆盖恢复会替换目标设备上的本地数据。** 操作前先备份目标设备，恢复后抽查图片、错题和最近的学习记录。Web 在线版和本地启动器使用不同的浏览器存储，切换访问方式也需要迁移数据。

Android 可设置每天或每周自动备份，并指定网络、充电和旧备份保留条件。Windows 下载版通过本机启动器转发 WebDAV 请求，在线版由浏览器直连。

</details>

<details>
<summary>Android 与桌面 Web 功能对照</summary>

<a name="原生版与-web-版区别"></a>

| 维度 | Android 原生版 | Web 版 |
| --- | --- | --- |
| 使用方式 | 安装 APK，Android 8.0+ | 在线使用，或解压后双击启动器 |
| 数据存储 | 应用本地数据 | 当前浏览器与访问地址对应的本地数据 |
| 离线能力 | 导入、刷题和本地备份可离线；在线 AI、MinerU 和 WebDAV 需要连接服务 | 基础功能可离线；PDF、公式和 OCR 扩展库可按需下载 |
| 文档识别 | MinerU 在线 OCR、DOCX 图片提取 | PDF.js 文字层解析、OCR 测试区 |
| 特色 | 多章节练习、按章复习、背题、斩题和智能复习 | 桌面题库清洗、OCR、AI 导入与单题解析 |
| 适合 | 手机和平板日常刷题 | 电脑整理题库与快速使用 |

### 刷题与考试

**双端都有**

- 支持随机练习、顺序练习、考试、错题复习、收藏和学习记录。
- 支持单选、多选、判断、填空（含多空）、简答和逐空作答的完形填空。
- 错题、收藏、学习记录和学习分析可按练习范围、全部题库或指定题库筛选。筛选只影响本页，保留原来的出题范围。
- 按练习范围查看已练与未做题数。可只练未做题、只练已做题，或在全部题目中优先练未做题。
- 学习分析可查看学习时长、练习与考试次数、逐题耗时和薄弱题目。没有逐题计时的旧记录不参与单题用时排名。
- **掌握门槛**可设为连续答对 1～8 次，默认 2 次。取消掌握后重新累计连对次数。
- 学习记录支持多选和全选删除。删除后保留已练标记，次数和时长按剩余记录统计。
- 练习中可向 AI 提问，复制回答或摘录到笔记，也可在 AI 设置中调整问答偏好。Web 的「问 AI」发送题干、选项、问答偏好和本次对话，在记录详情中还会发送参考答案和解析。
- 支持记忆顺序练习进度，以及独立设置练习和考试的选项打乱。
- 支持题目快速编辑、考试倒计时、答题卡和结果统计；学习记录可逐题复盘。

- **章节管理**支持手动勾选和按原题号范围选题。错题本也能按章节筛选。
- **学习笔记**可记录理解、错因与 AI 摘录。错题本和收藏夹支持「仅看有笔记」。个人笔记随完整备份保存，单独分享题库不包含笔记。
- **斩题**可将已掌握的题目移出常规出题范围，之后可在斩题本恢复。

**Android 原生版额外支持**

- **批量练习**支持整组提交。
- **智能复习**可调整复习策略。
- **紧凑模式**可压缩题目和选项的间距。
- **练习设置折叠**：即时练习在可用高度不足时收起答题开关，通过「刷题设置」入口调整；高度充足时完整展示。
- **题量范围**：题量可输入单个数字或 `51-100` 这样的题号范围，顺序练习按范围连续出题，随机练习在范围内随机排序。
- **考试细化设置**：可按题型设置题量、分值和时长，并支持滑动切题。

**Web 版额外 / 实现不同**

- 可在设置中开启单选、判断选择后立即判题，以及答对后自动下一题；也可分别记住练习和考试设置。
- 考试结果可按题型汇总得分。
- 题库管理支持「搜题与笔记」、分页预览、分章和重复题核对。题库合并按章节名匹配，保留原题号。
- 「设置/导出」可调答题字号。保存退出的进度保存在当前浏览器，换设备时请另行备份题库和笔记。
- 「记录」中的「导出所选范围」只导出所选题库的作答明细。删除仍以完整场次为单位。

### 题库导入与文档处理

**双端都有**

- 支持 `docx`、`xlsx` / `csv`、`txt`、`json` 和粘贴文本导入。
- 支持“题目文件 + 答案文件”双文件导入。
- 自动识别题号、题干、选项、答案、解析、题型和分区。
- 支持导入预览、异常提示、手动修正和全文查找 / 替换。
- 普通多题库 JSON 可按来源勾选、分别新建或合并。要迁移错题、收藏和记录，请用完整备份恢复。
- 导入 Excel / CSV 时识别「章节」列。Web 分开读取「章节」和「分类」，保留原题号。
- 支持提取 DOCX 内嵌图片，以及按标准 XLSX 表格的题目行尝试关联图片；归属不明的图片需人工核对。
- 对材料题、共用题干和集中答案区提供兼容解析；复杂排版请先预览和核对。

**Android 原生版额外支持**

- **一级分组选择**：新建题库时可以选已有分组、选择未分组或新建分组。追加题目时沿用目标题库的分组。
- **MinerU 在线 OCR**：支持扫描 PDF 识别和精准模式图片绑定。题目与答案分成两份 PDF 时，可分别识别，再送入双文件导入。

**Web 版额外支持**

- **PDF.js** 直接解析文字层 PDF。
- **OCR 测试区**：扫描 PDF 可转为文本或 DOCX 后再人工核对导入。
- 更适合在电脑上先做全文清洗，再进入识别预览。

### 界面与平台能力

**Android 原生版**

- Kotlin + Jetpack Compose + Material3 原生界面。
- 支持浅色 / 暗夜模式、Shiroha 模式（默认开启）、平板侧边导航和系统返回键。
- 公开 APK 使用 KaTeX 离线排版 LaTeX，渲染失败时保留原文，长公式支持横向滚动。
- 主要面向手机和平板日常刷题。

**Web 版**

- HTML + CSS + JavaScript，浏览器直接运行。
- 支持本地启动器和在线版，主要面向电脑端题库整理与快速使用。

</details>

## 开发与反馈

欢迎通过 [Issue](https://github.com/reiqr/shiroha-quiz/issues/new/choose) 提交 Bug、题库兼容问题、导入失败样例、功能建议或文档修正。

提交时请注明平台（原生版 / Web 版），方便定位问题。

- [CONTRIBUTING.md](./CONTRIBUTING.md)
- [CHANGELOG.md](./CHANGELOG.md)

<details>
<summary>仓库结构、本地运行与测试</summary>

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

感谢每一位提交代码、提供题库样例、测试和反馈问题的朋友。

<p>
  <a href="https://github.com/reiqr"><img src="https://avatars.githubusercontent.com/u/93467189?s=120" width="44" height="44" alt="@reiqr" title="@reiqr" /></a>
  <a href="https://github.com/lyoualker-sudo"><img src="https://avatars.githubusercontent.com/u/326272956?s=120" width="44" height="44" alt="@lyoualker-sudo" title="@lyoualker-sudo" /></a>
  <a href="https://github.com/jiesou"><img src="https://avatars.githubusercontent.com/u/84175239?s=120" width="44" height="44" alt="@jiesou" title="@jiesou" /></a>
  <a href="https://github.com/suiren0219"><img src="https://avatars.githubusercontent.com/u/244131495?s=120" width="44" height="44" alt="@suiren0219" title="@suiren0219" /></a>
  <a href="https://github.com/Anyeling0620"><img src="https://avatars.githubusercontent.com/u/154720088?s=120" width="44" height="44" alt="@Anyeling0620" title="@Anyeling0620" /></a>
  <a href="https://github.com/anupamme"><img src="https://avatars.githubusercontent.com/u/667857?s=120" width="44" height="44" alt="@anupamme" title="@anupamme" /></a>
</p>

[查看全部代码贡献者](https://github.com/reiqr/shiroha-quiz/graphs/contributors)

<details>
<summary>社区贡献与相关 PR</summary>

- [@jiesou](https://github.com/jiesou) —— Web 练习页单题 AI 解析/追问与 WebDAV 同步相关贡献
- [@anupamme](https://github.com/anupamme) —— 指出 AI API Key 明文存储问题并提供最小修复思路
- [@lyoualker-sudo](https://github.com/lyoualker-sudo) —— 为原生 Android 版实现离线 KaTeX 公式排版，并补充渲染回退、无障碍与测试题库（[PR #147](https://github.com/reiqr/shiroha-quiz/pull/147)）
- [@suiren0219](https://github.com/suiren0219) —— 实现 Web 和原生 Android 获取与选择 AI 模型列表、Web 多题库 JSON 识别与拆分导入（[PR #163](https://github.com/reiqr/shiroha-quiz/pull/163)）
- [@Anyeling0620](https://github.com/Anyeling0620) —— 补充 Web AI 辅助整理超限提示与边界测试，实现大文本自动分段和结果合并（[PR #162](https://github.com/reiqr/shiroha-quiz/pull/162)、[PR #165](https://github.com/reiqr/shiroha-quiz/pull/165)）

</details>

---

## 许可证

本项目采用 `GPL-3.0` 开源。

### 第三方组件

<details>
<summary>点击展开第三方组件与许可声明</summary>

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
