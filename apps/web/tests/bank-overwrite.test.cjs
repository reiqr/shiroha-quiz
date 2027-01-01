const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const source = fs.readFileSync(path.join(__dirname, '..', 'app.js'), 'utf8');

function createHarness(initialStorage = {}) {
  const storageMap = new Map(Object.entries(initialStorage));
  let setItemHook = null;
  let getItemHook = null;
  const localStorage = {
    getItem(k) {
      if (getItemHook) return getItemHook(k, storageMap);
      return storageMap.has(k) ? storageMap.get(k) : null;
    },
    setItem(k, v) {
      if (setItemHook) setItemHook(k, v, storageMap);
      storageMap.set(k, String(v));
    },
    removeItem(k) {
      storageMap.delete(k);
    }
  };
  const fields = new Map();
  function makeEl(selector) {
    return {
      id: selector.startsWith('#') ? selector.slice(1) : '',
      dataset: {},
      style: {},
      value: '',
      hidden: false,
      disabled: false,
      checked: false,
      innerHTML: '',
      textContent: '',
      className: '',
      options: [],
      selectedIndex: 0,
      onchange: null,
      onclick: null,
      classList: { add() {}, remove() {}, contains() { return false; }, toggle() {} },
      setAttribute() {},
      removeAttribute() {},
      closest() { return null; },
      querySelector() { return null; },
      querySelectorAll() { return []; },
      insertAdjacentHTML() {},
      insertAdjacentElement() {},
      insertBefore() {},
      scrollIntoView() {}
    };
  }
  function field(selector) {
    if (!fields.has(selector)) fields.set(selector, makeEl(selector));
    return fields.get(selector);
  }
  const testSource = source.replace(
    /\ninit\(\);\s*\n\}\)\(\);/,
    `
globalThis.testApi = {
  state,
  KEY,
  BANK_OVERWRITE_SNAPSHOT_KEY,
  alignBankOverwriteQuestions,
  previewBankOverwrite,
  effectiveBankOverwriteCounts,
  overwriteBankWithImportedQuestions,
  undoLastBankOverwrite,
  readBankOverwriteSnapshotMeta,
  clearStoredState,
  deleteBanksV32,
  applyNormalizedBackupV378,
  webdavSyncAdapter,
  renderWrongBook,
  toggleFavoriteV27,
  addWrong,
  bookItems,
  clearBook,
  syncImportAppendUiV59,
  getCurrentOverwritePreview,
  setImportCache(arr) { importCache = arr; },
  setMultiBankMeta(meta) { multiBankMetaV1120 = meta; },
  setConfirmedDoubtful(ids) { overwriteConfirmedDoubtfulSet = new Set(ids); },
  getConfirmedDoubtful() { return [...overwriteConfirmedDoubtfulSet]; },
  setActivePractice(p) { practice = p; },
  getActivePractice() { return practice; },
  setActiveExam(e) { exam = e; },
  getActiveExam() { return exam; },
  resetOverwriteUiCache() {
    overwritePreviewCacheKey = '';
    overwritePreviewCache = null;
    overwriteConfirmedDoubtfulSet.clear();
    overwriteDoubtPage = 0;
  },
  resetAllForTest() {
    Object.keys(state).forEach(k => delete state[k]);
    Object.assign(state, blankState());
    practice = { items: [], idx: 0, answered: 0, correct: 0, wrong: 0, start: 0 };
    exam = { items: [], answers: {}, start: 0, timer: null, deadline: 0, submitted: false };
    importCache = [];
    multiBankMetaV1120 = null;
    overwriteConfirmedDoubtfulSet.clear();
    overwritePreviewCacheKey = '';
    overwritePreviewCache = null;
  }
};
confirm = () => true;
alert = () => {};
showNotice = toast = renderAll = () => {};
scheduleMathJaxTypesetV56 = () => {};
})();`
  );
  assert.notEqual(testSource, source, 'Failed to inject testApi into app.js');

  const context = {
    localStorage,
    sessionStorage: { getItem: () => null, setItem() {}, removeItem() {} },
    document: {
      getElementById: (id) => field('#' + id),
      querySelector: field,
      querySelectorAll: () => [],
      createElement: () => makeEl('div')
    },
    window: { addEventListener() {} },
    AbortController,
    Response,
    console,
    URL,
    Blob,
    TextEncoder,
    TextDecoder,
    btoa,
    setTimeout,
    clearTimeout,
    clearInterval: () => {},
    Event,
    crypto: require('node:crypto').webcrypto,
    location: { origin: 'https://reiqr.github.io', href: 'https://reiqr.github.io/shiroha-quiz' },
    fetch: () => Promise.reject(new Error('unused'))
  };
  vm.createContext(context);
  vm.runInContext(testSource, context, { filename: 'app.js' });
  return {
    api: context.testApi,
    field,
    storageMap,
    setSetItemHook(fn) { setItemHook = fn; },
    setGetItemHook(fn) { getItemHook = fn; }
  };
}

