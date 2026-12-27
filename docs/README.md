# Shiroha Quiz 文档索引

第一次导入题库，先按手里的文件选入口。下方提供可复制的示例、Excel 模板和完整操作指南。

v2.8.26-beta 更新了配伍题示例。Android v0.9.32-native 可在导入预览中核对被拆分的 B/B1 题组。Web v0.8.23-alpha 按单选逐题练习，导出时保留分组。

**用外部 AI 整理题库**　将 [Markdown 指南](./标准题库格式示例/AI题库整理指南.md) 或 [Word 指南](./标准题库格式示例/AI题库整理指南.docx) 与原题和已有答案一起发送，先试导几道题。安装包见 [GitHub Releases](https://github.com/reiqr/shiroha-quiz/releases/latest)，更新内容见[版本记录](../CHANGELOG.md)。

## 目录

- [用户文档](README.md#docs-user)
- [原生 Android](README.md#docs-native)
- [工程与发布](README.md#docs-engineering)
- [计划归档参考](README.md#docs-plan)
- [归档文档](README.md#docs-archive)

<a name="docs-user"></a>

## 用户文档

### 按文件选入口

| 手里的材料 | 怎么导入 | 示例和说明 |
| --- | --- | --- |
| Word、TXT 或粘贴的文字 | 用「导入题库」。题目和答案分开时选双文件 | [标准写法](./标准题库格式示例/标准题库格式示例.md#std-04) · [双文件对号](./标准题库格式示例/标准题库格式示例.md#std-12) |
| 普通 Excel 或 CSV | 每行一题，章节和分类分列 | [下载 Excel 通用模板](./标准题库格式示例/Shiroha_Quiz_Excel题库导入通用模板.xlsx) |
| 含图 XLSX 或一份 XLSX 加图片的 ZIP | 用普通导入，检查题干、选项和解析的图片归属 | [下载 Excel 图片题模板](../apps/web/data/excel-pictures.xlsx) · [图片与 ZIP 规则](./标准题库格式示例/标准题库格式示例.md#excel-图片与-zip-图片包) |
| AI 整理的 JSON 或多个题库 | 用普通导入，勾选所需题库，分别新建或合并 | [可直接试导的 JSON](./标准题库格式示例/标准题库格式示例.md#std-16) |
| 多题共用材料或选项 | 共用材料按小题补入题干。共用选项可在 Android 按组练习。 | [材料题](./题库导入格式支持说明/Shiroha_Quiz_题库导入格式支持说明.md#format-14) · [配伍题](./标准题库格式示例/标准题库格式示例.md#std-18) |
| PDF 或扫描卷 | Web 先试提取文字，扫描件可用 OCR。Android 在线文档识别需上传原件 | [识别与核对](./题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md) |
| 含错题、收藏和记录的完整备份 | Web 用「设置/导出 → 导入备份 JSON/ZIP」，Android 用「我的 → 数据管理 → 导入题库」 | [WebDAV 云备份与恢复](./WebDAV云备份使用指南/Shiroha%20Quiz%20WebDAV%20云备份使用指南.md) |

### 完整手册

| 想解决的问题 | 在线阅读 | 离线查看 |
| --- | --- | --- |
| 选入口、核对预览、AI 分段、练习与备份 | [题库导入策略与使用指南](./题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md) | [Word](./题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.docx) |
| 照着样例整理题目 | [标准题库格式示例](./标准题库格式示例/标准题库格式示例.md) | [Word](./标准题库格式示例/标准题库格式示例.docx) · [PDF](./标准题库格式示例/标准题库格式示例.pdf) |
| 查题型、表头、答案和 JSON 字段 | [题库导入格式支持说明](./题库导入格式支持说明/Shiroha_Quiz_题库导入格式支持说明.md) | [Word](./题库导入格式支持说明/Shiroha_Quiz_题库导入格式支持说明.docx) |
| 排查漏题、串题、图片错位或答案错配 | [题目导入解析方法说明](./题目导入解析方法说明/Shiroha%20Quiz%20题目导入解析方法说明.md) | [Word](./题目导入解析方法说明/Shiroha%20Quiz%20题目导入解析方法说明.docx) |
| 上传、下载和恢复完整备份 | [WebDAV 云备份使用指南](./WebDAV云备份使用指南/Shiroha%20Quiz%20WebDAV%20云备份使用指南.md) | [Word](./WebDAV云备份使用指南/Shiroha%20Quiz%20WebDAV%20云备份使用指南.docx) |

Android 在「我的 → 标准导入格式」查阅离线手册或导出 AI 指南。桌面 Web 在「导入题库 → 查看导入格式说明」查看示例和下载指南。

- [快速编辑、AI 请求头和 B 型题](./native/原生版更新说明-快速编辑与AI请求头及B型题.md)
- [图片选项的编辑、作答与回看](./universal/图片选项更新与验收.md)
- [Web 离线扩展资源](../apps/web/离线资源下载速查.txt)：PDF.js、MathJax 和 OCR 的本地资源获取方法。

<a name="docs-native"></a>

## 原生 Android

- [原生开发进度](./native/原生开发进度.md)
- [原生练习体验与启动优化计划](./native/练习体验与启动优化计划.md)
- [LaTeX 引擎选型与对照测试](../test/android-katex/README.md)
- [MinerU 与 WebDAV 功能实施记录](./native/MinerU与WebDAV功能实施记录.md)
- [解析器回归测试说明](./native/解析器回归测试说明.md)
- [测试入口与历史整理记录](./native/测试体系整理说明.md)
- [解析器回归测试剩余关注项](./native/解析器回归测试未覆盖功能点.md)

### 设计规范

本地开发的跨端设计原则见工作区 `AGENTS.md` 的 UI / UX 全局设计规则。

仓库维护现行实现规范及运行时 Token。工作室交付的品牌视觉规范、开屏原型和历史素材保存在工作室设计档案中。

- [原生 Compose 视觉规范](./native/Shiroha_Quiz_原生Android_Compose视觉规范_v30.md) · 页面布局、组件用法和原生界面验收。
- [安卓设计 Token 规范](./native/安卓设计Token规范.md) · Compose 主题、字体、尺寸和动效的实现入口。
- [安卓组件与状态说明](./native/安卓组件与状态说明.md) · 练习、导入、考试及导航的交互状态。

<a name="docs-engineering"></a>

## 工程与发布

- [WebDAV 多端同步开发计划（#158，待开发）](./universal/WebDAV多端同步开发计划.md)
- [v2.8.20-beta 双端更新计划与本地验收记录](./universal/v2.8.20-beta.md)
- [架构说明](./universal/架构说明.md)
- [WebDAV 同步早期设计（历史参考）](./WebDAV同步实现方案/Shiroha%20Quiz%20WebDAV%20同步实现方案.md)
- [Git Release 操作速查](./universal/Git-Release-操作速查.md)

<a name="docs-plan"></a>

## 计划归档参考

这里收录仍有参考价值的阶段计划，但不代表当前必须按这些旧计划执行。

- [后续功能开发计划 33-34](./archive/native/Shiroha_Quiz_后续功能开发计划33-34.md)

<a name="docs-archive"></a>

## 归档文档

- [历史原生计划](./archive/native/)
- [历史 Web 计划](./archive/web/)
- [历史通用架构建议](./archive/universal/)
- [阶段 32-33 计划归档](./archive/native/Shiroha_Quiz_后续功能开发计划32-33.md)
