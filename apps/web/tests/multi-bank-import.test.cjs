const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const source = fs.readFileSync(path.join(__dirname, '..', 'app.js'), 'utf8');
const testSource = source.replace(/\ninit\(\);\s*\n\}\)\(\);/,
  '\nglobalThis.testApi={multiBankEntriesV1120,multiBankDisplayNameV1120,multiBankGroupNameV1120,splitMultiBankRowsV1120,stripMultiBankTagsV1120,attachMultiBankIndexV1120,MULTI_BANK_INDEX_V1120};\n})();');
assert.notEqual(testSource, source);
const context = {
  localStorage: { getItem: () => null }, sessionStorage: { getItem: () => null },
  document: { getElementById: () => ({}), querySelector: () => null, querySelectorAll: () => [] },
  window: {}, console, URL, Blob, TextDecoder, btoa, setTimeout, clearTimeout, Event,
  crypto: require('node:crypto').webcrypto,
  location: { origin: 'https://reiqr.github.io', href: 'https://reiqr.github.io/shiroha-quiz' },
  fetch: () => Promise.reject(new Error('unused')),
};
vm.createContext(context);
vm.runInContext(testSource, context, { filename: 'app.js' });
const api = context.testApi;

const bankA = { name: '线性代数', questions: [{ type: 'blank', question: 'A1', answer: ['1'] }] };
const bankB = { name: '大学物理CⅠ', groupName: '期末', questions: [{ type: 'single', question: 'B1', options: [{ key: 'A', text: 'x' }], answer: ['A'] }] };

// A plain question array must not be mistaken for a bank collection.
assert.equal(api.multiBankEntriesV1120([{ type: 'single', question: 'q', options: [], answer: [] }]), null);
assert.equal(api.multiBankEntriesV1120({ questions: [{}] }), null);
assert.equal(api.multiBankEntriesV1120({ name: 'x' }), null);
// Objects with a banks array and arrays of bank objects are collections.
assert.equal(api.multiBankEntriesV1120({ banks: [bankA, bankB] }).length, 2);
assert.equal(api.multiBankEntriesV1120([bankA, bankB]).length, 2);
// Mixed arrays (questions + banks) are rejected and fall back to plain JSON parsing.
assert.equal(api.multiBankEntriesV1120([bankA, { type: 'single', question: 'q' }]), null);

assert.equal(api.multiBankDisplayNameV1120({ name: ' 复变函数 ' }, 0), '复变函数');
assert.equal(api.multiBankDisplayNameV1120({ title: 'T' }, 2), 'T');
assert.equal(api.multiBankDisplayNameV1120({}, 1), '题库2');
assert.equal(api.multiBankGroupNameV1120({}), '');
assert.equal(api.multiBankGroupNameV1120({ groupName: '期末' }), '期末');

const rows = [
  api.attachMultiBankIndexV1120({ number: '1' }, 1),
  api.attachMultiBankIndexV1120({ number: '2' }, 0),
  api.attachMultiBankIndexV1120({ number: '3' }, 0),
  api.attachMultiBankIndexV1120({ number: '4' }, 9),
];
const groups = api.splitMultiBankRowsV1120(rows, [{ name: 'A', groupName: '' }, { name: 'B', groupName: '期末' }]);
assert.equal(groups.length, 2);
assert.equal(groups[0].name, 'A');
assert.equal(groups[0].questions.length, 2);
assert.equal(groups[1].name, 'B');
assert.equal(groups[1].groupName, '期末');
assert.equal(groups[1].questions.length, 1);

const stripped = api.stripMultiBankTagsV1120(rows[0]);
assert.equal(stripped[api.MULTI_BANK_INDEX_V1120], undefined);
assert.equal(stripped.number, '1');
// Symbol metadata survives object spread, so preview edits keep the bank mapping.
const spread = { ...rows[0] };
assert.equal(spread[api.MULTI_BANK_INDEX_V1120], 1);
assert.equal(JSON.stringify(spread).includes('multi_bank'), false);

console.log('Multi-bank JSON detection, naming, grouping and tag cleanup passed');