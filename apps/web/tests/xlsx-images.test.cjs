const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const appSource = fs.readFileSync(path.join(__dirname, '..', 'app.js'), 'utf8');
const testSource = appSource.replace(
  /\ninit\(\);\s*\n\}\)\(\);/,
  '\nglobalThis.xlsxTestApi = { extractXlsxSheetsV49, tableSheetsToQuestionsV49, readTableImportFileV49, prepareBankQuestions };\n})();'
);
assert.notEqual(testSource, appSource, 'Could not expose the current Web import functions');
const context = {
  localStorage: { getItem: () => null },
  console,
  document: {},
  window: {},
  crypto: require('node:crypto').webcrypto,
  TextDecoder,
  Blob,
  URL,
  btoa,
};
vm.createContext(context);
vm.runInContext(testSource, context, { filename: 'app.js' });

function makeStoredZip(parts) {
  const local = [];
  const central = [];
  let offset = 0;
  for (const [name, value] of Object.entries(parts)) {
    const fileName = Buffer.from(name);
    const data = Buffer.isBuffer(value) ? value : Buffer.from(value);
    const header = Buffer.alloc(30);
    header.writeUInt32LE(0x04034b50, 0);
    header.writeUInt16LE(20, 4);
    header.writeUInt32LE(data.length, 18);
    header.writeUInt32LE(data.length, 22);
    header.writeUInt16LE(fileName.length, 26);
    local.push(header, fileName, data);
    const directory = Buffer.alloc(46);
    directory.writeUInt32LE(0x02014b50, 0);
    directory.writeUInt16LE(20, 4);
    directory.writeUInt16LE(20, 6);
    directory.writeUInt32LE(data.length, 20);
    directory.writeUInt32LE(data.length, 24);
    directory.writeUInt16LE(fileName.length, 28);
    directory.writeUInt32LE(offset, 42);
    central.push(directory, fileName);
    offset += header.length + fileName.length + data.length;
  }
  const directory = Buffer.concat(central);
  const end = Buffer.alloc(22);
  end.writeUInt32LE(0x06054b50, 0);
  end.writeUInt16LE(Object.keys(parts).length, 8);
  end.writeUInt16LE(Object.keys(parts).length, 10);
  end.writeUInt32LE(directory.length, 12);
  end.writeUInt32LE(offset, 16);
  return Buffer.concat([...local, directory, end]);
}

