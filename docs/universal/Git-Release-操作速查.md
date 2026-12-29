# Git & Release 操作速查

> 默认只创建 Draft。确认正式发布后再公开。不要删除 Git 标签或已发布的 Release。提交时逐一指定文件，禁止 `git add .`、`git add -A` 和 `git add <目录>`。

## 正式编译前检查 PR

每次发版都在版本文档整理好后、正式编译或打包前检查，包括单端和手动发布。复用已有包时，在创建草稿前检查。

1. 在维护机运行 `./release.ps1 -CheckPRs`，或查看 [GitHub 开放 PR](https://github.com/reiqr/shiroha-quiz/pulls)。检查新 PR 和已有 PR 的最新提交。查询失败时改用网页核实。
2. 对照当前代码评审。适合本版的先整合、补测并同步更新文档，再构建受影响的包。已覆盖的核实后按授权处理，暂缓的说明原因。本版无需合并所有 PR。
3. `-Draft` 会在构建前复查。若有已评审、决定暂不合入的 PR，用 `./release.ps1 -Draft -ReviewedPR '编号@完整提交SHA'` 指定检查结果中的编号和提交，多项用逗号分隔。新增 PR 或提交变化会暂停构建，脚本不会自动合并或关闭 PR。

## 本机双端发布入口

按本次实际交付的端判断版本线。Android 和 Web 同批更新时，只建一个统一版草稿，将签名 APK 与 Windows Web ZIP 放在一起。即使某端已经有独立草稿，也先核对统一版的两个附件，再按授权清理旧草稿并保留原标签。仅一端更新时才单独发版。

在维护机的项目根目录用 PowerShell 7.4 或更高版本运行。发布脚本按仓库约定保存在本机，普通克隆可使用下方手动流程。

```powershell
# 预览统一版标题与正文，不构建、不联网
.\release.ps1 -Preview | Format-List

# 仅构建本地 APK 和 Web ZIP
.\release.ps1

# 已获授权推送并准备草稿时，直接执行这条即可
.\release.ps1 -Draft
```

1. 开发时完成相关测试。更新版本时同步 Gradle、README、CHANGELOG、文档索引、原生进度和受影响的指南，完成上述 PR 检查后提交到本地 main。三张版本表用于核对版本，草稿标题与正文读取 CHANGELOG 顶部对应版本的完整说明。
2. 草稿模式检查工作区和远端。Android 标准签名版离线构建与 Web 打包并行，按需推送 main，不等待 Pages 部署。远端领先时先按下节整合，再重新执行。
3. 确认 APK 签名、包名、版本和两端构建结果后才创建并推送公开标签，上传两份附件，核对 GitHub 返回的 SHA-256。遇到已有草稿只补缺失附件，保留手写说明。同名附件内容不同、标签指向其他提交或版本已发布时停止。
4. 核对草稿，获得正式发布确认后再公开。若只需单端本地包，使用 `build-native-release.ps1` 或 `build-release.ps1`。

## 发布说明怎么写

先在 [CHANGELOG](../../CHANGELOG.md) 写一份可以直接发布的说明。参考 [v2.8.25-beta](https://github.com/reiqr/shiroha-quiz/releases/tag/v2.8.25-beta) 的分类与用户场景，避免把三个版本表的摘要重复拼在一起。

- 二级标题写成 `## v版本号 · YYYY-MM-DD · 本次最重要的变化`。日期使用北京时间，草稿跨日发布时，以 GitHub 实际公开日期为准。发布标题保留版本号和主题。
- 开头写明平台和版本。按下表顺序使用三级标题，生成 GitHub 发布说明时自动提升为二级。没有内容的栏目直接省略。每项只归入一个栏目，跨端差异写在条目开头。

| 栏目 | 内容 |
| --- | --- |
| ✨ 新增 | 新功能、新题型或新格式，说明入口和用法 |
| 🐛 修复 | 问题发生的条件、修复结果和关联议题 |
| ⚡ 优化 | 现有功能在速度、布局或操作上的改善 |
| 🔧 调整 | 默认值、入口或行为的变化 |
| 📝 更新说明 | 升级兼容、旧数据处理、已知限制及注意事项 |
| 🧪 测试 | 实际验证过的场景和重要未验证项，区分模拟环境与真机 |
| 📦 下载与使用 | 各端附件文件名、安装方式和相关链接 |

- 重要变化可以用一两句具体场景解释，普通修复尽量一条说清。保留原始贡献者署名和致谢。
- 只写本版确实交付的内容。修复类更新说明触发条件、修复结果和是否需要重新导入。涉及外部服务时说明发送内容和可能的费用。保留原有致谢、已知限制和相关议题。
- 下载区写出实际文件名和安装方式。链接使用完整 URL。跨端统一版要能从对应版本表、Gradle 和两个附件读出一致的版本号。单端小修复可用简短段落，只列实际提供的附件。
- 公开后核对标签、发布时间、附件和更新日志。历史说明勘误只改标题和正文，保留原有版本、署名、附件和发布状态。同一端版本多次随包发布时，端版本表记录首次公开日期。

## 已获授权的提交与推送

```powershell
# 1. 查看改了什么
git status

# 2. 添加文件（只暂存本次相关文件，逐个 add）
git add README.md
git add apps/web/app.js

# 3. 提交
git diff --cached --name-status
git diff --cached --check
git commit -m "feat: 做了什么"
```

授权推送时，先运行 `git status --short` 和 `git fetch origin`，核对远端与当前分支。如果远端领先，先确认工作区能够安全变基，再用 `git pull --rebase` 整合并验证。准备完毕后，推送到本次任务指定的远端分支。

---

## Commit 类型速查

| 类型          | 用途       | 示例                            |
| ----------- | -------- | ----------------------------- |
| `feat:`     | 新功能      | `feat: Android WebView 壳方案落地` |
| `fix:`      | 修复 bug   | `fix: 修复选项错位`                 |
| `style:`    | UI/样式调整  | `style: 调整刷题页面布局`             |
| `docs:`     | 文档修改     | `docs: 更新 README`             |
| `chore:`    | 配置/忽略等杂项 | `chore: 更新 .gitignore`        |
| `refactor:` | 重构       | `refactor: 拆分题库解析模块`          |

---

## 版本号规则

本项目使用三条并行的版本线：

| 版本线 | 格式 | 适用场景 |
| --- | --- | --- |
| 双端统一 | `v2.X.Y-beta` | 双端同时发布（含 APK + Web ZIP） |
| Web 版 | `v0.X.Y-alpha` | 仅 Web 端变更 |
| 原生 Compose 版 | `v0.X.Y-native` | 仅原生端变更 |

变更级别与位数对应：

- **第四位**（`v0.9.9` → `v0.9.9.1`）：小修复、文档微调
- **第三段**（`v0.9.9` → `v0.9.10`）：功能级变更示例
- **第二段**（`v0.9.x` → `v0.10.x`）：架构级变更示例

---

## 创建标签（Tag）

Tag 是 Git 层面的版本标记，独立于 Release。

```powershell
# 创建标签
git tag -a <tag> -m "<tag>"

# 推送标签到远端
git push origin <tag>

# 查看已有标签
git tag -l
```

---

## 创建 Release（基于已有的 Tag）

Release 是 GitHub 层面的发布，可以附带说明和附件。

按本项目约定先创建 Draft。下面的手动流程使用已经核对的正文文件。

```powershell
# 第一步：基于已核对的远端标签创建草稿
gh release create <tag> --verify-tag --draft -t "<tag> · <更新主题>" --notes-file <说明文件> --repo reiqr/shiroha-quiz

# 第二步：上传附件（可多次执行）
gh release upload <tag> "./apps/压缩包.zip" --repo reiqr/shiroha-quiz
gh release upload <tag> "./apps/xxx.apk" --repo reiqr/shiroha-quiz
```

---

## 修改 Release 说明

```powershell
gh release edit <tag> --title "<tag> · <更新主题>" --notes-file <说明文件>
gh release view <tag> --json tagName,name,body,isDraft,isPrerelease,publishedAt,assets
```

---

## 补传附件

> **重要：** Release 发布后不可补传、不可删除。只有 Draft（草稿）可以补传附件。

Draft 状态可反复更新附件：

```powershell
gh release upload <tag> "./apps/xxx.apk" --clobber
```

已发布 Release 需要补充内容时，发布新版本；不要删除旧 Release 或标签。

---

## 查看信息

```powershell
git status                        # 当前改动
git log --oneline -10             # 最近 10 条提交
git tag -l                        # 本地标签列表
gh release list                   # Release 列表
gh release view <tag>      # 查看某个 Release
```

---

## 撤销操作

```powershell
git restore 文件名                  # 撤销还没 add 的改动
git restore --staged 文件名         # 取消暂存
git rm -r --cached 文件夹名/        # 取消跟踪（不删除本地文件）
# 禁止删除 Git 标签（本地或远程）；如标签创建有误，先停止并确认处理方式
```

---

## 忽略文件

编辑 `.gitignore`，每行一条规则：

```text
文件夹名/          # 忽略整个文件夹
*.log             # 忽略所有 .log 文件
文件名.txt         # 忽略指定文件
```

加入 `.gitignore` = 永久排除。Git 不会检测这些文件的改动。

---

## 关键规则

| 规则                 | 说明                                 |
| ------------------ | ---------------------------------- |
| Tag 和 Release 是两回事 | Tag 是 Git 标记，Release 是 GitHub 发布页  |
| Release 附件在草稿阶段确认 | 上传后核对名称、版本和附件是否齐全                  |
| 压缩包不进源码仓库          | 放 `.gitignore`，只上传到 Release Assets |
| 附件同名优先改名           | 不要轻易覆盖，避免中途失败丢失旧文件                 |
| 不要删除 tag 重建        | 仓库有 tag 保护规则，删除后无法重建同名 tag         |
