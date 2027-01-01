# Shiroha Quiz 使用手册

从建立个人题库到日常练习、考试和复习，Android 和桌面 Web 都可以完成。第一次使用，先从[项目首页](../README.md#快速开始)选择适合自己设备的版本。

<a name="docs-user"></a>

## 从这里开始

| 想做什么 | 操作 | 详细说明 |
| :--- | :--- | :--- |
| 建立题库 | 导入文件或粘贴文本，核对题目和答案后保存 | [选择导入方式](./题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#一导入入口总览) |
| 更新题库 | Android 和桌面 Web 均可选择旧库，核对修订版中需要继承进度的题目 | [更新与撤销](./题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#用修订版更新题库) |
| 整理题目 | 编辑题目、划分章节，确认题目归属 | [题库管理](./题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#题库管理与章节) |
| 开始练习 | 选好范围，按顺序或随机练习，也可以直接背题 | [练习与背题](./题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#练习与背题) |
| 接着练、回看前面的题 | 顺序练习选择全部题量和全部进度，返回原范围后选「继续上次」 | [完整答题卡与重练](./题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#练习与背题) |
| 模拟考试 | 选择题量与时长，交卷后查看成绩和答题详情 | [考试与阅卷](./题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#模拟考试与成绩) |
| 安排复习 | 在「管理背诵」移出或恢复复习，在记录页合并配置相同的练习 | [复习与分析](./题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#复习与学习分析) |
| 更换设备 | 在原设备导出完整备份，在新设备恢复并核对 | [备份与恢复](./题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#五恢复完整备份-json-或-zip) |

## 手册与下载

| 在线阅读 | 适合什么时候看 | 离线文件 |
| :--- | :--- | :--- |
| [使用指南](./题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md) | 了解导入、练习、复习与备份流程 | [Word](./题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.docx) |
| [标准题库格式示例](./标准题库格式示例/标准题库格式示例.md) | 照着样例整理文本、表格、图片题和 JSON | [Word](./标准题库格式示例/标准题库格式示例.docx) · [PDF](./标准题库格式示例/标准题库格式示例.pdf) |
| [题库导入格式支持说明](./题库导入格式支持说明/Shiroha_Quiz_题库导入格式支持说明.md) | 查题号、题型、答案写法和字段规则 | [Word](./题库导入格式支持说明/Shiroha_Quiz_题库导入格式支持说明.docx) |
| [导入问题排查](./题目导入解析方法说明/Shiroha%20Quiz%20题目导入解析方法说明.md) | 定位漏题、串题、图片错位和答案错配 | [Word](./题目导入解析方法说明/Shiroha%20Quiz%20题目导入解析方法说明.docx) |
| [AI 题库整理指南](./标准题库格式示例/AI题库整理指南.md) | 与原题和已有答案一起提供给外部 AI | [Word](./标准题库格式示例/AI题库整理指南.docx) |
| [WebDAV 题库同步和云备份](./WebDAV云备份使用指南/Shiroha%20Quiz%20WebDAV%20云备份使用指南.md) | 预览并同步所选题库、处理冲突、上传和恢复完整备份 | [Word](./WebDAV云备份使用指南/Shiroha%20Quiz%20WebDAV%20云备份使用指南.docx) |

### 题库模板

- **表格题库**　普通题目使用 [Excel 通用模板](./标准题库格式示例/Shiroha_Quiz_Excel题库导入通用模板.xlsx)，含图题目使用 [Excel 图片题模板](../apps/web/data/excel-pictures.xlsx)。
- **文本和 JSON**　可复制[文本样例](./标准题库格式示例/标准题库格式示例.md#std-04)或 [JSON 样例](./标准题库格式示例/标准题库格式示例.md#std-16)试导，再对照原题检查识别结果。

手机和平板可以在「我的 → 标准导入格式」查阅离线手册、导出模板和 AI 指南。桌面 Web 在「导入题库 → 查看导入格式说明」查看示例。

## 专题参考

<details>
<summary><strong>导入与编辑</strong>　分开的题目和答案、图片与共用题组</summary>

<br>

- 试卷和答案分成两个文件时，先[核对题号与分区](./标准题库格式示例/标准题库格式示例.md#std-12)。

- 导入[含图表格或 ZIP 图片包](./标准题库格式示例/标准题库格式示例.md#excel-图片与-zip-图片包)后，可在预览里核对图片归属。

- 多道小题可能共用[一段材料](./题库导入格式支持说明/Shiroha_Quiz_题库导入格式支持说明.md#format-14)，也可能共用[一组选项](./标准题库格式示例/标准题库格式示例.md#std-18)。请按原题结构选择写法。

</details>
<br>

<details>
<summary><strong>平台与设置</strong>　学习偏好、AI 辅助与离线资源</summary>

<br>

- [Android 搜索练习与背题](./题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#android-搜索练习与背题)和[平板分栏](./题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#android-平板与分屏)
- [桌面 Web 分章与复习](./题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#web-桌面版分章与复习)
- [应用内 AI 辅助导入](./题库导入策略与使用指南/Shiroha%20Quiz%20题库导入策略与使用指南.md#七ai-辅助导入怎么用)与[自定义请求头](./native/原生版更新说明-快速编辑与AI请求头及B型题.md#自定义-ai-请求头)
- [Web 离线资源下载说明](../apps/web/离线资源下载速查.txt)

</details>

## 开发与维护

<a name="docs-engineering"></a>

<details>
<summary><strong>工程与发布</strong>　架构、测试与发布流程</summary>

<br>

- [项目架构](./universal/架构说明.md)
- [开发与测试入口](../README.md#开发与反馈)
- [Git 与发布操作](./universal/Git-Release-操作速查.md)
- [版本更新记录](../CHANGELOG.md)

</details>
<br>

<a name="docs-native"></a>

<details>
<summary><strong>Android 原生开发</strong>　开发进度、设计规范与回归测试</summary>

<br>

- [原生开发进度](./native/原生开发进度.md)
- [LaTeX 引擎选型与对照测试](../test/android-katex/README.md)
- [MinerU 与 WebDAV 功能实施记录](./native/MinerU与WebDAV功能实施记录.md)
- [解析器回归测试说明](./native/解析器回归测试说明.md)
- [测试入口与历史整理记录](./native/测试体系整理说明.md)
- [解析器回归测试剩余关注项](./native/解析器回归测试未覆盖功能点.md)

### 设计规范

- [原生 Compose 视觉规范](./native/Shiroha_Quiz_原生Android_Compose视觉规范_v30.md) · 页面布局、组件用法和原生界面验收。
- [安卓设计 Token 规范](./native/安卓设计Token规范.md) · Compose 主题、字体、尺寸和动效的实现入口。
- [安卓组件与状态说明](./native/安卓组件与状态说明.md) · 练习、导入、考试及导航的交互状态。

</details>
<br>

<a name="docs-plan"></a>
<a name="docs-archive"></a>

<details>
<summary><strong>计划与归档</strong>　方案、验收记录与历史资料</summary>

<br>

这里保存开发过程中的方案和验收记录。已发布功能请查阅上方的使用手册和版本记录。

- [WebDAV 多端同步开发计划](./universal/WebDAV多端同步开发计划.md)
- [WebDAV 早期设计](./WebDAV同步实现方案/Shiroha%20Quiz%20WebDAV%20同步实现方案.md)
- [Android 练习体验与启动优化](./native/练习体验与启动优化计划.md)
- [图片选项的编辑、作答与验收](./universal/图片选项更新与验收.md)
- [双端更新与验收记录](./universal/v2.8.20-beta.md)
- [后续功能开发计划 33-34](./archive/native/Shiroha_Quiz_后续功能开发计划33-34.md)
- [历史原生计划](./archive/native/)
- [历史 Web 计划](./archive/web/)
- [历史通用架构建议](./archive/universal/)
- [阶段 32-33 计划归档](./archive/native/Shiroha_Quiz_后续功能开发计划32-33.md)

</details>
