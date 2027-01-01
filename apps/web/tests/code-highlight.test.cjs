'use strict';

const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const source = fs.readFileSync(path.join(__dirname, '..', 'app.js'), 'utf8');
const testSource = source.replace(/\ninit\(\);\s*\n\}\)\(\);/, `
globalThis.api = {
  state,
  esc,
  normalizeQuestion,
  serializeQuestionForCrossExportV53,
  serializeState,
  renderQuestionContent,
  choiceContent,
  analysisContent,
  studyMarkdown,
  isCodeHighlightEnabledV180,
  splitFenceSegmentsV180,
  formatCStyleCodeV180,
  stripAllWhitespaceV180,
  findInlineCodeHighlightsV180,
  highlightCodeHtmlV180,
  applyStudyTheme
};
})();`);
assert.notEqual(source, testSource, 'Failed to instrument app.js');

const elements = new Map();
const rootDataset = {};
const styleProps = {};
const context = {
  console,
  window: {},
  document: {
    documentElement: {
      dataset: rootDataset,
      style: { setProperty(k, v) { styleProps[k] = v; } }
    },
    getElementById: () => ({}),
    head: { appendChild() {} },
    querySelector: sel => elements.get(sel) || null,
    querySelectorAll: () => []
  },
  localStorage: { getItem: () => null, setItem() {} },
  matchMedia: () => ({ matches: false, addEventListener() {} }),
  crypto: require('node:crypto').webcrypto,
  TextDecoder,
  Blob,
  URL,
  btoa,
  setTimeout: () => 0,
  clearTimeout: () => {}
};
vm.createContext(context);
vm.runInContext(testSource, context, { filename: 'app.js' });
const api = context.api;

function stripTags(html) {
  return html
    .replace(/<br\s*\/?>/gi, '\n')
    .replace(/<[^>]+>/g, '')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
    .replace(/&amp;/g, '&');
}

function setToggle(enabled) {
  api.state.settings.appearance = { ...(api.state.settings.appearance || {}), codeHighlight: enabled };
}

// 0. 默认关闭，且关闭时完全沿用原有纯文本/围栏渲染
assert.equal(api.isCodeHighlightEnabledV180(), false, '默认应关闭代码高亮与排版');
const sample1 = '阅读下列代码：public class Counter { public static int run(int n) { int s = 0; for (int i = 1; i <= n; i++) { if (i % 2 == 0) { s += i; } } return s; } } 请问 run(4) 的返回值是？';
const sample1Off = api.renderQuestionContent(sample1);
assert.doesNotMatch(sample1Off, /q-code-block/, '关闭时不应自动生成代码块');
assert.doesNotMatch(sample1Off, /q-tok-kw/, '关闭时不应出现语法高亮 token');

const sample8 = 'A 正确：接口方法默认 public abstract，返回字符串 "ok"（参见 https://example.com/java），复杂度为 $O(n)$。';
const sample8Off = api.analysisContent(sample8);
assert.doesNotMatch(sample8Off, /q-tok-kw/, '关闭时解析不应着色');

// 开启总开关
setToggle(true);
assert.equal(api.isCodeHighlightEnabledV180(), true);

// 样题 1：压成一行的 Java 方法体
const s1Segs = api.splitFenceSegmentsV180(sample1, { autoDetect: true, formatSingleLine: true });
assert.equal(s1Segs.length, 3);
assert.equal(s1Segs[0].type, 'prose');
assert.equal(s1Segs[1].type, 'code');
assert.equal(s1Segs[2].type, 'prose');
assert.ok(s1Segs[1].code.includes('\n    public static int run(int n) {'), 'Java 代码应按 4 空格缩进');
assert.equal(
  api.stripAllWhitespaceV180(s1Segs.map(s => (s.type === 'code' ? s.code : s.text)).join('')),
  api.stripAllWhitespaceV180(sample1),
  '样题 1 非空白字符必须 100% 一致'
);
const s1Html = api.renderQuestionContent(sample1);
assert.match(s1Html, /<pre class="q-code-block" data-language="java">/);
assert.match(s1Html, /<span class="q-tok-kw">public<\/span>/);
assert.doesNotMatch(s1Html, /plus-code-btn|复制|折叠|横滑/, '首版不应包含复制/横滑/折叠按钮');