function makeQ(overrides = {}) {
  return {
    id: overrides.id || 'q_' + Math.random().toString(36).slice(2, 8),
    number: overrides.number != null ? String(overrides.number) : '1',
    type: overrides.type || 'single',
    question: overrides.question || '默认题干',
    options: overrides.options || [
      { key: 'A', text: '选项一' },
      { key: 'B', text: '选项二' }
    ],
    answer: overrides.answer || ['A'],
    blankAnswers: overrides.blankAnswers || [],
    clozeItems: overrides.clozeItems || [],
    analysis: overrides.analysis || '',
    category: overrides.category || '',
    images: overrides.images || [],
    importChapterTitle: overrides.importChapterTitle || '',
    chapterId: overrides.chapterId || '',
    inkStrokes: overrides.inkStrokes || []
  };
}

function seedBank(api, opts = {}) {
  const bankId = opts.id || 'bank_1';
  const bank = {
    id: bankId,
    name: opts.name || '测试题库',
    groupName: opts.groupName || '默认',
    createdAt: '2026-01-01T00:00:00.000Z',
    updatedAt: '2026-01-01T00:00:00.000Z',
    chapters: opts.chapters || [],
    questions: opts.questions || [],
    practicedIds: opts.practicedIds || [],
    studyNotes: opts.studyNotes || undefined,
    recallV1: opts.recallV1 || undefined,
    slashed: opts.slashed || undefined
  };
  api.state.banks.push(bank);
  if (!api.state.activeBankId) api.state.activeBankId = bankId;
  return bank;
}

function runTest(name, fn) {
  fn();
  console.log('ok - ' + name);
}
function plain(v) {
  return JSON.parse(JSON.stringify(v));
}

// 1. Exact stem + reorder matching & changedContentCount
runTest('exact stem reorder matches confidently even when answer/analysis corrected', () => {
  const { api } = createHarness();
  const oldQs = [
    makeQ({ id: 'o1', number: '1', question: 'Java中哪个关键字用于继承？', answer: ['A'], analysis: '旧解析1' }),
    makeQ({ id: 'o2', number: '2', question: 'HTTP 默认端口是多少？', answer: ['B'], analysis: '旧解析2' })
  ];
  const newQs = [
    makeQ({ id: 'n2', number: '1', question: 'HTTP 默认端口是多少？', answer: ['B'], analysis: '旧解析2' }),
    makeQ({ id: 'n1', number: '2', question: 'Java中哪个关键字用于继承？', answer: ['B'], analysis: '新解析1' })
  ];
  const preview = api.previewBankOverwrite(oldQs, newQs);
  assert.equal(preview.confidentCount, 2);
  assert.equal(preview.doubtfulItems.length, 0);
  assert.equal(preview.newOnlyCount, 0);
  assert.equal(preview.unmatchedOldCount, 0);
  assert.equal(preview.changedContentCount, 1);
  assert.equal(preview.matches[0].oldIndex, 1);
  assert.equal(preview.matches[1].oldIndex, 0);
});

// 2. Fuzzy stem (>= 0.80) + NEGATION_CHANGED doubt
runTest('fuzzy stem and negation difference are flagged doubtful', () => {
  const { api } = createHarness();
  const oldQs = [
    makeQ({ id: 'o1', question: '下列关于多线程同步机制的描述正确的是' })
  ];
  const newQs = [
    makeQ({ id: 'n1', question: '下列关于多线程同步机制的描述不正确的是' })
  ];
  const preview = api.previewBankOverwrite(oldQs, newQs);
  assert.equal(preview.confidentCount, 0);
  assert.equal(preview.doubtfulItems.length, 1);
  const reasons = preview.doubtfulItems[0].reasons;
  assert.ok(reasons.includes('STEM_CHANGED'));
  assert.ok(reasons.includes('NEGATION_CHANGED'));
});

// 3. OPTIONS_CHANGED, TYPE_CHANGED, DUPLICATE_STEM (incl 1-char), IMAGE_REVIEW (q & option), strict STEM_CHANGED
runTest('options, type, duplicate stem, short duplicate, image review, and casing changes require confirmation', () => {
  const { api } = createHarness();
  // OPTIONS_CHANGED
  let p = api.previewBankOverwrite(
    [makeQ({ question: '题干相同一', options: [{ key: 'A', text: '旧A' }, { key: 'B', text: '旧B' }] })],
    [makeQ({ question: '题干相同一', options: [{ key: 'A', text: '新A' }, { key: 'B', text: '旧B' }] })]
  );
  assert.ok(p.doubtfulItems[0].reasons.includes('OPTIONS_CHANGED'));

  // TYPE_CHANGED
  p = api.previewBankOverwrite(
    [makeQ({ type: 'single', question: '题干相同二' })],
    [makeQ({ type: 'multiple', question: '题干相同二' })]
  );
  assert.ok(p.doubtfulItems[0].reasons.includes('TYPE_CHANGED'));

  // DUPLICATE_STEM including 1-char short duplicates
  p = api.previewBankOverwrite(
    [makeQ({ id: 'o1', question: '甲' }), makeQ({ id: 'o2', question: '甲' })],
    [makeQ({ id: 'n1', question: '甲' })]
  );
  assert.equal(p.doubtfulItems.length, 1);
  assert.ok(p.doubtfulItems[0].reasons.includes('DUPLICATE_STEM'));

  // IMAGE_REVIEW on question images
  p = api.previewBankOverwrite(
    [makeQ({ question: '看图选答案', images: [{ id: 'img1', dataUrl: 'data:image/png;base64,a' }] })],
    [makeQ({ question: '看图选答案', images: [{ id: 'img2', dataUrl: 'data:image/png;base64,b' }] })]
  );
  assert.ok(p.doubtfulItems[0].reasons.includes('IMAGE_REVIEW'));

  // IMAGE_REVIEW on option images
  p = api.previewBankOverwrite(
    [makeQ({ question: '图文选项题', options: [{ key: 'A', text: '图A', images: [{ dataUrl: 'data:image/png;base64,x' }] }] })],
    [makeQ({ question: '图文选项题', options: [{ key: 'A', text: '图A', images: [] }] })]
  );
  assert.ok(p.doubtfulItems[0].reasons.includes('IMAGE_REVIEW'));

  // Strict STEM_CHANGED on casing/whitespace
  p = api.previewBankOverwrite(
    [makeQ({ question: 'HTML 是什么' })],
    [makeQ({ question: 'html是什么' })]
  );
  assert.equal(p.confidentCount, 0);
  assert.ok(p.doubtfulItems[0].reasons.includes('STEM_CHANGED'));
});

