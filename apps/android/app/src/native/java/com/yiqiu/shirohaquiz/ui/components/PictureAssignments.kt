package com.yiqiu.shirohaquiz.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.importer.assets.QuestionImportAssetExtractor
import com.yiqiu.shirohaquiz.importer.model.OptionPictures
import com.yiqiu.shirohaquiz.importer.model.Question
import java.io.File
import java.io.IOException
import java.util.Base64
import java.util.UUID

private const val STEM = -2
private const val ANALYSIS = -1
private fun Question.field(i: Int) = if (i == ANALYSIS) analysis else options[i].text
private fun Question.pictures(i: Int) = OptionPictures.sources(field(i))
private fun Question.replacePictures(i: Int, urls: List<String>): Question {
    val value = OptionPictures.compose(OptionPictures.plain(field(i)), urls)
    return if (i == ANALYSIS) copy(analysis = value)
    else copy(options = options.mapIndexed { j, item -> if (j == i) item.copy(text = value) else item })
}

internal fun Question.movePicture(dir: File, from: Int, index: Int, to: Int, delta: Int = 0): Question {
    if (delta != 0) {
        if (from == STEM) {
            val list = images.toMutableList()
            java.util.Collections.swap(list, index, index + delta)
            return copy(images = list.mapIndexed { i, image -> image.copy(order = i+1) })
        }
        val urls = pictures(from).toMutableList()
        java.util.Collections.swap(urls,index,index + delta)
        return replacePictures(from, urls)
    }
    val url = if (from == STEM) {
        val file = File(images[index].localPath)
        require(file.canonicalPath.startsWith(dir.canonicalPath + File.separator) && file.length() in 1..2_999_970L)
        val mime = when (file.extension.lowercase()) {
            "jpg","jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            else -> "image/png"
        }
        OptionPictures.encode(file.readBytes(), mime)
    } else pictures(from)[index]
    val draft = if (from == STEM) copy(images = images.filterIndexed { i,_ -> i != index })
        else replacePictures(from,pictures(from).filterIndexed { i,_ -> i != index })
    if (to != STEM) {
        require(url !in draft.pictures(to))
        return draft.replacePictures(to,draft.pictures(to) + url)
    }
    require(url.length <= 4_000_000)
    val folder = File(dir,"question_assets/rebind_" + UUID.randomUUID())
    if (!folder.mkdirs()) throw IOException()
    val image = QuestionImportAssetExtractor.saveQuestionImage(folder,
        "picture." + url.substringAfter('/').substringBefore(';'), images.size + 1,
        Base64.getDecoder().decode(url.substringAfter(',')))
    require(image.width != null && image.height != null)
    return draft.copy(images = images + image)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PictureAssignments(q: Question, update: (Question) -> Unit) {
    val context = LocalContext.current
    val targets = STEM..q.options.lastIndex
    fun label(i: Int) = when (i) { STEM -> "题干"; ANALYSIS -> "解析"; else -> "选项 " + q.options[i].key }
    fun count(i: Int) = if (i == STEM) q.images.size else q.pictures(i).size
    if (targets.none { count(it) > 0 }) return
    var expanded by remember(q.id) { mutableStateOf(false) }
    TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "收起图片管理" else "管理图片归属与顺序") }
    if (!expanded) return
    targets.forEach { from ->
        val size = count(from)
        repeat(size) { index ->
            Text(label(from) + " · 第 " + (index + 1) + " 张", style = MaterialTheme.typography.labelLarge)
            if (from == STEM) QuestionImagesBlock(listOf(q.images[index]), maxPreviewHeight = 130.dp, showMeta = false)
            else OptionPicturesBlock(OptionPictures.compose("",listOf(q.pictures(from)[index])), label(from))
            FlowRow(Modifier.fillMaxWidth()) {
                var menu by remember { mutableStateOf(false) }
                Box {
                    TextButton(onClick = { menu = true }) { Text("移至") }
                    DropdownMenu(menu, onDismissRequest = { menu = false }) {
                        targets.filter { it != from }.forEach { to ->
                            DropdownMenuItem(text = { Text(label(to)) }, onClick = {
                                menu = false
                                try { update(q.movePicture(context.filesDir,from,index,to)) }
                                catch (_: IOException) { Toast.makeText(context,"无法读写图片，已保留原图",Toast.LENGTH_LONG).show() }
                                catch (_: IllegalArgumentException) { Toast.makeText(context,"图片重复、过大或无效，已保留原图",Toast.LENGTH_LONG).show() }
                            })
                        }
                    }
                }
                if (size > 1) for (d in listOf(-1,1)) {
                    TextButton(enabled = index+d in 0 until size, onClick = { update(q.movePicture(context.filesDir,from,index,from,d)) }) {
                        Text(if (d < 0) "上移" else "下移")
                    }
                }
                TextButton(onClick = {
                    update(if (from == STEM) q.copy(images = q.images.filterIndexed { i,_ -> i != index })
                        else q.replacePictures(from,q.pictures(from).filterIndexed { i,_ -> i != index }))
                }) { Text("移除") }
            }
        }
    }
}