async function main() {
  const sheet = `<worksheet xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheetData>
    <row r="1"><c r="A1" t="inlineStr"><is><t>题型</t></is></c><c r="B1" t="inlineStr"><is><t>题干</t></is></c><c r="C1" t="inlineStr"><is><t>答案</t></is></c></row>
    <row r="2" />
    <row r="3"><c r="A3" t="inlineStr"><is><t>判断题</t></is></c><c r="B3" t="inlineStr"><is><t>有图题</t></is></c><c r="C3" t="inlineStr"><is><t>正确</t></is></c></row>
    <row r="4"><c r="A4" t="inlineStr"><is><t>判断题</t></is></c><c r="B4" t="inlineStr"><is><t>无图题</t></is></c><c r="C4" t="inlineStr"><is><t>错误</t></is></c></row>
    </sheetData><drawing r:id="rId1"/></worksheet>`;
  const workbook = '<workbook><sheets><sheet name="题库" r:id="rId1"/></sheets></workbook>';
  const workbookRels = '<Relationships><Relationship Id="rId1" Target="worksheets/sheet1.xml"/></Relationships>';
  // Match Android's SpreadsheetImportTest, including Excel's styled empty cells.
  const rows = [
    ['题号','题型','题干','选项A','选项B','选项C','选项D','选项E','选项F','选项G','正确答案','解析','章节'],
    ['', '单选题','地球的卫星','月球','火星','','','','','','A','月球绕地球公转','天文'],
    ['', '', '最小的质数','1','2','','','','','','B','','数学'],
    ['42','单选题','水的化学式','H2O','CO2','','','','','','A','',''],
  ];
  for (const mode of ['csv', 'omitted', 'styled']) {
    const xml = rows.map((row, i) => '<row r="' + (i+1) + '">' + row.map((value, j) => {
      const ref = String.fromCharCode(65+j) + (i+1);
      if (!value) return mode === 'styled' ? `<c r="${ref}" s="1"/>` : '';
      return `<c r="${ref}" t="inlineStr"><is><t>${value}</t></is></c>`;
    }).join('') + '</row>').join('');
    const bytes = makeStoredZip({
      'xl/workbook.xml': workbook,
      'xl/_rels/workbook.xml.rels': workbookRels,
      'xl/worksheets/sheet1.xml': '<worksheet><sheetData>' + xml + '</sheetData></worksheet>',
    });
    const { questions } = await context.xlsxTestApi.readTableImportFileV49(mode === 'csv'
      ? { name:'questions.csv', text:async () => rows.map(row => row.join(',')).join('\r\n') }
      : { name:'questions.xlsx', arrayBuffer:async () => Uint8Array.from(bytes).buffer });
    assert.deepEqual(Array.from(questions, q => Number(q.number)), [1,2,42], mode);
    questions.forEach((q,i) => {
      const row = rows[i+1];
      assert.equal(q.type, 'single', mode);
      assert.equal(q.question, row[2], mode);
      assert.deepEqual(Array.from(q.options, o => [o.key,o.text]), [['A',row[3]],['B',row[4]]], mode);
      assert.deepEqual(Array.from(q.answer), [row[10]], mode);
      assert.equal(q.analysis, row[11] ? '答案：A。' + row[11] : '', mode);
      if (row[12]) assert.equal(q.importChapterTitle, row[12], mode);
    });
    const saved = context.xlsxTestApi.prepareBankQuestions(questions);
    assert.deepEqual(Array.from(saved.questions, q => q.number), [1,2,42], mode);
    assert.deepEqual(Array.from(saved.chapters, c => c.title), ['天文','数学'], mode);
    assert.equal(saved.questions[1].chapterId, saved.chapters[1].id);
    assert.equal(saved.questions[2].chapterId, undefined);
  }
  const sheetRels = '<Relationships><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/drawing" Target="../drawings/drawing1.xml"/></Relationships>';
  const drawing = `<xdr:wsDr><xdr:oneCellAnchor><xdr:from><xdr:row>0</xdr:row></xdr:from><a:blip r:embed="rId1"/></xdr:oneCellAnchor>
    <xdr:oneCellAnchor><xdr:from><xdr:row>2</xdr:row></xdr:from><a:blip r:embed="rId2"/></xdr:oneCellAnchor></xdr:wsDr>`;
  const drawingRels = '<Relationships><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/header.png"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/question.png"/></Relationships>';
  const png = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVQIHWP4z8DwHwAFgAI/ScL/nwAAAABJRU5ErkJggg==', 'base64');
  const parts = {
    'xl/workbook.xml': workbook,
    'xl/_rels/workbook.xml.rels': workbookRels,
    'xl/worksheets/sheet1.xml': sheet,
    'xl/worksheets/_rels/sheet1.xml.rels': sheetRels,
    'xl/drawings/drawing1.xml': drawing,
    'xl/drawings/_rels/drawing1.xml.rels': drawingRels,
    'xl/media/header.png': png,
    'xl/media/question.png': png,
  };
  const zip = makeStoredZip(parts);
  const file = { arrayBuffer: async () => zip.buffer.slice(zip.byteOffset, zip.byteOffset + zip.byteLength) };
  const sheets = await context.xlsxTestApi.extractXlsxSheetsV49(file);
  assert.equal(sheets.length, 1);
  assert.equal(sheets[0].rows[1].sourceRow, 3);
  const result = context.xlsxTestApi.tableSheetsToQuestionsV49(sheets, 'sample.xlsx');
  assert.equal(result.questions.length, 2);
  assert.equal(result.questions[0].images.length, 1);
  assert.equal(result.questions[1].images.length, 0);
  assert.ok(result.warnings.some(warning => warning.includes('第 1 行')));
  // Blank D3 contains a drawing only. E3 contains both text and the same drawing.
  const optionSheet = sheet.replace('</row>', '<c r="D1" t="inlineStr"><is><t>选项A</t></is></c><c r="E1" t="inlineStr"><is><t>选项B</t></is></c></row>')
    .replace('判断题','单选题').replace('正确</t></is></c></row>', 'B</t></is></c><c r="E3" t="inlineStr"><is><t>说明</t></is></c></row>');
  const anchored = drawing.replace('<xdr:row>0', '<xdr:col>4</xdr:col><xdr:row>2')
    .replace('<xdr:from><xdr:row>2','<xdr:from><xdr:col>3</xdr:col><xdr:row>2');
  const optionZip = makeStoredZip({...parts,'xl/worksheets/sheet1.xml':optionSheet,'xl/drawings/drawing1.xml':anchored});
  const optionSheets = await context.xlsxTestApi.extractXlsxSheetsV49({
    arrayBuffer: async () => optionZip.buffer.slice(optionZip.byteOffset,optionZip.byteOffset+optionZip.byteLength)
  });
  const picture = context.xlsxTestApi.tableSheetsToQuestionsV49(optionSheets, 'options.xlsx').questions[0];
  assert.equal(picture.images?.length||0,0);
  assert.deepEqual(Array.from(picture.options,o=>o.key),['A','B']);
  assert.match(picture.options[0].text,/^!\[.*data:image\/png/);
  assert.match(picture.options[1].text,/^说明 .*data:image\/png/);
  assert.equal(picture.answer[0],'B');
  const cellSheet = '<worksheet><sheetData><row r="1">'+
    ['题号','题干','选项A','选项B','答案','解析','配图一','配图二'].map((v,i)=>'<c r="'+'ABCDEFGH'[i]+'1" t="inlineStr"><is><t>'+v+'</t></is></c>').join('')+
    '</row><row r="2"/><row r="3"><c r="A3"><v>220</v></c><c r="B3"><v>看图选择</v></c>'+
    '<c r="C3"><f>_xlfn.DISPIMG(&quot;PICTURE&quot;,1)</f><v>#VALUE!</v></c><c r="D3"><v>pics/b.png</v></c>'+
    '<c r="E3"><v>B</v></c><c r="F3" t="e" vm="1"><v>#VALUE!</v></c><c r="G3"><v>one.png</v></c><c r="H3"><v>two.png</v></c></row>'+
    '<row r="4"><c r="A4"><v>221</v></c><c r="B4"><v>判断题干</v></c><c r="C4"><v>甲</v></c><c r="D4"><v>乙</v></c><c r="E4"><v>A</v></c><c r="F4"><v>../bad.png</v></c><c r="G4"><v>missing.png</v></c><c r="H4"><v>dup.png</v></c></row></sheetData></worksheet>';
  const book=makeStoredZip({...parts,'xl/worksheets/sheet1.xml':cellSheet,
    'xl/cellimages.xml':'<etc:cellImage><xdr:cNvPr name="PICTURE"/><a:blip r:embed="rId1"/></etc:cellImage>',
    'xl/_rels/cellimages.xml.rels':drawingRels.replaceAll('../media/','media/'),
    'xl/metadata.xml':'<metadataType name="XLRICHVALUE"/><futureMetadata name="XLRICHVALUE"><bk><xlrd:rvb i="0"/></bk></futureMetadata><valueMetadata><bk><rc t="1" v="0"/></bk></valueMetadata>',
    'xl/richData/rdrichvalue.xml':'<rv s="0"><v>0</v></rv>',
    'xl/richData/rdrichvaluestructure.xml':'<s t="_localImage"><k n="_rvRel:LocalImageIdentifier"/></s>',
    'xl/richData/richValueRel.xml':'<rel r:id="rId2"/>',
    'xl/richData/_rels/richValueRel.xml.rels':drawingRels});
  const pack=makeStoredZip({'quiz.xlsx':book,'pics/b.png':png,'one.png':png,'two.png':png,'x/dup.png':png,'y/dup.png':png});
  const parsed=await context.xlsxTestApi.readTableImportFileV49({name:'figures.zip',arrayBuffer:async()=>pack.buffer.slice(pack.byteOffset,pack.byteOffset+pack.length)});
  assert.deepEqual(Array.from(parsed.questions,q=>String(q.number)),['220','221']);
  assert.deepEqual(Array.from(parsed.questions,q=>q.images.length),[2,0]);
  assert.equal(parsed.questions[0].options.filter(o=>o.text.includes('data:image/')).length,2);
  assert.ok(parsed.questions[0].analysis.includes('data:image/'));
  for(const hint of ['F4','G4','H4','x/dup.png','y/dup.png'])assert.ok(parsed.warnings.some(w=>w.includes(hint)),parsed.warnings.join(','));
  const broken = makeStoredZip({ ...parts, 'xl/media/question.png': Buffer.from('broken image') });
  const brokenFile = { arrayBuffer: async () => broken.buffer.slice(broken.byteOffset, broken.byteOffset + broken.byteLength) };
  const brokenSheets = await context.xlsxTestApi.extractXlsxSheetsV49(brokenFile);
  const brokenResult = context.xlsxTestApi.tableSheetsToQuestionsV49(brokenSheets, 'broken.xlsx');
  assert.equal(brokenResult.questions.length, 2);
  assert.equal(brokenResult.questions[0].images.length, 0);
  assert.ok(brokenResult.warnings.some(warning => warning.includes('图片格式或内容损坏')));
  console.log('CSV and XLSX empty columns, styled blank rows and image binding passed');
}

main().catch(error => {
  console.error(error);
  process.exitCode = 1;
});
