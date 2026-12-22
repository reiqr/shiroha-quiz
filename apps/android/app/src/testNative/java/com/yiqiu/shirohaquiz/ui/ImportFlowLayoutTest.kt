@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
package com.yiqiu.shirohaquiz.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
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
    private val width get() = activity.resources.configuration.screenWidthDp * 2
    private var height = activity.resources.configuration.screenHeightDp * 2
    private val longModel = "study-" + "long-model-".repeat(6) + "v3"
    @Volatile private var mode = "success"
    @Volatile private var requests = 0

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
                        check("按原卷章节归类" in system && "批量解释" !in system)
                        val raw = messages.getJSONObject(1).getString("content")
                        val questions = org.json.JSONArray()
                        JSONObject(raw).getString("sourceText").lines().filter { it.matches(Regex("""\d+\. .*""")) }.forEach {
                            questions.put(JSONObject().put("number", it.substringBefore(".")).put("type", "blank")
                                .put("question", it).put("answer", org.json.JSONArray().put("甲")))
                        }
                        val answer = JSONObject().put("mode", "direct_questions").put("questions", questions)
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
                        if (current != "slow") throw error
                        Unit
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
                v.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, if (v === view) View.MeasureSpec.EXACTLY else View.MeasureSpec.AT_MOST))
                v.layout(0, 0, width, v.measuredHeight)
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

    @Test fun promptAndModel() {
        click("我的")
        click("AI 设置")
        shot("android-settings", "获取模型列表")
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
        check(Quiz.aiInstructions.size == 4 && PromptTask.SINGLE !in Quiz.aiInstructions)
        click("全部恢复默认")
        click("恢复默认")
        check(Quiz.aiInstructions.isEmpty() && Quiz.isAiConfigured())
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