// 4. Unique-number fallback (>= 0.45) and rejection when number duplicated
runTest('same unique number fallback works only when number is unique and similarity >= 0.45', () => {
  const { api } = createHarness();
  const oldQs = [
    makeQ({ number: '10', question: '关于数据库事务隔离级别脏读幻读问题说明' }),
    makeQ({ number: '20', question: '关于操作系统进程调度算法时间片轮转' }),
    makeQ({ number: '20', question: '关于计算机网络TCP三次握手状态机' })
  ];
  const newQs = [
    makeQ({ number: '10', question: '数据库事务隔离级别与脏读概念辨析' }),
    makeQ({ number: '20', question: '关于操作系统进程调度时间片轮转新题' })
  ];
  const p = api.previewBankOverwrite(oldQs, newQs);
  assert.equal(p.matches[0].oldIndex, 0);
  assert.ok(p.doubtfulItems.some(d => d.newIndex === 0 && d.reasons.includes('STEM_CHANGED')));
  // Duplicate number '20' matches via Pass 2 fuzzy if >= 0.80, NOT via Pass 3 number fallback if < 0.80
  const lowSimNew = [
    makeQ({ number: '20', question: '操作系统进程调度时间片相关说法' })
  ];
  const p2 = api.previewBankOverwrite(oldQs, lowSimNew);
  assert.equal(p2.matches[0], null);
});

// 5. Many similar questions keep 1-to-1 uniqueness without auto-confirm
runTest('many similar questions remain 1-to-1 and require confirmation', () => {
  const { api } = createHarness();
  const oldQs = Array.from({ length: 12 }, (_, i) =>
    makeQ({ id: 'o' + i, number: String(i + 1), question: `第${i + 1}组关于软件工程测试方法的标准描述` })
  );
  const newQs = Array.from({ length: 12 }, (_, i) =>
    makeQ({ id: 'n' + i, number: String(i + 1), question: `第${i + 1}组关于软件工程测试方法的修正描述` })
  );
  const p = api.previewBankOverwrite(oldQs, newQs);
  assert.equal(p.confidentCount, 0);
  assert.equal(p.doubtfulItems.length, 12);
  const usedOld = new Set(p.matches.map(m => m.oldIndex));
  assert.equal(usedOld.size, 12);
});

// 6. Effective preview counts depend on per-question confirmations
runTest('effectiveBankOverwriteCounts updates dynamically with confirmations', () => {
  const { api } = createHarness();
  const oldQs = [
    makeQ({ id: 'o1', question: '完全一致题目一' }),
    makeQ({ id: 'o2', question: '下列选项说法正确的是关于线程' }),
    makeQ({ id: 'o3', question: '旧库独有题目' })
  ];
  const newQs = [
    makeQ({ id: 'n1', question: '完全一致题目一' }),
    makeQ({ id: 'n2', question: '下列选项说法不正确的是关于线程' }),
    makeQ({ id: 'n3', question: '新库独有题目' })
  ];
  const p = api.previewBankOverwrite(oldQs, newQs);
  assert.deepEqual(plain(api.effectiveBankOverwriteCounts(p, [])), {
    confirmedDoubtfulCount: 0,
    effectiveMatchedCount: 1,
    effectiveAddedCount: 2,
    effectiveUnmatchedOldCount: 2
  });
  assert.deepEqual(plain(api.effectiveBankOverwriteCounts(p, [1])), {
    confirmedDoubtfulCount: 1,
    effectiveMatchedCount: 2,
    effectiveAddedCount: 1,
    effectiveUnmatchedOldCount: 1
  });
});

