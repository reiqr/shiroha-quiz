package com.yiqiu.shirohaquiz.ui.components

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.yiqiu.shirohaquiz.importer.model.OptionPictures
import java.io.IOException
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun decodePicture(bytes: ByteArray, max: Int): android.graphics.Bitmap? {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    if (opts.outWidth !in 1..12000 || opts.outHeight !in 1..12000) return null
    opts.inJustDecodeBounds = false
    opts.inSampleSize = 1
    while (maxOf(opts.outWidth, opts.outHeight) / opts.inSampleSize > max) opts.inSampleSize *= 2
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
}

@Composable
private fun Picture(source: String, title: String, large: Boolean = false) {
    val bitmap = remember(source, large) {
        if (source.length > 4_000_000) null else try {
            decodePicture(Base64.getDecoder().decode(source.substringAfter(',')), if (large) 2400 else 680)?.asImageBitmap()
        } catch (_: IllegalArgumentException) { null }
    }
    if (bitmap == null) {
        Text("图片无法显示，请检查格式或大小", color = MaterialTheme.colorScheme.error)
        return
    }
    Box(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(10.dp))) {
        Image(bitmap, title, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().heightIn(max = if (large) 540.dp else 170.dp).padding(6.dp))
    }
}

@Composable
internal fun OptionPicturesBlock(text: String, label: String, header: (@Composable RowScope.() -> Unit)? = null, remove: ((Int) -> Unit)? = null) {
    val sources = remember(text) { OptionPictures.sources(text) }
    var zoom by remember(text) { mutableIntStateOf(-1) }
    sources.forEachIndexed { i, source ->
        val title = (if (label.length == 1) "选项$label" else label) + " 图片 " + (i + 1)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (i == 0 && header != null) header()
            else Spacer(Modifier.weight(1f))
            IconButton(onClick = { zoom = i }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.ZoomIn, "放大$title", Modifier.size(21.dp), tint = MaterialTheme.colorScheme.primary)
            }
        }
        val words = OptionPictures.plain(text)
        if (header != null && i == 0 && words.isNotBlank()) QuestionCodeText(text = words, style = MaterialTheme.typography.bodyMedium, inOption = true)
        Picture(source, title)
        if (remove != null) TextButton(onClick = { remove(i) }) { Text("移除图片") }
    }
    if (zoom in sources.indices) Dialog(onDismissRequest = { zoom = -1 }) {
        Surface(shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(14.dp)) {
                Picture(sources[zoom], "$label 大图", true)
                TextButton(onClick = { zoom = -1 }, modifier = Modifier.align(Alignment.End)) { Text("关闭") }
            }
        }
    }
}

@Composable
internal fun OptionRichText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    inOption: Boolean = false,
    isAnalysis: Boolean = false
) {
    if (!OptionPictures.has(text)) {
        if (isAnalysis) AnalysisCodeText(text = text, style = style, color = color, modifier = modifier)
        else QuestionCodeText(text = text, style = style, color = color, modifier = modifier, inOption = inOption)
        return
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        val words = OptionPictures.plain(text)
        if (words.isNotBlank()) {
            if (isAnalysis) AnalysisCodeText(text = words, style = style, color = color)
            else QuestionCodeText(text = words, style = style, color = color, inOption = inOption)
        }
        OptionPicturesBlock(text, if (words.startsWith("解析") || words.isBlank()) "解析" else words.take(1))
    }
}

@Composable
internal fun <T> ChoiceLayout(items: List<T>, text: (T) -> String, content: @Composable (T) -> Unit) {
    if (items.size < 2 || !items.all { OptionPictures.has(text(it)) && OptionPictures.plain(text(it)).isBlank() }) {
        items.forEach { content(it) }
        return
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 280.dp && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.25f) 2 else 1
        Column {
            items.chunked(columns).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { item -> Column(Modifier.weight(1f)) { content(item) } }
                    if (pair.size < columns) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun OptionEditor(value: String, onValueChange: (String) -> Unit, label: @Composable () -> Unit,
                          modifier: Modifier = Modifier, keyboardOptions: KeyboardOptions = KeyboardOptions.Default, analysisField: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sources = remember(value) { OptionPictures.sources(value) }
    val plain = remember(value) {
        val suffix = OptionPictures.token.findAll(value).joinToString(" ") { it.value }
        if (suffix.isEmpty()) value
        else if (value.endsWith(suffix)) value.removeSuffix(suffix).removeSuffix(" ")
        else OptionPictures.plain(value)
    }
    val current by rememberUpdatedState(value)
    var loading by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            loading = true
            val original = current
            try {
                val data = withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                        val out = java.io.ByteArrayOutputStream()
                        val block = ByteArray(8192)
                        while (true) {
                            val count = stream.read(block)
                            if (count < 0) break
                            if (out.size() + count > 2_999_970) throw IOException("请先将选项图片压缩至 3 MB 以内")
                            out.write(block, 0, count)
                        }
                        out.toByteArray()
                    } ?: throw IOException("无法读取图片")
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    if (opts.outMimeType !in setOf("image/png", "image/jpeg", "image/gif", "image/webp") ||
                        opts.outWidth !in 1..12000 || opts.outHeight !in 1..12000) throw IOException("图片损坏、尺寸过大或格式不支持")
                    OptionPictures.encode(bytes, opts.outMimeType)
                }
                if (current == original) onValueChange(OptionPictures.compose(plain, sources + data))
            } catch (e: IOException) { Toast.makeText(context, e.message, Toast.LENGTH_LONG).show() }
            catch (_: SecurityException) { Toast.makeText(context, "无法读取所选图片", Toast.LENGTH_LONG).show() }
            finally { loading = false }
        }
    }
    Column(modifier) {
        OutlinedTextField(value = plain, onValueChange = { onValueChange(OptionPictures.compose(it, sources)) },
            label = label, minLines = if (analysisField) 4 else 1, modifier = Modifier.fillMaxWidth(), keyboardOptions = keyboardOptions)
        if (sources.isNotEmpty()) OptionPicturesBlock(value, "") { i ->
            onValueChange(OptionPictures.compose(plain, sources.filterIndexed { index, _ -> index != i }))
        }
        TextButton(enabled = !loading, onClick = { picker.launch("image/*") }) { Text(if (loading) "正在读取…" else if (analysisField) "添加解析图" else "添加选项图") }
    }
}

@Composable
internal fun OptionPreviewList(options: List<com.yiqiu.shirohaquiz.importer.model.Option>) {
    val rows = options.map { it.key + ". " + it.text }
    val style = MaterialTheme.typography.bodyMedium
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    if (rows.none { OptionPictures.has(it) }) QuestionCodeText(rows.joinToString("  "), style = style, color = color, inOption = true)
    else rows.forEach { row -> OptionRichText(row, style, color, Modifier.fillMaxWidth(), inOption = true) }
}
