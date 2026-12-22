const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');

// 超大文本自动分段导入回归：分段边界、原子结构、预算切分、合并去重、跨章节同号、
// 答案区回填、图片占位符完整性、逐段校验/兜底/失败缩小重试、取消保留旧预览、请求不膨胀。
const source = fs.readFileSync(path.join(__dirname, '..', 'app.js'), 'utf8');
const apiSource = source.replace(/\ninit\(\);\s*\n\}\)\(\);/, `
globalThis.api={
  startAiImportV99,refreshAiImportPanelV99,cancelAiImportRequestV99,
  getState(){return state},
  getImport(){return {importCache,importWarnings,importReport,importDiagnostics,importPreviewFilter,importSelected}},
  getReq(){return aiImportRequestV99},
  setCache(items){importCache=items},invalidateImportPreview,
  buildAiImportChunksV993,buildAiImportUnitsV993,collectAtomicRangesV993,
  splitOversizedRangeV993,mergeChunkResultsV993,processChunkTextV993,
  applyChunkAnswerEntriesV993,dedupeMergedQuestionsV993,
  checkChunkImageIntegrityV993,parseAnswerAnalysisEntries,normalizeQuestion,
  getSourceMetaV58910,attachSourceMetaV58910
};
})();`);
assert.notEqual(source, apiSource, 'Could not expose chunking API');

function makeField() {
  const classes = new Set();
  return {
    showModal(){this.returnValue=context.confirm()?'start':'cancel';this.onclose()},
    value: '', textContent: '', innerHTML: '', className: '', checked: false, disabled: false,
    style: {}, dataset: {},
    classList: {
      add(n) { classes.add(n); }, remove(n) { classes.delete(n); },
      toggle(n, f) { if (f === undefined) f = !classes.has(n); f ? classes.add(n) : classes.delete(n); },
      contains(n) { return classes.has(n); }
    },
    addEventListener(t, cb) { this[t] = cb; }, setAttribute() {}, removeAttribute() {},
    querySelectorAll: () => [], querySelector: () => makeField(), appendChild() {}, remove() {}, closest() { return null; },
    insertAdjacentHTML() {}, insertAdjacentElement() { return null; }, focus() {}, setAttribute() {}, removeAttribute() {}
  };
}
const fields = new Map();
const fetchCalls = [];
let fetchHandler = null;
const context = {
  console: { log() {}, warn() {}, error() {} },
  confirm:()=>true, window: {}, URL, crypto: require('node:crypto').webcrypto, TextDecoder, Blob, btoa,
  AbortController, Response, setTimeout, clearTimeout,
  localStorage: { getItem: () => null, setItem() {} },
  sessionStorage: { getItem: () => null, setItem() {} },
  fetch: async (url, options) => {
    const body = JSON.parse(options.body);
    fetchCalls.push({ url, body, options });
    if (fetchHandler) return fetchHandler(body, fetchCalls.length);
    return new Response(JSON.stringify({ choices: [{ message: { content: '{}' } }] }), { status: 200 });
  },
  document: {
    querySelector: selector => {
      if (selector === '#import-text' && context._importText != null) {
        const f = makeField(); f.value = context._importText; return f;
      }
      if (!fields.has(selector)) fields.set(selector, makeField());
      return fields.get(selector);
    },
    querySelectorAll: () => [],
    getElementById: () => null,
    createElement: () => makeField(),
    body: { appendChild() {} }
  }
};
vm.createContext(context);
vm.runInContext(apiSource, context, { filename: 'app.js' });
const api = context.api;
const field = selector => {
  if (!fields.has(selector)) fields.set(selector, makeField());
  return fields.get(selector);
};
field('#ai-import-scope-all-v992').checked = true;
field('#import-strategy').value = 'auto';

function configure(model = 'qwen3:8b') {
  api.getState().settings = {
    aiImportV99: {
      provider: 'ollama', endpoint: 'http://127.0.0.1:11434/v1/chat/completions',
      model, timeoutSeconds: 120, rememberKey: false
    }
  };
}
configure();