// 7. Strict identity isolation: unconfirmed imported JSON carrying old IDs CANNOT reattach old data
runTest('imported JSON carrying old IDs cannot reattach unconfirmed wrong/favorites/notes/recall', () => {
  const { api } = createHarness();
  const oldQ = makeQ({ id: 'legacy_q1', question: '原题干：下列说法正确的是操作系统', answer: ['A'] });
  seedBank(api, {
    id: 'b1',
    questions: [oldQ],
    studyNotes: { legacy_q1: { text: '我的私密笔记', reasons: [], excerpts: [] } },
    recallV1: { legacy_q1: { reviews: [[1700000000000, 3]] } },
    slashed: { legacy_q1: 1700000000000 },
    practicedIds: ['legacy_q1']
  });
  api.state.wrongBook.b1 = [{ id: 'legacy_q1', wrongCount: 2, rightCount: 0, status: '未掌握', lastWrongAt: '2026-12-01T00:00:00.000Z' }];
  api.state.favorites.b1 = ['legacy_q1'];

  // Incoming question has SAME id 'legacy_q1' but is a doubtful negation change, NOT confirmed
  const incoming = makeQ({ id: 'legacy_q1', question: '原题干：下列说法不正确的是操作系统', answer: ['B'] });
  const outcome = api.overwriteBankWithImportedQuestions({
    bankId: 'b1',
    newQuestions: [incoming],
    keepUnmatchedEntries: false,
    confirmedDoubtfulIndexes: []
  });
  assert.equal(outcome.ok, true);
  assert.equal(outcome.summary.alignedCount, 0);
  assert.equal(outcome.summary.skippedDoubtfulCount, 1);
  const savedQ = api.state.banks[0].questions[0];
  assert.notEqual(savedQ.id, 'legacy_q1', 'Unconfirmed question must receive a fresh ID');
  assert.equal(api.state.wrongBook.b1.length, 0);
  assert.equal(api.state.favorites.b1.length, 0);
  assert.deepEqual(plain(api.state.banks[0].studyNotes), {});
  assert.deepEqual(plain(api.state.banks[0].recallV1), {});
  assert.deepEqual(plain(api.state.banks[0].slashed), {});
  assert.deepEqual(plain(api.state.banks[0].practicedIds), []);
});

// 8. Full learning data preservation + recall preserved on analysis-only edit & reset on stem/image edit + chapter ID reuse + inkStrokes
runTest('overwrite preserves learning data, reuses unique chapter IDs, preserves recall on analysis-only edit and resets on image change', () => {
  const { api } = createHarness();
  const q1 = makeQ({
    id: 'q1',
    question: '分析修改题',
    analysis: '旧解析',
    chapterId: 'ch_old_1',
    inkStrokes: [{ x: 1, y: 2 }]
  });
  const q2 = makeQ({
    id: 'q2',
    question: '配图更换题',
    images: [{ id: 'img1', dataUrl: 'data:image/png;base64,old' }],
    chapterId: 'ch_old_2'
  });
  const q3 = makeQ({
    id: 'q3',
    question: '存疑确认题：线程安全指的是',
    chapterId: 'ch_old_1'
  });
  seedBank(api, {
    id: 'b1',
    chapters: [{ id: 'ch_old_1', title: '第一章' }, { id: 'ch_old_2', title: '第二章' }],
    questions: [q1, q2, q3],
    practicedIds: ['q1', 'q2', 'q3'],
    studyNotes: {
      q1: { text: '笔记1', reasons: ['粗心'], excerpts: [] },
      q3: { text: '笔记3', reasons: [], excerpts: [] }
    },
    recallV1: {
      q1: { reviews: [[1700000000000, 3]] },
      q2: { reviews: [[1700000000000, 4]] }
    },
    slashed: { q1: 1700000000000 }
  });
  api.state.wrongBook.b1 = [
    { id: 'q1', wrongCount: 3, rightCount: 1, status: '复习中', nativeQuestion: q1 }
  ];
  api.state.favorites.b1 = ['q1', 'q3'];
  api.state.crossPlatformMeta.favoriteQuestions.b1 = {
    q1: { favoritedAt: 1000, question: q1 },
    q3: { favoritedAt: 2000, question: q3 }
  };

  const incoming = [
    makeQ({ id: 'new_a', question: '分析修改题', analysis: '全新修正解析', importChapterTitle: '第一章', inkStrokes: [{ x: 7, y: 8 }] }),
    makeQ({
      id: 'new_b',
      question: '配图更换题',
      images: [{ id: 'img2', dataUrl: 'data:image/png;base64,new' }],
      importChapterTitle: '第二章'
    }),
    makeQ({ id: 'new_c', question: '存疑确认题：线程安全一般指的是', importChapterTitle: '第一章' })
  ];
  const outcome = api.overwriteBankWithImportedQuestions({
    bankId: 'b1',
    newQuestions: incoming,
    keepUnmatchedEntries: true,
    confirmedDoubtfulIndexes: [1, 2]
  });
  assert.equal(outcome.ok, true);
  assert.equal(outcome.summary.alignedCount, 3);
  assert.equal(outcome.summary.confirmedDoubtfulCount, 2);

  const bank = api.state.banks[0];
  assert.equal(bank.chapters.find(c => c.title === '第一章').id, 'ch_old_1');
  assert.equal(bank.chapters.find(c => c.title === '第二章').id, 'ch_old_2');
  assert.equal(bank.questions[0].id, 'q1');
  assert.equal(bank.questions[0].analysis, '全新修正解析');
  assert.deepEqual(plain(bank.questions[0].inkStrokes), [{ x: 1, y: 2 }]);
  assert.equal(bank.questions[0].chapterId, 'ch_old_1');
  assert.equal(bank.studyNotes.q1.text, '笔记1');
  assert.equal(bank.studyNotes.q3.text, '笔记3');
  assert.ok(bank.recallV1.q1, 'Analysis-only change must preserve recallV1');
  assert.equal(bank.recallV1.q2, undefined, 'Image change must reset recallV1');
  assert.equal(bank.slashed.q1, 1700000000000);
  assert.deepEqual(plain(bank.practicedIds).sort(), ['q1', 'q2', 'q3']);
  assert.equal(api.state.wrongBook.b1[0].nativeQuestion.analysis, '全新修正解析');
  assert.equal(api.state.crossPlatformMeta.favoriteQuestions.b1.q1.question.analysis, '全新修正解析');
});

