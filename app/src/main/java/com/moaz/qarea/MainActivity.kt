package com.moaz.qarea

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.graphicsLayer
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

    // His name in the corner fades in as the last beat of the launch, after the
    // splash hands over - not with the rest of the shelf.
    var signatureOn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(180)
        signatureOn = true
    }
    val signatureAlpha by animateFloatAsState(
        targetValue = if (signatureOn) 1f else 0f,
        animationSpec = tween(Motion.HEAVY_MS, easing = Motion.Ease),
        label = "signature"
    )
    var open by remember { mutableStateOf<Book?>(null) }
    var tick by remember { mutableStateOf(0) }
    var progress by remember { mutableStateOf<Map<String, Float>>(emptyMap()) }
    var errors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val ordered = remember(books, tick) { books.sortedByDescending { store.lastRead(it.id) } }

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
        transitionSpec = { fadeIn(tween(Motion.LIGHT_MS)) togetherWith fadeOut(tween(Motion.LIGHT_MS)) },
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
                    .background(Brush.verticalGradient(listOf(InkDeep, Ink, InkLift)))
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                    contentPadding = PaddingValues(
                        start = Space.m, end = Space.m, top = Space.l, bottom = Space.xl
                    )
                ) {
                    item {
                        Column(Modifier.fillMaxWidth()) {
                            Text(
                                text = "طلل",
                                color = Cream,
                                fontFamily = AmiriBold,
                                fontSize = Type.display
                            )
                            Text(
                                text = "مكتبة خيال علمي · ٢٥ كتابًا مجانيًّا",
                                color = Muted,
                                fontFamily = Tajawal,
                                fontSize = Type.caption,
                                modifier = Modifier.padding(top = Space.xxs)
                            )
                            Spacer(
                                Modifier
                                    .padding(top = Space.s)
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(GoldHair)
                            )
                        }
                    }
                    items(ordered, key = { it.id }) { book ->
                        BookRow(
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
                            color = Muted.copy(alpha = 0.6f),
                            fontFamily = Tajawal,
                            fontSize = Type.caption,
                            lineHeight = 18.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = Space.l)
                        )
                    }
                }
                SignatureChip(
                    alpha = signatureAlpha,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(end = Space.m, top = Space.l)
                )
            }
        }
    }
}

/** The designer credit at the top of the shelf. Text and link live here only. */
internal const val DESIGNER_LABEL = "المصمم"
internal const val DESIGNER_HANDLE = "moaz_.3mk"
internal const val DESIGNER_URL = "https://www.instagram.com/moaz_.3mk/"

@Composable
private fun SignatureChip(alpha: Float, modifier: Modifier) {
    val ctx = LocalContext.current
    var lastOpen by remember { mutableStateOf(0L) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier
            .graphicsLayer { this.alpha = alpha }
            .heightIn(min = 48.dp)
            .semantics { contentDescription = "designer-chip" }
            .clickable(interactionSource = interaction, indication = null) {
                val now = SystemClock.elapsedRealtime()
                if (now - lastOpen < 800L) return@clickable
                lastOpen = now
                try {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(DESIGNER_URL)))
                } catch (e: Exception) {
                    // No browser to open it with: the chip does nothing.
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            Modifier
                .background(if (pressed) GoldFaint else Color.Transparent, RoundedCornerShape(10.dp))
                .border(
                    1.dp,
                    if (pressed) Gold.copy(alpha = 0.55f) else GoldHair,
                    RoundedCornerShape(10.dp)
                )
                .padding(horizontal = Space.s, vertical = Space.xxs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = DESIGNER_LABEL,
                color = Muted,
                fontFamily = Amiri,
                fontSize = Type.label
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = DESIGNER_HANDLE,
                color = GoldText,
                fontFamily = Tajawal,
                fontSize = Type.label
            )
        }
    }
}

@Composable
private fun BookRow(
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
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = Space.xxs + 1.dp)
            .background(Card2, shape)
            .border(1.dp, GoldHair, shape)
            .clickable(enabled = progress == null) { onOpen() }
            .semantics { contentDescription = "book:${book.id}" }
    ) {
        if (progress != null) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .align(Alignment.CenterStart)
                    .background(GoldFaint)
            )
        }
        Column(Modifier.padding(start = Space.m, end = Space.m, top = Space.m, bottom = Space.s)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(text = book.title, color = Cream, fontFamily = Amiri, fontSize = Type.title)
                    Text(
                        text = if (book.year.isNotEmpty()) "${book.author} · ${book.year}" else book.author,
                        color = Muted,
                        fontFamily = Tajawal,
                        fontSize = Type.caption,
                        modifier = Modifier.padding(top = Space.xxs)
                    )
                }
                if (downloaded) {
                    Box {
                        TextButton(onClick = { menu = true }) {
                            Text("⋯", color = Muted, fontSize = Type.subtitle)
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
                color = MutedFaint,
                fontFamily = Tajawal,
                fontSize = Type.body,
                lineHeight = Type.bodyLine,
                modifier = Modifier.padding(top = Space.xs)
            )
            when {
                progress != null -> {
                    Text(
                        text = "بيتحمّل ${(progress * 100).toInt()}٪",
                        color = GoldText,
                        fontFamily = Tajawal,
                        fontSize = Type.caption,
                        modifier = Modifier.padding(top = Space.s)
                    )
                }
                error != null -> {
                    Text(
                        text = "التحميل فشل: $error · دوس تاني",
                        color = Error,
                        fontFamily = Tajawal,
                        fontSize = Type.caption,
                        modifier = Modifier.padding(top = Space.s)
                    )
                }
                downloaded -> {
                    Column(Modifier.padding(top = Space.s)) {
                        if (pages > 0 && page > 0) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(GoldFaint)
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth((page.toFloat() / pages).coerceIn(0f, 1f))
                                        .height(1.dp)
                                        .background(Gold)
                                )
                            }
                            Text(
                                text = "كمّل من صفحة ${page + 1} من $pages",
                                color = GoldText,
                                fontFamily = Tajawal,
                                fontSize = Type.caption,
                                modifier = Modifier
                                    .padding(top = Space.xs)
                                    .semantics { contentDescription = "progress:${book.id}:${page + 1}" }
                            )
                        } else {
                            Text(
                                text = "محمّل · ${mb(size)}",
                                color = Muted.copy(alpha = 0.8f),
                                fontFamily = Tajawal,
                                fontSize = Type.caption
                            )
                        }
                    }
                }
                else -> {
                    Text(
                        text = "اضغط للتحميل والقراءة",
                        color = GoldText,
                        fontFamily = Tajawal,
                        fontSize = Type.caption,
                        modifier = Modifier.padding(top = Space.s)
                    )
                }
            }
        }
    }
}
