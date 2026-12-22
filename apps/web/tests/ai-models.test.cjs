const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const http = require('node:http');

const source = fs.readFileSync(path.join(__dirname, '..', 'app.js'), 'utf8');
const testSource = source.replace(/\ninit\(\);\s*\n\}\)\(\);/,
  '\nglobalThis.testApi={aiModelsEndpointV1100,extractAiModelIdsV1100,requestAiModelsV1100};\n})();');
assert.notEqual(testSource, source);
let captured;
const context = {
  localStorage: { getItem: () => null }, sessionStorage: { getItem: () => null },
  document: { getElementById: () => ({}) }, window: {}, console, URL, Blob, TextDecoder, btoa,
  crypto: require('node:crypto').webcrypto, setTimeout, clearTimeout,
  location: { origin: 'https://reiqr.github.io', href: 'https://reiqr.github.io/shiroha-quiz' },
  fetch: (url, options) => { captured = options; return fetch(url, options); },
};
vm.createContext(context);
vm.runInContext(testSource, context, { filename: 'app.js' });
const api = context.testApi;

assert.equal(api.aiModelsEndpointV1100('https://api.deepseek.com/v1/chat/completions'), 'https://api.deepseek.com/v1/models');
assert.equal(api.aiModelsEndpointV1100('https://api.deepseek.com/chat/completions'), 'https://api.deepseek.com/models');
assert.equal(api.aiModelsEndpointV1100('http://127.0.0.1:11434/v1/chat/completions'), 'http://127.0.0.1:11434/v1/models');
assert.equal(api.aiModelsEndpointV1100('https://api.example.com/custom/chat/completions/'), 'https://api.example.com/custom/models');

assert.deepEqual(Array.from(api.extractAiModelIdsV1100({ data: [{ id: 'gpt-4o-mini' }, { id: 'deepseek-chat' }, { id: 'deepseek-chat' }] })), ['deepseek-chat', 'gpt-4o-mini']);
assert.deepEqual(Array.from(api.extractAiModelIdsV1100({ models: [{ name: 'qwen3:8b' }, { name: 'llama3:8b' }] })), ['llama3:8b', 'qwen3:8b']);
assert.deepEqual(Array.from(api.extractAiModelIdsV1100(['b', { model: 'a' }, 'b', ''])), ['a', 'b']);
assert.deepEqual(Array.from(api.extractAiModelIdsV1100({})), []);

(async () => {
  let seen = null;
  const server = http.createServer((req, res) => {
    seen = { url: req.url, method: req.method, authorization: req.headers.authorization };
    if (req.url === '/v1/models') {
      res.setHeader('Content-Type', 'application/json');
      res.end(JSON.stringify({ object: 'list', data: [{ id: 'qwen3:8b' }, { id: 'deepseek-chat' }] }));
      return;
    }
    res.statusCode = 404;
    res.end('not found');
  });
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  try {
    const base = `http://127.0.0.1:${server.address().port}`;
    const result = await api.requestAiModelsV1100({ endpoint: `${base}/v1/chat/completions`, provider: 'ollama', apiKey: 'test-key' });
    assert.deepEqual(Array.from(result.models), ['deepseek-chat', 'qwen3:8b']);
    assert.equal(result.endpoint, `${base}/v1/models`);
    assert.equal(seen.url, '/v1/models');
    assert.equal(seen.method, 'GET');
    assert.equal(seen.authorization, 'Bearer test-key');
    assert.equal(captured.redirect, 'error');
    assert.equal(captured.targetAddressSpace, 'loopback');

    await api.requestAiModelsV1100({ endpoint: `${base}/v1/chat/completions`, provider: 'ollama', apiKey: '' });
    assert.equal(seen.authorization, undefined);

    await assert.rejects(
      () => api.requestAiModelsV1100({ endpoint: `${base}/custom/chat/completions`, provider: 'custom', apiKey: '' }),
      error => error.status === 404 && error.message.includes('手动填写')
    );
  } finally { await new Promise(resolve => server.close(resolve)); }
  for(const [status,body,pattern] of [[401,'secret',/鉴权/],[429,'secret',/频繁/],[500,'secret',/HTTP 500/],[200,'bad',/JSON/],[200,'[]',/可用模型/]]){
    context.fetch=async()=>({ok:status===200,status,text:async()=>body});
    await assert.rejects(api.requestAiModelsV1100({endpoint:'https://example.com/v1/chat/completions',apiKey:'secret'}),
      e=>pattern.test(e.message)&&!e.message.includes('secret'));
  }
  console.log('AI model list endpoint, parsing and local HTTP round-trip passed');
})().catch(error => { console.error(error); process.exitCode = 1; });