// 9. keepUnmatchedEntries true vs false, snapshot visibility in renderWrongBook/bookItems, cross-bank ID isolation
runTest('keepUnmatchedEntries retains snapshot entries without polluting bank.questions and keeps other banks isolated', () => {
  const { api, field } = createHarness();
  const sharedId = 'same_id_1';
  const qKeep = makeQ({ id: sharedId, question: '将被删掉的旧错题' });
  const qFav = makeQ({ id: 'old_fav_only', question: '将被删掉的旧收藏' });
  seedBank(api, { id: 'b1', name: '库一', questions: [qKeep, qFav] });
  seedBank(api, { id: 'b2', name: '库二', questions: [makeQ({ id: sharedId, question: '库二同名ID题' })] });
  api.state.wrongBook.b1 = [{ id: sharedId, wrongCount: 2, rightCount: 0, status: '未掌握' }];
  api.state.wrongBook.b2 = [{ id: sharedId, wrongCount: 5, rightCount: 0, status: '未掌握' }];
  api.state.favorites.b1 = ['old_fav_only'];

  const outcome = api.overwriteBankWithImportedQuestions({
    bankId: 'b1',
    newQuestions: [makeQ({ id: 'fresh_1', question: '全新不相关题' })],
    keepUnmatchedEntries: true
  });
  assert.equal(outcome.ok, true);
  assert.equal(api.state.banks[0].questions.length, 1);
  assert.equal(api.state.wrongBook.b1.length, 1);
  assert.equal(api.state.wrongBook.b1[0].nativeQuestion.question, '将被删掉的旧错题');
  assert.equal(api.state.favorites.b1.length, 1);
  assert.equal(api.state.crossPlatformMeta.favoriteQuestions.b1.old_fav_only.question.question, '将被删掉的旧收藏');
  // Other bank untouched
  assert.equal(api.state.wrongBook.b2[0].wrongCount, 5);
  assert.equal(api.state.banks[1].questions[0].question, '库二同名ID题');

  // Verify wrongbook and favorites UI/helpers see retained unmatched entries
  api.state.activeBankId = 'b1';
  field('#wrongbook-scope').value = 'bank';
  field('#wrongbook-bank').value = 'b1';
  field('#favorites-scope').value = 'bank';
  field('#favorites-bank').value = 'b1';
  field('#wrong-status-filter').value = 'all';
  api.renderWrongBook();
  assert.match(field('#wrongbook-list').innerHTML, /将被删掉的旧错题/);
  assert.match(field('#wrongbook-list').innerHTML, /原题已从题库移除/);
  const wrongItems = api.bookItems('wrongbook');
  assert.ok(wrongItems.some(i => i.bankId === 'b1' && i.question.id === sharedId));
  const favItems = api.bookItems('favorites');
  assert.ok(favItems.some(i => i.bankId === 'b1' && i.question.id === 'old_fav_only'));
  // clearBook can clear retained unmatched entries too
  api.clearBook('favorites');
  assert.equal(api.state.favorites.b1.length, 0);

  // Now verify keepUnmatchedEntries = false removes them
  const o2 = api.overwriteBankWithImportedQuestions({
    bankId: 'b1',
    newQuestions: [makeQ({ id: 'fresh_2', question: '又一道全新题' })],
    keepUnmatchedEntries: false
  });
  assert.equal(o2.ok, true);
  assert.equal(o2.summary.removedUnmatchedWrongCount, 1);
  assert.equal(api.state.wrongBook.b1.length, 0);
  assert.equal(api.state.wrongBook.b2.length, 1);
});

runTest('retained questions survive transfer even after the source list is cleared', () => {
  const {api,field}=createHarness();
  const a=makeQ({id:'a',question:'旧错题'}),b=makeQ({id:'b',question:'旧收藏'});
  seedBank(api,{id:'b1',questions:[a,b]});
  api.state.wrongBook.b1=[{id:'a'}];
  api.state.favorites.b1=['b'];
  for(const page of ['wrongbook','favorites']){
    field('#'+page+'-scope').value='bank';
    field('#'+page+'-bank').value='b1';
  }
  assert.ok(api.overwriteBankWithImportedQuestions({bankId:'b1',newQuestions:[makeQ({question:'全新题目'})]}).ok);
  const [wrong]=api.bookItems('wrongbook'),[fav]=api.bookItems('favorites');
  assert.ok(wrong.retained && fav.retained);
  api.toggleFavoriteV27('a','b1',wrong.question);
  api.addWrong('b','b1',true,fav.question);
  api.toggleFavoriteV27('b','b1');
  api.state.wrongBook.b1=api.state.wrongBook.b1.filter(e=>e.id!=='a');
  assert.equal(api.bookItems('favorites')[0].question.question,'旧错题');
  assert.equal(api.bookItems('wrongbook')[0].question.question,'旧收藏');
});