// 样题 2：压成一行的 C/C++ 函数与指针成员访问
const sample2C = '阅读程序：#include <stdio.h> int main() { int a = 3; int b = 5; printf("%d\\n", a + b); return 0; } 程序运行结果是？';
const s2Segs = api.splitFenceSegmentsV180(sample2C, { autoDetect: true, formatSingleLine: true });
assert.equal(s2Segs.length, 3);
assert.equal(s2Segs[1].type, 'code');
assert.equal(s2Segs[1].language, 'cpp');
assert.ok(s2Segs[1].code.startsWith('#include <stdio.h>\nint main() {'), '#include <stdio.h> 应独立成行且不插入多余空格');
assert.equal(
  api.stripAllWhitespaceV180(s2Segs.map(s => (s.type === 'code' ? s.code : s.text)).join('')),
  api.stripAllWhitespaceV180(sample2C),
  '样题 2C 非空白字符必须 100% 一致'
);
const sample2Cpp = 'struct Node { int v; Node* next; }; void show(Node* p) { if (p->next != nullptr) { std::cout << p->v << std::endl; } }';
const s2CppFormatted = api.formatCStyleCodeV180(sample2Cpp);
assert.ok(s2CppFormatted.includes('p->next != nullptr'), '-> 成员访问应保持紧凑');
assert.ok(s2CppFormatted.includes('std::cout << p->v << std::endl;'), ':: 作用域访问应保持紧凑');
assert.equal(api.stripAllWhitespaceV180(s2CppFormatted), api.stripAllWhitespaceV180(sample2Cpp));

// 样题 3：故意写错的代码（漏写分号 + 字符串拼写错误）
const sample3 = '找出下面代码的编译错误：public class BugDemo { public static void main(String[] args) { int x = 10 System.out.println("helo; world"); } }';
const s3Segs = api.splitFenceSegmentsV180(sample3, { autoDetect: true, formatSingleLine: true });
assert.equal(s3Segs.length, 2);
assert.equal(s3Segs[1].type, 'code');
assert.ok(s3Segs[1].code.includes('int x = 10 System.out.println("helo; world");'), '不得补写漏掉的分号，也不得修改字符串字面量');
assert.equal(
  api.stripAllWhitespaceV180(s3Segs.map(s => (s.type === 'code' ? s.code : s.text)).join('')),
  api.stripAllWhitespaceV180(sample3),
  '样题 3 非空白字符必须 100% 一致'
);

// 样题 4：单行 // 注释换行丢失的歧义代码必须按原文显示
const sample4a = '下面代码输出什么？ int x = 1; // int x = 2; System.out.println(x);';
const sample4b = 'public class A { void f() { int x = 1; // note System.out.println(x); } }';
assert.doesNotMatch(api.renderQuestionContent(sample4a), /q-code-block/, '单行 // 歧义代码不应自动重排');
assert.doesNotMatch(api.renderQuestionContent(sample4b), /q-code-block/, '单行 // 歧义块代码不应自动重排');
assert.equal(stripTags(api.renderQuestionContent(sample4a)), sample4a);
assert.equal(api.formatCStyleCodeV180(sample4b), sample4b, '直接调用 formatCStyleCodeV180 遇到单行 // 也应返回原文');

// 样题 5：代码与 LaTeX 公式、图片占位符混排
const sample5 = '已知时间复杂度满足 $T(n) = O(n^2)$ 且参照结构图 [[SHIROHA_IMAGE:img_0001]]：void bubble(int[] a, int n) { for (int i = 0; i < n; i++) { for (int j = 0; j < n - 1; j++) { if (a[j] > a[j + 1]) { int t = a[j]; a[j] = a[j + 1]; a[j + 1] = t; } } } } 则最坏比较次数为 $\\frac{n(n-1)}{2}$。';
const s5Html = api.renderQuestionContent(sample5);
assert.match(s5Html, /data-formula-source="latex">\$T\(n\) = O\(n\^2\)\$/);
assert.ok(s5Html.includes('[[SHIROHA_IMAGE:img_0001]]'), '图片占位符必须原样保留');
assert.match(s5Html, /<pre class="q-code-block" data-language="java">/);
assert.match(s5Html, /\\frac\{n\(n-1\)\}\{2\}/);
const pureFormula = '$\\begin{cases} int x = 1; \\\\ y = 2 \\end{cases}$';
assert.doesNotMatch(api.renderQuestionContent(pureFormula), /q-code-block/, '纯公式内容绝不能被误判为代码');

// 样题 6：单个关键字、类名或普通英文句子不误判
for (const prose of [
  'Java 中 public 与 protected 的访问权限区别是什么？',
  'ArrayList',
  'For (a) and (b), choose the best class; otherwise return the default value; explain why.'
]) {
  const html = api.renderQuestionContent(prose);
  assert.doesNotMatch(html, /q-code-block/, `不应误判为代码块: ${prose}`);
  assert.doesNotMatch(html, /q-tok-kw/, `题干普通句子不应着色: ${prose}`);
}

