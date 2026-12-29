/* 按题库手动同步。版本正文只创建，不覆盖。只有带条件写入的清单才发布新版本。 */
window.ShirohaSync=(()=>{
  'use strict';
  const directory='ShirohaQuiz/Sync/v1', indexLimit=2*1024*1024, bankLimit=24*1024*1024;
  const encoder=new TextEncoder();
  const randomId=()=>Array.from(crypto.getRandomValues(new Uint8Array(16)),x=>x.toString(16).padStart(2,'0')).join('');
  const strong=etag=>typeof etag==='string'&&/^"[\x21\x23-\x7e]+"$/.test(etag);
  const encode=obj=>encoder.encode(JSON.stringify(obj));
  const check=(ok,message='题库格式不受支持，未应用此版本。')=>{if(!ok)throw new Error(message)};
  const string=x=>typeof x==='string';
  const id=x=>string(x)&&x.trim()!==''&&!/[\u0000-\u001f]/.test(x)&&!(x in Object.prototype);
  const unique=items=>Array.isArray(items)&&items.every(x=>id(x?.id))&&new Set(items.map(x=>x.id)).size===items.length;
  const record=(x,keys)=>x&&typeof x==='object'&&!Array.isArray(x)&&Object.keys(x).every(k=>keys.includes(k));
  const integer=n=>Number.isSafeInteger(n)&&n>=0;
  const equal=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
  const missing='题库在预览后已发生变化，请重新检查。';
  const unsupported='服务端未验证条件写入，已停止上传。请检查强 ETag、跨域响应头和条件写入支持，或使用完整备份。';
  const fields=['id','name','groupName','questionCount','sha256','size'];
  function parseIndex(data){
    check(record(data,['schemaVersion','revision','banks'])&&data.schemaVersion===1&&integer(data.revision)
      &&data.revision>0&&data.revision<Number.MAX_SAFE_INTEGER&&unique(data.banks),'云端清单格式或版本无效。');
    for(const b of data.banks){
      check(record(b,fields)&&/^[a-f0-9]{32}$/.test(b.id)&&string(b.sha256)&&/^[a-f0-9]{64}$/.test(b.sha256)
        &&string(b.name)&&b.name.trim()&&string(b.groupName)&&integer(b.questionCount)&&b.questionCount>0
        &&integer(b.size)&&b.size>0&&b.size<=bankLimit,'云端清单含无效题库信息或超过 24 MiB 的题库。');
    }
    return data;
  }
  function imageSize(uri){
    check(string(uri)&&/^data:image\/(?:png|jpeg|webp|gif|bmp);base64,[A-Za-z0-9+/]+={0,2}$/.test(uri),'题图必须是内嵌的 PNG、JPEG、WebP、GIF 或 BMP。');
    const encoded=uri.slice(uri.indexOf(',')+1);
    check(encoded.length%4!==1,'图片编码无效。');
    let bytes;
    try{bytes=atob(encoded)}catch{throw new Error('图片编码无效。')}
    const format=bytes.startsWith('\x89PNG\r\n\x1a\n')?'png':bytes.startsWith('\xff\xd8\xff')?'jpeg':
      bytes.startsWith('RIFF')&&bytes.slice(8,12)==='WEBP'?'webp':/^GIF8[79]a/.test(bytes)?'gif':bytes.startsWith('BM')?'bmp':'';
    check(format&&uri.startsWith('data:image/'+format+';')&&bytes.length>12,'图片损坏或文件类型与内容不符。');
    return bytes.length;
  }
  function validateText(text){
    check(string(text));
    let embedded=0;
    for(const match of text.matchAll(/!\[[^\]\n]*\]\(([^)\n]*)\)/g)){imageSize(match[1]);embedded++}
    check(embedded===(text.match(/data:image\//gi)||[]).length,'题目含不完整的图片。');
    check(!/\[\[DOCX_IMAGE_\d+\]\]/.test(text),'题目含缺失的图片引用。');
  }
  const option=({key,text})=>({key,text});
  const questionKeys=['id','number','type','matchingGroupId','commonAnalysis','question','analysis','category','chapterId','score',
    'options','answer','rubric','clozeItems','blankAnswers','images','subject','grade','difficulty','knowledgePoints','tags','source','version','reviewStatus'];
  const types=['SINGLE','MULTIPLE','JUDGE','MATCHING','BLANK','SHORT','CLOZE'];
  function validateOptions(options){
    check(Array.isArray(options)&&new Set(options.map(o=>o.key)).size===options.length);
    for(const o of options){
      check(record(o,['key','text'])&&id(o.key));validateText(o.text);
    }
  }
  function validateBank(bank){
    check(record(bank,['id','name','groupName','chapters','questions'])&&string(bank.name)&&bank.name.trim()&&string(bank.groupName));
    check(unique(bank.chapters)&&unique(bank.questions)&&bank.questions.length,'题库为空、章节或题目 ID 缺失或重复，无法安全关联。');
    const chapters=new Set(bank.chapters.map(c=>c.id));
    for(const c of bank.chapters)check(record(c,['id','title'])&&string(c.title)&&c.title.trim());
    for(const q of bank.questions){
      check(record(q,questionKeys)&&types.includes(q.type)&&string(q.number)&&string(q.question)&&(q.question.trim()||q.images?.length)&&string(q.analysis)&&string(q.category)
        &&(!q.chapterId||chapters.has(q.chapterId))&&(q.score===undefined||Number.isFinite(q.score))&&integer(q.version)
        &&Array.isArray(q.answer)&&q.answer.every(string)&&unique(q.images));
      for(const k of ['chapterId','matchingGroupId','commonAnalysis','subject','grade','difficulty','source','reviewStatus'])if(k in q)check(string(q[k]));
      for(const k of ['knowledgePoints','tags'])if(k in q)check(Array.isArray(q[k])&&q[k].every(string));
      if(q.source)check(!/[\\/:]/.test(q.source));
      check(q.type==='MATCHING'?id(q.matchingGroupId):!q.matchingGroupId);
      validateOptions(q.options);
      for(const t of [q.question,q.analysis,q.commonAnalysis||'',...q.answer])validateText(t);
      if(q.blankAnswers)check(q.type==='BLANK'&&Array.isArray(q.blankAnswers)&&q.blankAnswers.every(a=>Array.isArray(a)&&a.every(string)));
      if(q.rubric)check(q.type==='SHORT'&&Array.isArray(q.rubric)&&q.rubric.every(r=>record(r,['description','points'])&&string(r.description)&&Number.isFinite(r.points)));
      if(q.type==='CLOZE'||q.clozeItems){
        check(q.type==='CLOZE'&&Array.isArray(q.clozeItems)&&q.clozeItems.length);
        for(const c of q.clozeItems){
          check(record(c,['number','answer','analysis','options'])&&integer(c.number)&&string(c.answer));
          validateOptions(c.options);validateText(c.analysis);
        }
      }
      for(const img of q.images){
        check(record(img,['id','order','localPath','width','height','sizeBytes'])&&integer(img.order)
          &&(img.width==null||integer(img.width))&&(img.height==null||integer(img.height))&&imageSize(img.localPath)===img.sizeBytes,'题图格式或大小不符。');
      }
    }
    return bank;
  }
  // 只传输协议字段。批注、笔记、学习记录、设备路径、个人设置和密钥均留在本机。
  function wireQuestion(q){
    const type=q.matchingGroupId?'MATCHING':q.type.toUpperCase();
    const out={id:q.id,number:String(q.number??''),type};
    if(q.matchingGroupId)Object.assign(out,{matchingGroupId:q.matchingGroupId,commonAnalysis:q.commonAnalysis||''});
    const images=[];
    function append(img){
      const localPath=String(img.dataUrl||img.localPath||'').replace(/^data:image\/jpg;/,'data:image/jpeg;');
      const order=images.length+1;
      images.push({id:img.id||'image_'+order,localPath,order,width:img.width??undefined,height:img.height??undefined,sizeBytes:imageSize(localPath)});
    }
    const embedded=new Set();
    out.question=q.question.replace(/!\[([^\]\n]*)\]\((data:image\/[^)]+)\)/gi,(_,alt,src)=>{
      const match=(q.images||[]).find(img=>(img.dataUrl||img.localPath)===src&&!embedded.has(img));
      if(match)embedded.add(match);
      append(match||{dataUrl:src});
      return match?'':'【'+(alt||'题图')+'】';
    }).trim()||'【题图】';
    for(const img of q.images||[])if(!embedded.has(img))append(img);
    if(!images.length)check(q.question.trim(),'题干为空，无法同步。');
    Object.assign(out,{analysis:q.analysis||'',category:q.category||''});
    if(q.chapterId)out.chapterId=q.chapterId;
    if(q.score!=null)out.score=q.score;
    out.options=(q.options||[]).map(option);
    out.answer=q.answer||[];
    if(q.rubric?.length)out.rubric=q.rubric.map(({description,points})=>({description,points}));
    if(q.clozeItems?.length)out.clozeItems=q.clozeItems.map(c=>({number:c.number,answer:c.answer,analysis:c.analysis||'',options:c.options.map(option)}));
    if(q.blankAnswers?.length)out.blankAnswers=q.blankAnswers;
    out.images=images;
    for(const key of ['subject','grade','difficulty','knowledgePoints','tags'])if(q[key]?.length)out[key]=q[key];
    if(q.source&&!/[\\/:]/.test(q.source))out.source=q.source;
    out.version=q.version??1;
    if(q.reviewStatus&&q.reviewStatus!=='approved')out.reviewStatus=q.reviewStatus;
    return out;
  }
  function encodeBank(local,remoteId){
    const bank=validateBank({id:remoteId,name:local.name,groupName:local.groupName||'未分组',
      chapters:(local.chapters||[]).map(({id,title})=>({id,title})),questions:local.questions.map(wireQuestion)});
    const bytes=encode({schemaVersion:1,bank});
    check(bytes.length<=bankLimit,'题库超过同步上限 24 MiB，请拆分后重试。');
    return bytes;
  }
  function decodeBank(api,data,entry){
    const bank=data?.bank;
    check(record(data,['schemaVersion','bank'])&&data.schemaVersion===1&&bank?.id===entry.id&&bank.name===entry.name
      &&bank.groupName===entry.groupName&&bank.questions?.length===entry.questionCount,'题库与清单不一致。');
    validateBank(bank);
    const questions=bank.questions.map((q,i)=>{
      const normalized=api.normalize(q,i);
      check(normalized.type===(q.type==='MATCHING'?'single':q.type.toLowerCase())&&normalized.id===q.id
        &&normalized.analysis===q.analysis&&(!q.question||normalized.question===q.question||normalized.question.startsWith(q.question+'\n'))
        &&(q.score===undefined||normalized.score===q.score)
        &&equal(normalized.answer,q.answer)&&equal(normalized.options.map(option),q.options.map(option))
        &&equal(normalized.blankAnswers||[],q.blankAnswers||[])&&equal(normalized.rubric||[],q.rubric||[]),
        '第 '+(i+1)+' 题的题干、解析、选项或评分内容无法完整保留。');
      return normalized;
    });
    return {name:bank.name,groupName:bank.groupName,chapters:bank.chapters,questions};
  }
  function readJson(bytes){
    try{return JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(bytes))}
    catch{throw new Error('云端文件不是有效的 UTF-8 JSON。')}
  }
  async function readBytes(response,limit){
    const message='云端文件过大或与清单大小不符。';
    check(Number(response.headers.get('Content-Length')||0)<=limit,message);
    check(response.body,'云端文件为空。');
    const reader=response.body.getReader(),chunks=[];
    let length=0,expired=false;
    const timer=setTimeout(()=>{expired=true;reader.cancel().catch(()=>{})},120000);
    try{
      while(true){
        const {done,value}=await reader.read();
        check(!expired,'接收文件超时，请重新检查。');
        if(done)break;
        length+=value.length;check(length<=limit,message);chunks.push(value);
      }
    }finally{clearTimeout(timer);reader.cancel().catch(()=>{})}
    const bytes=new Uint8Array(length);
    let offset=0;
    for(const chunk of chunks){bytes.set(chunk,offset);offset+=chunk.length}
    return bytes;
  }
  function remoteStore(api,config,password){
    const request=(file,options={})=>api.request(config,password,directory+'/'+file,{...options,redirect:'error',timeoutMs:120000});
    const get=(file,allowMissing=false)=>request(file,{acceptStatuses:allowMissing?[200,404]:[200]});
    const put=(file,body,etag)=>request(file,{method:'PUT',body,acceptStatuses:[200,201,204,412],
      headers:{'Content-Type':'application/json; charset=utf-8',...(etag?{'If-Match':etag}:{'If-None-Match':'*'})}});
    const filename=b=>'bank-'+b.id+'-'+b.sha256+'.json';
    async function index(){
      const response=await get('index.json',true);
      if(response.status===404)return {data:{schemaVersion:1,revision:0,banks:[]},etag:null,exists:false};
      return {data:parseIndex(readJson(await readBytes(response,indexLimit))),etag:response.headers.get('ETag'),exists:true};
    }
    async function download(entry){
      const bytes=await readBytes(await get(filename(entry)),entry.size);
      check(bytes.length===entry.size&&await api.sha(bytes)===entry.sha256,'题库下载不完整或摘要不符。');
      return decodeBank(api,readJson(bytes),entry);
    }
    // 用随机探针实测创建、重复创建、正常更新和过期更新，避免代理忽略条件头。
    let verified=false;
    async function verify(){
      if(verified)return;
      await api.mkdir({...config,remoteDir:directory},password);
      const file='probe-'+randomId()+'.json',first=encode({probe:1}),second=encode({probe:2});
      check((await put(file,first)).status!==412,unsupported);
      try{
        const tag=(await get(file)).headers.get('ETag');
        check(strong(tag)&&(await put(file,second)).status===412,unsupported);
        check((await put(file,second,tag)).status!==412,unsupported);
        const next=(await get(file)).headers.get('ETag');
        check(strong(next)&&next!==tag&&(await put(file,first,tag)).status===412,unsupported);
        verified=true;
      }finally{
        try{await request(file,{method:'DELETE',acceptStatuses:[200,202,204,404,405]})}
        catch{api.warn('服务端未清理临时测试文件，文件不含题库数据。')}
      }
    }
    async function upload(entry,bytes,previous,localCheck,reserve){
      await verify();
      const current=await index();
      check(!current.exists||strong(current.etag),unsupported);
      check(current.data.banks.find(b=>b.id===entry.id)?.sha256===previous?.sha256,missing);
      const banks=current.data.banks.filter(b=>b.id!==entry.id).concat(entry);
      const manifest=encode(parseIndex({schemaVersion:1,revision:current.data.revision+1,banks}));
      check(manifest.length<=indexLimit,'清单超过 2 MiB。');
      localCheck();
      await put(filename(entry),bytes);
      await download(entry);
      localCheck();
      reserve();
      let failure;
      try{
        const response=await put('index.json',manifest,current.etag);
        if(response.status===412)failure=new Error('其他设备已更新清单，请重新检查后同步。');
      }catch(error){failure=error}
      // 服务器可能已经提交，但返回响应时断网。以读回的本库版本为准。
      const latest=await index();
      if(latest.data.banks.find(b=>b.id===entry.id)?.sha256!==entry.sha256)throw failure||new Error(missing);
    }
    return {index,download,upload};
  }
  function hasRemovedStudyData(state,bank,incoming){
    const keep=new Set(incoming.questions.map(q=>q.id)),bid=bank.id;
    const dropped=bank.questions.filter(q=>!keep.has(q.id));
    if(!dropped.length)return false;
    const keys=new Set(dropped.map(q=>q.id));
    const linked=[...Object.keys(bank.slashed||{}),...Object.keys(bank.studyNotes||{}),...Object.keys(bank.recallV1||{}),
      ...(bank.practicedIds||[]),...(state.favorites[bid]||[]),...(state.wrongBook[bid]||[]).map(e=>e.id)];
    return dropped.some(q=>q.inkStrokes?.length)||linked.some(x=>keys.has(x))||
      state.records.some(r=>r.details?.some(d=>(d.sourceBankId||r.bankId)===bid&&keys.has(d.questionId||d.nativeQuestion?.id)));
  }
  async function open(api){
    const {state,sha}=api;
    const {config,password}=api.connection();
    check(new URL(config.endpoint).protocol==='https:','题库同步需要 HTTPS 服务地址，请检查 WebDAV 配置。');
    const scope=await sha(encode([config.endpoint,config.username,directory]));
    const store=remoteStore(api,config,password);
    const saved=state.webdavSync1?.scope===scope?state.webdavSync1:{scope,links:[]};
    let base=saved;
    const localBy=localId=>state.banks.find(b=>b.id===localId);
    const localFingerprint=(bank,remoteId)=>sha(encodeBank(bank,remoteId));
    async function preview(only){
      const {data,etag,exists}=await store.index();
      const entries=new Map(data.banks.map(b=>[b.id,b])),remaining=new Map(state.banks.map(b=>[b.id,b]));
      const rows=[];
      async function add(local,remote,link){
        const key=link?.pending?link.localId:link?.id||remote?.id||local.id;
        if(only?.size&&!only.has(key))return;
        const row={local,remote,link,key,id:link?.id||remote?.id||randomId(),localId:link?.localId||local?.id,
          title:local?.name||remote?.name||link.name,selected:!!link&&link.selected!==false};
        rows.push(row);
        if(link&&(!local||(!remote&&!link.pending))){row.direction='missing';row.selected=false;return}
        if(local&&api.busy(local.id)){row.reason='练习、考试或编辑中，退出后再试。';return}
        if(local){
          try{row.hash=await localFingerprint(local,row.id)}
          catch(error){row.reason=error.message;return}
        }
        if(link?.pending)row.direction=!remote?'upload':row.hash===remote.sha256?'align':'conflict';
        else if(!link){row.direction=local?'upload':'download'}
        else{
          const changed=link.local!==row.hash,cloudChanged=link.sha256!==remote.sha256;
          row.direction=!changed&&!cloudChanged?'same':row.hash===remote.sha256?'align':
            changed&&cloudChanged?'conflict':changed?'upload':'download';
        }
        if(row.direction==='conflict')row.selected=false;
        if(exists&&!strong(etag)){
          row.noUpload=true;
          if(row.direction==='upload')row.reason=unsupported;
        }
      }
      for(const link of base.links){
        const local=remaining.get(link.localId),remote=entries.get(link.id);
        remaining.delete(link.localId);entries.delete(link.id);
        if(local||remote)await add(local,remote,link);
      }
      for(const local of remaining.values()){
        if(local.builtInLazy&&!local.questions.length)continue;
        await add(local,null,null);
      }
      for(const remote of entries.values())await add(null,remote,null);
      return rows;
    }
    async function apply(row,action,selection){
      const {id:remoteId,remote}=row;
      let localId=row.localId;
      check(!row.reason&&((action===row.direction&&!['same','missing','conflict'].includes(action))||
        (action==='both'&&row.link&&row.direction==='download')||
        (action==='unlink'&&row.link)||(row.direction==='conflict'&&['both','upload','download'].includes(action))),'该题库暂不能执行此操作。');
      let current=localBy(localId);
      let before=current&&JSON.stringify(current);
      function unchanged(){
        const latest=api.connection();
        check(latest.config.endpoint===config.endpoint&&latest.config.username===config.username&&latest.password===password,'连接配置已修改，请重新检查。');
        check(localId===undefined||(!api.busy(localId)&&JSON.stringify(localBy(localId))===before),missing);
        check(!api.stale(), '另一个标签页已更改数据，请刷新后重试。');
      }
      unchanged();
      if(current&&action!=='unlink')check(await localFingerprint(current,remoteId)===row.hash,missing);
      let incoming,cloudHash=remote?.sha256,localHash=row.hash;
      if(action==='upload'){
        check(current&&!row.noUpload,unsupported);
        check(!base.links.some(l=>l.id!==remoteId&&l.localId===current.id),missing);
        const bytes=encodeBank(current,remoteId);
        cloudHash=await sha(bytes);
        check(cloudHash===row.hash,missing);
        const entry={id:remoteId,name:current.name,groupName:current.groupName||'未分组',questionCount:current.questions.length,sha256:cloudHash,size:bytes.length};
        await store.upload(entry,bytes,remote,unchanged,()=>{
          if(row.link)return;
          // 首次发布前仅预留身份。若清单提交后断网，下次先按该身份核对，不重复新建题库。
          const pending={id:remoteId,localId:current.id,name:current.name,pending:true};
          const next={...base,links:base.links.concat(pending)};
          api.commit({webdavSync1:next});
          base=next;
        });
      }else if(action!=='unlink'){
        check(remote&&['download','both','align'].includes(action),missing);
        if(action!=='align'){
          incoming=await store.download(remote);
          localHash=await localFingerprint(incoming,remoteId);
          if(!current){
            // 只在所选库下载后比较完整正文（含逐题 ID 和顺序），同名或近似文本不构成关联依据。
            const candidates=[];
            for(const b of state.banks){
              if(!b.questions.length||b.name!==incoming.name||b.questions.length!==incoming.questions.length||api.busy(b.id)||base.links.some(l=>l.localId===b.id))continue;
              if(await localFingerprint(b,remoteId)===localHash)candidates.push(b);
            }
            if(candidates.length===1&&api.confirm('“'+incoming.name+'”与本地同名题库逐题一致，是否直接关联？取消将另存云端版本。')){
              current=candidates[0];before=JSON.stringify(current);localId=current.id;
              check(await localFingerprint(current,remoteId)===localHash,missing);
              incoming=null;action='align';
            }
          }
          else if(localHash===row.hash){incoming=null;action='align'}
          else if(action==='download'&&current&&hasRemovedStudyData(state,current,incoming)){
            if(!api.confirm('新版移除了有关联记录、错题、收藏或笔记的题目。是否保留本地原库和记录，另存云端版本？'))throw new Error('已保留本地原库，未下载。');
            action='both';
          }
        }
        const latest=await store.index();
        check(latest.data.banks.find(b=>b.id===remoteId)?.sha256===cloudHash,missing);
      }
      unchanged();
      let nextBank=current;
      const changes={};
      if(incoming){
        const updatedAt=new Date().toISOString();
        if(!current||action==='both'){
          nextBank={...incoming,id:'bank_'+randomId(),createdAt:updatedAt,updatedAt};
          changes.banks=state.banks.concat(nextBank);
        }else{
          const oldQuestions=new Map(current.questions.map(q=>[q.id,q]));
          for(const q of incoming.questions){
            const old=oldQuestions.get(q.id);
            if(old?.inkStrokes)q.inkStrokes=old.inkStrokes;
          }
          nextBank={...current,...incoming,updatedAt};
          if(current.recallV1){
            const unchanged=incoming.questions.filter(q=>{
              const old=oldQuestions.get(q.id);
              return old&&api.signature(old)===api.signature(q);
            });
            nextBank.recallV1=api.recall(current.recallV1,unchanged);
          }
          changes.banks=state.banks.map(b=>b===current?nextBank:b);
          const fresh=new Map(incoming.questions.map(q=>[q.id,q]));
          if(state.wrongBook[current.id]){
            changes.wrongBook={...state.wrongBook,[current.id]:state.wrongBook[current.id].map(w=>
              w.nativeQuestion&&fresh.has(w.id)?{...w,nativeQuestion:fresh.get(w.id)}:w)};
          }
          const favorites=state.crossPlatformMeta?.favoriteQuestions;
          if(favorites?.[current.id]){
            const meta=Object.fromEntries(Object.entries(favorites[current.id]).map(([id,item])=>
              [id,item.question&&fresh.has(id)?{...item,question:fresh.get(id)}:item]));
            changes.crossPlatformMeta={...state.crossPlatformMeta,favoriteQuestions:{...favorites,[current.id]:meta}};
          }
        }
        if(!state.activeBankId)changes.activeBankId=nextBank.id;
      }
      const links=base.links.filter(l=>l.id!==remoteId).map(l=>selection?.has(l.id)?{...l,selected:selection.get(l.id)}:l);
      if(action!=='unlink')links.push({id:remoteId,localId:nextBank.id,name:nextBank.name,local:localHash,sha256:cloudHash,selected:true});
      changes.webdavSync1={scope,links,lastAt:action==='unlink'?base.lastAt:new Date().toISOString()};
      api.commit(changes);
      base=changes.webdavSync1;
      return action;
    }
    return {preview,apply,lastAt:base.lastAt};
  }
  function mount(api,container){
    const {esc}=api;
    container.insertAdjacentHTML('afterend',`
      <section class="dav-sync">
        <div class="dav-sync-row">
          <label><input type="checkbox" id="webdav-sync-enable"> 启用题库同步</label>
          <button class="ghost" id="webdav-sync-check" type="button">立即同步</button>
        </div>
        <p class="muted">手动同步所选题库，不同步学习记录、批注、笔记和设置。使用独立目录 <code>${directory}/</code>。关闭后两端数据都保留。</p>
        <div id="webdav-sync-status" role="status"></div>
      </section>
      <dialog id="webdav-sync-dialog" aria-labelledby="webdav-sync-title">
        <h2 id="webdav-sync-title">题库同步</h2>
        <p class="muted" id="webdav-sync-target"></p>
        <p role="status" id="webdav-sync-summary"></p>
        <div id="webdav-sync-items"></div>
        <footer class="dav-sync-row">
          <button type="button" class="ghost" id="webdav-sync-cancel">取消</button>
          <button type="button" class="primary" id="webdav-sync-confirm" disabled>确认同步</button>
        </footer>
      </dialog>`);
    const el=name=>document.getElementById('webdav-sync-'+name);
    const enabled=el('enable'),checkButton=el('check'),dialog=el('dialog'),items=el('items'),summary=el('summary');
    const cancel=el('cancel'),submit=el('confirm'),status=el('status');
    let running=false,stopping=false,rows=[],session;
    const directions={upload:'上传到云端',download:'下载到本机',both:'保留两份',conflict:'两端均已修改',align:'内容相同，确认关联版本',unlink:'仅解除关联',same:'已同步',missing:'一端缺失，不自动恢复或删除'};
    const report=message=>{summary.textContent=message;status.textContent=message};
    const describe=b=>b?[b.groupName||'未分组',b.name,(b.questionCount??b.questions.length)+' 题'].join(' · '):'无';
    const reset=()=>{enabled.checked=api.enabled();checkButton.disabled=!enabled.checked;if(!enabled.checked)status.textContent=''};
    reset();
    enabled.onchange=()=>{
      try{api.enable(enabled.checked);reset()}
      catch{reset();status.textContent='未能保存同步开关，请检查浏览器本地存储。'}
    };
    function close(){
      if(running){stopping=true;cancel.disabled=true;summary.textContent='正在完成当前题库，随后停止…';return}
      dialog.close();
    }
    dialog.oncancel=e=>{e.preventDefault();close()};
    dialog.onclose=()=>{items.replaceChildren();rows=[];session=null;checkButton.focus()};
    cancel.onclick=close;
    const choices=()=>rows.flatMap((row,i)=>{
      const control=items.children[i];
      if(!control.querySelector('input:checked'))return [];
      return [{row,action:control.querySelector('select')?.value||row.direction}];
    });
    function update(){
      const count=choices().length;
      submit.disabled=!count||running;
      submit.textContent=count?'确认同步（'+count+'）':'确认同步';
    }
    function display(){
      items.innerHTML=rows.map((r,i)=>{
        const conflict=r.direction==='conflict';
        const options=conflict?['both',...(!r.noUpload?['upload']:[]),'download','unlink']:
          r.direction==='missing'?['unlink']:r.link?[r.direction,...(r.direction==='download'?['both']:[]),'unlink']:[];
        const disabled=!!r.reason||r.direction==='same';
        const direction=r.reason||directions[r.direction];
        return `<article>
          <label><input type="checkbox" value="${i}" ${disabled?'disabled':r.selected?'checked':''}>
            <span><strong>${esc(r.title)}</strong> · ${esc(direction)}</span></label>
          <p class="muted">本机　${esc(describe(r.local))}<br>云端　${esc(describe(r.remote))}</p>
          ${conflict?'<p>保留两份会保留本机原库及记录，另存并关联云端版本。</p>':''}
          ${options.length&&!r.reason?`<select aria-label="${esc(r.title)} 处理方式">${options.map(v=>'<option value="'+v+'">'+directions[v]+'</option>').join('')}</select>`:''}
        </article>`;
      }).join('')||'<p class="muted">本机和云端都没有可同步的题库。</p>';
      const count=d=>rows.filter(r=>r.direction===d&&!r.reason).length;
      report('待上传 '+count('upload')+' · 待下载 '+count('download')+' · 冲突 '+count('conflict')+' · 已同步 '+count('same')+
        (session.lastAt?'　上次成功 '+new Date(session.lastAt).toLocaleString():''));
      items.onchange=e=>{
        if(e.target.tagName==='SELECT'){
          const box=e.target.closest('article').querySelector('input');
          box.disabled=e.target.value==='same';
          box.checked=!box.disabled;
        }
        update();
      };
      submit.onclick=execute;
      update();
    }
    function finish(message,failed){
      running=false;
      report(message);
      cancel.disabled=false;cancel.textContent='关闭';
      submit.hidden=!failed;submit.disabled=false;
      submit.textContent='重新检查';
      submit.onclick=()=>start(failed);
    }
    async function start(only){
      if(running||!enabled.checked)return;
      running=true;stopping=false;
      items.replaceChildren();
      submit.hidden=false;submit.disabled=true;submit.textContent='确认同步';
      cancel.disabled=false;cancel.textContent='取消';
      if(!dialog.open)dialog.showModal();
      report('正在检查题库变化…');
      try{
        const {config}=api.connection();
        el('target').textContent=config.endpoint+'/'+directory+'/ · 仅同步勾选的题库，学习记录留在本机。';
        session=await open(api);
        rows=await session.preview(only);
        running=false;
        if(stopping){report('检查已取消，未更改题库。');close();return}
        display();
      }catch(error){finish('检查失败，'+error.message,only||new Set())}
    }
    async function execute(){
      const selected=choices();
      if(running||!selected.length)return;
      const warnings=selected.filter(({row,action})=>row.remote&&row.local&&['upload','download'].includes(action));
      if(warnings.length&&!api.confirm(warnings.map(({row,action})=>row.title+' 将'+(action==='upload'?'覆盖云端版本':'覆盖本机版本')).join('\n')+'\n确认继续？'))return;
      running=true;stopping=false;submit.disabled=true;cancel.textContent='停止后续同步';
      items.replaceChildren();
      const failed=new Set(),successes=[],selection=new Map();
      // 只记住本次预览中可选行的状态。重试一项时不取消其他题库的勾选。
      for(const r of rows)if(!r.reason&&!['same','missing'].includes(r.direction))selection.set(r.id,false);
      for(const {row} of selected)selection.set(row.id,true);
      let skipped=rows.length-selected.length;
      for(const {row,action} of selected){
        if(stopping){skipped++;failed.add(row.key);items.append(result(row.title+' · 已取消'));continue}
        summary.textContent='正在同步 '+row.title+'…';
        try{
          const done=await session.apply(row,action,selection);
          successes.push(row);
          items.append(result(row.title+' · '+directions[done]+'成功'));
        }catch(error){failed.add(row.key);items.append(result(row.title+' · 失败，'+error.message))}
      }
      finish('成功 '+successes.length+' · 跳过 '+skipped+' · 失败 '+(rows.length-skipped-successes.length),failed.size?failed:null);
      if(successes.length)api.refresh();
    }
    function result(message){const line=document.createElement('p');line.textContent=message;return line}
    checkButton.onclick=()=>start();
    return reset;
  }
  return {mount,open,encodeBank,decodeBank,parseIndex};
})();