runTest('doubt preview shows both options, the entire stem and inline pictures', () => {
  const {api,field}=createHarness();
  const stem='较长的题干'.repeat(30)+'末尾信息';
  const pic='![配图](data:image/png;base64,YWJj)';
  seedBank(api,{id:'b1',questions:[makeQ({question:stem,options:[{key:'A',text:'苹果'}]})]});
  api.setImportCache([makeQ({question:stem,options:[{key:'A',text:'梨子'+pic}]})]);
  field('#import-save-mode-v59').value='overwrite';
  field('#import-target-bank-v59').value='b1';
  api.syncImportAppendUiV59();
  const html=field('#import-overwrite-panel').innerHTML;
  for(const part of ['末尾信息','苹果','梨子','请人工核对配图','<img'])assert.ok(html.includes(part),part);
});

// 10. Empty import / missing bank rejection with zero mutation
runTest('refuses empty import and missing bank without modifying state', () => {
  const { api } = createHarness();
  seedBank(api, { id: 'b1', questions: [makeQ({ id: 'q1', question: '原题' })] });
  assert.deepEqual(plain(api.overwriteBankWithImportedQuestions({ bankId: 'b1', newQuestions: [] })), { ok: false, reason: 'EMPTY_QUESTIONS' });
  assert.deepEqual(plain(api.overwriteBankWithImportedQuestions({ bankId: 'missing', newQuestions: [makeQ()] })), { ok: false, reason: 'BANK_NOT_FOUND' });
  assert.equal(api.state.banks[0].questions[0].question, '原题');
});

// 11. SNAPSHOT_FAILED aborts cleanly with zero mutation
runTest('aborts cleanly without mutating state when snapshot write fails', () => {
  const h = createHarness();
  const { api } = h;
  seedBank(api, { id: 'b1', questions: [makeQ({ id: 'q1', question: '原题不动' })] });
  h.setSetItemHook((k) => {
    if (k === api.BANK_OVERWRITE_SNAPSHOT_KEY) throw new Error('QuotaExceededError');
  });
  const outcome = api.overwriteBankWithImportedQuestions({
    bankId: 'b1',
    newQuestions: [makeQ({ id: 'n1', question: '新题不应写入' })]
  });
  assert.equal(outcome.ok, false);
  assert.equal(outcome.reason, 'SNAPSHOT_FAILED');
  assert.equal(api.state.banks[0].questions[0].question, '原题不动');
});

// 12. SAVE_FAILED rolls back state and restores previous snapshot
runTest('rolls back state and restores previous snapshot when state save fails', () => {
  const h = createHarness();
  const { api, storageMap } = h;
  seedBank(api, { id: 'b1', questions: [makeQ({ id: 'q1', question: '旧题版本A' })] });
  // Create an initial valid snapshot via first overwrite
  assert.equal(api.overwriteBankWithImportedQuestions({
    bankId: 'b1',
    newQuestions: [makeQ({ id: 'q2', question: '旧题版本B' })]
  }).ok, true);
  const prevSnapRaw = storageMap.get(api.BANK_OVERWRITE_SNAPSHOT_KEY);
  assert.ok(prevSnapRaw);

  h.setSetItemHook((k) => {
    if (k === api.KEY) {
      const err = new Error('disk full');
      err.name = 'QuotaExceededError';
      throw err;
    }
  });
  const outcome = api.overwriteBankWithImportedQuestions({
    bankId: 'b1',
    newQuestions: [makeQ({ id: 'q3', question: '不应生效版本C' })]
  });
  assert.equal(outcome.ok, false);
  assert.equal(outcome.reason, 'SAVE_FAILED');
  assert.equal(api.state.banks[0].questions[0].question, '旧题版本B');
  assert.equal(storageMap.get(api.BANK_OVERWRITE_SNAPSHOT_KEY), prevSnapRaw);
});