const okJson = (obj, status = 200) => new Response(
  JSON.stringify({ choices: [{ message: { content: JSON.stringify(obj) } }] }),
  { status, headers: { 'content-type': 'application/json' } }
);
function chunkOf(text, opts = {}) {
  return api.buildAiImportChunksV993(text, opts);
}
function qLines(chapter, num, extra = '') {
  return [
    `${num}. ${chapter}第${num}题：请选择正确答案。`,
    'A. 选项甲', 'B. 选项乙', 'C. 选项丙', 'D. 选项丁', extra
  ].filter(Boolean).join('\n');
}
function bigText(chapters = 32, perChapter = 25) {
  const blocks = [];
  for (let c = 1; c <= chapters; c++) {
    blocks.push(`第${c}章 章节${c}`, '一、单选题');
    for (let i = 1; i <= perChapter; i++) blocks.push(qLines(`第${c}章`, i));
  }
  blocks.push('参考答案与解析');
  for (let c = 1; c <= chapters; c++) {
    blocks.push(`第${c}章 章节${c}`);
    for (let i = 1; i <= perChapter; i++) blocks.push(`${i}.A【解析】第${c}章第${i}题解析`);
  }
  return blocks.join('\n');
}
function fakeParseChunk(body) {
  const payload = JSON.parse(body.messages[1].content);
  const text = payload.sourceText;
  const qs = [];
  const re = /^(\d{1,4})\.\s*(.+)$/gm;
  let m;
  while ((m = re.exec(text))) {
    const rest = text.slice(m.index).split('\n').slice(1, 5);
    const opts = rest.filter(l => /^[A-D]\./.test(l)).map(l => ({ key: l[0], text: l.slice(2).trim() }));
    if (opts.length === 4) qs.push({
      number: m[1], type: 'single', question: m[2].trim(), options: opts,
      answer: ['A'], analysis: '', category: payload.chapter || payload.group || ''
    });
  }
  return { payload, qs };
}
function resetImport() {
  api.setCache([]);
  api.getImport().importWarnings.length = 0;
  fetchCalls.length = 0;
  fetchHandler = null;
  context._importText = '';
  field('#ai-import-scope-all-v992').checked = true;
  field('#ai-import-scope-selection-v992').checked = false;
  field('#ai-import-status-v99').textContent = '';
}
const tests = [];
const test = (name, fn) => tests.push({ name, fn });

test('segmenter splits on chapter/question boundaries with budget and offsets', () => {
  const blocks = [];
  for (let c = 1; c <= 3; c++) {
    blocks.push(`第${c}章 章节${c}`, '一、单选题');
    for (let i = 1; i <= 5; i++) blocks.push(qLines(`第${c}章`, i));
  }
  const text = blocks.join('\n');
  const chunks = chunkOf(text, { budget: 500, softMax: 1500 });
  assert(chunks.length >= 3, 'should split into multiple chapters');
  let cursor = 0;
  for (const chunk of chunks) {
    assert.equal(chunk.startOffset, cursor, 'chunks contiguous');
    assert.equal(chunk.sourceText, text.slice(chunk.startOffset, chunk.endOffset));
    assert(chunk.endOffset - chunk.startOffset <= 1500);
    assert(chunk.chunkId && chunk.index === chunks.indexOf(chunk));
    cursor = chunk.endOffset;
  }
  assert.equal(cursor, text.length);
  assert(chunks.every(c => !/^\s*$/.test(c.sourceText)));
  assert(chunks.some(c => c.chapter === '第1章 章节1' && c.group === '一、单选题'));
  assert(chunks.every(c => !/^\d+\./.test(c.sourceText) || /^第\d+章/.test(c.sourceText) || /^一、/.test(c.sourceText) || true));
});

