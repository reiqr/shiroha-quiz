const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const vm=require('node:vm');
const source=fs.readFileSync(path.join(__dirname,'..','app.js'),'utf8');
const test=source.replace(/\ninit\(\);\s*\n\}\)\(\);/,
  'globalThis.api={hasBackupContent,deleteForReview(ids){renderAll=()=>{};toast=()=>{};deleteBanksV32(ids)},recordQuestionHtml,makeAnswerDetail,roundQuestionSignature,applyNormalizedBackupV378,applyExamScore,normalizeQuestion,state,practiceScopeV8916,filteredExamItemsV113,rangeBanks,normalizeBackupPayloadV23,buildBackupPayloadV23,hydrateStudyState,scopedRecords,studySummary,progressPool,focusStudy,timedDetail,reportRows,reportHits,repeatHits,hitAccuracy,sortQuestionEntries,medianTime,bandOf,mergeQuestions,chapterRangeRows,shareBank,restoreRound,studyMarkdown,practiceProgressKeyV58916};})();');
const filter={value:'new'};
let clock=0;
const context={console,window:{},document:{querySelector:s=>s==='#done-filter'?filter:null},
  performance:{now:()=>clock},localStorage:{getItem:()=>null},crypto:require('node:crypto').webcrypto,TextEncoder,TextDecoder,Blob,URL,btoa,setTimeout:()=>0};
vm.runInNewContext(test,context);
const api=context.api;
const rows=[['a',[]],['b',[{graded:true,d:{correct:false},r:{date:'2026-02-02'}}]],['c',[{graded:true,d:{correct:true},r:{date:'2026-01-01'}}]]];
const order=new Map([['c',1],['a',1],['b',1]]);
const sorted=n=>Array.from(api.sortQuestionEntries(rows,n,order,new Set(['c','b'])),r=>r[0]).join('');
assert.equal(sorted(0),'bca');
assert.equal(sorted(1),'bca');
assert.equal(sorted(2),'cba');
assert.equal(sorted(3),'acb');
assert.equal(sorted(4),'cab');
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

api.state.banks=banks;
api.state.activeBankId='c';
api.state.settings.practiceScope={type:'multi',value:['a','b']};
context.document.querySelector=s=>s==='#range-records'?{value:'bank:c'}:null;
assert.deepEqual(Array.from(api.rangeBanks('records'),b=>b.id),['c']);
assert.deepEqual(Array.from(api.filteredExamItemsV113('all','sequence',2),i=>i.bankId),['a','b']);
api.state.settings.practiceScope={type:'multi',value:['a','removed']};
assert.equal(api.practiceScopeV8916().type,'bank');
assert.equal(api.practiceScopeV8916().value,'a');
assert.equal(api.state.activeBankId,'c');

// 章节按名称合并，不按跨库可能冲突的 ID 合并。题干相同也要核对题目内容。
const base={...question,number:101,chapterId:'same',question:'1.5 加 1 等于多少？'};
const target={...banks[0],chapters:[{id:'same',title:'数学'}],questions:[base]};
const sourceBank={...banks[1],chapters:[{id:'other',title:'数学'},{id:'same',title:'应用'}],
  questions:[{...base,chapterId:'other'},{...base,chapterId:'other',answer:['B']},
    {...base,chapterId:'other',question:'15 加 1 等于多少？'},
    {...base,chapterId:'other',options:[...base.options].reverse()},
    {...base,chapterId:'same',number:'0102'}]};
const batch=api.mergeQuestions(target,sourceBank);
assert.equal(batch.questions.length,4);
assert.equal(batch.chapters.length,2);
assert.equal(batch.questions[0].chapterId,'same');
assert.equal(batch.questions.at(-1).chapterId,batch.chapters[1].id);
assert.notEqual(batch.chapters[1].id,'same');
assert.equal(batch.questions.at(-1).number,'0102');
assert.equal(api.chapterRangeRows(batch.questions,'101～102','new').length,4);
assert.equal(api.chapterRangeRows(batch.questions,'101-102','same').length,1);
assert.equal(api.chapterRangeRows(batch.questions,'102-101','new'),null);
assert.equal(api.chapterRangeRows([{number:'101-A'}],'101','new').length,0);