// 13. undoLastBankOverwrite restores bank + wrong + favorites + notes + recall + slashed + practicedIds + progress + trails + savedRound WITHOUT touching other banks or records
runTest('undo restores only target bank data and preserves other banks and history records', () => {
  const h = createHarness();
  const { api, storageMap } = h;
  const b1q = makeQ({ id: 'b1q1', question: '库一原题' });
  const b2q = makeQ({ id: 'b2q1', question: '库二原题' });
  seedBank(api, {
    id: 'b1',
    name: '库一',
    questions: [b1q],
    practicedIds: ['b1q1'],
    studyNotes: { b1q1: { text: '原笔记', reasons: [], excerpts: [] } },
    recallV1: { b1q1: { reviews: [[1700000000000, 3]] } },
    slashed: { b1q1: 123 }
  });
  seedBank(api, { id: 'b2', name: '库二', questions: [b2q] });
  api.state.wrongBook.b1 = [{ id: 'b1q1', wrongCount: 4, rightCount: 0, status: '未掌握' }];
  api.state.wrongBook.b2 = [{ id: 'b2q1', wrongCount: 2, rightCount: 0, status: '未掌握' }];
  api.state.favorites.b1 = ['b1q1'];
  api.state.favorites.b2 = ['b2q1'];
  api.state.settings.practiceProgressV58916 = {
    '["bank","b1","all","all"]': { scopeType: 'bank', scopeValue: 'b1', nextSessionKey: 'b1#b1q1', nextIndex: 0 },
    '["bank","b2","all","all"]': { scopeType: 'bank', scopeValue: 'b2', nextSessionKey: 'b2#b2q1', nextIndex: 0 }
  };
  api.state.sequenceTrails = {
    t_b1: { records: ['rec1'], cursor: 'b1#b1q1', drafts: {}, orders: {}, bankIds: ['b1'] },
    t_b2: { records: [], cursor: 'b2#b2q1', drafts: {}, orders: {}, bankIds: ['b2'] }
  };
  api.state.savedRound = { roundId: 'r1', refs: [{ bankId: 'b1', id: 'b1q1', key: 'b1#b1q1' }], idx: 0, times: [], details: [] };
  api.state.records = [{ id: 'rec1', mode: '练习', bankId: 'b1', total: 1, correct: 0 }];

  const out = api.overwriteBankWithImportedQuestions({
    bankId: 'b1',
    newQuestions: [makeQ({ id: 'new_only', question: '完全替换的新题' })],
    keepUnmatchedEntries: false
  });
  assert.equal(out.ok, true);
  assert.equal(api.state.wrongBook.b1.length, 0);
  assert.equal(api.state.savedRound, undefined);

  // Simulate edits to bank 2 and records AFTER overwrite — undo must NOT revert them!
  api.state.wrongBook.b2[0].wrongCount = 9;
  api.state.records.push({ id: 'rec2', mode: '练习', bankId: 'b1', total: 1, correct: 1 });
  api.state.settings.practiceProgressV58916['["bank","b2","all","all"]'].nextIndex = 7;

  assert.equal(api.undoLastBankOverwrite(), true);
  assert.equal(api.state.banks[0].questions[0].id, 'b1q1');
  assert.equal(api.state.wrongBook.b1[0].wrongCount, 4);
  assert.deepEqual(plain(api.state.favorites.b1), ['b1q1']);
  assert.equal(api.state.banks[0].studyNotes.b1q1.text, '原笔记');
  assert.ok(api.state.banks[0].recallV1.b1q1);
  assert.equal(api.state.banks[0].slashed.b1q1, 123);
  assert.deepEqual(plain(api.state.banks[0].practicedIds), ['b1q1']);
  assert.equal(api.state.settings.practiceProgressV58916['["bank","b1","all","all"]'].nextSessionKey, 'b1#b1q1');
  assert.ok(api.state.sequenceTrails.t_b1);
  assert.equal(api.state.savedRound.roundId, 'r1');

  // Other bank & records preserved
  assert.equal(api.state.wrongBook.b2[0].wrongCount, 9);
  assert.equal(api.state.records.length, 2);
  assert.equal(api.state.settings.practiceProgressV58916['["bank","b2","all","all"]'].nextIndex, 7);
  assert.equal(storageMap.has(api.BANK_OVERWRITE_SNAPSHOT_KEY), false);
});

// 14. Snapshot persists across reload, tampered digest returns false, only latest overwrite is undoable
runTest('snapshot persists across reload, tampered digest fails safely, and only latest is undoable', () => {
  const h1 = createHarness();
  seedBank(h1.api, { id: 'b1', questions: [makeQ({ id: 'q1', question: 'V1题' })] });
  assert.equal(h1.api.overwriteBankWithImportedQuestions({
    bankId: 'b1',
    newQuestions: [makeQ({ id: 'q2', question: 'V2题' })]
  }).ok, true);
  assert.equal(h1.api.overwriteBankWithImportedQuestions({
    bankId: 'b1',
    newQuestions: [makeQ({ id: 'q3', question: 'V3题' })]
  }).ok, true);

  // Fresh instance reading persisted storage
  const persisted = Object.fromEntries(h1.storageMap.entries());
  const h2 = createHarness(persisted);
  assert.ok(h2.api.readBankOverwriteSnapshotMeta());
  assert.equal(h2.api.undoLastBankOverwrite(), true);
  assert.equal(h2.api.state.banks[0].questions[0].question, 'V2题');
  assert.equal(h2.api.undoLastBankOverwrite(), false);

  // Tampered digest must return false without mutating bank
  h2.api.overwriteBankWithImportedQuestions({
    bankId: 'b1',
    newQuestions: [makeQ({ id: 'q4', question: 'V4题' })]
  });
  const wrapper = JSON.parse(h2.storageMap.get(h2.api.BANK_OVERWRITE_SNAPSHOT_KEY));
  wrapper.digest = '00000000';
  h2.storageMap.set(h2.api.BANK_OVERWRITE_SNAPSHOT_KEY, JSON.stringify(wrapper));
  assert.equal(h2.api.readBankOverwriteSnapshotMeta(), null);
  assert.equal(h2.api.undoLastBankOverwrite(), false);
  assert.equal(h2.api.state.banks[0].questions[0].question, 'V4题');
});

