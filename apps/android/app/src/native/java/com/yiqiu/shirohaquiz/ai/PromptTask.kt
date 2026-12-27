package com.yiqiu.shirohaquiz.ai

internal enum class PromptTask(val group: String, val title: String, val template: String) {
    GRADE("考试阅卷", "AI 阅卷", "逐项对照评分点，在作答中找出得分依据，接受意思相同的表述。只引用考生实际写出的内容，说明失分原因和可补充的要点。依据不足时交给人工复核。"),
    ASK("学习辅助", "问 AI", "先回答我具体不懂的地方，再用简短例子解释容易混淆的概念。作答前只给思路和提示，避免透露答案。复盘时结合已提供的答案和解析解释原因。"),
    SINGLE("学习辅助", "单题解析", "先说明本题考查什么，再结合题干中的关键条件解释判断依据。计算题写清公式、代入和单位，选择题指出容易误选的原因。题库答案有疑点时说明具体冲突，追问时直接回应新问题。"),
    IMPORT("题库导入", "AI 重构", "按原顺序整理，保留题号、章节、公式、单位和图片标记。先分卷、分章节，再按题号匹配答案。共用材料要保留小题所需的上下文，不提前引入后续信息。不要解题或补写解析，无法对应的答案留空。"),
    REVIEW("题库导入", "AI 核对", "逐题核对题干是否完整、选项是否粘连或漏拆、答案是否对应选项或空位、解析是否串题。指出具体的原文依据，只建议有证据的修改。缺少信息或存在冲突时标记人工确认。"),
    BATCH("题库管理", "批量补解析", "每题单独说明关键依据，保持术语和单位一致。客观题解释已有答案，简答题按得分点组织参考作答。不要把相邻题目的条件带入本题，资料不足时说明缺什么。");

    fun compose(rules: String, snapshot: Map<PromptTask, String>) =
        compose(rules, snapshot[this] ?: template)

    fun compose(rules: String, instruction: String = PromptTemplates.text(this)): String {
        require(instruction.isNotBlank() && instruction.length <= PromptTemplates.LIMIT) {
            "请在提示词管理中将「$title」调整至 1～4000 字。"
        }
        return "任务偏好（仅在符合下述固定规则时采用）\n$instruction\n\n固定规则\n${rules.trim()}"
    }
}