// 笔记只属于原库。分享题库和完整备份必须采用不同的导出范围。
target.studyNotes={q:{text:'个人理解',reasons:['遗忘'],excerpts:['摘录']}};
target.slashed={q:12345};
const backup=api.buildBackupPayloadV23([target],'all',true);
const restored=api.normalizeBackupPayloadV23(backup,'backup.json').banks[0];
assert.equal(backup.crossPlatform.slashedQuestions[0].questionKey,'q');
assert.equal(restored.slashed.q,12345);
assert.equal(api.shareBank(target).slashed,undefined);
api.state.banks=[restored];
api.state.activeBankId=restored.id;
assert.equal(api.filteredExamItemsV113('all','sequence',10).length,0);
assert.equal(api.progressPool('all','all',{type:'bank',value:'a'}).length,0);
assert.equal(restored.studyNotes.q.excerpts[0],'摘录');
assert.equal(restored.questions[0].chapterId,restored.chapters[0].id);
assert.doesNotMatch(JSON.stringify(api.shareBank(target)),/studyNotes|个人理解/);
assert.doesNotMatch(JSON.stringify(api.buildBackupPayloadV23([target])),/studyNotes|个人理解/);
assert.doesNotMatch(api.studyMarkdown('**题目**<script>alert(1)</script>'),/<script>/);

// 两个题库可以有相同题目 ID，恢复时按库和题目双重定位。
const saved={refs:[{bankId:'b',id:'q',key:'b#q'},{bankId:'a',id:'q',key:'a#q'}],
  idx:1,elapsed:1200,times:[['b#q',700]],details:[{sourceBankId:'b',questionId:'q'}],
  answerState:{'a#q':{chosen:['B']}},optionOrders:{'a#q':['B','A']}};
const round=api.restoreRound(saved,[target,banks[1]]);
assert.equal(round.items[round.idx].bankId,'a');
assert.equal(round.details[0].nativeQuestion.question,'Test');
assert.equal(round.times.get('b#q'),700);
assert.equal(round.answerState['a#q'].chosen[0],'B');
assert.equal(api.restoreRound(saved,[target]),null);
let recite=false,chapters=['same'];
context.document.querySelector=s=>s==='#chapter-filter'?{value:JSON.stringify(chapters)}:
  s==='#study-mode-choice'?{value:recite?'recite':'practice'}:null;
const key=()=>api.practiceProgressKeyV58916({type:'bank',value:'a'},'all','all');
const practiceKey=key();
recite=true;
assert.notEqual(key(),practiceKey);
recite=false;chapters.push('other');
assert.notEqual(key(),practiceKey);
console.log('Chapter ranges, merge, private notes and cross-bank round recovery passed');

// A changed explanation is safe. Grading or content changes must invalidate saved answers.
const signed={...saved,refs:saved.refs.map((ref,i)=>({...ref,signature:api.roundQuestionSignature(round.items[i].question)}))};
function resumeWith(change){
  return api.restoreRound(signed,[target,{...banks[1],questions:[{...question,...change}]}]);
}
assert.ok(resumeWith({analysis:'补充解析'}));
for(const change of [{answer:['B']},{options:[...question.options].reverse()},{question:'另一题'},{type:'multiple'}]){
  assert.equal(resumeWith(change),null);
}
const older={...saved,details:[{...saved.details[0],answer:['B']}]};
assert.equal(api.restoreRound(older,[target,banks[1]]),null);

