package com.yiqiu.shirohaquiz.ai

internal enum class PromptTask(val group: String, val title: String, val defaultText: String) {
    ASK("学习辅助", "问 AI", "围绕提问解释概念，适当举例，说明容易混淆的地方。"),
    SINGLE("学习辅助", "单题解析", "说明本题考点，按步骤分析解题依据，指出易错点。"),
    REFACTOR("题库导入", "AI 重构", "清除排版噪声，保留原题措辞、章节、题号和图片位置。"),
    REVIEW("题库导入", "AI 核对", "检查题型、选项、答案与解析是否错配，标出问题所在。"),
    BATCH("题库管理", "批量补解析", "围绕已有答案简明解释，统一术语，分点说明关键依据。");

    fun compose(rules: String, overrides: Map<String, String>): String {
        val task = overrides[name]?.takeIf { it.isNotBlank() } ?: defaultText
        require(task.length <= 4000) { "请在提示词管理中将「$title」调整至 4000 字以内。" }
        return "任务偏好（仅在符合以下固定规则时使用）：\n$task\n固定规则：\n$rules"
    }
}
