'use strict';

const assert = require('node:assert/strict');
const { startServer, storageKeys, loadPlaywright } = require('./harness.cjs');
const { fixture, FAKE_KEY, MOCK_ENDPOINT } = require('./fixtures.cjs');

async function verify(browser, url, width, height) {
  const page = await browser.newPage({ viewport: { width, height }, serviceWorkers: 'block' });
  const errors = [];
  page.setDefaultTimeout(6000);
  page.on('pageerror', e => errors.push(e.message));
  const warnings=[];
  page.on('dialog', d => {
    if(d.message().includes('未判分')){warnings.push(d.message());return d.dismiss()}
    return d.accept();
  });
  const keys = storageKeys(), initial = fixture();
  initial.records = [];
  initial.banks[0].questions = [
    { id:'first', type:'single', question:'题干示例', options:[{key:'A',text:'甲'},{key:'B',text:'乙'}],
      answer:['A'], analysis:'题目解析示例' },
    { id:'second', type:'short', question:'请写出两个要点', score:10, options:[], answer:['参考要点'],
      rubric:[{description:'主要内容',points:2}] },
    { id:'third', type:'short', question:'下一道简答题', score:10, options:[], answer:['参考答案'],
      rubric:[{description:'第二问',points:2}] }
  ];
  await page.addInitScript(({ initial, keys, key }) => {
    localStorage.setItem(keys.state, JSON.stringify(initial));
    sessionStorage.setItem(keys.session, key);
    const now = performance.now.bind(performance);
    window.noteTime = 0;
    performance.now = () => now() + window.noteTime;
  }, { initial, keys, key:FAKE_KEY });
  let calls = 0;
  let release, arrived;
  const responseGate = new Promise(resolve => { release = resolve; });
  const secondCall = new Promise(resolve => { arrived = resolve; });
  await page.route('**/*', async route => {
    const request = route.request();
    if (request.url().startsWith(url)) return route.continue();
    if (request.url() !== MOCK_ENDPOINT) return route.abort();
    const content = JSON.stringify({criteria:[{index:0, score:1, reason:'少一个要点', evidence:'我答'}],
      needsReview:false, feedback:'建议补充'});
    calls++;
    if (calls === 2) {
      arrived();
      await responseGate;
    }
    return route.fulfill({status:200, headers:{'Access-Control-Allow-Origin':'*'},
      contentType:'application/json', body:JSON.stringify({choices:[{message:{role:'assistant',content}}]})});
  });
  const click = selector => page.locator(selector).click();
  const read = () => page.evaluate(k => JSON.parse(localStorage.getItem(k)).records, keys.state);
  const checkCopy = async shown => {
    await click('#p-copy-text');
    const text = await page.locator('#library-dialog textarea').inputValue();
    assert(text.includes('题干示例') && text.includes('甲'));
    assert.equal(text.includes('题目解析示例'), shown);
    assert.equal(text.includes('参考答案'), shown);
    await page.keyboard.press('Escape');
  };
  await page.goto(url);
  await click('.nav[data-view="practice"]');
  await page.selectOption('#practice-order','sequence');
  await page.selectOption('#practice-limit','all');
  await page.selectOption('#practice-start-mode-v58916','from_start');
  await click('#start-practice-btn');
  await checkCopy(false);
  await click('#p-note');
  await page.locator('#note-dialog textarea').fill('记录知识点');
  await page.evaluate(() => { window.noteTime += 60000; });
  await click('#note-dialog [data-save]');
  await page.evaluate(() => new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve))));
  await page.evaluate(() => { window.noteTime += 5000; });
  await click('#practice-card .option[data-key="A"]');
  await click('#p-submit');
  await checkCopy(true);
  const first = (await read())[0].details[0];
  assert(first.elapsedMs>=5000 && first.elapsedMs<60000, '记笔记时暂停，关闭后恢复计时');
  await click('#p-next');
  await page.locator('#practice-card .text-answer').fill('我答了一个要点');
  await click('#p-submit');
  assert.equal(await page.locator('.grade-hint').count(),0);
  if(width===1528) {
    await click('#p-next');
    await click('#p-next');
  }else await click('#p-exit');
  assert.equal(warnings.length,1);
  assert.equal(await page.locator('.practice-grade[open]').count(),1);
  assert.equal(await page.locator('#practice-card .text-answer').inputValue(),'我答了一个要点');
  if(process.argv[3])await page.screenshot({path:process.argv[3]+'/grade-'+width+'.png'});
  assert.equal(calls,0);
  await click('#p-ask-grade');
  await page.locator('.practice-grade [role=status]').getByText(/建议补充/).waitFor();
  assert.equal(await page.locator('#p-grade-value').inputValue(),'5');
  assert.equal((await read())[0].details.length,1);
  await page.locator('#p-grade-value').fill('11');
  await click('#p-confirm-grade');
  assert.equal((await read())[0].details.length,1);
  await page.locator('#p-grade-value').fill('7');
  await click('#p-confirm-grade');
  const second=(await read())[0].details[1];
  assert.equal(second.score,7);
  assert.equal(second.suggestedScore,5);
  assert.equal(second.correct,false);
  assert.equal(second.reviewedBy,'自评');
  assert.equal(calls,1);
  // A late suggestion must not overwrite a manual decision, even if the question is rendered again.
  await click('#p-next');
  await page.locator('#practice-card .text-answer').fill('我答了第二问');
  await click('#p-submit');
  await click('.practice-grade summary');
  await click('#p-ask-grade');
  await Promise.race([secondCall, page.waitForTimeout(4000).then(()=>{throw Error('未发出评分请求')})]);
  await click('#p-self-right');
  await click('#p-prev');
  const completed = page.waitForResponse(r=>r.url()===MOCK_ENDPOINT);
  release();
  await completed;
  const record = (await read())[0];
  assert.equal(record.details.length,3);
  assert.equal(record.details[2].correct,true);
  assert.equal(record.details[2].suggestedScore,undefined);
  assert.match(await page.locator('#p-feedback').innerText(),/简答得分 7 \/ 10/);
  assert.deepEqual(errors,[]);
  assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
  await page.close();
  console.log(width, height, 'copy, timing, manual and AI practice marks passed');
}

(async()=>{
  const server=await startServer();
  let browser;
  try {
    browser=await loadPlaywright().chromium.launch({headless:true,executablePath:process.argv[2]});
    for(const [w,h] of [[1366,768],[1528,732],[1920,1080]])await verify(browser,server.url,w,h);
  } finally {await browser?.close();await server.close();}
})().catch(error=>{console.error(error);process.exitCode=1;});
