@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
package com.yiqiu.shirohaquiz.ui
import androidx.compose.runtime.*
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.node.RootForTest
import kotlinx.coroutines.*
import kotlinx.coroutines.test.StandardTestDispatcher

import android.os.*
import android.view.*
import androidx.activity.ComponentActivity
import com.yiqiu.shirohaquiz.state.*
import com.yiqiu.shirohaquiz.state.QuizRepository as Q
import com.yiqiu.shirohaquiz.ui.app.ShirohaAppShell
import com.yiqiu.shirohaquiz.ui.theme.ShirohaQuizTheme
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.*
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="zh-rCN-w412dp-h873dp-normal-port-496dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StudyReportLayoutTest {
 @Test fun dashboardOpensAllReportSections(){
    val activity=Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
    Q.init(activity)
    Q.banks.clear()
    Q.loadTrialBanks(true)
    Q.setCardAnimationEnabled(activity,false)
    Q.setShirohaModeEnabled(activity,true)
    val view=ComposeView(activity)
    val clock=BroadcastFrameClock()
    val dispatcher=StandardTestDispatcher()
    val ctx=dispatcher+clock
    val recomposer=Recomposer(ctx)
    val job=CoroutineScope(ctx).launch { recomposer.runRecomposeAndApplyChanges() }
    view.setParentCompositionContext(recomposer)
    activity.setContentView(view)
    view.setContent { ShirohaQuizTheme { ShirohaAppShell() } }
    fun root(v:View): RootForTest? {
       if(v is RootForTest)return v
       if(v is ViewGroup)for(i in 0 until v.childCount)root(v.getChildAt(i))?.let{return it}
       return null
    }
    fun waitFrames(){ repeat(24){
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(16,TimeUnit.MILLISECONDS)
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        dispatcher.scheduler.runCurrent()
        clock.sendFrame(SystemClock.uptimeMillis()*1_000_000)
        dispatcher.scheduler.runCurrent()
        view.measure(View.MeasureSpec.makeMeasureSpec(1280,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(2706,View.MeasureSpec.EXACTLY))
        view.layout(0,0,1280,2706)
        root(view)?.measureAndLayoutForTest()
    } }
    fun nodes(n:SemanticsNode):List<SemanticsNode> = listOf(n)+n.children.flatMap(::nodes)
    fun all()=nodes(root(view)!!.semanticsOwner.rootSemanticsNode)
    fun click(label:String){
        val n=all().firstOrNull{it.config.getOrNull(SemanticsActions.OnClick)!=null && it.config.getOrNull(SemanticsProperties.Text).orEmpty().any{a->a.text==label}}
        if(n==null)error("Missing "+label+" "+all().mapNotNull{it.config.getOrNull(SemanticsProperties.Text)})
        n.config.getOrNull(SemanticsActions.OnClick)!!.action!!.invoke()
    }
    fun expect(label: String) {
        waitFrames()
        Assert.assertTrue(label, all().any { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { label in it.text } })
    }
    try {
        waitFrames()
        click("分析")
        expect("题目分布")
        click("累计学习")
        expect("学习趋势")
        click("答题效率")
        expect("单题作答用时")
        click("考试分析")
        expect("考试趋势")
        click("薄弱分析")
        expect("错后再答")
    } finally {
        view.disposeComposition()
        recomposer.cancel()
        job.cancel()
        Q.resetForTesting()
    }
 }
}