// 样题 7：Python 多行显式代码围栏保留缩进与基础着色
const sample7 = [
  '下列 Python 函数输出什么？',
  '```python',
  'def calc(items):',
  '    # keep indentation',
  '    total = 0',
  '    for x in items:',
  '        if x > 0:',
  '            total += x',
  '    return total',
  '```'
].join('\n');
const s7Segs = api.splitFenceSegmentsV180(sample7, { autoDetect: true, formatSingleLine: true });
assert.equal(s7Segs.length, 2);
assert.equal(s7Segs[1].language, 'python');
const expectedPy = [
  'def calc(items):',
  '    # keep indentation',
  '    total = 0',
  '    for x in items:',
  '        if x > 0:',
  '            total += x',
  '    return total'
].join('\n');
assert.equal(s7Segs[1].code, expectedPy, 'Python 缩进与换行必须逐字节保留');
const s7Html = api.renderQuestionContent(sample7);
assert.match(s7Html, /<span class="q-tok-kw">def<\/span>/);
assert.match(s7Html, /<span class="q-tok-cmt"># keep indentation<\/span>/);

// SQL 围栏保留原排版与基础着色
const sqlSample = '```sql\nSELECT id, name\nFROM users\nWHERE active = 1 -- filter\n```';
const sqlHtml = api.renderQuestionContent(sqlSample);
assert.match(sqlHtml, /<span class="q-tok-kw">SELECT<\/span>/);
assert.match(sqlHtml, /<span class="q-tok-cmt">-- filter<\/span>/);

// 样题 8：解析与 AI 回复原位着色 + 显式围栏保原貌 + URL 不误染
const s8Html = api.analysisContent(sample8);
assert.doesNotMatch(s8Html, /q-code-block/, '解析短片段不应切成代码块');
assert.doesNotMatch(s8Html, /<br>/, '解析短片段不应打断整句话');
assert.match(s8Html, /<span class="q-tok-kw">public<\/span>/);
assert.match(s8Html, /<span class="q-tok-kw">abstract<\/span>/);
assert.match(s8Html, /<span class="q-tok-str">&quot;ok&quot;<\/span>/);
assert.ok(s8Html.includes('https://example.com/java'), 'URL 应原样保留');
assert.doesNotMatch(s8Html, /q-tok-cmt/, 'https:// 不应被误染成注释');
assert.match(s8Html, /data-formula-source="latex">\$O\(n\)\$/);

const s8Fence = '说明如下：\n```java\nint  a = 1; // keep spaces\n    int b = 2;\n```\n结束。';
const s8FenceHtml = api.analysisContent(s8Fence);
assert.match(s8FenceHtml, /<pre class="q-code-block" data-language="java">/);
assert.ok(stripTags(s8FenceHtml).includes('int  a = 1; // keep spaces\n    int b = 2;'), '解析显式围栏应保留原始空格与缩进');

const aiReply = '接口方法默认 `public abstract`，示例：\n```java\nvoid  go() {\n  return;\n}\n```';
const aiHtml = api.studyMarkdown(aiReply);
assert.match(aiHtml, /<code><span class="q-tok-kw">public<\/span> <span class="q-tok-kw">abstract<\/span><\/code>/);
assert.ok(stripTags(aiHtml).includes('void  go() {\n  return;\n}'), 'AI 回复显式围栏应保留原始缩进');
assert.doesNotMatch(api.studyMarkdown('**标题**<script>alert(1)</script>'), /<script>/, '仍需转义 HTML 防 XSS');

// 选项内代码使用透明底色 .q-code-option
const optHtml = api.choiceContent('public class X { int a = 1; }');
assert.match(optHtml, /<span class="q-code-option" data-language="java">/);
assert.doesNotMatch(optHtml, /<pre class="q-code-block"/);

// 题库原文与导出内容零改动
const rawQuestion = {
  id: 'code-1',
  type: 'single',
  question: sample1,
  options: [{ key: 'A', text: '6' }, { key: 'B', text: '4' }],
  answer: ['A'],
  analysis: sample8
};
const normalized = api.normalizeQuestion(rawQuestion);
const exported = api.serializeQuestionForCrossExportV53(normalized);
assert.equal(normalized.question, sample1);
assert.equal(normalized.analysis, sample8);
assert.equal(exported.question, sample1);
assert.equal(exported.analysis, sample8);

// 偏好序列化与默认开关同步
elements.set('#show-ink', { checked: true });
elements.set('#code-highlight', { checked: false });
elements.set('#reading-size', { value: 'default' });
elements.set('#study-mode', { value: 'light' });
elements.set('#study-color', { value: '#2563eb' });
elements.set('#study-custom', { value: '#2563eb', hidden: true });
api.applyStudyTheme();
assert.equal(elements.get('#code-highlight').checked, true);
assert.equal(rootDataset.codeHighlight, 'on');
assert.equal(JSON.parse(api.serializeState()).settings.appearance.codeHighlight, true);

console.log('=== PR COMPARISON SAMPLES ===');
console.log('[1] Java formatted:\n' + s1Segs[1].code);
console.log('[2] C formatted:\n' + s2Segs[1].code);
console.log('[3] Broken code preserved:\n' + s3Segs[1].code);
console.log('[4] Single-line // kept raw:\n' + stripTags(api.renderQuestionContent(sample4a)));
console.log('[7] Python preserved:\n' + s7Segs[1].code);
console.log('Web code highlight: all 8 shared samples, invariants, guards and settings passed');
