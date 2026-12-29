const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const vm=require('node:vm');
const test=require('node:test');
const source=name=>fs.readFileSync(path.join(__dirname,'..',name),'utf8');
const dir='ShirohaQuiz/Sync/v1/';
const image='data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=';
function bank(id='b1',name='数学'){
  return {id,name,groupName:'理科',chapters:[{id:'c1',title:'第一节'}],questions:[
    {id:'q1',number:1,type:'single',chapterId:'c1',question:'请看下图（12）\n![题图]('+image+')',answer:['B'],
      options:[{key:'A',text:'![选项]('+image+')'},{key:'B',text:'乙'}],analysis:'说明',inkStrokes:[{tool:'private'}]},
    {id:'q2',number:2,type:'short',question:'简述',answer:['参考'],score:5,rubric:[{description:'要点',points:5}]}
  ],practicedIds:['q1'],studyNotes:{q1:{text:'private'}},recallV1:{q1:{reviews:[[10,3]]}}};
}
function server(){
  let version=0;
  const files=new Map(),log=[];
  const srv={files,log,
    write(file,bytes){files.set(file,{bytes,etag:'"'+(++version)+'"'})},
    async fetch(url,opts){
      const name=new URL(url).pathname.slice(1);
      assert.equal(opts.redirect,'error');
      if(opts.method==='MKCOL')return new Response(null,{status:201});
      assert.ok(name.startsWith(dir));
      const file=name.slice(dir.length);
      log.push([opts.method,file]);
      const old=files.get(file);
      if(opts.method==='GET'){
        if(srv.offline)throw new Error('offline');
        if(!old)return new Response(null,{status:404});
        return new Response(old.bytes,{headers:{ETag:srv.weak?'W/'+old.etag:old.etag}});
      }
      if(opts.method==='DELETE'){
        assert.match(file,/^probe-[a-f0-9]{32}\.json$/);files.delete(file);return new Response(null,{status:204});
      }
      assert.equal(opts.method,'PUT');
      if(srv.beforePut)srv.beforePut(file);
      if(!srv.ignore){
        if(opts.headers['If-None-Match']==='*'?files.has(file):opts.headers['If-Match']!==files.get(file)?.etag)return new Response(null,{status:412});
      }
      srv.write(file,opts.body);
      if(file==='index.json'&&srv.interrupt){srv.offline=true;throw new Error('offline')}
      if(file==='index.json'&&srv.timeout)throw new Error('connection reset');
      return new Response(null,{status:201});
    }};
  return srv;
}
function client(srv,banks=[]){
  const memory=new Map();
  const context=vm.createContext({
    console,window:{addEventListener(){}},fetch:srv.fetch,
    document:{getElementById:()=>({}),head:{appendChild(){}}},
    localStorage:{getItem:k=>memory.get(k)||null,setItem:(k,v)=>memory.set(k,v),removeItem:k=>memory.delete(k)},sessionStorage:{getItem:()=>null,removeItem(){}},
    TextEncoder,TextDecoder,AbortController,Blob,URL,atob,btoa,crypto:require('node:crypto').webcrypto,setTimeout,clearTimeout,
  });
  vm.runInContext(source('webdav-sync.js'),context);
  vm.runInContext(source('app.js').replace(/\ninit\(\);\s*\n\}\)\(\);/,'\nglobalThis.api=webdavSyncAdapter();globalThis.restore=applyNormalizedBackupV378;globalThis.reload=upgradeState;globalThis.clear=clearWebdavStorageV378;\n})();'),context);
  const api=context.api;
  api.state.banks=banks;
  api.state.settings.aiKey='private';
  api.connection=()=>({config:{endpoint:'https://example.invalid',username:'user'},password:'private'});
  api.confirm=()=>true;
  const sync=context.window.ShirohaSync;
  return {api,state:api.state,context,sync,async preview(){
    const session=await sync.open(api);
    const rows=await session.preview();
    return {rows,apply:session.apply};
  }};
}
async function transfer(device,action,index=0){
  const {rows,apply}=await device.preview();
  const row=rows[index];
  assert.equal(row.direction,action,row.reason);
  return apply(row,action);
}
test('题库同步在发送请求前拒绝非 HTTPS 地址',async()=>{
  const srv=server(),a=client(srv,[bank()]);
  a.api.connection=()=>({config:{endpoint:'http://example.invalid',username:'user'},password:'private'});
  await assert.rejects(a.preview(),/HTTPS/);
  assert.equal(srv.log.length,0);
});

