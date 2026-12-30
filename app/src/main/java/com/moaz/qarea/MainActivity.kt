package com.moaz.qarea

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val Ink = Color(0xFF0A0A0C)
val InkDeep = Color(0xFF07070A)
val Card2 = Color(0xFF15151C)
val Gold = Color(0xFFC9A227)
val GoldSoft = Color(0xFFE8B65A)
val Cream = Color(0xFFEDE7DA)
val Muted = Color(0xFF9A958C)
val GoldLine = Color(0x33C9A227)
val ChromeScrim = Color(0xE6080810)

private val Amiri = FontFamily(Font(R.font.amiri_regular))
private val AmiriBold = FontFamily(Font(R.font.amiri_bold))
private val Tajawal = FontFamily(Font(R.font.tajawal_regular))

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(
                    colorScheme = darkColorScheme(
                        background = Ink,
                        surface = Card2,
                        primary = Gold,
                        onBackground = Cream,
                        onSurface = Cream
                    )
                ) {
                    Root()
                }
            }
        }
    }
}

private fun mb(bytes: Long): String {
    val m = bytes / (1024.0 * 1024.0)
    return String.format("%.1f", m) + " م.ب"
}

@Composable
fun Root() {
    val ctx = LocalContext.current
    val store = remember { BookStore(ctx) }
    var books by remember { mutableStateOf<List<Book>>(emptyList()) }
    var loadProgress by remember { mutableFloatStateOf(0.08f) }
    var loaded by remember { mutableStateOf(false) }
    var splashDone by remember { mutableStateOf(false) }
    var introDone by remember { mutableStateOf(store.introSeen()) }

    LaunchedEffect(Unit) {
        loadProgress = 0.35f
        books = withContext(Dispatchers.IO) { Library.load(ctx) }
        loadProgress = 0.92f
        delay(120)
        loadProgress = 1f
        loaded = true
    }

    when {
        !splashDone -> SplashScreen(
            loaded = loaded,
            progress = loadProgress,
            onFinished = { splashDone = true }
        )
        !introDone -> IntroScreen(onDone = {
            store.markIntroSeen()
            introDone = true
        })
        else -> Shelf(books = books, store = store)
    }
}

@Composable
private fun Shelf(books: List<Book>, store: BookStore) {
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf<Book?>(null) }
    var tick by remember { mutableStateOf(0) }
    var progress by remember { mutableStateOf<Map<String, Float>>(emptyMap()) }
    var errors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val ordered = remember(books, tick) {
        books.sortedByDescending { store.lastRead(it.id) }
    }

    fun startDownload(book: Book) {
        if (progress.containsKey(book.id)) return
        errors = errors - book.id
        scope.launch {
            try {
                Downloader.fetch(Library.pdfUrl(book.id), store.file(book.id)) { p ->
                    progress = progress + (book.id to p)
                }
                progress = progress - book.id
                tick++
                open = book
            } catch (e: Exception) {
                progress = progress - book.id
                errors = errors + (book.id to (e.message ?: "التحميل فشل"))
            }
        }
    }

    AnimatedContent(
        targetState = open,
        transitionSpec = {
            fadeIn(tween(Motion.LIGHT_MS)) togetherWith fadeOut(tween(Motion.LIGHT_MS))
        },
        label = "shelf"
    ) { target ->
        if (target != null) {
            ReaderScreen(book = target, store = store, onClose = {
                tick++
                open = null
            })
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(InkDeep, Ink, Color(0xFF101017))))
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 28.dp)
                ) {
                    item {
                        Column(Modifier.fillMaxWidth()) {
                            Text(text = "رَفّ", color = Cream, fontFamily = AmiriBold, fontSize = 40.sp)
                            Text(
                                text = "مكتبتك الخاصة · ٢٥ كتاب خيال علمي مجاني",
                                color = Muted,
                                fontFamily = Tajawal,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                            Spacer(
                                Modifier
                                    .padding(top = 14.dp)
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(GoldLine)
                            )
                        }
                    }
                    items(ordered, key = { it.id }) { book ->
                        BookCard(
                            book = book,
                            page = store.page(book.id),
                            pages = store.count(book.id),
                            downloaded = store.isDownloaded(book.id),
                            size = store.sizeOf(book.id),
                            progress = progress[book.id],
                            error = errors[book.id],
                            onOpen = {
                                if (store.isDownloaded(book.id)) open = book else startDownload(book)
                            },
                            onDelete = {
                                store.delete(book.id)
                                tick++
                            }
                        )
                    }
                    item {
                        Text(
                            text = "كل الكتب من مؤسسة هنداوي، مجانية وقانونية.\nالملفات بتتحمّل مرة واحدة وبتفضل على جهازك.",
                            color = Muted.copy(alpha = 0.75f),
                            fontFamily = Tajawal,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookCard(
    book: Book,
    page: Int,
    pages: Int,
    downloaded: Boolean,
    size: Long,
    progress: Float?,
    error: String?,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp)
            .background(Card2, shape)
            .border(1.dp, GoldLine, shape)
            .clickable(enabled = progress == null) { onOpen() }
            .semantics { contentDescription = "book:${book.id}" }
    ) {
        if (progress != null) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .align(Alignment.CenterStart)
                    .background(Gold.copy(alpha = 0.14f))
            )
        }
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(text = book.title, color = Cream, fontFamily = Amiri, fontSize = 24.sp)
                    Text(
                        text = if (book.year.isNotEmpty()) "${book.author} · ${book.year}" else book.author,
                        color = Muted,
                        fontFamily = Tajawal,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
                if (downloaded) {
                    Box {
                        TextButton(onClick = { menu = true }) {
                            Text("⋯", color = Muted, fontSize = 20.sp)
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("حذف الكتاب من الجهاز", color = Cream, fontFamily = Tajawal) },
                                onClick = {
                                    menu = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }
            }
            Text(
                text = book.note,
                color = Muted.copy(alpha = 0.95f),
                fontFamily = Tajawal,
                fontSize = 13.sp,
                lineHeight = 21.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
            when {
                progress != null -> {
                    Text(
                        text = "بيتحمّل ${(progress * 100).toInt()}%",
                        color = GoldSoft,
                        fontFamily = Tajawal,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
                error != null -> {
                    Text(
                        text = "التحميل فشل: $error · دوس تاني",
                        color = Color(0xFFD98A7A),
                        fontFamily = Tajawal,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
                downloaded -> {
                    Column(Modifier.padding(top = 14.dp)) {
                        if (pages > 0 && page > 0) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(GoldLine)
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth((page.toFloat() / pages).coerceIn(0f, 1f))
                                        .height(2.dp)
                                        .background(Gold)
                                )
                            }
                            Text(
                                text = "كمّل من صفحة ${page + 1} من $pages",
                                color = GoldSoft,
                                fontFamily = Tajawal,
                                fontSize = 11.sp,
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .semantics { contentDescription = "progress:${book.id}:${page + 1}" }
                            )
                        } else {
                            Text(
                                text = "محمّل · ${mb(size)}",
                                color = Muted,
                                fontFamily = Tajawal,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
                else -> {
                    Text(
                        text = "اضغط للتحميل والقراءة",
                        color = Gold,
                        fontFamily = Tajawal,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }
        }
    }
}
