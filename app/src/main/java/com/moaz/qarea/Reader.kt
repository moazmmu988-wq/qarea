package com.moaz.qarea

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class PdfPages(file: File) : AutoCloseable {
    private val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(pfd)
    val count: Int = renderer.pageCount

    @Synchronized
    fun render(index: Int, widthPx: Int): Bitmap {
        require(index in 0 until count) { "bad page $index" }
        val page = renderer.openPage(index)
        try {
            val w = widthPx.coerceAtLeast(320)
            val h = (page.height.toFloat() * w / page.width.toInt()).toInt().coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(Color.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bmp
        } finally {
            page.close()
        }
    }

    override fun close() {
        runCatching { renderer.close() }
        runCatching { pfd.close() }
    }
}

private val Amiri = FontFamily(Font(R.font.amiri_regular))
private val Tajawal = FontFamily(Font(R.font.tajawal_regular))

@Composable
fun ReaderScreen(book: Book, store: BookStore, onClose: () -> Unit) {
    val pages = remember(book.id) { runCatching { PdfPages(store.file(book.id)) }.getOrNull() }
    val cache = remember(book.id) { LruCache<Int, Bitmap>(3) }
    var count by remember { mutableIntStateOf(pages?.count ?: 0) }
    var index by remember { mutableIntStateOf(0) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var chrome by remember { mutableStateOf(true) }
    var showJump by remember { mutableStateOf(false) }
    var showMarks by remember { mutableStateOf(false) }
    var marks by remember { mutableStateOf(store.marks(book.id)) }
    var dir by remember { mutableIntStateOf(1) }
    var turnValue by remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    var firstPage by remember { mutableStateOf(true) }
    var finishTicked by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    val cfg = LocalConfiguration.current
    val density = LocalDensity.current
    val widthPx = with(density) { cfg.screenWidthDp.dp.toPx() }.toInt()

    LaunchedEffect(pages) {
        count = pages?.count ?: 0
        if (count > 0) store.setCount(book.id, count)
        index = if (count > 0) store.page(book.id).coerceIn(0, count - 1) else 0
    }

    LaunchedEffect(index, count, widthPx) {
        if (count == 0 || pages == null) return@LaunchedEffect
        val hit = cache.get(index)
        if (hit != null) {
            bitmap = hit
        } else {
            val bmp = withContext(Dispatchers.Default) { runCatching { pages.render(index, widthPx) }.getOrNull() }
            if (bmp != null) {
                cache.put(index, bmp)
                bitmap = bmp
            }
        }
        store.setPage(book.id, index)
        store.touch(book.id)
        val nextIdx = index + 1
        if (nextIdx < count && cache.get(nextIdx) == null) {
            withContext(Dispatchers.Default) { runCatching { cache.put(nextIdx, pages.render(nextIdx, widthPx)) } }
        }
        val prevIdx = index - 1
        if (prevIdx >= 0 && cache.get(prevIdx) == null) {
            withContext(Dispatchers.Default) { runCatching { cache.put(prevIdx, pages.render(prevIdx, widthPx)) } }
        }
    }

    LaunchedEffect(index) {
        if (firstPage) {
            firstPage = false
            return@LaunchedEffect
        }
        turnValue = 0f
        val anim = Animatable(0f)
        anim.animateTo(1f, tween(durationMillis = Motion.HEAVY_MS, easing = Motion.Ease)) {
            turnValue = value
        }
    }

    BackHandler(enabled = true) { onClose() }

    LaunchedEffect(chrome) {
        if (chrome && !showJump && !showMarks) {
            delay(4500)
            chrome = false
        }
    }

    fun go(delta: Int) {
        if (count <= 0) return
        val target = (index + delta).coerceIn(0, count - 1)
        if (target == index) return
        dir = delta
        index = target
        store.setPage(book.id, target)
        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
        if (target == count - 1 && delta > 0 && !finishTicked) {
            finishTicked = true
            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .semantics { contentDescription = "reader:${index + 1}/$count" }
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(count) {
                    var acc = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { acc = 0f },
                        onDragEnd = {
                            val width = size.width.toFloat().coerceAtLeast(1f)
                            if (acc > width * 0.18f) {
                                go(1)
                            } else if (acc < -width * 0.18f) {
                                go(-1)
                            } else {
                                val from = turnValue
                                scope.launch {
                                    val a = Animatable(from)
                                    a.animateTo(1f, tween(Motion.LIGHT_MS, easing = Motion.Ease)) {
                                        turnValue = value
                                    }
                                }
                            }
                            acc = 0f
                        },
                        onDragCancel = { acc = 0f }
                    ) { change, drag ->
                        change.consume()
                        acc += drag
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val follow = 1f - (kotlin.math.abs(acc) / (width * 0.75f))
                        turnValue = follow.coerceIn(0.2f, 1f)
                    }
                }
                .pointerInput(count) {
                    detectTapGestures { offset ->
                        val w = size.width.toFloat()
                        when {
                            offset.x < w * 0.33f -> go(1)
                            offset.x > w * 0.67f -> go(-1)
                            else -> chrome = !chrome
                        }
                    }
                }
        ) {
            PageTurnView(
                bitmap = bitmap,
                progress = turnValue,
                direction = dir,
                widthPx = widthPx,
                placeholder = if (count == 0) "الملف مش مقروء" else "بيجهّز الصفحة…",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp)
            )
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Text(
                text = if (count > 0) "صفحة ${index + 1} من $count" else "",
                color = Muted,
                fontFamily = Tajawal,
                fontSize = Type.caption,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(GoldHair)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(if (count > 0) (index + 1).toFloat() / count else 0f)
                        .height(2.dp)
                        .background(Gold)
                )
            }
        }

        if (chrome) {
            Row(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(ChromeScrim, ChromeScrim.copy(alpha = 0.55f), androidx.compose.ui.graphics.Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = Space.xs, vertical = Space.xxs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onClose) {
                    Text("رجوع", color = GoldSoft, fontFamily = Tajawal, fontSize = Type.label)
                }
                Text(
                    text = book.title,
                    color = Cream.copy(alpha = 0.55f),
                    fontFamily = Amiri,
                    fontSize = Type.body,
                    maxLines = 1,
                    textAlign = TextAlign.Start,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = Space.xs)
                )
                TextButton(onClick = {
                    val added = store.toggleMark(book.id, index)
                    marks = store.marks(book.id)
                    chrome = added || chrome
                }) {
                    Text(if (marks.contains(index)) "★" else "☆", color = Gold, fontSize = 18.sp)
                }
                TextButton(onClick = { showMarks = true }) {
                    Text("العلامات", color = Muted, fontFamily = Tajawal, fontSize = 13.sp)
                }
                TextButton(onClick = { showJump = true }) {
                    Text("انتقال", color = Muted, fontFamily = Tajawal, fontSize = 13.sp)
                }
            }
        }
    }

    if (showJump && count > 0) {
        var target by remember { mutableIntStateOf(index + 1) }
        AlertDialog(
            onDismissRequest = { showJump = false },
            confirmButton = {
                TextButton(onClick = {
                    dir = if (target - 1 > index) 1 else -1
                    index = (target - 1).coerceIn(0, count - 1)
                    showJump = false
                }) { Text("روح", color = Gold, fontFamily = Tajawal) }
            },
            dismissButton = {
                TextButton(onClick = { showJump = false }) { Text("إلغاء", color = Muted, fontFamily = Tajawal) }
            },
            title = { Text("انتقال لصفحة", color = Cream, fontFamily = Amiri) },
            text = {
                Column {
                    Text("$target من $count", color = Gold, fontFamily = Tajawal)
                    Slider(
                        value = target.toFloat(),
                        onValueChange = { target = it.toInt().coerceIn(1, count) },
                        valueRange = 1f..count.toFloat()
                    )
                }
            },
            containerColor = Card2
        )
    }

    if (showMarks) {
        AlertDialog(
            onDismissRequest = { showMarks = false },
            confirmButton = {
                TextButton(onClick = { showMarks = false }) { Text("تمام", color = Gold, fontFamily = Tajawal) }
            },
            title = { Text("العلامات", color = Cream, fontFamily = Amiri) },
            text = {
                if (marks.isEmpty()) {
                    Text("مفيش علامات لسه. دوس النجمة وأنت واقف على أي صفحة.", color = Muted, fontFamily = Tajawal, fontSize = 14.sp)
                } else {
                    LazyColumn {
                        items(marks.sorted()) { p ->
                            TextButton(onClick = {
                                dir = if (p > index) 1 else -1
                                index = (p - 1).coerceIn(0, count - 1)
                                showMarks = false
                            }) {
                                Text("صفحة ${p + 1}", color = Cream, fontFamily = Tajawal)
                            }
                        }
                    }
                }
            },
            containerColor = Card2
        )
    }
}
