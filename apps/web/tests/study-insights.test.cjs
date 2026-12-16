const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const vm=require('node:vm');
const source=fs.readFileSync(path.join(__dirname,'..','app.js'),'utf8');
const test=source.replace(/\ninit\(\);\s*\n\}\)\(\);/,
  'globalThis.api={state,normalizeBackupPayloadV23,buildBackupPayloadV23,hydrateStudyState,scopedRecords,studySummary,progressPool,focusStudy,timedDetail,reportRows,reportHits,repeatHits,hitAccuracy,medianTime,bandOf};})();');
const filter={value:'new'};
let clock=0;
const context={console,window:{},document:{querySelector:s=>s==='#done-filter'?filter:null},
  performance:{now:()=>clock},localStorage:{getItem:()=>null},crypto:require('node:crypto').webcrypto,TextDecoder,Blob,URL,btoa,setTimeout:()=>0};
vm.runInNewContext(test,context);
const api=context.api;
const question={id:'q',type:'single',question:'Test',answer:['A'],options:[{key:'A',text:'a'},{key:'B',text:'b'}]};
const banks=['a','b','c'].map(id=>({id,name:id,groupName:id,questions:[question],practicedIds:id==='c'?['q']:[]}));
const results=banks.slice(0,2).map((b,i)=>({question,userAnswer:['A'],sourceBankId:b.id,correct:true,elapsedMs:i?3000:1000}));
const native={banks,crossPlatform:{wrongBook:[{bankId:'a',question,reviewed:false}],
  studyRecords:[{id:'r',source:'考试',title:'原生考试',total:2,correct:2,durationSeconds:7,questionResults:results}]}};
Object.assign(api.state,api.normalizeBackupPayloadV23(native,'test.json'));
api.hydrateStudyState();
const scope={type:'multi',value:['a','b']};
assert.equal(api.progressPool('all','all',scope).length,0);
const full=api.studySummary(api.scopedRecords(banks));
assert.equal(full.exams,1);
assert.equal(full.total,7);
assert.equal(full.mean,2000);
assert.equal(full.longest.d.sourceBankId,'b');
assert.equal(api.studySummary(api.scopedRecords([banks[0]])).total,1);
const out=api.buildBackupPayloadV23(api.state.banks,'all',true);
assert.equal(out.crossPlatform.wrongBook[0].reviewed,false);
assert.equal(out.crossPlatform.studyRecords[0].questionResults[1].elapsedMs,3000);
assert.equal(out.banks[2].practicedIds[0],'q');
assert.equal(api.buildBackupPayloadV23(api.state.banks).banks[2].practicedIds,undefined);
api.state.records=[];
filter.value='seen';
assert.equal(api.progressPool('all','all',scope).length,2);
assert.equal(api.studySummary(api.state.records).total,0);
const session={};
api.focusStudy(session,'a#q');clock=1000;
api.focusStudy(null,null);clock=9000;
api.focusStudy(session,'a#q');clock=9500;
api.focusStudy(null,null);
assert.equal(api.timedDetail(session,{bankId:'a',question},{}).elapsedMs,1500);
console.log('Study scope, coverage, whole and partial time, deletion and backup roundtrip passed');

const attempts=[1,2,3,4,5].map((day,i)=>({id:String(day),bankId:i===1?'b':'a',date:'2026-12-0'+day+'T09:00:00',mode:i===1?'考试':'练习',
  details:[{questionId:'same',chosen:i===3?[]:['A'],correct:i!==0,autoScored:i!==4,elapsedMs:[2000,4000,8000,30000,0][i]}]}));
const hits=api.reportHits(attempts);
assert.equal(api.medianTime(hits),4000);
assert.equal(api.repeatHits(hits).length,1);
assert.equal(api.repeatHits(hits)[0].r.id,'3');
assert.equal(api.hitAccuracy(hits),200/3);
assert.equal(api.reportRows(attempts,{period:'7'},'练习','2026-12-09').length,3);
assert.equal(api.reportRows(attempts,{period:'custom',from:'2026-12-02',to:'2026-12-02'},'考试').length,1);
assert.equal(api.bandOf(30000),1);
assert.equal(api.bandOf(30001),2);