test('仅重试一个题库时保留其他库的同步选择',async()=>{
  const srv=server(),a=client(srv,[bank(),bank('b2','英语')]);
  await transfer(a,'upload');
  await transfer(a,'upload',1);
  a.state.banks[0].name='修订版';
  const session=await a.sync.open(a.api);
  const first=a.state.webdavSync1.links.find(l=>l.localId==='b1');
  const [row]=await session.preview(new Set([first.id]));
  await session.apply(row,'upload',new Map([[first.id,true]]));
  assert.equal(a.state.webdavSync1.links.find(l=>l.localId==='b2').selected,true);
});

test('只发布选中的题库，图片与简答评分可往返，本机记录不跟随上传',async()=>{
  const srv=server(),a=client(srv,[bank(),bank('b2','英语')]),b=client(srv);
  const preview=await a.preview();
  assert.equal(preview.rows.length,2);
  assert.equal(srv.log.length,1);
  assert.equal(srv.files.size,0);
  await preview.apply(preview.rows[0],'upload');
  const encoded=[...srv.files.values()].map(f=>new TextDecoder().decode(f.bytes)).join('');
  assert.doesNotMatch(encoded,/private|studyNotes|inkStrokes|practicedIds|英语|recallV1|sourceFileId/);
  assert.equal(srv.files.size,2);
  assert.equal((await a.preview()).rows[0].direction,'same');
  await transfer(b,'download');
  const local=b.state.banks[0],id=local.id;
  assert.notEqual(id,'b1');
  assert.ok(local.questions[0].question.includes(image));
  assert.ok(local.questions[0].options[0].text.includes(image));
  assert.equal(local.questions[1].rubric[0].points,5);
  assert.equal(local.questions[0].analysis,'说明');
  b.context.reload();
  assert.equal(local.questions[0].analysis,'说明');
  assert.equal((await b.preview()).rows[0].direction,'same');
  local.name='改名';local.questions.reverse();local.questions[0].answer=['修正'];
  await transfer(b,'upload');
  a.state.wrongBook.b1=[{id:'q1',wrongCount:3}];a.state.favorites.b1=['q1'];
  a.state.records=[{bankId:'b1',details:[{questionId:'q1'}]}];
  await transfer(a,'download');
  const updated=a.state.banks[0];
  assert.equal(updated.name,'改名');
  assert.equal(updated.id,'b1');
  assert.equal(updated.questions[0].answer[0],'修正');
  assert.equal(updated.questions[1].inkStrokes[0].tool,'private');
  assert.equal(updated.studyNotes.q1.text,'private');
  assert.equal(a.state.wrongBook.b1[0].wrongCount,3);
  assert.equal(a.state.favorites.b1[0],'q1');
  assert.equal((await a.preview()).rows[0].direction,'same');
});
test('改题后按本机规则失效记忆复习，更新收藏、错题快照且保留历史记录',async()=>{
  const srv=server(),a=client(srv,[bank()]),b=client(srv);
  await transfer(a,'upload');await transfer(b,'download');
  const old=b.state.banks[0],original=old.questions[0];
  old.recallV1={q1:{reviews:[[12,3]]},q2:{reviews:[[34,2]]}};
  b.state.wrongBook[old.id]=[{id:'q1',nativeQuestion:original}];
  b.state.crossPlatformMeta.favoriteQuestions[old.id]={q1:{question:original,favoritedAt:123}};
  b.state.records=[{bankId:old.id,details:[{questionId:'q1',nativeQuestion:original}]}];
  a.state.banks[0].questions[0].answer=['A'];
  await transfer(a,'upload');await transfer(b,'download');
  assert.equal(b.state.banks[0].recallV1.q1,undefined);
  assert.equal(b.state.banks[0].recallV1.q2.reviews[0][0],34);
  assert.equal(b.state.crossPlatformMeta.favoriteQuestions[old.id].q1.question.answer[0],'A');
  assert.equal(b.state.wrongBook[old.id][0].nativeQuestion.answer[0],'A');
  assert.equal(b.state.records[0].details[0].nativeQuestion.answer[0],'B');
  b.api.enable(true);assert.equal(b.api.enabled(),true);
  b.context.clear();assert.equal(b.api.enabled(),false);
});
test('冲突和删除已学习题时保留原库与记录，仅云端副本保持关联',async()=>{
  const srv=server(),a=client(srv,[bank()]),b=client(srv);
  await transfer(a,'upload');await transfer(b,'download');
  a.state.banks[0].name='甲';b.state.banks[0].name='乙';
  await transfer(b,'upload');
  const preview=await a.preview();
  assert.equal(preview.rows[0].direction,'conflict');
  await preview.apply(preview.rows[0],'both');
  assert.equal(a.state.banks[0].studyNotes.q1.text,'private');
  assert.equal(a.state.banks[1].name,'乙');
  assert.equal(a.state.webdavSync1.links[0].localId,a.state.banks[1].id);
  a.state.favorites[a.state.banks[1].id]=['q1'];
  b.state.banks[0].questions.shift();await transfer(b,'upload');
  assert.equal(await transfer(a,'download'),'both');
  assert.equal(a.state.banks.length,3);
  assert.equal(a.state.banks[1].questions.length,2);
});
test('不支持条件写或缺失强 ETag 时禁止写入。提交响应丢失可读回确认',async()=>{
  for(const option of ['ignore','weak']){
    const srv=server(),a=client(srv,[bank()]);srv[option]=true;
    await assert.rejects(transfer(a,'upload'),/条件写入/);
    assert.equal(srv.files.size,0);
    assert.equal(a.state.webdavSync1,undefined);
  }
  const srv=server(),a=client(srv,[bank()]);srv.timeout=true;
  await transfer(a,'upload');
  assert.equal((await a.preview()).rows[0].direction,'same');
});
test('云端并发写入和本地预览后编辑均停止覆盖',async()=>{
  const srv=server(),a=client(srv,[bank()]),b=client(srv);
  await transfer(a,'upload');await transfer(b,'download');
  a.state.banks[0].name='A';
  let p=await a.preview();
  a.state.banks[0].questions.reverse();
  await assert.rejects(p.apply(p.rows[0],'upload'),/预览/);
  p=await a.preview();
  b.state.banks[0].name='B';await transfer(b,'upload');
  await assert.rejects(p.apply(p.rows[0],'upload'),/预览/);
  assert.equal((await a.preview()).rows[0].direction,'conflict');
  assert.equal((await b.preview()).rows[0].direction,'same');
  srv.beforePut=file=>{if(file==='index.json')srv.write(file,srv.files.get(file).bytes)};
  b.state.banks[0].name='new';
  await assert.rejects(transfer(b,'upload'),/清单/);
});
test('下载校验失败、浏览器配额不足或配置切换不应用旧基线',async()=>{
  const srv=server(),a=client(srv,[bank()]),b=client(srv);
  await transfer(a,'upload');
  const body=[...srv.files.keys()].find(n=>n.startsWith('bank-'));
  const old=srv.files.get(body);
  srv.write(body,new Uint8Array(old.bytes.length));
  await assert.rejects(transfer(b,'download'),/摘要/);
  assert.equal(b.state.banks.length,0);
  srv.files.set(body,old);
  b.context.localStorage.setItem=()=>{throw new Error('full')};
  await assert.rejects(transfer(b,'download'),/存储/);
  assert.equal(b.state.banks.length,0);assert.equal(b.state.webdavSync1,undefined);
  a.api.connection=()=>({config:{endpoint:'https://example.invalid',username:'other'},password:''});
  assert.equal((await a.preview()).rows.length,2);
});
test('拒绝不可信路径、重复题 ID、外部图片和不支持的题型',async()=>{
  const srv=server(),a=client(srv,[bank()]);
  await transfer(a,'upload');
  const read=file=>JSON.parse(new TextDecoder().decode(srv.files.get(file).bytes));
  const index=read('index.json'),entry=index.banks[0];
  const payload=()=>read('bank-'+entry.id+'-'+entry.sha256+'.json');
  assert.throws(()=>a.sync.parseIndex({...index,banks:[{...entry,id:'../outside'}]}));
  for(const revision of [0,1.1,Number.MAX_SAFE_INTEGER])assert.throws(()=>a.sync.parseIndex({...index,revision}));
  for(const mutate of [q=>q[0].id=q[1].id,q=>q[0].images[0].localPath='file:///x',q=>q[0].options[0].text='![x](https://example.invalid/x)',q=>q[0].type='UNKNOWN']){
    const data=payload();mutate(data.bank.questions);assert.throws(()=>a.sync.decodeBank(a.api,data,entry));
  }
});
test('首次提交后断网，保留预留标识，重试只确认一次',async()=>{
  const srv=server(),a=client(srv,[bank()]);
  srv.interrupt=true;
  await assert.rejects(transfer(a,'upload'));
  const reserved=a.state.webdavSync1.links[0];
  assert.equal(reserved.pending,true);
  assert.equal(reserved.sha256,undefined);
  srv.interrupt=srv.offline=false;
  const retry=await a.preview();
  assert.equal(retry.rows.length,1);
  assert.equal(retry.rows[0].direction,'align');
  await retry.apply(retry.rows[0],'align');
  assert.equal(a.state.webdavSync1.links[0].id,reserved.id);
  assert.equal(srv.log.filter(([method,file])=>method==='PUT'&&file==='index.json').length,1);
});
test('两端首次选择不同库不会相互覆盖，解除关联和删除不改云端',async()=>{
  const srv=server(),a=client(srv,[bank()]),b=client(srv,[bank('b2','英语')]);
  const first=await a.preview(),second=await b.preview();
  await first.apply(first.rows[0],'upload');
  await second.apply(second.rows[0],'upload');
  let p=await a.preview();
  assert.deepEqual(Array.from(p.rows,r=>r.direction),['same','download']);
  const original=srv.files.get('index.json');
  await p.apply(p.rows[0],'unlink');
  assert.equal(a.state.webdavSync1.links.length,0);
  assert.equal(a.state.banks.length,1);
  b.state.banks=[];
  p=await b.preview();
  assert.equal(p.rows[0].direction,'missing');
  await p.apply(p.rows[0],'unlink');
  assert.equal(b.state.banks.length,0);
  assert.equal(srv.files.get('index.json'),original);
});
test('忙碌题库推迟处理，备份覆盖后清除旧基线',async()=>{
  const srv=server(),a=client(srv,[bank()]);
  a.state.savedRound={refs:[{bankId:'b1'}]};
  assert.match((await a.preview()).rows[0].reason,/练习/);
  delete a.state.savedRound;
  await transfer(a,'upload');
  a.context.restore({banks:[bank()],records:[]},'overwrite');
  assert.equal(a.state.webdavSync1,undefined);
  assert.equal((await a.preview()).rows.length,2);
});
