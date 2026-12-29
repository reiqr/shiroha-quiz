'use strict';
const assert = require('node:assert/strict');
const { loadPlaywright, startServer, storageKeys } = require('./harness.cjs');
async function verify(browser,url,width,height){
  const page=await browser.newPage({viewport:{width,height},serviceWorkers:'block'});
  page.setDefaultTimeout(4600);
  const errors=[];
  page.on('pageerror',error=>{errors.push(error.message);console.error(error.message)});
  page.on('dialog',dialog=>dialog.accept());
  await page.route('**/*',r=>r.request().url().startsWith(url)?r.continue():r.abort());
  await page.addInitScript(key=>{
    const banks=['a','b'].map(id=>({id,name:id==='a'?'民法':'行政法',
      chapters:[{id:'first',title:'第一章'}],
      questions:Array.from({length:id==='a'?3:6},(_,i)=>({
        id:'q'+i,number:String(i+1),type:'single',chapterId:'first',question:id+'第'+(i+1)+'题',
        ...(id==='a'?{matchingGroupId:'g'}:{}),
        options:[{key:'A',text:'甲'},{key:'B',text:'乙'}],answer:['A'],analysis:'解析'
      }))}));
    const records=[1,2].map(n=>({id:'r'+n,mode:'练习',bankId:null,scopeType:'GROUP',bankName:'跨库练习',
      date:'2026-12-0'+n+'T12:00:00Z',duration:4,total:2,answered:2,correct:n,details:banks.map(b=>({
        sourceBankId:b.id,questionId:'q0',type:'single',question:b.questions[0].question,
        chosen:n===1&&b.id==='a'?['B']:['A'],answer:['A'],correct:n===2||b.id==='b',elapsedMs:2000
      }))}));
    localStorage.setItem(key,JSON.stringify({banks,activeBankId:'a',settings:{suppressDefaultBank:true,
      practiceScope:{type:'multi',value:['a','b']}},wrongBook:{},favorites:{},records}));
  },storageKeys().state);
  const click=s=>page.locator(s).click();
  const screenshot=async name=>{
    if(process.argv[3])await page.screenshot({path:process.argv[3]+'/'+name+'-'+width+'.png'});
  };
  await page.goto(url);
  await click('.nav[data-view="records"]');
  await page.selectOption('#record-view','bank');
  const list=page.locator('#records-list');
  const progress=list.locator('[data-progress]');
  assert.equal(await progress.count(),2);
  assert.match(await progress.first().innerText(),/1 \/ 3.*50\.0%/s);
  assert.match(await progress.last().innerText(),/1 \/ 6.*100\.0%/s);
  await progress.first().click();
  await progress.first().click();
  assert.match(await list.innerText(),/上次答对 · 作答 2 次 · 错 1 次/);
  await list.locator('[data-question]').last().scrollIntoViewIfNeeded();
  if(width<720)await page.evaluate(()=>document.querySelector('#records-list [data-question]:last-child').scrollIntoView({block:'center',behavior:'instant'}));
  await screenshot('chapter');
  if(width<720)assert.ok(await list.locator('[data-question]').last().evaluate(el=>el.getBoundingClientRect().bottom <= document.querySelector('.side').getBoundingClientRect().top));
  await list.locator('[data-kind="1"]').click();
  assert.equal(await list.locator('[data-question]').count(),2);
  await list.locator('[data-kind="2"]').click();
  await list.locator('[data-question]').click();
  assert.equal(await page.locator('#report-panel .study-task').count(),2);
  await page.locator('#report-panel .study-task').first().click();
  assert.equal(await page.locator('#record-dialog .question-log article').count(),2);
  await page.keyboard.press('Escape');
  assert.equal(await page.locator('#report-panel').isVisible(),true);
  await page.keyboard.press('Escape');
  assert.equal(await list.locator('[data-question]').count(),1);
  await page.selectOption('#record-view','time');
  assert.equal(await list.locator('[data-record]').count(),2);
  await click('.nav[data-view="exam"]');
  await page.fill('#exam-count','5');
  await click('#exam-allocation');
  const dialog=page.locator('#exam-allocation-dialog');
  await dialog.locator('select').selectOption('count');
  const inputs=dialog.locator('input');
  await inputs.first().fill('2');await inputs.last().fill('3');
  await dialog.locator('[data-ok]').click();
  assert.match(await dialog.innerText(),/配伍题/);
  await dialog.locator('[data-suggest]').click();
  assert.equal(await inputs.first().inputValue(),'3');
  assert.equal(await inputs.last().inputValue(),'2');
  await dialog.locator('select').selectOption('percent');
  await inputs.first().fill('80');await inputs.last().fill('20');
  assert.equal(await dialog.locator('[data-ok]').isDisabled(),true);
  await inputs.first().fill('50');await inputs.last().fill('50');
  assert.match(await dialog.innerText(),/抽 3 题/);
  assert.equal(await dialog.evaluate(d=>d.scrollWidth<=d.clientWidth+1),true);
  await screenshot('paper');
  await dialog.locator('[data-ok]').click();
  assert.match(await page.locator('#exam-allocation').innerText(),/按比例 · 5 题/);
  await page.fill('#exam-count','7');
  assert.match(await page.locator('#exam-allocation').innerText(),/按比例 · 7 题/);
  await page.fill('#exam-count','5');
  await click('#start-exam-btn');
  const questions=page.locator('#exam-card .exam-q');
  await questions.first().waitFor();
  assert.equal(await questions.count(),5);
  assert.equal(await questions.filter({hasText:'a第'}).count(),3);
  assert.equal(await questions.filter({hasText:'b第'}).count(),2);
  assert.deepEqual(errors,[]);
  await page.close();
  console.log(width,height,'record grouping, drilldown, group preservation, rounding and paper passed');
}
(async()=>{
  const server=await startServer();let browser;
  try{
    browser=await loadPlaywright().chromium.launch({headless:true,executablePath:process.argv[2]});
    for(const [w,h] of [[1366,768],[1920,1080],[1358,636],[390,844]])await verify(browser,server.url,w,h);
  }finally{await browser?.close();await server.close()}
})().catch(error=>{console.error(error);process.exitCode=1});
