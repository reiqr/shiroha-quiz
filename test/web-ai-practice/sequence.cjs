'use strict';
const assert = require('node:assert/strict');
const { loadPlaywright, startServer, storageKeys } = require('./harness.cjs');

async function verify(browser, url, width, height) {
  const page = await browser.newPage({viewport:{width,height},serviceWorkers:'block'});
  const failures = [];
  const alerts = [];
  page.on('pageerror', e => failures.push(e.message));
  page.setDefaultTimeout(6000);
  const key = storageKeys().state;
  const read = () => page.evaluate(k=>JSON.parse(localStorage.getItem(k)),key);
  let cancel = false;
  page.on('dialog', dialog=>{
    if(dialog.type()!=='confirm')alerts.push(dialog.message());
    if(cancel && dialog.message().includes('清空'))return dialog.dismiss();
    return dialog.accept();
  });
  await page.route('**/*', route=>route.request().url().startsWith(url)?route.continue():route.abort());
  await page.addInitScript(k=>{
    if(localStorage.getItem(k))return;
    const banks=['math','english'].map(id=>({id,name:id,questions:Array.from({length:546},(_,i)=>({
      id:'q'+i,number:String(i+1),type:'single',question:id+' 第 '+(i+1)+' 题',
      options:[{key:'A',text:'甲'},{key:'B',text:'乙'}],answer:['A'],analysis:'本题解析 '+(i+1)
    }))}));
    localStorage.setItem(k,JSON.stringify({banks,activeBankId:'math',settings:{suppressDefaultBank:true,
      practiceScope:{type:'bank',value:'math'}},wrongBook:{},favorites:{},records:[]}));
  },key);
  await page.goto(url);
  const click = selector => page.locator(selector).click();
  const open = () => click('.nav[data-view="practice"]');
  const startMode = '#practice-start-mode-v58916';
  const switchBank = async id=>{
    await click('#practice-scope-summary-v8916 button');
    await page.locator('#range-dialog').getByText('清空',{exact:true}).click();
    await click('#range-dialog [data-pick][value="'+id+'"]');
    await click('#range-dialog footer .primary');
  };
  const start = async mode=>{
    await page.selectOption('#practice-order','sequence');
    await page.selectOption('#practice-limit','all');
    if(mode)await page.selectOption(startMode,mode);
    await click('#start-practice-btn');
    await page.locator('#p-submit').waitFor();
  };
  const jump = n=>'[data-practice-jump="'+(n-1)+'"]';
  const answer = async value=>{
    await click('#practice-card .option[data-key="'+value+'"]');
    await click('#p-submit');
    await click('#p-next');
  };
  await open();
  await start('from_start');
  for(let i=0;i<5;i++)await answer(i===1?'B':'A');
  await click('#p-save-round');
  await switchBank('english');
  await start('from_start');
  assert.equal(await page.locator('.practice-nav-grid-v26 .done').count(),0);
  await answer('A');
  await click('#p-exit');
  await page.reload();
  await open();
  await switchBank('math');
  await start();
  assert.equal(await page.locator('[data-practice-jump]').count(),546);
  assert.equal(await page.locator(jump(6)+'.current').count(),1);
  assert.equal(await page.locator('.practice-nav-grid-v26 .ok').count(),4);
  assert.equal(await page.locator(jump(2)+'.bad').count(),1);
  await click(jump(2));
  assert.ok(await page.locator('#p-submit').isDisabled());
  assert.ok((await page.locator('#p-feedback').innerText()).includes('本题解析 2'));
  assert.ok(await page.locator('#practice-card input[value="B"]').isChecked());
  assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);
  await click('#p-exit');
  await start('from_start');
  assert.equal(await page.locator(jump(1)+'.current.ok').count(),1);
  await click('#p-save-round');
  await page.selectOption(startMode,'locate');
  await page.fill('#practice-number-range-v58916','13');
  await click('#start-practice-btn');
  await page.locator(jump(13)+'.current').waitFor();
  await answer('A');
  await click('#p-exit');
  const records=(await read()).records;
  assert.equal(records.reduce((n,r)=>n+r.answered,0),7);
  await page.selectOption(startMode,'restart');
  cancel=true;
  await click('#start-practice-btn');
  assert.ok(await page.isVisible('#start-practice-btn'));
  cancel=false;
  // Failed restart must survive the next successful save, not just a reload from disk.
  const previousTrails=(await read()).sequenceTrails;
  await page.evaluate(k=>{
    const write=Storage.prototype.setItem;
    Storage.prototype.setItem=function(name,value){
      if(name===k){
        Storage.prototype.setItem=write;
        throw new DOMException('测试存储空间不足','QuotaExceededError');
      }
      return write.call(this,name,value);
    };
  },key);
  await click('#start-practice-btn');
  assert.match(alerts.shift()||'',/已保留原答题卡/);
  assert.ok(await page.isVisible('#start-practice-btn'));
  await switchBank('english');
  await switchBank('math');
  assert.deepEqual((await read()).sequenceTrails,previousTrails);
  await start('continue');
  assert.equal(await page.locator('.practice-nav-grid-v26 .done').count(),6);
  await click('#p-exit');
  await page.selectOption(startMode,'restart');
  await click('#start-practice-btn');
  assert.equal(await page.locator('.practice-nav-grid-v26 .done').count(),0);
  await click('#p-exit');
  assert.equal((await read()).records.length,records.length);
  await switchBank('english');
  await start();
  await page.locator(jump(2)+'.current').waitFor();
  assert.equal(await page.locator(jump(1)+'.ok').count(),1);
  assert.deepEqual(alerts,[]);
  assert.deepEqual(failures,[]);
  console.log(width,height,'sequence A → B → reload → A, review, restart, isolation passed');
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