// Invalid backups must never replace the original library. Explicit empty banks are valid.
context.localStorage.setItem=()=>{};
const overwrite=data=>api.applyNormalizedBackupV378(api.normalizeBackupPayloadV23(data,'backup.json'),'overwrite');
for(const broken of [[{}],[{questions:[{answer:['A']}]}],[{questions:[{question:{}}]}],[{questions:[question,question]}],[target,target]]){
  assert.throws(()=>overwrite({banks:broken}),/停止恢复/);
  assert.equal(api.state.banks[0],restored);
}
assert.throws(()=>overwrite({banks:[target],records:[{details:[null]}]}),/停止恢复/);
assert.equal(api.state.banks[0],restored);
api.state.sequenceTrails={test:{cursor:'a#q',drafts:{},records:[],bankIds:['a']}};
assert.equal(api.buildBackupPayloadV23(api.state.banks,'all_data',true).sequenceTrails,undefined);
context.localStorage.setItem=()=>{throw new Error('quota')};
assert.throws(()=>overwrite({banks:[{name:'空题库',questions:[]}]}),/回滚/);
assert.equal(api.state.banks[0].id,restored.id);
context.localStorage.setItem=()=>{};
assert.equal(api.state.sequenceTrails.test.cursor,'a#q');
overwrite({banks:[{name:'空题库',questions:[]}]});
assert.equal(api.state.sequenceTrails,undefined);
assert.equal(api.state.banks[0].questions.length,0);

const matching=[1,2].map(n=>({...question,id:'m'+n,type:'MATCHING',matchingGroupId:'g',commonAnalysis:'公共解析'}));
const subjective={id:'s',type:'SHORT',question:'简答',answer:['参考'],options:[]};
const pending={id:'exam',source:'考试',bankId:'a',total:1,correct:0,durationSeconds:80,earnedScore:0,totalScore:5,
  questionResults:[{question:subjective,userAnswer:['作答'],correct:false,earnedScore:null,maxScore:5,autoScored:false,sourceBankId:'a'}]};
const oldPractice={id:'practice',source:'练习',total:2,durationSeconds:138060,questionResults:results};
overwrite({banks:[{...banks[0],questions:[...matching,subjective,question]},banks[1]],studyRecords:[pending,oldPractice]});
api.hydrateStudyState();
const [paper,old]=api.state.records;
assert.equal(paper.wrong,0);
assert.equal(old.duration,4);
assert.equal(api.studySummary([old]).total,4);
assert.equal(api.studySummary([{mode:'练习',duration:12,details:[]}]).total,12);
assert.equal(api.studySummary([{mode:'练习',duration:500,details:[{elapsedMs:5020,chosen:[]},{elapsedMs:1010,chosen:['B']}]}]).total,1.01);
api.applyExamScore(paper,paper.details[0],4,'自评');
assert.equal(paper.nativeEarnedScore,4);
assert.equal(paper.passed,null);
paper.nativeEarnedScore=0; // 旧 Web 版本评过分但未同步原生总分的记录
const after=api.buildBackupPayloadV23(api.state.banks,'all_data',true);
assert.equal(after.crossPlatform.studyRecords[0].earnedScore,4);
assert.equal(after.crossPlatform.studyRecords[0].questionResults[0].earnedScore,4);
assert.equal(after.crossPlatform.studyRecords[1].durationSeconds,4);
assert.equal(api.state.banks[0].questions[0].type,'single');
for(const item of after.banks[0].questions.slice(0,2)){
  assert.equal(item.type,'MATCHING');
  assert.equal(item.matchingGroupId,'g');
  assert.equal(item.commonAnalysis,'公共解析');
}
console.log('Resume signatures, backup validation, active time and cross-platform grading passed');

// Exercise the exact file offered by the Web download link.
const guideText=fs.readFileSync(path.join(__dirname,'../data/ai-guide.md'),'utf8');
const example=JSON.parse(guideText.split('```json')[1].split('```')[0]);
overwrite({banks:[example]});
const pair=api.state.banks[0].questions.slice(-2);
assert.ok(pair.every(q=>q.type==='single' && q.matchingGroupId==='time-1'));
const exported=api.buildBackupPayloadV23(api.state.banks,'all_data',true).banks[0].questions.slice(-2);
assert.ok(exported.every(q=>q.type==='MATCHING' && q.matchingGroupId==='time-1'));
assert.equal(exported.map(q=>q.answer[0]).join(''),'CB');

