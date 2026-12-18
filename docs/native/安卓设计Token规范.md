# 安卓设计 Token 规范

## 文档目的

这份文档用于统一 `Shiroha Quiz` 安卓原生版本的设计基础参数，避免后续页面边做边改、每页风格不一致。

它覆盖：

- 颜色
- 圆角
- 阴影
- 间距
- 字体
- 按钮
- 卡片
- 标签
- 选项态

具体值以当前 Compose 源码为准。页面布局和组件组合见 [Compose 视觉规范](./Shiroha_Quiz_原生Android_Compose视觉规范_v30.md)。

| 设计参数 | 实现入口 |
| --- | --- |
| 浅色与深色主题、Material3 色彩角色 | [Theme.kt](../../apps/android/app/src/native/java/com/yiqiu/shirohaquiz/ui/theme/Theme.kt) |
| 语义颜色、圆角、间距、尺寸和动效 | [Tokens.kt](../../apps/android/app/src/native/java/com/yiqiu/shirohaquiz/ui/theme/Tokens.kt) |
| 字体、字号、字重与行高 | [Type.kt](../../apps/android/app/src/native/java/com/yiqiu/shirohaquiz/ui/theme/Type.kt) |
| 卡片、按钮、标签与选项控件 | [ShirohaComponents.kt](../../apps/android/app/src/native/java/com/yiqiu/shirohaquiz/ui/components/ShirohaComponents.kt) |

---

## 1. 视觉基调

整体方向：

- 主视觉：苹果卡片质感
- 平台交互：Material 3
- 页面氛围：轻、静、柔和、有高级感

卡片使用轻柔的表面、描边和层次，导航、返回、输入与无障碍交互沿用 Android 平台习惯。

---

## 2. 颜色 Token

页面底色、正文和主操作优先使用 `MaterialTheme.colorScheme` 中的对应角色。项目专用组件使用 `ShirohaColors` 中的语义颜色。

| 用途 | 常用 Token |
| --- | --- |
| 背景与卡片 | `BgApp`、`BgElevated`、`CardGlass`、`CardSoft`、`CardMuted` |
| 描边与选中 | `LineSoft`、`LineStrong`、`LineSelected` |
| 文本与品牌 | `TextPrimary`、`TextSecondary`、`TextOnBrand`、`BrandPrimary`、`BrandPrimarySoft` |
| 正确、警告与错误 | `StateSuccess`、`StateWarning`、`StateDanger` 及各自的 `Soft` 背景 |

浅色与深色使用各自的配色映射。新增或调整文字配色时，一起检查前景色和实际背景色。半透明卡片按叠加后的背景检查。

---

## 3. 圆角 Token

复用 `ShirohaRadius` 的 `Sm`、`Md`、`Lg`、`Xl` 和 `Pill`。

使用建议：

- 输入框：`14dp`
- 小标签：`999dp`
- 普通卡片：`24dp`
- 主 Hero 卡：`30dp`

---

## 4. 间距 Token

通用间距使用 `ShirohaSpacing` 的 `Xs` 至 `Xxxl`。页面边距、按钮内边距和选项标签间距等固定角色使用 `ShirohaDimens`。

使用原则：

- 页面外边距优先 `20dp`
- 卡片内边距优先 `20dp`
- 卡片内模块间距优先 `12dp` 或 `16dp`
- 主内容块之间优先 `16dp`

---

## 5. 字体 Token

原生界面使用 `ShirohaTypography` 中的系统无衬线字体（`FontFamily.SansSerif`），由系统处理字体回退与缩放。

### 字号层级

- 页面标题使用 `displaySmall`，内容标题使用 `titleLarge` 或 `titleMedium`。
- 正文、说明与辅助信息使用 `bodyLarge`、`bodyMedium` 和 `bodySmall`。按钮标签使用 `labelLarge`。

### 字重层级

优先使用排版样式提供的字重。公共组件内的标题和标签可按角色明确指定字重。

### 使用规则

题干与选项遵循练习和考试页面的内容样式，支持已有的刷题字号设置。长内容随字号换行，预览省略时可进入完整内容。

---

## 6. 阴影与氛围 Token

整体原则：

- 不使用传统厚重阴影
- 更偏柔和光晕和层次感

建议层级：

- `shadowNone`
- `shadowSoft`
- `shadowFocus`

视觉策略：

- 卡片主要靠亮底 + 柔和描边 + 轻微分层
- 背景可带很淡的蓝白渐变和模糊光团

---

## 7. 按钮 Token

### 主按钮

用途：

- 开始刷题
- 提交答案
- 确认导入
- 开始考试

样式：

- 实心蓝底
- 白字
- 圆角 `999dp`
- 高度偏舒展

### 副按钮

用途：

- 查看解析
- 导入题库
- 再次筛选
- 更多操作

样式：

- 半透明白底
- 细描边
- 深色字

### 危险按钮

用途：

- 删除题库
- 清空记录

样式：

- 浅红底或红色描边
- 不要过度刺激

---

## 8. 卡片 Token

### Hero Card

用途：

- 首页顶部欢迎卡。练习范围入口放在今日状态卡内，沿用状态卡的间距和圆角。

特征：

- 大圆角
- 浅玻璃感
- 内边距大
- CTA 清晰

### Metric Card

用途：

- 错题数
- 最近成绩
- 今日进度

特征：

- 小卡片
- 信息短平快
- 数值为焦点

### Question Card

用途：

- 刷题页题干与选项容器

特征：

- 大字题干
- 单一视觉中心
- 下方操作区稳定

### Preview Card

用途：

- 导入预览单题

特征：

- 结构清楚
- 支持显示异常状态

---

## 9. 标签 Token

标签类型：

- 普通标签
- 强调标签
- 状态标签

使用示例：

- `第12题`
- `单选题`
- `顺序练习`
- `待确认`
- `已选`

规则：

- 标签文案要短
- 不堆满一整行
- 不让标签抢过主内容

---

## 10. 选项状态 Token

### 默认态

- 白底或浅卡底
- 弱描边
- 普通字重

### 已选态

- 浅蓝底
- 明显描边
- 选项字母圆点变强
- 文字字重略升

### 正确态

- 浅绿底
- 绿色描边
- 正确标签可出现

### 错误态

- 浅红底
- 红色描边
- 只在提交后出现

### 禁用态

- 降低对比
- 不影响正确答案信息展示

---

## 11. 输入区 Token

适用：

- 导入文本框
- 搜索框
- 文件导入说明区

规则：

- 输入框圆角统一
- 文字区边框轻
- 高级选项默认折叠
- 不做后台表格味

---

## 12. 动效 Token

### 页面切换

- 淡入
- 轻上浮

### 选项交互

- 120~180ms 快速反馈
- 边框和底色同时变化

### 结果展示

- 分段出现
- 不做夸张弹跳

---

## 13. 公共组件用法

新页面优先复用已有组件：

- `ShirohaHeader`
- `GlassCard`
- `MetricGlassCard`
- `ActionPillButton`
- `StatusChip`
- `QuizOptionCard`
- `UploadPanel`
- `NoticeCard`

---

组件所需的新参数先核对现有语义 Token。确有跨组件复用需求时，再补入主题或 Token 源码。
