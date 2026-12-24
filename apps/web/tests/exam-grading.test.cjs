const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const source = fs.readFileSync(path.join(__dirname, '..', 'app.js'), 'utf8')
  .replace(/\ninit\(\);\s*\n\}\)\(\);/, `
globalThis.api={gradeExamText,applyExamScore,examPending,updateExamTotals,examPassScore,examReportScores,rate,reviewScoreText};
})();`);
const context = {localStorage:{getItem(){return null}},window:{},document:{querySelector:()=>null},console,URL,Blob,TextDecoder,btoa,
  crypto:require('node:crypto').webcrypto,setTimeout,clearTimeout};
vm.runInNewContext(source, context);
const {gradeExamText,applyExamScore,examPending,updateExamTotals,examPassScore,examReportScores,rate,reviewScoreText}=context.api;
assert.equal(examPassScore(7,'percent','60'),4.2);
assert.equal(examPassScore(7,'points','60'),null);
assert.equal(examPassScore(7,'points','4.5'),4.5);
assert.equal(examPassScore(7,'percent','101'),null);
assert.equal(examPassScore(7,'points',''),null);
assert.equal(examPassScore(7,'percent','0'),0);
(async()=>{
  const d={nativeQuestion:{question:'描述测量步骤'},type:'short',answer:['读数并写单位'],userAnswer:['先读数'],reviewable:true,autoScored:false,fullScore:5};
  const rec={details:[{score:3,correct:true},d],passScore:6,totalScore:8};
  updateExamTotals(rec);
  assert.equal(rec.passed,null);
  assert.equal(rec.wrong,0);
  const earlier={score:7,totalScore:10,passScore:6};
  assert.equal(reviewScoreText(rec),'3 / 3');
  assert.equal(rate(rec),null);
  assert.equal(examReportScores([rec]).passRate,null);
  assert.equal(examReportScores([rec,earlier]).meanScore,70);
  assert.equal(examReportScores([rec,earlier]).passRate,100);
  assert.equal(examReportScores([rec,earlier]).pending,1);
  assert.equal(examReportScores([{score:5,totalScore:7,passScore:60}]).passRate,null);
  const ask=async (rules,input)=>!input.rubric?{rubric:[{description:'读数',points:2},{description:'单位',points:2}]}:
    {criteria:[{index:0,score:2,evidence:'读数',reason:'正确'},{index:1,score:0,evidence:'',reason:'未写'}],needsReview:false};
  const result=await gradeExamText(d,ask);
  assert.equal(result.score,2.5);
  assert.equal(result.details[1].score,0);
  assert.equal(result.details[0].evidence,'读数');
  assert.equal(result.details[1].reason,'未写');
  assert.equal(result.review,false);
  assert.equal((await gradeExamText({...d,answer:[]},ask)).review,true);
  await assert.rejects(()=>gradeExamText({...d,userAnswer:['未引用']},ask),/校验失败/);
  assert.throws(()=>applyExamScore(rec,d,6,'自评'));
  applyExamScore(rec,d,result.score,'AI');
  assert.equal(rec.score,5.5);
  assert.equal(rec.passed,false);
  assert.equal(examReportScores([rec,earlier]).passRate,50);
  assert.equal(examReportScores([rec,earlier]).pending,0);
  applyExamScore(rec,d,5,'自评');
  assert.equal(rec.score,8);
  assert.equal(examReportScores([rec,earlier]).passRate,100);
  assert.equal(rec.correct,2);
  assert.equal(examPending(rec).length,0);
})().catch(err=>{console.error(err);process.exitCode=1});