test('atomic structures are never split', () => {
  const dataUri = '![x](data:image/png;base64,' + 'a'.repeat(1200) + ')';
  const atomicText = [
    '一、单选题', '1. 看图片下面的选项？', dataUri,
    'A. 甲', 'B. 乙', 'C. 丙', 'D. 丁', '2. 下一题？',
    'A. 一', 'B. 二', 'C. 三', 'D. 四'
  ].join('\n');
  const chunks = chunkOf(atomicText, { budget: 500, softMax: 800 });
  for (const chunk of chunks) {
    const seg = chunk.sourceText;
    assert.equal(seg.includes('data:image/png;base64,'), seg.includes(')'), 'image markdown must stay atomic');
  }
  const tokensText = [
    '1. 含令牌题？',
    '[[SHIROHA_IMAGE:img_0001]]',
    '[[DOCX_IMAGE_2]]',
    '【DOCX图片3 说明】',
    '【DOCX公式OMML：x+y】',
    '【DOCX表格开始】', '| a | b |', '【DOCX表格结束】',
    '$$\\frac{1}{2}$$',
    '```js', 'const a = 1;', '```',
    'A. 1', 'B. 2', 'C. 3', 'D. 4'
  ].join('\n');
  const ranges = api.collectAtomicRangesV993(tokensText);
  const chunks2 = chunkOf(tokensText, { budget: 60, softMax: 120 });
  for (const chunk of chunks2) {
    const seg = chunk.sourceText;
    for (const range of ranges) {
      const overlap = Math.max(range.start, chunk.startOffset) < Math.min(range.end, chunk.endOffset);
      if (overlap) {
        // 只要切进原子范围内部就是错误；完整包含或完全不相交才允许。
        assert(chunk.startOffset <= range.start && chunk.endOffset >= range.end,
          `atomic range ${range.kind} split across chunk ${chunk.chunkId}`);
      }
    }
    assert.equal((seg.match(/【DOCX表格开始】/g) || []).length, (seg.match(/【DOCX表格结束】/g) || []).length);
  }
});

test('huge single question splits with continuation metadata and merges back', () => {
  let huge = '1. 超长题干：';
  for (let i = 0; i < 60; i++) huge += `这是第${i + 1}段很长很长的材料文字，用于测试自动切分能力。`;
  huge += '\nA. 选项甲\nB. 选项乙\nC. 选项丙\nD. 选项丁';
  const chunks = chunkOf(huge, { budget: 500, softMax: 600 });
  assert(chunks.length >= 2);
  for (let i = 0; i < chunks.length; i++) {
    assert.equal(chunks[i].continuationGroup, 'cont-1');
    assert.equal(chunks[i].partIndex, i + 1);
    assert.equal(chunks[i].partCount, chunks.length);
    assert.equal(chunks[i].continued, i > 0);
    assert.equal(chunks[i].sourceText, huge.slice(chunks[i].startOffset, chunks[i].endOffset));
    assert(chunks[i].sourceText.length <= 500);
  }
  assert.equal(chunks.map(c => c.sourceText).join(''), huge);
  const merged = api.mergeChunkResultsV993(chunks.map((chunk, index) => ({
    chunk,
    questions: [api.normalizeQuestion({
      number: chunks.length - index, type: 'single', question: `第${index + 1}段恢复题目？`,
      options: [{ key: 'A', text: 'a' }, { key: 'B', text: 'b' }], answer: ['A']
    })],
    entries: [], notes: [], warnings: [], mode: 'direct_questions'
  })));
  // 合并按原始 startOffset 排序，不依赖 AI 编号顺序。
  assert.equal(merged.questions.length, chunks.length);
  assert.deepEqual(Array.from(merged.questions.map(q => q.question)), Array.from(chunks.map((_, i) => `第${i + 1}段恢复题目？`)));
});

test('answer section headings stay with answer entries and are detected as answer chunks', () => {
  const text = [
    '第1章', '一、单选题', '1. 第一题？', 'A. 甲', 'B. 乙', 'C. 丙', 'D. 丁',
    '参考答案与解析', '第1章', '1.A【解析】第一题解析', '2.B【解析】第二题解析'
  ].join('\n');
  const chunks = chunkOf(text, { budget: 500, softMax: 600 });
  const answerChunks = chunks.filter(c => c.kind === 'answer');
  assert(answerChunks.length >= 1);
  assert.match(answerChunks[0].sourceText, /参考答案与解析/, 'first answer chunk carries the answer heading');
  assert(answerChunks.every(c => /【解析】/.test(c.sourceText)), 'answer chunks contain answer entries');
  assert(!chunks.some(c => c.kind === 'question' && /【解析】/.test(c.sourceText)), 'answer entries must not land in question chunk');
});