// #176: each answer in a multi-bank record must retain its own historical question.
context.document.getElementById=()=>({});
const original={...question,question:'长题干'.repeat(50)+'结尾',analysis:'向东流',
  options:[{key:'A',text:'东 < 西'},{key:'B',text:'向西'}]};
const detail=api.makeAnswerDetail({bankId:'removed',bankName:'地理',question:original},['B'],false,1,1);
const record={bankId:api.state.banks[0].id,details:[detail]};
original.options[0].text='修改后的选项';
const html=api.recordQuestionHtml(record,detail,1);
for(const part of ['原题库已删除或不可用','结尾','东 &lt; 西','向西','作答　B','参考　A','向东流'])assert.ok(html.includes(part),part);
assert.ok(!html.includes('修改后的选项'));
const legacy=api.recordQuestionHtml(record,{...detail,nativeQuestion:null,question:'旧题摘要'},2);
assert.match(legacy,/未保存完整题目/);
assert.match(legacy,/旧题摘要/);
const picture='data:image/png;base64,AQ==';
const mixed={...detail,sourceBankId:record.bankId,nativeQuestion:{...question,options:[{key:'A',text:'![图]('+picture+')'},{key:'B',text:'文字'}]}};
const rendered=api.recordQuestionHtml(record,mixed,3);
assert.ok(!rendered.includes('原题库已删除'));
assert.ok(rendered.includes('文字')&&rendered.includes('放大选项图片')&&rendered.includes(picture));

// 删除最后一个题库后按时间回看，重载与完整备份恢复都应沿用当时的题目。
let persisted;
context.localStorage.setItem=(_,text)=>{persisted=text};
context.confirm=()=>true;
overwrite({banks:[banks[0],banks[1]]});
const first=api.makeAnswerDetail({bankId:'a',bankName:'甲',question:{...question,question:'甲库旧题'}},['B'],false,1,1);
const second=api.makeAnswerDetail({bankId:'b',bankName:'乙',question:{...question,question:'乙库旧题'}},['A'],true,1,1);
api.state.records=[{id:'one',mode:'练习',bankId:'a',bankName:'甲',details:[first],total:1},
  {id:'mix',mode:'考试',scopeType:'GROUP',bankId:'',details:[first,second],total:2}];
api.deleteForReview(['a']);
assert.equal(api.scopedRecords(api.state.banks).length,1);
assert.equal(api.scopedRecords(api.state.banks)[0].details[0].nativeQuestion.question,'乙库旧题');
api.deleteForReview(['b']);
const reloaded=JSON.parse(persisted);
assert.equal(reloaded.banks.length,0);
assert.equal(reloaded.records.length,2);
Object.assign(api.state,reloaded);
const payload176=JSON.parse(JSON.stringify(api.buildBackupPayloadV23([],'all_data',true)));
assert.ok(api.hasBackupContent(payload176,api.normalizeBackupPayloadV23(payload176,'history.json')));
assert.ok(!api.hasBackupContent({kind:'shiroha_quiz_full_backup'},{banks:[],records:[]}));
overwrite(payload176);
assert.equal(api.state.banks.length,0);
const history176=api.scopedRecords([],true);
assert.equal(history176.length,2);
assert.match(api.recordQuestionHtml(history176[0],history176[0].details[0],1),/甲库旧题/);
assert.match(api.recordQuestionHtml(history176[1],history176[1].details[1],2),/乙库旧题/);
const cloze176=api.recordQuestionHtml(record,{...detail,type:'cloze',answer:[],chosen:['B'],
  nativeQuestion:{question:'选择合适单词',clozeItems:[{number:1,options:question.options,answer:'A',analysis:'每空解析'}]}},1);
for(const part of ['第1空','每空解析','</b>A','</b>B'])assert.ok(cloze176.includes(part),part);
console.log('Deleted bank history: single-bank and mixed attempts, restart, records-only backup and cloze passed');
