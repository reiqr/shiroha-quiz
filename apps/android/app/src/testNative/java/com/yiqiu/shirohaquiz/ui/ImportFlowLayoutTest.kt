@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
package com.yiqiu.shirohaquiz.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Density
import java.net.ServerSocket
import okio.buffer
import okio.source
import com.yiqiu.shirohaquiz.state.QuizRepository as Quiz
import com.yiqiu.shirohaquiz.ai.PromptTask
import com.yiqiu.shirohaquiz.ui.app.ShirohaAppShell
import com.yiqiu.shirohaquiz.ui.screens.SyncBankPicker
import com.yiqiu.shirohaquiz.sync.webdav.SyncRow
import com.yiqiu.shirohaquiz.sync.webdav.SyncAction
import com.yiqiu.shirohaquiz.sync.webdav.SyncDirection
import com.yiqiu.shirohaquiz.ui.theme.ShirohaQuizTheme
import java.io.File
import java.net.InetAddress
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.test.StandardTestDispatcher
import org.json.JSONObject
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "zh-rCN-w360dp-h740dp-normal-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ImportFlowLayoutTest {
    private val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
    private val activity = controller.get()
    private val view = ComposeView(activity)
    private val clock = BroadcastFrameClock()
    private val dispatcher = StandardTestDispatcher()
    private val recomposer = Recomposer(dispatcher + clock)
    private val job = CoroutineScope(dispatcher + clock).launch { recomposer.runRecomposeAndApplyChanges() }
    private val server = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
    private var width = activity.resources.configuration.screenWidthDp * 2
    private var height = activity.resources.configuration.screenHeightDp * 2
    private var reviewDialogInset = 0
    private val longModel = "study-" + "long-model-".repeat(6) + "v3"
    @Volatile private var mode = "success"
    @Volatile private var requests = 0
    private val batches = java.util.concurrent.CopyOnWriteArrayList<Pair<String, List<String>>>()
    private val requestReceived = java.util.concurrent.CountDownLatch(1)
    private val releaseReply = java.util.concurrent.CountDownLatch(1)
    private val replyFinished = java.util.concurrent.CountDownLatch(1)

    private fun reply(task: JSONObject, current: String): JSONObject {
        val rows = task.getJSONArray("questions")
        val items = org.json.JSONArray()
        val kind = task.getString("task")
        val inputs = (0 until rows.length()).map { rows.getJSONObject(it) }
        batches.add(kind to inputs.map { it.getString("question") })
        requestReceived.countDown()
        if (kind == "generate_analysis") {
            for (q in if (current == "partial") inputs.take(1) else inputs) {
                items.put(JSONObject().put("questionId", q.getString("questionId"))
                    .put("analysis", "本地回归生成的解析，足够长以区分待补题目和已补题目。"))
            }
        }
        return JSONObject().put("items", items)
    }


    @Before fun mount() {
        kotlin.concurrent.thread(isDaemon = true) {
            while (!server.isClosed) {
                val socket = try { server.accept() } catch (_: java.net.SocketException) { break }
                socket.use {
                    val reader = socket.getInputStream().source().buffer()
                    val line = reader.readUtf8LineStrict()
                    var length = 0L
                    while (true) {
                        val h = reader.readUtf8LineStrict()
                        if (h.isEmpty()) break
                        if (h.startsWith("Content-Length:", true)) length = h.substringAfter(':').trim().toLong()
                    }
                    val current = mode
                    val bytes = if (line.startsWith("GET")) {
                        """{"data":[{"id":"test"},{"id":"$longModel"}]}""".toByteArray()
                    } else {
                        requests++
                        val messages = JSONObject(reader.readUtf8(length)).getJSONArray("messages")
                        val system = messages.getJSONObject(0).getString("content")
                        val task = JSONObject(messages.getJSONObject(1).getString("content"))
                        val answer = if (task.has("rubric")) {
                            check(task.getString("answer") == "记录数值")
                            JSONObject("""{"criteria":[{"index":0,"score":3,"reason":"已说明记录步骤","evidence":"记录数值"},{"index":1,"score":0,"reason":"遗漏单位","evidence":""}],"needsReview":false,"feedback":"补充单位。"}""")
                        } else if (task.has("questions")) reply(task, current) else {
                            check("按原卷章节归类" in system && "批量解释" !in system)
                            val questions = org.json.JSONArray()
                            task.getString("sourceText").lines().filter { it.matches(Regex("""\d+\. .*""")) }.forEach {
                                questions.put(JSONObject().put("number", it.substringBefore(".")).put("type", "blank")
                                    .put("question", it).put("answer", org.json.JSONArray().put("甲")))
                            }
                            JSONObject().put("mode", "direct_questions").put("questions", questions)
                        }
                        if (current == "held") check(releaseReply.await(10, TimeUnit.SECONDS))
                        """{"choices":[{"message":{"content":${JSONObject.quote(answer.toString())}}}]}""".toByteArray()
                    }
                    if (current == "slow") Thread.sleep(1000)
                    val status = if (current == "fail") "429 Too Many Requests" else "200 OK"
                    try {
                        socket.getOutputStream().apply {
                            write("HTTP/1.1 $status\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
                            write(bytes)
                        }
                    } catch (error: java.io.IOException) {
                        if (current != "slow" && current != "held") throw error
                        Unit
                    } finally {
                        if (current == "held") replyFinished.countDown()
                    }
                }
            }
        }
        Quiz.resetForTesting()
        activity.getSharedPreferences("shiroha_quiz_native", 0).edit()
            .putString("prompt_ASK", "升级前的问答要求")
            .putString("prompt_REFACTOR", "按原卷章节归类")
            .putString("prompt_template_BATCH", "批量解释").commit()
        Quiz.init(activity)
        Quiz.setCardAnimationEnabled(activity, false)
        Quiz.setAiInterfaceConfig(activity, "custom", "http://127.0.0.1:${server.localPort}", "", "test")
        Quiz.setAiRefactorEnabled(activity, true)
        Quiz.setAiRefactorMaxChars(activity, 5000)
        view.setParentCompositionContext(recomposer)
        activity.setContentView(view)
        view.setContent {
            ShirohaQuizTheme(darkTheme = width > 1400) {
                CompositionLocalProvider(LocalDensity provides Density(2f, 1.15f)) { ShirohaAppShell() }
            }
        }
        frames(22)
    }

    @After fun release() {
        releaseReply.countDown()
        server.close()
        view.disposeComposition()
        recomposer.cancel()
        job.cancel()
        Quiz.resetForTesting()
        controller.pause().stop().destroy()
    }

    private fun root(v: View): RootForTest? {
        if (v is RootForTest) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) root(v.getChildAt(i))?.let { return it }
        return null
    }
    private fun dialog() = ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }?.window?.decorView
    private fun frames(count: Int = 8) {
        repeat(count) {
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(16, TimeUnit.MILLISECONDS)
            Snapshot.sendApplyNotifications()
            dispatcher.scheduler.runCurrent()
            clock.sendFrame(SystemClock.uptimeMillis() * 1_000_000)
            dispatcher.scheduler.runCurrent()
            for (v in listOfNotNull(view, dialog())) {
                val inset = if (v === view) 0 else reviewDialogInset
                v.measure(View.MeasureSpec.makeMeasureSpec(width - 2 * inset, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height - 2 * inset, if (v === view) View.MeasureSpec.EXACTLY else View.MeasureSpec.AT_MOST))
                v.layout(0, 0, v.measuredWidth, v.measuredHeight)
                root(v)?.measureAndLayoutForTest()
            }
        }
    }
    private fun children(n: SemanticsNode): List<SemanticsNode> = listOf(n) + n.children.flatMap(::children)
    private fun all() = children(requireNotNull(root(dialog() ?: view)).semanticsOwner.rootSemanticsNode)
    private fun SemanticsNode.labels() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
        config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
    private fun find(label: String, clickable: Boolean = false) = all().firstOrNull { n ->
        n.labels().any { it.startsWith(label) } && (!clickable || n.config.getOrNull(SemanticsActions.OnClick) != null)
    }
    private fun waitFor(label: String) {
        repeat(100) {
            frames(2)
            if (find(label) != null) return
            Thread.sleep(12)
        }
        error("未出现 $label，页面为 " + all().flatMap { it.labels() }.map { it.take(65) })
    }
    private fun reveal(node: SemanticsNode) {
        val scroll = generateSequence(node.parent) { it.parent }.firstOrNull { it.config.contains(SemanticsActions.ScrollBy) }
        if (scroll != null) {
            val dy = node.positionInRoot.y + node.size.height / 2 - scroll.boundsInRoot.center.y
            scroll.config[SemanticsActions.ScrollBy].action!!.invoke(0f, dy)
            frames(15)
        }
    }
    private fun click(label: String) {
        waitFor(label)
        val target = all().firstOrNull { label in it.labels() && it.config.contains(SemanticsActions.OnClick) }
            ?: find(label, true) ?: error("无法点击 $label")
        reveal(target)
        val n = all().first { it.id == target.id }
        check(n.boundsInRoot.height > 0 && !n.config.contains(SemanticsProperties.Disabled)) { "按钮不可达 $label ${n.boundsInRoot}" }
        check(n.config[SemanticsActions.OnClick].action!!.invoke())
        frames(22)
    }
    private fun input(text: String, index: Int = 0) {
        val field = all().filter { it.config.contains(SemanticsActions.SetText) }[index]
        reveal(field)
        field.config.getOrNull(SemanticsActions.RequestFocus)?.action?.invoke()
        check(field.config[SemanticsActions.SetText].action!!.invoke(AnnotatedString(text)))
        frames()
    }
    private fun shot(name: String, label: String) {
        waitFor(label)
        reveal(requireNotNull(find(label)))
        val directory = System.getenv("SHIROHA_UI_DIR") ?: return
        val v = dialog() ?: view
        val bitmap = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bitmap))
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    @Test @Config(qualifiers = "zh-rCN-w360dp-h800dp-normal-port-xxxhdpi")
    fun headerActionsOnPhone() = verifyHeaderActions(1440, 3200, 4f, 1f)

    @Test @Config(qualifiers = "zh-rCN-w410dp-h910dp-normal-port-500dpi")
    fun headerActionsOnLargeFontPhone() = verifyHeaderActions(1280, 2844, 3.125f, 1.3f)

    private fun verifyHeaderActions(w: Int, h: Int, density: Float, scale: Float) {
        width = w
        height = h
        view.setContent {
            ShirohaQuizTheme(darkTheme = scale > 1f) {
                CompositionLocalProvider(LocalDensity provides Density(density, scale)) { ShirohaAppShell() }
            }
        }
        frames(20)
        click("我的")
        click("AI 设置")
        waitFor("获取模型列表")
        click("高级配置 · 请求头 0")
        shot("ai-actions-$w", "添加应用标识")
        val add = checkNotNull(find("添加应用标识", true)).boundsInRoot
        val fetch = checkNotNull(find("获取模型列表", true)).boundsInRoot
        check(add.top == fetch.top && add.right <= fetch.left && fetch.right <= w) { "$add / $fetch" }
        click("添加应用标识")
        check(find("添加应用标识") == null)
        click("获取模型列表")
        waitFor("搜索模型")
    }

    @Test fun invalidHeaderReportsTheActionAndCanBeCorrected() {
        click("我的")
        click("AI 设置")
        click("高级配置 · 请求头 0")
        click("添加请求头")
        for ((button, action) in listOf("保存配置" to "保存 AI 接口配置", "测试连接" to "测试 AI 连接", "获取模型列表" to "获取模型列表")) {
            click(button)
            waitFor("$action 失败：请求头名称无效。")
        }
        click("查看错误详情")
        waitFor("异常类型：IllegalArgumentException")
        shot("issue167-details", "收起详情")
        click("删除")
        click("保存配置")
        waitFor("AI 接口配置已保存")
        check(find("异常类型：") == null)
    }

    @Test fun promptAndModel() {
        click("我的")
        click("AI 设置")
        shot("android-settings", "获取模型列表")
        click("保存配置")
        waitFor("AI 接口配置已保存")
        click("获取模型列表")
        waitFor("搜索模型")
        input("long")
        shot("android-model", "搜索模型")
        click(longModel)
        click("提示词管理")
        shot("android-prompts", "单题解析")
        click("问 AI")
        check(all().any { it.config.getOrNull(SemanticsProperties.EditableText)?.text == "升级前的问答要求" })
        input("请举一个生活中的例子")
        height = 850
        frames()
        shot("android-editor", "保存修改")
        click("保存修改")
        check(Quiz.aiInstructions[PromptTask.ASK] == "请举一个生活中的例子")
        check(Quiz.aiInstructions[PromptTask.BATCH] == "批量解释")
        check(Quiz.aiInstructions[PromptTask.IMPORT] == "按原卷章节归类")
    }

    @Test fun editAllTasksAndResetWithoutChangingService() {
        click("我的")
        click("AI 设置")
        click("提示词管理")
        for (task in PromptTask.entries) {
            click(task.title)
            if (task == PromptTask.ASK) {
                input("")
                check(find("保存修改", true)!!.config.contains(SemanticsProperties.Disabled))
                input("长".repeat(4001))
                check(find("保存修改", true)!!.config.contains(SemanticsProperties.Disabled))
                shot("android-limit", "保存修改")
            }
            input("专用要求 " + task.title)
            click("保存修改")
            check(Quiz.aiInstructions[task] == "专用要求 " + task.title)
        }
        click("单题解析")
        click("恢复默认")
        click("保存修改")
        check(Quiz.aiInstructions.keys == PromptTask.entries.toSet() - PromptTask.SINGLE)
        click("全部恢复默认")
        click("恢复默认")
        check(Quiz.aiInstructions.isEmpty() && Quiz.isAiConfigured())
    }

    @Test @Config(qualifiers = "zh-rCN-w360dp-h740dp-normal-port-xhdpi")
    fun examReviewOnOriginalPhone() = exerciseReview(360, 740, 1f)

    @Test @Config(qualifiers = "zh-rCN-w360dp-h800dp-normal-port-xxxhdpi")
    fun examReviewOnNarrowScreen() = exerciseReview(360, 800, 1.15f, density = 4f)

    @Test @Config(qualifiers = "zh-rCN-w410dp-h910dp-normal-port-500dpi")
    fun examReviewOnSecondPhone() = exerciseReview(410, 910, 1f, density = 3.125f, windowWidth = 1280, windowHeight = 2844)

    @Test @Config(qualifiers = "zh-rCN-w390dp-h845dp-normal-port-xhdpi")
    fun examReviewOnTallPhone() = exerciseReview(390, 845, 1f, dark = true)

    @Test @Config(qualifiers = "zh-rCN-w360dp-h640dp-normal-port-xhdpi")
    fun examReviewOnShortPhone() = exerciseReview(360, 640, 1.3f)

    private fun exerciseReview(w: Int, h: Int, font: Float, dark: Boolean = false, density: Float = 2f,
                               windowWidth: Int = (w * density).toInt(), windowHeight: Int = (h * density).toInt()) {
        width = windowWidth
        height = windowHeight
        val bank = requireNotNull(Quiz.parseImportJsonBank("""{"name":"读数","questions":[{"type":"short","question":"如何记录测量结果？","score":5,"answer":["记录数值和单位"],"rubric":[{"description":"记录数值","points":3},{"description":"单位","points":2}]}]}"""))
        Quiz.importSelectedBanks(activity, listOf(bank))
        Quiz.examGradingMode = "assist"
        check(Quiz.startExam(1, 30))
        view.setContent {
            ShirohaQuizTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalDensity provides Density(density, font)) {
                    ShirohaAppShell()
                }
            }
        }
        frames(20)
        click("模拟考试")
        waitFor("切换练习")
        input("记录数值")
        Quiz.submitExam()
        waitFor("查看与自评")
        click("查看与自评")
        waitFor("第 1 题")
        repeat(60) {
            if (Quiz.studyRecords.first().questionResults.single().suggestedScore == null) {
                frames(2)
                Thread.sleep(16)
            }
        }
        val draft = Quiz.studyRecords.first().questionResults.single()
        check(draft.suggestedScore == 3.0 && draft.earnedScore == null) { all().flatMap { it.labels() }.toString() }
        check(draft.reviewPoints.map { it.score } == listOf(3.0, 0.0))
        shot("exam-review-${w}x$h", "考试模式")
        reviewDialogInset = (24 * density).toInt()
        click("第 1 题")
        waitFor("扣分原因")
        System.getenv("SHIROHA_UI_DIR")?.let { directory ->
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            view.draw(canvas)
            canvas.drawColor(0x66000000)
            val overlay = requireNotNull(dialog())
            canvas.translate((width - overlay.width) / 2f, (height - overlay.height) / 2f)
            overlay.draw(canvas)
            File(directory, "exam-points-${w}x$h.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
        input("4")
        click("确认评分")
        check(Quiz.studyRecords.first().earnedScore == 4.0 && requests == 1)
        check(Quiz.studyRecords.first().questionResults.single().reviewPoints == draft.reviewPoints)
        waitFor("得分率 80%")
        shot("exam-final-${w}x$h", "考试模式")
        shot("exam-actions-${w}x$h", "查看详情")
    }

    @Test @Config(qualifiers = "zh-rCN-w360dp-h800dp-normal-port-xxxhdpi")
    fun imageChoicesSelectAndZoom() = imageExam(360,800,4f,false)
    @Test @Config(qualifiers = "zh-rCN-w410dp-h910dp-normal-port-500dpi")
    fun imageChoicesDark() = imageExam(410,910,3.125f,true)

    private fun imageExam(w: Int, h: Int, density: Float, dark: Boolean) {
        width = if (w == 410) 1280 else (w*density).toInt()
        height = if (w == 410) 2844 else (h*density).toInt()
        val options = org.json.JSONArray()
        val colors = listOf(0xff2563eb, 0xff159477, 0xffe18b30, 0xffc65d85)
        for ((i,key) in "ABCD".withIndex()) {
            val bmp = Bitmap.createBitmap(280, 180, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(android.graphics.Color.WHITE)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = colors[i].toInt() }
            when (i) {
                0 -> canvas.drawCircle(140f,90f,60f,paint)
                1 -> canvas.drawRect(80f,30f,200f,150f,paint)
                2 -> canvas.drawPath(android.graphics.Path().apply { moveTo(140f,20f); lineTo(220f,152f); lineTo(60f,152f); close() },paint)
                else -> canvas.drawOval(45f,42f,235f,138f,paint)
            }
            val bytes = java.io.ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG,100,bytes)
            val url = com.yiqiu.shirohaquiz.importer.model.OptionPictures.encode(bytes.toByteArray(),"image/png")
            options.put(JSONObject().put("key",key.toString()).put("images",org.json.JSONArray().put(JSONObject().put("dataUrl",url))))
            bmp.recycle()
        }
        val raw = """{"name":"几何基础","questions":[{"type":"single","question":"下列图形中，哪一个是正方形？","options":$options,"answer":["B"]}]}"""
        val bank = requireNotNull(Quiz.parseImportJsonBank(raw))
        check(bank.questions.single().options.all { it.text.startsWith("![选项图]") })
        Quiz.importSelectedBanks(activity, listOf(bank))
        val backup = Quiz.exportBanksBackupJson(setOf(checkNotNull(Quiz.activeBank()).id))
        val restored = checkNotNull(Quiz.parseImportJsonBank(backup)).questions.single()
        check(restored.options == bank.questions.single().options)
        check(restored.answer == bank.questions.single().answer)
        if (w == 360) System.getenv("SHIROHA_UI_DIR")?.let {
            File(it, "choice-android-backup.json").writeText(backup)
        }
        check(Quiz.startExam(1, 30))
        view.setContent {
            ShirohaQuizTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalDensity provides Density(density,1f)) { ShirohaAppShell() }
            }
        }
        frames(20)
        click("模拟考试")
        waitFor("放大选项B")
        shot("choice-$w", "考试模式")
        click("放大选项B")
        click("关闭")
        check(Quiz.examAnswers.isEmpty())
        click("B")
        check(Quiz.examAnswers.values.single() == listOf("B"))
        if (w == 360) click("收起")
        shot("choice-selected-$w", "考试模式")
        check(checkNotNull(find("立即交卷")).boundsInRoot.height > 0)
        Quiz.submitExam()
        check(Quiz.studyRecords.first().correct == 1)
    }

    @Test @Config(qualifiers = "zh-rCN-w360dp-h800dp-normal-port-xxxhdpi")
    fun spreadsheetAnalysisIsHiddenUntilSubmitted() {
        width = 1440
        height = 3200
        view.setContent {
            ShirohaQuizTheme(darkTheme = false) {
                CompositionLocalProvider(LocalDensity provides Density(4f, 1f)) { ShirohaAppShell() }
            }
        }
        frames(20)
        val bytes = activity.assets.open("templates/excel-pictures.xlsx").use { it.readBytes() }
        val source = checkNotNull(com.yiqiu.shirohaquiz.importer.assets.QuestionImportAssetExtractor.decode(activity, bytes, "example.xlsx"))
        val parsed = com.yiqiu.shirohaquiz.importer.parser.QuizImportParser.parseStandardText(source.text)
        val rows = com.yiqiu.shirohaquiz.importer.assets.QuestionImageBinder.attach(parsed, source.images).questions
        check(rows.map { it.number } == listOf("220","221","222","223","224"))
        val q = rows.single { it.number == "223" }
        check(q.images.isEmpty() && q.analysis.contains("data:image/"))
        Quiz.importBank(activity, "图片测试", listOf(q))
        Quiz.setPracticeAutoSubmitEnabled(activity, false)
        Quiz.setPracticeAutoNextEnabled(activity, false)
        click("练习")
        click("开始练习")
        waitFor("放大选项B")
        check(find("放大解析") == null)
        check(find("补答 1 题") != null)
        shot("xlsx-before", "放大选项B")
        click("B")
        click("提交答案")
        check(Quiz.practiceLastResult?.correct == true)
        waitFor("放大解析")
        shot("xlsx-after", "放大解析")
        click("放大解析")
        click("关闭")
        val backup = Quiz.exportBanksBackupJson(setOf(checkNotNull(Quiz.activeBank()).id))
        val restored = checkNotNull(Quiz.parseImportJsonBank(backup)).questions.single()
        check(restored.analysis == q.analysis && restored.options == q.options)
        width = 1280
        height = 2844
        view.setContent {
            ShirohaQuizTheme(darkTheme = true) {
                CompositionLocalProvider(LocalDensity provides Density(3.125f, 1.3f)) {
                    androidx.compose.material3.Surface {
                        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
                            var draft by remember { mutableStateOf(rows.first()) }
                            com.yiqiu.shirohaquiz.ui.components.PictureAssignments(draft) { draft = it }
                        }
                    }
                }
            }
        }
        frames(20)
        click("管理图片归属与顺序")
        shot("xlsx-manager", "收起图片管理")
        click("下移")
        click("移除")
        check(find("下移") == null)
    }

    @Test fun regularImportAndPractice() {
        Quiz.setPracticeAutoSubmitEnabled(activity, false)
        Quiz.setPracticeAutoNextEnabled(activity, false)
        click("导入")
        input("1. 以下哪个是偶数？\nA. 2\nB. 3\nC. 5\nD. 7\n答案：A")
        click("开始解析")
        click("保存新题库")
        check(Quiz.activeBank()!!.questions.single().answer == listOf("A"))
        click("练习")
        click("开始练习")
        waitFor("提交答案")
        val option = all().first { it.labels().any { text -> text == "2" } && it.config.contains(SemanticsActions.OnClick) }
        reveal(option)
        check(option.config[SemanticsActions.OnClick].action!!.invoke())
        frames()
        click("提交答案")
        check(Quiz.practiceLastResult?.correct == true)
        shot("android-regular", "正确答案")
    }

    private fun openTwoBanks(count: Int = 2) {
        Quiz.setAiAnalysisEnabled(activity, true)
        Quiz.setAiReviewEnabled(activity, true)
        Quiz.setAiProcessingLimits(activity, 5, 30)
        click("导入")
        val math = (1..count).joinToString(",") { """{"number":"$it","type":"blank","question":"数学$it ____","answer":["2"]}""" }
        input("""{"banks":[{"name":"数学","questions":[$math]},
            {"name":"英语","questions":[{"number":"1","type":"blank","question":"英语1 ____","answer":["apple"]}]}]}""")
        click("开始解析")
        waitFor("合并为一个题库")
    }

    private fun toggleSource(index: Int) {
        val box = all().filter { it.config.getOrNull(SemanticsProperties.Role) == Role.Checkbox }.takeLast(2)[index]
        reveal(box)
        check(box.config[SemanticsActions.OnClick].action!!.invoke())
        frames()
    }

    private fun startTask(analysis: Boolean) {
        click(if (analysis) "AI 补解析" else "AI 核对")
        val label = if (analysis) "开始补解析" else "开始核对"
        val sheet = android.view.inspector.WindowInspector.getGlobalWindowViews()
            .mapNotNull { root(it) }.filter { it != root(view) }.flatMap { owner ->
                owner.measureAndLayoutForTest()
                children(owner.semanticsOwner.rootSemanticsNode)
            }
        val start = sheet.first { label in it.labels() && it.config.contains(SemanticsActions.OnClick) }
        check(!start.config.contains(SemanticsProperties.Disabled))
        check(start.config[SemanticsActions.OnClick].action!!.invoke())
        frames(18)
    }

    @Test fun selectedPayloadPartialRetryAndRecheck() {
        openTwoBanks()
        toggleSource(1)
        check(find("英语1 ____") == null)
        startTask(false)
        waitFor("AI 核对完成")
        mode = "partial"
        startTask(true)
        waitFor("AI 补解析失败")
        mode = "success"
        click("继续处理")
        waitFor("AI 补解析完成")
        val math = listOf("数学1 ____", "数学2 ____")
        check(batches.toList() == listOf("review_questions" to math, "generate_analysis" to math,
            "generate_analysis" to math.takeLast(1))) { batches.toString() }
        toggleSource(0)
        for (label in listOf("AI 核对", "AI 补解析", "确认导入 0 题")) {
            check(find(label, true)!!.config.contains(SemanticsProperties.Disabled))
        }
        check(find("继续处理") == null)
        toggleSource(1)
        startTask(false)
        waitFor("AI 核对完成")
        check(batches.last() == ("review_questions" to listOf("英语1 ____")))
        toggleSource(1)
        toggleSource(0)
        click("确认导入 2 题")
        repeat(80) { if (Quiz.banks.none { it.name == "数学" }) { frames(2); Thread.sleep(10) } }
        val saved = Quiz.banks.single { it.name == "数学" }
        check(saved.questions.map { it.question } == math && saved.questions.all { it.analysis.startsWith("本地回归") })
        check(Quiz.banks.none { it.name == "英语" })
    }

    @Test fun changingBanksCancelsInFlightAndInvalidatesContinuation() {
        openTwoBanks(6)
        mode = "held"
        startTask(true)
        check(requestReceived.await(5, TimeUnit.SECONDS))
        check(batches.single().second.size == 5)
        toggleSource(0)
        releaseReply.countDown()
        check(replyFinished.await(5, TimeUnit.SECONDS))
        frames(18)
        check(batches.size == 1 && find("继续处理") == null)
        check(find("数学1 ____") == null)
        mode = "fail"
        startTask(true)
        waitFor("AI 补解析失败")
        check(batches.last().second == listOf("英语1 ____"))
        toggleSource(1)
        toggleSource(0)
        check(find("继续处理") == null && find("AI已补解析") == null)
        val toggle = all().last { it.config.getOrNull(SemanticsProperties.Role) == Role.Switch }
        check(toggle.config[SemanticsActions.OnClick].action!!.invoke())
        frames()
        click("确认导入 6 题")
        repeat(80) { if (Quiz.banks.none { it.name == "合并题库" }) { frames(2); Thread.sleep(10) } }
        val saved = Quiz.banks.single { it.name == "合并题库" }
        check(saved.questions.size == 6 && saved.questions.all { it.question.startsWith("数学") && it.analysis.isBlank() })
        check(batches.size == 2)
    }

    @Test fun repeatedSinglesRequireExplicitConfirmationBeforeGrouping() = reviewMatching("phone")

    @Test @Config(qualifiers = "zh-rCN-w900dp-h700dp-large-land-xhdpi")
    fun matchingReviewOnTablet() = reviewMatching("tablet")

    @Test @Config(qualifiers = "zh-rCN-w320dp-h640dp-normal-port-xhdpi")
    fun matchingReviewAtLargeFont() {
        view.setContent {
            ShirohaQuizTheme {
                CompositionLocalProvider(LocalDensity provides Density(2f, 1.35f)) { ShirohaAppShell() }
            }
        }
        frames(20)
        reviewMatching("large-font")
    }

    private fun reviewMatching(device: String) {
        click("导入")
        input("""{"name":"共用选项","questions":[
            {"number":"1","type":"single","question":"第一题","options":["甲","乙"],"answer":["B"]},
            {"number":"2","type":"single","question":"第二题","options":["甲","乙"],"answer":["A"]}]}""")
        click("开始解析")
        shot("matching-$device", "核对配伍题（1 组）")
        click("核对配伍题（1 组）")
        click("取消")
        check(find("识别 B 型题") == null)
        click("核对配伍题（1 组）")
        val box = all().single { it.config.getOrNull(SemanticsProperties.Role) == Role.Checkbox }
        check(box.config[SemanticsActions.OnClick].action!!.invoke())
        frames()
        shot("matching-dialog-$device", "确认为配伍题")
        click("确认为配伍题")
        waitFor("识别 B 型题 1 组")
        click("保存新题库")
        val saved = Quiz.activeBank()!!.questions
        check(saved.map { it.answer } == listOf(listOf("B"), listOf("A")))
        check(saved.all { it.isMatching } && saved.distinctBy { it.matchingGroupId }.size == 1)
    }

    @Test fun syncPreviewRequiresASelectionAndKeepsBothByDefault() {
        val conflict = SyncRow("sync","local","高等数学 · 第一章","专业课",120,122,
            "高等数学 · 修订版","专业课",SyncDirection.CONFLICT, false,true,"")
        var submitted = emptyMap<String, SyncAction>()
        view.setContent {
            ShirohaQuizTheme(darkTheme = true) {
                CompositionLocalProvider(LocalDensity provides Density(2f, 1.3f)) {
                    SyncBankPicker(listOf(conflict), {}, { error("意外解除关联") }, { submitted = it })
                }
            }
        }
        waitFor("选择同步题库")
        check(requireNotNull(find("确认同步")).config.contains(SemanticsProperties.Disabled))
        click("专业课 / 高等数学")
        waitFor("保留两份")
        shot("sync-conflict", "保留两份")
        click("确认同步")
        check(submitted == mapOf("sync" to SyncAction.KEEP_BOTH))
    }

    @Test fun syncOverwriteShowsTargetBeforeApplying() {
        val row = SyncRow("sync","local","物理","理科",10,11,"物理","理科",
            SyncDirection.DOWNLOAD, true,true,"")
        var submitted = emptyMap<String, SyncAction>()
        view.setContent {
            ShirohaQuizTheme(darkTheme = false) {
                SyncBankPicker(listOf(row), {}, { error("意外解除关联") }, { submitted = it })
            }
        }
        waitFor("选择同步题库")
        shot("sync-download", "下载到本机")
        click("确认同步")
        waitFor("确认更新已有题库")
        check(submitted.isEmpty())
        click("确认更新")
        check(submitted == mapOf("sync" to SyncAction.DOWNLOAD))
    }

    @Test fun overwriteConfirmationBelongsToOneBankOnly() {
        val row = """{"id":"old","number":"1","type":"blank","question":"下列说法正确的是 ____","answer":["甲"]}"""
        val old = requireNotNull(Quiz.parseImportJsonBank("""{"name":"旧题库","questions":[$row]}""")).questions
        Quiz.importBank(activity, "甲库", old, "覆盖测试")
        Quiz.importBank(activity, "乙库", old, "覆盖测试")
        click("导入")
        input("""{"name":"修订","questions":[${row.replace("正确","不正确")}]}""")
        click("开始解析")
        click("更新题库")
        click("覆盖测试 / 甲库")
        waitFor("确认是同一道题")
        val toggle = all().first { it.labels().any { label -> label.startsWith("确认是同一道题") } }
            .parent!!.children.first { it.config.contains(SemanticsActions.OnClick) }
        check(toggle.config[SemanticsActions.OnClick].action!!.invoke())
        waitFor("已确认是同一道题")
        click("覆盖测试 / 乙库")
        waitFor("确认是同一道题")
        click("更新选中题库")
        click("确认更新")
        waitFor("更新成功")
        check(Quiz.banks.single { it.name == "甲库" }.questions == old)
        check(Quiz.banks.single { it.name == "乙库" }.questions.single().id != "old")
        click("撤销上次题库覆盖")
        click("确认撤销")
        waitFor("已恢复覆盖前的题库和学习进度")
        check(!Quiz.hasBankOverwriteSnapshot)
        check(Quiz.banks.single { it.name == "乙库" }.questions.single().id == "old")
    }

    @Test fun singleJsonStillUsesOrdinarySave() {
        click("导入")
        input("""{"name":"单库回归","questions":[{"type":"blank","question":"英语 ____","answer":["English"]}]}""")
        click("开始解析")
        waitFor("保存新题库")
        check(find("合并为一个题库") == null)
        check(find("核对配伍题") == null)
        click("保存新题库")
        val bank = requireNotNull(Quiz.activeBank())
        check(bank.name == "单库回归" && bank.questions.single().answer == listOf("English"))
        check(requests == 0)
    }

    @Test fun exportedGuidePreservesMatchingAndDoesNotGroupSharedMaterial() {
        val guide = activity.assets.open("docs/ai_guide.md").bufferedReader().use { it.readText() }
        val json = guide.substringAfter("```json").substringBefore("```").trim()
        val rows = requireNotNull(Quiz.parseImportJsonBank(json)).questions
        check(rows.size == 8 && rows.take(6).none { it.isMatching })
        val matching = rows.takeLast(2)
        check(matching.all { it.isMatching } && matching.distinctBy { it.matchingGroupId }.size == 1)
        check(matching.map { it.answer } == listOf(listOf("C"), listOf("B")))
        check(matching.first().options.map { it.text } == listOf("12", "24", "60"))
        check(com.yiqiu.shirohaquiz.ui.screens.matchingCandidates(rows, emptyMap()).isEmpty())
        val (a, b) = matching.map { it.copy(matchingGroupId = "") }
        fun candidates(rows: List<com.yiqiu.shirohaquiz.importer.model.Question>, owners: Map<String,Int> = emptyMap()) =
            com.yiqiu.shirohaquiz.ui.screens.matchingCandidates(rows, owners)
        check(candidates(listOf(a, b), mapOf(a.id to 0, b.id to 1)).isEmpty())
        check(candidates(listOf(a, b.copy(chapterId = "new"))).isEmpty())
        check(candidates(listOf(a, b.copy(options = b.options.reversed()))).isEmpty())
    }

    @Test fun selectAndSave() {
        click("导入")
        val longName = "工程力学与材料基础知识期末复习综合模拟试卷".repeat(2)
        input("""{"banks":[{"name":"$longName","questions":[{"type":"blank","question":"1+1=____","answer":["2"]}]},
          {"name":"英语","questions":[{"type":"blank","question":"苹果 ____","answer":["apple"]}]}]}""")
        click("开始解析")
        shot("android-banks", "合并为一个题库")
        val checks = all().filter { it.config.getOrNull(SemanticsProperties.Role) == Role.Checkbox }
        val first = checks.takeLast(2).first()
        reveal(first)
        check(first.config[SemanticsActions.OnClick].action!!.invoke())
        frames()
        shot("android-selected", "确认导入 1 题")
        check(find("1+1=") == null)
        click("确认导入 1 题")
        repeat(80) { if (Quiz.banks.none { it.name == "英语" }) { frames(2); Thread.sleep(10) } }
        check(Quiz.banks.any { it.name == "英语" } && Quiz.banks.none { it.name == longName })
    }

    @Test
    @Config(sdk = [34], qualifiers = "zh-rCN-w900dp-h700dp-large-land-xhdpi")
    fun tabletMergeInDarkTheme() {
        click("导入")
        input("""{"banks":[{"name":"数学","questions":[{"type":"blank","question":"1+1=____","answer":["2"]}]},
          {"name":"英语","questions":[{"type":"blank","question":"苹果 ____","answer":["apple"]}]}]}""")
        click("开始解析")
        waitFor("合并为一个题库")
        val toggle = all().last { it.config.getOrNull(SemanticsProperties.Role) == Role.Switch }
        reveal(toggle)
        check(toggle.config[SemanticsActions.OnClick].action!!.invoke())
        frames()
        input("期末练习", all().count { it.config.contains(SemanticsActions.SetText) } - 2)
        shot("android-tablet", "确认导入 2 题")
        click("确认导入 2 题")
        repeat(80) { if (Quiz.banks.none { it.name == "期末练习" }) { frames(2); Thread.sleep(10) } }
        check(Quiz.banks.single { it.name == "期末练习" }.questions.size == 2)
    }

    @Test fun chunkFlow() {
        click("导入")
        input((1..18).joinToString("\n") { "$it. 原文" + "数据".repeat(170) + "____\n答案：甲" })
        click("开始解析")
        shot("android-chunk", "分段整理")
        click("分段整理")
        shot("android-consent", "开始分段整理")
        check(requests == 0)
        mode = "slow"
        click("开始分段整理")
        shot("android-progress", "取消整理")
        click("取消整理")
        shot("android-cancel", "AI 重构已取消")
        mode = "fail"
        click("分段整理")
        click("开始分段整理")
        shot("android-failed", "AI 重构失败")
        mode = "success"
        click("重试整理")
        click("开始分段整理")
        shot("android-retried", "AI 重构完成")
    }
}