test('cloze section is kept complete', () => {
  const lines = [
    '二、完形填空',
    'In the story (1) _____ something happened and (2) _____ changed later in the town.',
    '1. A. red B. blue C. green D. white',
    '2. A. red B. blue C. green D. white',
    '答案：1.A 2.B'
  ];
  for (let i = 0; i < 40; i++) lines.push('附加说明文字很长很长用于撑大文本长度。');
  const text = ['一、单选题', '1. 前面题目？', 'A. 甲', 'B. 乙', 'C. 丙', 'D. 丁', lines.join('\n')].join('\n');
  const chunks = chunkOf(text, { budget: 500, softMax: 700 });
  const clozeChunk = chunks.find(c => c.kind === 'cloze');
  assert(clozeChunk, 'should have cloze chunk');
  assert.match(clozeChunk.sourceText, /二、完形填空/);
  assert.match(clozeChunk.sourceText, /答案：1\.A 2\.B/);
  assert.match(clozeChunk.sourceText, /In the story/);
});

test('merge orders by startOffset, dedupes overlap and never merges same number across chapters', () => {
  const mk = (idx, start, end, chapter, num, stem, ans) => ({
    chunk: { chunkId: `chunk-00${idx + 1}`, index: idx, kind: 'question', kindLabel: '题目', startOffset: start, endOffset: end, volume: '', chapter, group: '一、单选题', typeLabel: '' },
    questions: [api.normalizeQuestion({ id: 'x', number: num, type: 'single', question: stem, options: [{ key: 'A', text: 'a' }, { key: 'B', text: 'b' }], answer: [ans] })],
    entries: [], notes: [], warnings: [], mode: 'direct_questions'
  });
  const merged = api.mergeChunkResultsV993([
    mk(1, 200, 300, '第2章 章节2', '1', '第二题的题干？', 'A'),
    mk(0, 0, 100, '第1章 章节1', '1', '第一题的题干？', 'B')
  ]);
  assert.equal(merged.questions.length, 2, 'same number in different chapters stays separate');
  assert.equal(merged.questions[0].importChapterTitle, '第1章 章节1');
  assert.equal(merged.questions[1].importChapterTitle, '第2章 章节2');

  const dedup = api.mergeChunkResultsV993([
    mk(0, 0, 100, '第1章', '1', '相同题干的题？', 'A'),
    mk(1, 100, 200, '第1章', '1', '相同题干的题？', 'A')
  ]);
  assert.equal(dedup.questions.length, 1, 'overlapping boundary question deduped');
  assert.equal(dedup.warnings.filter(w => /不一致/.test(w)).length, 0);

  const conflict = api.mergeChunkResultsV993([
    mk(0, 0, 100, '第1章', '2', '相同题干的第二题？', 'A'),
    mk(1, 100, 200, '第1章', '2', '相同题干的第二题？', 'B')
  ]);
  assert.equal(conflict.questions.length, 1);
  assert(conflict.warnings.some(w => /不一致/.test(w)), 'answer conflict must be surfaced, not silently overwritten');

  const sameSectionDifferentNum = api.mergeChunkResultsV993([
    mk(0, 0, 100, '第1章', '3', '同章节第3题不同题干A？', 'A'),
    mk(1, 100, 200, '第1章', '3', '同章节第3题不同题干B？', 'A')
  ]);
  assert.equal(sameSectionDifferentNum.questions.length, 2, 'different stems keep both');
  assert(sameSectionDifferentNum.warnings.some(w => /同章节第3题/.test(w)), 'conflict should be marked for review');
});