// 15. Snapshot cleared on deleteBanksV32, overwrite backup restore, and clearStoredState
runTest('snapshot is cleared on bank delete, overwrite backup restore, and clearStoredState', () => {
  const { api, storageMap } = createHarness();
  seedBank(api, { id: 'b1', questions: [makeQ({ id: 'q1', question: '库一题' })] });
  seedBank(api, { id: 'b2', questions: [makeQ({ id: 'q2', question: '库二题' })] });
  api.overwriteBankWithImportedQuestions({ bankId: 'b1', newQuestions: [makeQ({ id: 'n1', question: '新1' })] });
  assert.ok(storageMap.has(api.BANK_OVERWRITE_SNAPSHOT_KEY));
  api.deleteBanksV32(['b1']);
  assert.equal(storageMap.has(api.BANK_OVERWRITE_SNAPSHOT_KEY), false);

  api.overwriteBankWithImportedQuestions({ bankId: 'b2', newQuestions: [makeQ({ id: 'n2', question: '新2' })] });
  assert.ok(storageMap.has(api.BANK_OVERWRITE_SNAPSHOT_KEY));
  api.applyNormalizedBackupV378({
    banks: [{ id: 'b3', name: '恢复库', questions: [makeQ({ id: 'q3', question: '恢复题' })] }],
    wrongBook: {},
    favorites: {},
    records: [],
    settings: {},
    hasWebSettings: false,
    crossPlatformMeta: { favoriteQuestions: {} }
  }, 'overwrite');
  assert.equal(storageMap.has(api.BANK_OVERWRITE_SNAPSHOT_KEY), false);

  api.overwriteBankWithImportedQuestions({ bankId: 'b3', newQuestions: [makeQ({ id: 'n3', question: '新3' })] });
  assert.ok(storageMap.has(api.BANK_OVERWRITE_SNAPSHOT_KEY));
  api.clearStoredState();
  assert.equal(storageMap.has(api.BANK_OVERWRITE_SNAPSHOT_KEY), false);
});

// 16. UI target-bank switch clears confirmedDoubtfulSet; multi-bank JSON resets mode out of overwrite
runTest('UI target switch clears confirmations and multi-bank JSON resets overwrite mode', () => {
  const { api, field } = createHarness();
  seedBank(api, { id: 'b1', questions: [makeQ({ id: 'q1', question: '下列描述正确的是网络协议' })] });
  seedBank(api, { id: 'b2', questions: [makeQ({ id: 'q2', question: '另一套题库的题目' })] });
  api.setImportCache([makeQ({ id: 'n1', question: '下列描述不正确的是网络协议' })]);

  const modeEl = field('#import-save-mode-v59');
  const targetEl = field('#import-target-bank-v59');
  modeEl.value = 'overwrite';
  targetEl.value = 'b1';
  api.syncImportAppendUiV59();
  api.setConfirmedDoubtful([0]);
  assert.deepEqual(plain(api.getConfirmedDoubtful()), [0]);

  // Changing target bank clears previous confirmations
  targetEl.value = 'b2';
  api.syncImportAppendUiV59();
  assert.deepEqual(plain(api.getConfirmedDoubtful()), []);

  // Multi-bank JSON resets mode out of overwrite
  api.setMultiBankMeta({ banks: [{ name: 'A', selected: true }], owner: new Map() });
  modeEl.value = 'overwrite';
  api.syncImportAppendUiV59();
  assert.equal(modeEl.value, 'new');
});

// 17. WebDAV per-bank sync clears snapshot only when the snapshotted bank is replaced/removed
runTest('webdavSyncAdapter commit clears overwrite snapshot only when target bank changes', () => {
  const { api, storageMap } = createHarness();
  seedBank(api, { id: 'b1', name: '库一', questions: [makeQ({ id: 'q1', question: '库一题A' })] });
  seedBank(api, { id: 'b2', name: '库二', questions: [makeQ({ id: 'q2', question: '库二题A' })] });
  assert.equal(api.overwriteBankWithImportedQuestions({
    bankId: 'b1',
    newQuestions: [makeQ({ id: 'n1', question: '库一题B' })]
  }).ok, true);
  assert.ok(storageMap.has(api.BANK_OVERWRITE_SNAPSHOT_KEY));

  const adapter = api.webdavSyncAdapter();
  const [bank1, bank2] = api.state.banks;
  // Syncing unrelated bank b2 preserves b1's overwrite snapshot
  adapter.commit({ banks: [bank1, { ...bank2, updatedAt: '2026-12-30T00:00:00.000Z' }] });
  assert.ok(storageMap.has(api.BANK_OVERWRITE_SNAPSHOT_KEY));

  // Syncing/replacing b1 clears b1's overwrite snapshot
  adapter.commit({ banks: [{ ...bank1, updatedAt: '2026-12-30T00:01:00.000Z' }, api.state.banks[1]] });
  assert.equal(storageMap.has(api.BANK_OVERWRITE_SNAPSHOT_KEY), false);
});

console.log('All bank overwrite tests passed');
