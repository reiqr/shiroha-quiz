'use strict';
const assert = require('node:assert/strict');
const { loadPlaywright, startServer, storageKeys } = require('./harness.cjs');

async function run(browser, url, width, height) {
  const page = await browser.newPage({viewport:{width,height},serviceWorkers:'block'});
  const key = storageKeys().state;
  const errors = [];
  page.on('pageerror',e=>errors.push(e.message));
  page.on('dialog',dialog=>dialog.accept());
  await page.route('**/*',r=>r.request().url().startsWith(url)?r.continue():r.abort());
  page.setDefaultTimeout(5000);
  await page.addInitScript(key=>{
    if(localStorage.getItem(key))return;
    const bank = {id:'b',name:'民法基础',questions:[
      {id:'a',type:'short',question:'简述民事法律行为的生效条件。',answer:['意思表示真实'],analysis:'核对要件'},
      {id:'b',type:'short',question:'未到期的问题',answer:['其他答案']}
    ],recallV1:{a:{reviews:[[Date.now()-660000,1]]},b:{reviews:[[Date.now(),4]]}}};
    localStorage.setItem(key,JSON.stringify({banks:[bank],activeBankId:'b',records:[],wrongBook:{},favorites:{},
      settings:{suppressDefaultBank:true,practiceScope:{type:'bank',value:'b'}}}));
  },key);
  await page.goto(url);
  const click=selector=>page.locator(selector).click();
  const capture=async name=>{
    if(process.argv[3])await page.screenshot({path:process.argv[3]+'/'+name+'-'+width+'.png'});
  };
  await click('.nav[data-view="insights"]');
  assert.match(await page.locator('#due-recall').innerText(),/到期背诵\s*1/);
  await capture('due');
  await click('#due-recall');
  assert.doesNotMatch(await page.locator('#practice-card').innerText(),/意思表示真实|未到期的问题/);
  await click('#recite-show');
  assert.match(await page.locator('#practice-card').innerText(),/意思表示真实/);
  await capture('rate');
  await click('[data-recite-rate="3"]');
  const stored=await page.evaluate(k=>JSON.parse(localStorage.getItem(k)),key);
  assert.equal(stored.records.length,0);
  assert.equal(stored.banks[0].recallV1.a.reviews.length,2);
  assert.equal(stored.banks[0].recallV1.b.reviews.length,1);
  assert.ok(!stored.settings.reciteMemoryEnabled);
  async function download(selector){
    const [file]=await Promise.all([page.waitForEvent('download'),page.locator(selector).evaluate(el=>el.click())]);
    const stream=await file.createReadStream();
    const chunks=[];
    for await(const chunk of stream)chunks.push(chunk);
    return Buffer.concat(chunks);
  }
  await click('#p-exit');
  await click('.nav[data-view="banks"]');
  await page.locator('#export-bank-all-v23').evaluate(el=>{if(!el.checked)el.click()});
  assert.ok(!(await download('#export-selected-banks-v23')).includes('recallV1'));
  await click('.nav[data-view="settings"]');
  const full=await download('#export-all-btn');
  assert.deepEqual(JSON.parse(full.toString().replace(/^\uFEFF/, '')).banks[0].recallV1,stored.banks[0].recallV1);
  const zip=await download('#settings-export-native-backup-v611');
  assert.ok(zip.includes('recallV1'),'Android export lost memory data');
  await page.evaluate(k=>{
    const data=JSON.parse(localStorage.getItem(k));
    delete data.banks[0].recallV1;
    localStorage.setItem(k,JSON.stringify(data));
  },key);
  await page.reload();
  await click('.nav[data-view="settings"]');
  await page.selectOption('#settings-backup-mode-v23','overwrite');
  const [picker]=await Promise.all([page.waitForEvent('filechooser'),page.locator('#settings-import-backup-v23').evaluate(el=>el.click())]);
  await picker.setFiles({name:'recall.json',mimeType:'application/json',buffer:full});
  await page.waitForFunction(k=>!!JSON.parse(localStorage.getItem(k)).banks[0].recallV1,key);
  assert.deepEqual(await page.evaluate(k=>JSON.parse(localStorage.getItem(k)).banks[0].recallV1,key),stored.banks[0].recallV1);
  await page.reload();
  await click('.nav[data-view="insights"]');
  assert.ok(await page.locator('#due-recall').isDisabled());
  assert.deepEqual(errors,[]);
  console.log(width,height,'due-only recall, privacy, restore and rescheduling passed');
  await page.close();
}

(async()=>{
  const server=await startServer();
  let browser;
  try {
    browser=await loadPlaywright().chromium.launch({headless:true,executablePath:process.argv[2]});
    for(const [w,h] of [[1366,768],[1920,1080]])await run(browser,server.url,w,h);
  } finally {await browser?.close();await server.close()}
})().catch(error=>{console.error(error);process.exitCode=1});
