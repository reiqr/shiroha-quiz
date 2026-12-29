'use strict';
const assert=require('node:assert/strict');
const {loadPlaywright,startServer,storageKeys}=require('./harness.cjs');

async function verify(browser,url,width,height){
  const page=await browser.newPage({viewport:{width,height},serviceWorkers:'block'});
  const failures=[],key=storageKeys().state;
  page.on('pageerror',e=>failures.push(e.message));
  page.on('dialog',d=>d.accept());
  await page.route('**/*',route=>route.request().url().startsWith(url)?route.continue():route.abort());
  page.setDefaultTimeout(6000);
  await page.addInitScript(k=>{
    if(localStorage.getItem(k))return;
    const bank={id:'math',name:'数学练习',questions:Array.from({length:6},(_,i)=>({
      id:'q'+i,type:'single',question:'第'+(i+1)+'题',answer:['A'],
      options:[{key:'A',text:'甲'},{key:'B',text:'乙'},{key:'C',text:'丙'}]
    })),recallV1:{q0:{reviews:[[Date.now()-720000,1]]},q1:{reviews:[[Date.now()-730000,1]]}}};
    localStorage.setItem(k,JSON.stringify({banks:[bank],activeBankId:'math',settings:{
      suppressDefaultBank:true,practiceScope:{type:'bank',value:'math'}},records:[],wrongBook:{},favorites:{}}));
  },key);
  const read=()=>page.evaluate(k=>JSON.parse(localStorage.getItem(k)),key);
  const click=s=>page.locator(s).first().click();
  const nav=async name=>{
    if(await page.locator('.app-splash-skip').isVisible())await click('.app-splash-skip');
    await click('.nav[data-view="'+name+'"]');
  };
  const capture=async name=>{
    if(process.argv[3])await page.screenshot({path:process.argv[3]+'/'+name+'-'+width+'.png'});
  };
  await page.goto(url);
  if(width===1528){
    await nav('settings');
    await page.selectOption('#study-mode','dark');
    await page.selectOption('#reading-size','larger');
    assert.equal(await page.locator('html').getAttribute('data-study-mode'),'dark');
  }
  await nav('practice');
  await page.selectOption('#practice-order','random');
  await click('#start-practice-btn');
  await click('#p-exit');
  assert.equal((await read()).records.length,0,'未作答退出不产生空记录');
  for(const [order,answer] of [['random','A'],['random','B'],['sequence','A']]){
    await nav('practice');
    await page.selectOption('#practice-order',order);
    await page.selectOption('#practice-limit','custom');
    await page.fill('#practice-custom-count','2');
    await click('#start-practice-btn');
    await click('#practice-card .option[data-key="'+answer+'"]');
    await click('#p-submit');
    await click('#p-exit');
  }
  await nav('records');
  const before=(await read()).records;
  assert.equal(before.length,3);
  assert.ok(before[1].practiceConfig);
  assert.equal(before[1].practiceConfig,before[2].practiceConfig);
  assert.notEqual(before[0].practiceConfig,before[1].practiceConfig);
  const boxes=page.locator('#records-list [data-record]');
  await boxes.nth(0).check();await boxes.nth(1).check();
  await click('#merge-practice-records');
  assert.equal(await page.locator('.merged-record').count(),0);
  await boxes.nth(0).uncheck();await boxes.nth(2).check();
  await click('#merge-practice-records');
  assert.equal(await page.locator('#records-list > .record-item').count(),2);
  await page.reload();await nav('records');
  const group=page.locator('.merged-record [data-group]');
  await group.check();
  assert.equal(await page.locator('[data-record]:checked').count(),2);
  assert.ok(await page.locator('#merge-practice-records').isDisabled());
  if(width<=720)assert.ok((await page.locator('.side').boundingBox()).height<190);
  await capture('selected');
  await click('.merged-record > details > summary');
  await page.locator('.merged-record [data-record]').first().uncheck();
  assert.ok(await group.evaluate(el=>el.indeterminate));
  await group.click();
  await group.uncheck();
  assert.equal(await page.locator('[data-record]:checked').count(),0);
  assert.equal(await page.locator('.merged-record [data-full]').count(),2);
  await capture('merge');
  await click('.merged-record [data-full]');
  await page.locator('#record-dialog').waitFor();
  await page.keyboard.press('Escape');
  await click('[data-unmerge]');
  assert.deepEqual((await read()).records,before);
  await nav('insights');
  await click('#due-recall');await click('#recite-show');await click('#recite-pause');
  assert.equal(await page.locator('[data-recite-rate]').count(),0);
  await click('#p-exit');
  await page.reload();await nav('insights');
  assert.match(await page.locator('#due-recall').innerText(),/到期背诵\s*1/);
  await click('#manage-recall');
  await click('.recall-manager [data-paused]');
  await click('.recall-manager input');
  await click('.recall-manager [data-apply]');
  await click('.recall-manager [data-active]');
  assert.equal(await page.locator('.recall-manager input').count(),2);
  await capture('recall-management');
  if(width===1528)assert.ok(await page.locator('.recall-list label').first().evaluate(el=>
    getComputedStyle(el).color===getComputedStyle(el.closest('dialog')).color));
  await page.setViewportSize({width:740,height:310});
  const list=page.locator('.recall-manager .recall-list');
  assert.ok(await list.evaluate(el=>el.clientHeight>=76));
  assert.ok(await page.locator('.recall-manager [data-apply]').evaluate(el=>el.getBoundingClientRect().bottom<=innerHeight));
  await capture('short-recall');
  await page.setViewportSize({width,height});
  for(const item of await page.locator('.recall-manager input').all())await item.check();
  await click('.recall-manager [data-active]');
  assert.equal(await page.locator('.recall-manager input:checked').count(),2);
  await click('.recall-manager [data-apply]');
  await click('.recall-manager [data-done]');
  await page.reload();await nav('insights');
  assert.equal(await page.locator('#due-recall').count(),0);
  const state=await read();
  assert.deepEqual(state.records,before);
  for(const entry of Object.values(state.banks[0].recallV1)){
    assert.equal(entry.paused,true);assert.equal(entry.reviews.length,1);
  }
  await click('#manage-recall');await click('.recall-manager [data-paused]');
  await click('.recall-manager [data-reset]');
  assert.equal(Object.keys((await read()).banks[0].recallV1).length,1);
  await click('.recall-manager [data-done]');
  if(width===1366){
    await nav('records');
    await boxes.nth(1).check();await boxes.nth(2).check();
    await click('#merge-practice-records');
    await nav('settings');
    const [file]=await Promise.all([page.waitForEvent('download'),click('#export-all-btn')]);
    const stream=await file.createReadStream(),chunks=[];
    for await(const chunk of stream)chunks.push(chunk);
    await page.selectOption('#settings-backup-mode-v23','merge');
    const [picker]=await Promise.all([page.waitForEvent('filechooser'),click('#settings-import-backup-v23')]);
    await picker.setFiles({name:'copy.json',mimeType:'application/json',buffer:Buffer.concat(chunks)});
    await page.waitForFunction(k=>JSON.parse(localStorage.getItem(k)).banks.length===2,key);
    const restored=await read();
    assert.equal(new Set(restored.records.map(r=>r.id)).size,6);
    const grouped=restored.records.filter(r=>r.practiceGroupId);
    assert.equal(new Set(grouped.map(r=>r.practiceGroupId)).size,2);
    assert.equal(new Set(grouped.map(r=>r.practiceConfig)).size,2);
    for(const r of grouped)assert.deepEqual(JSON.parse(r.practiceConfig)[1],[r.bankId]);
    await page.reload();await nav('records');
    assert.equal(await page.locator('.merged-record').count(),2);
    await click('[data-unmerge]');
    assert.equal(await page.locator('.merged-record').count(),1);
  }
  assert.deepEqual(failures,[]);
  console.log(width,height,'matching settings, manual grouping, reload, split, pause, resume and reset passed');
  await page.close();
}
(async()=>{
  const server=await startServer();
  let browser;
  try{
    browser=await loadPlaywright().chromium.launch({headless:true,executablePath:process.argv[2]});
    for(const [w,h] of [[1366,768],[1528,732],[390,844]])await verify(browser,server.url,w,h);
  }finally{await browser?.close();await server.close()}
})().catch(e=>{console.error(e);process.exitCode=1});