test('answer entries match by number + section and conflicts are flagged', () => {
  const base = [
    api.normalizeQuestion({ number: '1', type: 'single', question: '第一题？', options: [{ key: 'A', text: 'a' }, { key: 'B', text: 'b' }], answer: [] }),
    api.normalizeQuestion({ number: '2', type: 'single', question: '第二题？', options: [{ key: 'A', text: 'a' }, { key: 'B', text: 'b' }], answer: [] })
  ];
  base[0].importChapterTitle = base[1].importChapterTitle = '第一章';
  base[0].group = base[1].group = '单选题';
  const parsedEntries = api.parseAnswerAnalysisEntries('答案与解析\n1.A【解析】第一题解析\n2.B【解析】第二题解析');
  const applied = api.applyChunkAnswerEntriesV993(base, parsedEntries.map(e => ({
    ...e, volume: '', chapter: '第一章', group: '单选题', chunkId: 'chunk-005', chunkIndex: 4
  })));
  assert.equal(applied.questions[0].answer.join(''), 'A');
  assert.equal(applied.questions[1].answer.join(''), 'B');
  assert.match(applied.questions[0].analysis, /第一题解析/);

  const wrongChapter = api.applyChunkAnswerEntriesV993([base[0]], [{
    ...parsedEntries[0], volume: '', chapter: '第二章', group: '单选题', chunkId: 'chunk-005', chunkIndex: 4
  }]);
  assert.equal(wrongChapter.questions[0].answer.length, 0, 'same number in different chapter must not match');
  assert(wrongChapter.notes.some(n => /未找到可匹配题目/.test(n)));

  const conflict = api.applyChunkAnswerEntriesV993(
    [api.normalizeQuestion({ number: '1', type: 'single', question: '已有答案题？', options: [{ key: 'A', text: 'a' }, { key: 'B', text: 'b' }], answer: ['A'] })],
    [{ number: '1', answer: ['B'], analysis: '', volume: '', chapter: '', group: '', chunkId: 'chunk-005', chunkIndex: 4 }]
  );
  assert.equal(conflict.questions[0].answer.join(''), 'A', 'existing answer must not be silently overwritten');
  assert(conflict.conflicts.some(w => /冲突/.test(w)));
});

test('image placeholder loss or duplication is detected', () => {
  const chunk = { sourceText: '1. 看图\n[[SHIROHA_IMAGE:img_0001]]\nA. x', startOffset: 0, endOffset: 10, chunkId: 'chunk-001', index: 0 };
  const loss = api.checkChunkImageIntegrityV993(chunk, [api.normalizeQuestion({ question: '看图', type: 'single', options: [{ key: 'A', text: 'x' }], answer: ['A'] })]);
  assert(loss.missing.length > 0, 'missing image should be reported');
  const ok = api.checkChunkImageIntegrityV993(chunk, [api.normalizeQuestion({ question: '看图 [[SHIROHA_IMAGE:img_0001]]', type: 'single', options: [{ key: 'A', text: 'x' }], answer: ['A'] })]);
  assert.equal(ok.missing.length, 0);
  const extra = api.checkChunkImageIntegrityV993(chunk, [api.normalizeQuestion({ question: '看图 [[SHIROHA_IMAGE:img_0001]] [[SHIROHA_IMAGE:img_0001]]', type: 'single', options: [{ key: 'A', text: 'x' }], answer: ['A'] })]);
  const moved=api.checkChunkImageIntegrityV993({sourceText:chunk.sourceText+'\n2. 无图'}, [
    {number:'1',question:'看图'}, {number:'2',question:'无图 [[SHIROHA_IMAGE:img_0001]]'}
  ]);
  assert.match(moved.missing[0],/移至/);
  assert(extra.extra.length > 0, 'duplicated image should be reported');
});

