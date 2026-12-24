# Shiroha Quiz 文档索引

这里整理当前仍建议阅读的文档入口。主要文档按主题放在独立文件夹中；历史计划和旧方案统一放在 `archive/`，避免和当前主线混在一起。

公开主线为 Web 与原生 Android Compose。下载的版本以 [GitHub Releases](https://github.com/reiqr/shiroha-quiz/releases/latest) 中的附件为准；已合入但尚未发包的变更见 [CHANGELOG](../CHANGELOG.md)。Android 公式引擎的发布与开发状态见 [原生开发进度](./native/原生开发进度.md)。

当前源码对应统一版 v2.8.23-beta（Android v0.9.29-native、Web v0.8.20-alpha）。两端支持简答题考试、自评、AI 分项阅卷和失分题重做。AI 整理题库时，建议按[普通题库 JSON 示例](./标准题库格式示例/标准题库格式示例.md#std-16)输出，减少选项拆分和答案匹配错误。

## 目录

- [用户文档](README.md#docs-user)
- [原生 Android](README.md#docs-native)
- [工程与发布](README.md#docs-engineering)
- [计划归档参考](README.md#docs-plan)
- [归档文档](README.md#docs-archive)

<a name="docs-user"></a>

## 用户文档

- [快速编辑、AI 请求头和 B 型题](./native/原生版更新说明-快速编辑与AI请求头及B型题.md)

- [图片选项更新与验收](./universal/图片选项更新与验收.md)涵盖导入、编辑、显示、作答、回看与跨端兼容。

- 标准题库格式示例：推荐题库格式模板，含文本、Excel、普通 JSON 示例。  
  [Markdown](./标准题库格式示例/标准题库格式示例.md) / [Word](./标准题库格式示例/标准题库格式示例.docx) / [PDF](./标准题库格式示例/标准题库格式示例.pdf) / [Excel 通用模板](./标准题库格式示例/Shiroha_Quiz_Excel题库导入通用模板.xlsx)
- 题库导入格式支持说明：支持哪些文件格式、每种格式怎么写。  
  [Markdown](./题库导入格式支持说明/Shiroha_Quiz_题库导入格式支持说明.md) / [Word](./题库导入格式支持说明/Shiroha_Quiz_题库导入格式支持说明.docx)
- 题库导入策略与使用指南：导入入口、AI 辅助、预览检查和备份恢复。第十节介绍练习范围、桌面分章、背题与进度恢复、学习笔记和数据筛选。<br>
  [Markdown](./题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md) / [Word](./题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.docx)
- 题目导入解析方法说明：解释软件如何识别题号、选项、答案、解析、集中答案区和异常提示。<br>
  [Markdown](./题目导入解析方法说明/Shiroha%20Quiz%20题目导入解析方法说明.md) / [Word](./题目导入解析方法说明/Shiroha%20Quiz%20题目导入解析方法说明.docx)
- WebDAV 云备份使用指南：把题库备份到自己的 WebDAV 云盘，含双端配置、云端恢复与自动备份说明。<br>
  [Markdown](./WebDAV云备份使用指南/Shiroha%20Quiz%20WebDAV%20云备份使用指南.md) / [Word](./WebDAV云备份使用指南/Shiroha%20Quiz%20WebDAV%20云备份使用指南.docx)
- [Web 离线扩展资源](../apps/web/离线资源下载速查.txt)：PDF.js、MathJax 和 OCR 的本地资源获取方法。

<a name="docs-native"></a>

## 原生 Android

- [原生开发进度](./native/原生开发进度.md)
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
