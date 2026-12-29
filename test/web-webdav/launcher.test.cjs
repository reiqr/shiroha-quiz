'use strict';

const assert = require('node:assert/strict');
const { spawn } = require('node:child_process');
const { once } = require('node:events');
const { createServer } = require('node:http');
const path = require('node:path');
const test = require('node:test');
const { setTimeout: delay } = require('node:timers/promises');

async function listen(server) {
  server.listen(0, '127.0.0.1');
  await once(server, 'listening');
  return server.address().port;
}

test('Windows launcher supports WebDAV without upstream CORS', { skip: process.platform !== 'win32', timeout: 25000 }, async t => {
  const requests = [];
  const files = new Map();
  const upstream = createServer(async (request, response) => {
    const chunks = [];
    for await (const chunk of request) chunks.push(chunk);
    const body = Buffer.concat(chunks);
    requests.push({ method: request.method, url: request.url, headers: request.headers, body });
    response.setHeader('Set-Cookie', 'upstream=ignored');
    if (request.url === '/redirect/') {
      response.writeHead(302, { Location: '/dav/' }).end();
    } else if (request.url === '/denied/') {
      response.writeHead(401).end();
    } else if (request.method === 'PROPFIND') {
      response.writeHead(207).end('<d:multistatus xmlns:d="DAV:"/>');
    } else if (request.method === 'MKCOL') {
      response.writeHead(201).end();
    } else if (request.method === 'PUT') {
      if ((request.headers['if-none-match']==='*' && files.has(request.url)) ||
          (request.headers['if-match'] && request.headers['if-match']!=='"v1"')) {
        response.writeHead(412).end();
        return;
      }
      files.set(request.url, body);
      response.writeHead(201).end();
    } else if (request.method === 'DELETE') {
      files.delete(request.url);
      response.writeHead(204).end();
    } else {
      response.setHeader('ETag', '"v1"');
      response.writeHead(200).end(files.get(request.url));
    }
  });
  const target = `http://127.0.0.1:${await listen(upstream)}`;
  t.after(() => upstream.close());

  const reservation = createServer();
  const port = await listen(reservation);
  await new Promise(resolve => reservation.close(resolve));
  const origin = `http://127.0.0.1:${port}`;
  const launcher = spawn('powershell.exe', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File',
    path.resolve(__dirname, '../../apps/web/serve.ps1'), '-Port', String(port)], { windowsHide: true });
  t.after(() => launcher.kill());
  let launcherLog = '';
  for (const stream of [launcher.stdout, launcher.stderr]) stream.on('data', data => { launcherLog += data; });
  launcher.on('error', error => { launcherLog += error.message; });
  let page;
  for (let attempt = 0; attempt < 50 && launcher.exitCode === null && !page; attempt++) {
    try { page = await fetch(`${origin}/index.html`); } catch { await delay(100); }
  }
  assert.equal(page?.headers.get('X-Shiroha-WebDAV'), '1', launcherLog);
  assert.match(await page.text(), /Shiroha Quiz/);

  const authorization = `Basic ${btoa('test-user:fake-password')}`;
  function relay(method, relative, body, headers = {}) {
    return fetch(`${origin}/__shiroha/webdav`, {
      method: 'POST', body, headers: {
        Origin: origin, 'X-Shiroha-WebDAV': '1', 'X-WebDAV-Method': method,
        'X-WebDAV-URL': target + relative, Authorization: authorization, ...headers,
      },
    });
  }

  assert.equal((await relay('GET', '/dav/', undefined, { Origin: 'https://outside.invalid' })).status, 403);
  assert.equal((await relay('GET', '/dav/', undefined, { 'X-Shiroha-WebDAV': '' })).status, 403);
  assert.equal((await relay('DELETE', '/dav/')).status, 400);
  assert.equal(requests.length, 0);

  const xml = '<d:propfind xmlns:d="DAV:"/>';
  const list = await relay('PROPFIND', '/dav/', xml, { Depth: '1' });
  assert.equal(list.status, 207);
  assert.equal(list.headers.get('access-control-allow-origin'), null);
  assert.equal(list.headers.get('set-cookie'), null);
  assert.equal(list.headers.get('content-type'), 'application/octet-stream');
  assert.match(await list.text(), /multistatus/);
  assert.equal(requests[0].headers.depth, '1');
  assert.equal(requests[0].headers.authorization, authorization);
  assert.equal(requests[0].headers.origin, undefined);
  assert.match(requests[0].headers['content-type'], /^application\/xml/);
  assert.equal(requests[0].body.toString(), xml);

  assert.equal((await relay('MKCOL', '/dav/backup')).status, 201);
  const backup = Buffer.from('{"title":"测试题库"}');
  const file = '/dav/backup/backup.json';
  assert.equal((await relay('PUT', file, backup)).status, 201);
  const restored = await relay('GET', file);
  assert.equal(restored.status, 200);
  assert.deepEqual(Buffer.from(await restored.arrayBuffer()), backup);
  assert.equal(requests[3].headers.cookie, undefined);
  assert.equal((await relay('GET', '/denied/')).status, 401);
  const redirect = await relay('GET', '/redirect/');
  assert.equal(redirect.status, 302);
  assert.equal(redirect.headers.get('location'), null);
  assert.deepEqual(requests.map(request => request.method), ['PROPFIND', 'MKCOL', 'PUT', 'GET', 'GET', 'GET']);
  const sync='/dav/ShirohaQuiz/Sync/v1/';
  const probe=sync+'probe-'+'a'.repeat(32)+'.json';
  assert.equal((await relay('PUT',probe,'first',{'If-None-Match':'*'})).status,201);
  const checked=await relay('GET',probe);
  assert.equal(checked.headers.get('etag'),'"v1"');
  assert.equal((await relay('PUT',probe,'changed',{'If-None-Match':'*'})).status,412);
  assert.equal((await relay('PUT',probe,'changed',{'If-Match':'"stale"'})).status,412);
  assert.equal((await relay('GET',probe)).status,200);
  assert.equal(files.get(probe).toString(),'first');
  assert.equal((await relay('PUT',probe,'ok',{'If-Match':'"v1"'})).status,201);
  assert.equal(requests.at(-1).headers['if-match'],'"v1"');
  assert.equal((await relay('DELETE',sync+'index.json')).status,400);
  assert.equal((await relay('DELETE',probe)).status,204);
  assert.equal(files.has(probe),false);
});