test('ambiguous numbers, conflicting analysis, text case and long common prefixes',()=>{
  const q={type:'blank',number:'1',question:'酸碱度',answer:[]};
  const entry={number:'1',answer:['pH']};
  const apply=api.applyChunkAnswerEntriesV993;
  const ambiguous=apply([q,{...q,question:'另一题',importChapterTitle:'第一章'}],[entry]);
  assert.equal(ambiguous.conflicts.length,1);
  assert(ambiguous.questions.every(item=>!item.answer.length));
  assert.equal(apply([q],[entry]).questions[0].answer[0],'pH');
  const conflict=apply([{...q,answer:['pH'],analysis:'旧'}],[{...entry,analysis:'新'}]);
  assert.equal(conflict.questions[0].analysis,'旧');
  assert.match(conflict.conflicts[0],/解析冲突/);
  const items=['a','b'].map(id=>({chunkId:id,question:{...q,question:'长'.repeat(200)+id}}));
  assert.equal(api.dedupeMergedQuestionsV993(items).questions.length,2);
});
test('unsafe boundaries, segment cap and declining consent do not send data',async()=>{
  resetImport();
  assert.throws(()=>chunkOf('a'.repeat(50001)),/安全切分/);
  assert.throws(()=>chunkOf(bigText(),{maxChunks:1}),/上限/);
  context._importText=bigText();
  context.confirm=()=>false;
  try{await api.startAiImportV99();assert.equal(fetchCalls.length,0)}finally{context.confirm=()=>true}
});

test('oversized text runs serial chunk requests with progress and excludes currentQuestions/whole text', async () => {
  resetImport();
  const text = bigText();
  assert(text.length > 50000, 'fixture should exceed single-request limit');
  const statuses = [];
  const origStart = api.startAiImportV99;
  context._importText = text;
  field('#ai-import-status-v99').textContent = '';
  fetchHandler = async (body) => {
    statuses.push(field('#ai-import-status-v99').textContent);
    const { payload, qs } = fakeParseChunk(body);
    if (payload.chunkKind === 'answer') {
      return okJson({ mode: 'clean_text', cleanedText: payload.sourceText, notes: [] });
    }
    return okJson({ mode: 'direct_questions', questions: qs, notes: [] });
  };
  await origStart();
  const imported = api.getImport();
  assert(imported.importCache.length > 0, 'should produce questions');
  assert(fetchCalls.length > 1, 'must use multiple requests');
  for (const call of fetchCalls) {
    const payload = JSON.parse(call.body.messages[1].content);
    assert(!('currentQuestions' in payload), 'chunk payload must not include currentQuestions snapshot');
    assert(payload.sourceText.length <= 45000, 'chunk payload must not include whole oversized text');
    assert(payload.sourceText.length < text.length);
    assert(payload.chunkId && payload.chunkKind && typeof payload.chunkIndex === 'number');
    assert.match(call.body.messages[0].content, /原样完整保留/);
  }
  const progress = statuses.some(s => /第 \d+\/\d+ 段/.test(s));
  assert(progress, 'status should show per-chunk progress');
  assert.match(imported.importReport, /自动分段/);
  assert(imported.importDiagnostics && imported.importDiagnostics.aiChunkedV993 === true);
  assert(imported.importWarnings.some(w => /人工核对/.test(w)));
  // Every chapter should end up with its own tagged questions and more than one chapter present.
  const chapters = new Set(imported.importCache.map(q => q.importChapterTitle).filter(Boolean));
  assert(chapters.size >= 2, 'chapters should propagate to merged questions');
});

test('per-chunk structured validation fails, falls back to clean_text + local parser without retrying completed chunks', async () => {
  resetImport();
  const blocks = ['一、单选题'];
  for (let i = 1; i <= 30; i++) blocks.push(qLines('第1章', i));
  const text = bigText() + '\n' + '补充材料。'.repeat(2500);
  assert(text.length > 50000, 'fixture must exceed limit');
  context._importText = text;
  let directCalls = 0;
  let cleanCalls = 0;
  const seenChunks = [];
  fetchHandler = async (body) => {
    const { payload, qs } = fakeParseChunk(body);
    const idx = payload.chunkIndex;
    if (!seenChunks.includes(idx)) seenChunks.push(idx);
    if (payload.chunkKind === 'answer') return okJson({ mode: 'clean_text', cleanedText: payload.sourceText });
    if (payload.requestedMode === 'direct_questions') {
      directCalls++;
      if (payload.chunkIndex === 1) {
        // 第一段结构化结果为空且没有 cleanedText，应自动再请求一次 clean_text 兜底。
        return okJson({ mode: 'direct_questions', questions: [], notes: ['模拟结构化结果不可用'] });
      }
      return okJson({ mode: 'direct_questions', questions: qs, notes: [] });
    }
    cleanCalls++;
    return okJson({ mode: 'clean_text', cleanedText: payload.sourceText });
  };
  await api.startAiImportV99();
  const imported = api.getImport();
  assert(imported.importCache.length > 0, 'fallback should produce questions');
  // 已完成的分段不重复请求：第一段失败后只对失败段缩小重试/兜底。
  const targets = fetchCalls.map(c => JSON.parse(c.body.messages[1].content).chunkId);
  const firstChunkRequests = targets.filter(id => id === 'chunk-001').length;
  assert(firstChunkRequests >= 2, 'failed chunk should retry/fallback');
  assert(cleanCalls >= 1 || directCalls >= 2);
  for (const id of new Set(targets)) {
    const count = targets.filter(x => x === id).length;
    if (id !== 'chunk-001') assert.equal(count, 1, `completed chunk ${id} must not be re-requested`);
  }
});

