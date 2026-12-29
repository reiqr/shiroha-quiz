'use strict';
const assert = require('node:assert/strict');
const { loadPlaywright, startServer, storageKeys } = require('./harness.cjs');

async function verify(browser, url, width, height) {
  const page = await browser.newPage({viewport:{width,height},serviceWorkers:'block'});
  const failures = [];
  page.on('pageerror', error=>failures.push(error.message));
  page.on('dialog', dialog=>dialog.accept());
  page.setDefaultTimeout(5000);
  await page.route('**/*', route=>route.request().url().startsWith(url)?route.continue():route.abort());
  const key = storageKeys().state;
  const read = () => page.evaluate(k=>JSON.parse(localStorage.getItem(k)),key);
  await page.addInitScript(k=>{
    if(localStorage.getItem(k))return;
    const bank={id:'demo',name:'演示',questions:[
      {id:'q1',type:'short',question:'简述',answer:['雪山与雪山'],analysis:'解析示例'},
      {id:'q2',type:'blank',question:'分别是____和____。',answer:['甲乙'],blankAnswers:[['甲'],['乙']]},
      {id:'q3',type:'single',question:'选择',answer:['B'],analysis:'选项解释',options:[{key:'A',text:'一'},{key:'B',text:'二'}]}
    ]};
    localStorage.setItem(k,JSON.stringify({banks:[bank],activeBankId:'demo',settings:{suppressDefaultBank:true,
      practiceScope:{type:'bank',value:'demo'}},wrongBook:{},favorites:{},records:[]}));
  },key);
  await page.goto(url);
  const click = selector=>page.locator(selector).click();
  const text = ()=>page.locator('#p-feedback').innerText();
  const setup = async ()=>{
    await click('.nav[data-view="practice"]');
    await page.selectOption('#study-mode-choice','recite');
    await page.selectOption('#practice-order','sequence');
    await page.selectOption('#practice-limit','all');
    await page.selectOption('#practice-start-mode-v58916','from_start');
  };
  await setup();
  assert.equal(await page.inputValue('#recite-reveal-choice'),'direct');
  await page.check('#recite-memory');
  assert.equal(await page.inputValue('#recite-reveal-choice'),'tap');
  await page.selectOption('#recite-reveal-choice','mask');
  await click('#start-practice-btn');
  assert.doesNotMatch(await text(),/雪山|解析示例/);
  await click('#p-copy-text');
  assert.doesNotMatch(await page.inputValue('#p-copy-field'),/雪山|解析示例/);
  await page.keyboard.press('Escape');
  await click('#recite-show');
  assert.match(await text(),/雪山与雪山/);
  await click('#p-copy-text');
  assert.match(await page.inputValue('#p-copy-field'),/雪山与雪山/);
  await page.keyboard.press('Escape');
  await click('#recite-edit-mask');
  await page.locator('#recite-mask-text').evaluate(el=>el.setSelectionRange(3,5));
  await click('#recite-mask-add');
  await click('#recite-mask-save');
  assert.match(await text(),/雪山与〔1〕/);
  assert.doesNotMatch(await text(),/雪山与雪山|解析示例/);
  await click('[data-recite-part="0"]');
  assert.match(await text(),/雪山与雪山/);
  await click('#recite-show');
  await click('[data-recite-rate="3"]');
  assert.equal((await read()).banks[0].recallV1.q1.reviews.length,1);
  await click('#p-save-round');
  await page.reload();
  await click('.nav[data-view="practice"]');
  await click('#saved-round [data-resume]');
  assert.equal(await page.locator('[data-recite-part]').count(),2);
  await click('[data-recite-part="0"]');
  assert.match(await text(),/甲/);
  assert.doesNotMatch(await text(),/乙/);
  await click('#p-prev');
  await click('#recite-show');
  await click('#recite-undo');
  assert.equal((await read()).banks[0].recallV1.q1.reviews?.length||0,0);
  await click('#p-next');
  await click('#p-next');
  assert.equal(await page.locator('#practice-card .option.correct').count(),0);
  assert.doesNotMatch(await text(),/选项解释/);
  await click('#recite-show');
  assert.equal(await page.locator('#practice-card .option.correct').count(),1);
  assert.match(await text(),/选项解释/);
  await click('[data-recite-rate="4"]');
  await page.locator('#recite-undo').waitFor();
  await click('#p-exit');
  await page.reload();
  await setup();
  assert.equal(await page.inputValue('#recite-reveal-choice'),'mask');
  await click('#start-practice-btn');
  assert.match(await text(),/雪山与〔1〕/);
  assert.equal((await read()).records.length,0);
  assert.deepEqual(failures,[]);
  console.log(width,height,'recitation reveal, masks, ratings, undo and reload passed');
  await page.close();
}

(async()=>{
  const server=await startServer();
  let browser;
  try {
    browser=await loadPlaywright().chromium.launch({headless:true,executablePath:process.argv[2]});
    for(const [w,h] of [[1366,768],[1920,1080]])await verify(browser,server.url,w,h);
  } finally {await browser?.close();await server.close();}
})().catch(error=>{console.error(error);process.exitCode=1;});