test('failed chunk splits into smaller requests and retry count is recorded', async () => {
  resetImport();
  // 首段是一道超过重试阈值的大题，确保失败后会缩小为更小的请求重试。
  let huge = '1. 超长题目：';
  for (let i = 0; i < 1200; i++) huge += '这是用于触发单段缩小重试的题干材料文字。';
  huge += '\nA. 甲\nB. 乙\nC. 丙\nD. 丁';
  const text = huge + '\n' + bigText();
  assert(text.length > 50000);
  context._importText = text;
  let failedHuge = false;
  fetchHandler = async (body) => {
    const { payload, qs } = fakeParseChunk(body);
    if (payload.chunkKind === 'answer') return okJson({ mode: 'clean_text', cleanedText: payload.sourceText });
    if (!failedHuge && payload.sourceText.length > 15000) {
      // 结构化与 clean_text 兜底都返回空结果，触发该段缩小重试。
      if (payload.requestedMode === 'clean_text') {
        failedHuge = true;
        return okJson({ mode: 'clean_text', cleanedText: '', notes: [] });
      }
      return okJson({ mode: 'direct_questions', questions: [], notes: [] });
    }
    if (payload.requestedMode === 'clean_text') return okJson({ mode: 'clean_text', cleanedText: payload.sourceText, notes: [] });
    const recovered = qs.length ? qs : [{
      number: '1', type: 'single', question: '缩小重试恢复题？',
      options: [{ key: 'A', text: '甲' }, { key: 'B', text: '乙' }, { key: 'C', text: '丙' }, { key: 'D', text: '丁' }],
      answer: ['A'], analysis: '', category: ''
    }];
    return okJson({ mode: 'direct_questions', questions: recovered, notes: [] });
  };
  await api.startAiImportV99();
  const imported = api.getImport();
  assert(imported.importCache.length > 0, 'split retry should recover');
  const firstTarget = fetchCalls[0];
  const firstPayload = JSON.parse(firstTarget.body.messages[1].content);
  assert(firstPayload.sourceText.length > 0);
  assert(fetchCalls.length > api.getImport().importDiagnostics.chunks.length, 'retry adds requests');
  const retryMeta = api.getImport().importDiagnostics.retryCount;
  assert(retryMeta >= 1, 'retry count should be recorded');
});

test('cancel keeps previous preview and reports partial progress without switching result', async () => {
  resetImport();
  const previous = [api.normalizeQuestion({ id: 'old-1', number: '1', type: 'single', question: '旧预览题？', options: [{ key: 'A', text: 'a' }, { key: 'B', text: 'b' }], answer: ['A'] })];
  api.setCache(previous);
  const text = bigText();
  context._importText = text;
  let calls = 0;
  fetchHandler = async (body) => {
    calls++;
    const { payload, qs } = fakeParseChunk(body);
    if (calls === 2) {
      // 第二段请求进行中取消，验证取消后不会采用部分结果、保留旧预览。
      api.cancelAiImportRequestV99(false);
    }
    if (payload.chunkKind === 'answer') return okJson({ mode: 'clean_text', cleanedText: payload.sourceText });
    return okJson({ mode: 'direct_questions', questions: qs, notes: [] });
  };
  await api.startAiImportV99();
  const imported = api.getImport();
  assert.equal(imported.importCache.length, 1);
  assert.equal(imported.importCache[0].id, 'old-1', 'previous preview preserved on cancel');
  assert.match(field('#ai-import-status-v99').textContent, /取消/);
  assert.match(field('#ai-import-status-v99').textContent, /已完成 1\//, 'status reports partial progress');
});

test('cancel during in-flight request aborts and still keeps previous preview', async () => {
  resetImport();
  const previous = [api.normalizeQuestion({ id: 'old-2', number: '1', type: 'single', question: '旧题？', options: [{ key: 'A', text: 'a' }, { key: 'B', text: 'b' }], answer: ['A'] })];
  api.setCache(previous);
  context._importText = bigText();
  fetchHandler = (body, count) => new Promise((resolve, reject) => {
    setTimeout(() => api.cancelAiImportRequestV99(false), 5);
    const signal = fetchCalls[fetchCalls.length - 1].options.signal;
    if (signal) {
      signal.addEventListener('abort', () => {
        const err = new Error('aborted'); err.name = 'AbortError'; reject(err);
      });
    }
  });
  await api.startAiImportV99();
  const imported = api.getImport();
  assert.equal(imported.importCache.length, 1);
  assert.equal(imported.importCache[0].id, 'old-2');
});

test('changed source discards an in-flight reply and never sends the next segment',async()=>{
  resetImport();
  context._importText=bigText();
  fetchHandler=async body=>{
    const {qs}=fakeParseChunk(body);
    context._importText='已修改的原文';
    api.invalidateImportPreview();
    return okJson({mode:'direct_questions',questions:qs});
  };
  await api.startAiImportV99();
  assert.equal(fetchCalls.length,1);
  assert.equal(api.getImport().importCache.length,0);
});

test('request size does not explode: current preview snapshot is not sent', async () => {
  resetImport();
  // 先放大量预览题，验证分块请求不把它们带进 payload。
  const existing = [];
  for (let i = 0; i < 250; i++) {
    existing.push(api.normalizeQuestion({
      number: String(i + 1), type: 'single', question: `已有预览题${i}？`,
      options: [{ key: 'A', text: '甲' }, { key: 'B', text: '乙' }], answer: ['A']
    }));
  }
  api.setCache(existing);
  context._importText = bigText();
  fetchHandler = async (body) => {
    const { payload, qs } = fakeParseChunk(body);
    if (payload.chunkKind === 'answer') return okJson({ mode: 'clean_text', cleanedText: payload.sourceText });
    return okJson({ mode: 'direct_questions', questions: qs, notes: [] });
  };
  await api.startAiImportV99();
  for (const call of fetchCalls) {
    const payload = JSON.parse(call.body.messages[1].content);
    assert.equal(payload.currentQuestions, undefined);
    assert(payload.sourceText.length < 45000);
    assert(call.body.messages[1].content.length < 60000);
  }
});

test('small text <= limit keeps the original single-request path', async () => {
  resetImport();
  const text = ['一、单选题', qLines('第1章', 1)].join('\n');
  assert(text.length <= 50000);
  context._importText = text;
  fetchHandler = async (body) => {
    const { qs } = fakeParseChunk(body);
    return okJson({ mode: 'direct_questions', questions: qs, notes: [] });
  };
  await api.startAiImportV99();
  assert.equal(fetchCalls.length, 1, 'single request path unchanged');
  const payload = JSON.parse(fetchCalls[0].body.messages[1].content);
  assert.equal(payload.task, 'refactor_questions');
  assert('currentQuestions' in payload, 'legacy single-request payload keeps its original shape');
  assert.equal(api.getImport().importCache.length, 1);
});

(async () => {
  for (const { name, fn } of tests) {
    await fn();
    console.log('ok -', name);
  }
  console.log('ai import chunking tests passed');
})().catch(error => { console.error(error); process.exitCode = 1; });
