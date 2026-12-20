package com.moamen.thabat.ui.reading

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moamen.thabat.ThabatApp
import com.moamen.thabat.data.Book
import com.moamen.thabat.data.BookFiles
import com.moamen.thabat.data.BookLog
import com.moamen.thabat.data.PdfDocument
import com.moamen.thabat.ui.components.PillButton
import com.moamen.thabat.ui.components.TextInput
import com.moamen.thabat.ui.theme.Th
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.time.LocalDate

class PdfReaderViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as ThabatApp).repository
    var book by mutableStateOf<Book?>(null)
        private set
    var document by mutableStateOf<PdfDocument?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var firstRatio by mutableStateOf(1.414f)
        private set

    private var openedId = -1L
    /** Pages counted toward today's reading, so a page is never counted twice in a day. */
    private val counted = HashSet<String>()

    fun open(bookId: Long) {
        if (openedId == bookId) return
        openedId = bookId
        viewModelScope.launch {
            val b = repo.dao.bookOnce(bookId)
            book = b
            val path = b?.localPath
            if (b == null || path == null) {
                error = "الكتاب ده مش متنزّل على الموبايل."
                return@launch
            }
            val fd = BookFiles.open(getApplication(), path)
            if (fd == null) {
                error = "مقدرتش أفتح الملف. ممكن يكون اتمسح أو اتنقل."
                return@launch
            }
            try {
                val doc = PdfDocument(fd)
                firstRatio = doc.ratio(0)
                document = doc
                if (b.totalPages <= 0 && doc.pageCount > 0) repo.dao.upsertBook(b.copy(totalPages = doc.pageCount))
            } catch (e: Exception) {
                fd.close()
                error = "الملف ده مش PDF سليم."
            }
        }
    }

    fun savePage(page: Int) = viewModelScope.launch {
        val b = repo.dao.bookOnce(openedId) ?: return@launch
        val status = if (b.status == 0) 1 else b.status
        repo.dao.upsertBook(b.copy(lastPage = page, status = status))
    }

    /** Counts one page toward today's reading when the reader moves past the furthest page reached. */
    fun countPage(page: Int) = viewModelScope.launch {
        val today = LocalDate.now().toString()
        if (!counted.add("$today:$openedId:$page")) return@launch
        val b = repo.dao.bookOnce(openedId) ?: return@launch
        if (page <= b.pagesRead) return@launch
        val log = repo.dao.bookLogOn(b.id, today)
        repo.dao.upsertBookLog(BookLog(b.id, today, (log?.pages ?: 0) + 1))
        val finished = b.totalPages > 0 && page >= b.totalPages
        repo.dao.upsertBook(
            b.copy(
                pagesRead = page,
                status = if (finished) 2 else 1,
                finishedAt = if (finished) today else b.finishedAt,
            ),
        )
    }

    override fun onCleared() {
        val doc = document ?: return
        runBlocking { doc.close() }
    }
}

private val zoomLevels = listOf(1f, 1.5f, 2f)

@Composable
fun PdfReaderScreen(bookId: Long, onBack: () -> Unit) {
    val vm: PdfReaderViewModel = viewModel(key = "pdf-$bookId")
    LaunchedEffect(bookId) { vm.open(bookId) }
    val doc = vm.document
    val book = vm.book
    var zoom by remember { mutableFloatStateOf(1f) }
    var goTo by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(Color(0xFFEDEAF1))) {
        Row(
            Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowForward, contentDescription = "رجوع", tint = Th.Ink) }
            Text(
                book?.title ?: "الكتاب",
                fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Th.Ink,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            PillButton(
                "تكبير ×" + (if (zoom == 1f) "1" else zoom.toString()),
                onClick = { zoom = zoomLevels[(zoomLevels.indexOf(zoom) + 1) % zoomLevels.size] },
                filled = false,
            )
            PillButton("صفحة", onClick = { goTo = true }, filled = false, modifier = Modifier.padding(horizontal = 8.dp))
        }

        when {
            vm.error != null -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(vm.error ?: "", color = Th.Muted, fontSize = 14.sp)
            }
            doc == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("جاري فتح الكتاب…", color = Th.Muted)
            }
            else -> {
                val start = ((book?.lastPage ?: 1) - 1).coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
                val listState = rememberLazyListState(initialFirstVisibleItemIndex = start)
                val current = listState.firstVisibleItemIndex + 1

                LaunchedEffect(listState) {
                    snapshotFlow { listState.firstVisibleItemIndex + 1 }.collectLatest { page ->
                        delay(800)
                        vm.savePage(page)
                        // A page counts as read after 15 seconds on it.
                        delay(15_000)
                        vm.countPage(page)
                    }
                }

                // Pages keep their own left-to-right layout so wide pages scroll naturally when zoomed.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                        val pageWidth = maxWidth * zoom
                        val widthPx = with(LocalDensity.current) { pageWidth.roundToPx() }
                        Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.width(pageWidth),
                                contentPadding = PaddingValues(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(doc.pageCount) { index ->
                                    PdfPage(doc, index, widthPx, vm.firstRatio)
                                }
                            }
                        }
                    }
                }
                Text(
                    "صفحة $current من ${doc.pageCount}",
                    fontSize = 12.sp, color = Th.Muted,
                    modifier = Modifier.fillMaxWidth().background(Color.White).padding(vertical = 6.dp, horizontal = 16.dp),
                )

                if (goTo) {
                    var value by remember { mutableStateOf("") }
                    AlertDialog(
                        onDismissRequest = { goTo = false },
                        title = { Text("اذهب لصفحة") },
                        text = { TextInput(value, { value = it.filter(Char::isDigit) }, "رقم الصفحة (1–${doc.pageCount})", numeric = true) },
                        confirmButton = {
                            TextButton(onClick = {
                                value.toIntOrNull()?.let { p ->
                                    scope.launch { listState.scrollToItem((p - 1).coerceIn(0, doc.pageCount - 1)) }
                                }
                                goTo = false
                            }) { Text("اذهب") }
                        },
                        dismissButton = { TextButton(onClick = { goTo = false }) { Text("إلغاء") } },
                    )
                }
            }
        }
    }
}

@Composable
private fun PdfPage(doc: PdfDocument, index: Int, widthPx: Int, fallbackRatio: Float) {
    val bitmap by produceState<Bitmap?>(initialValue = null, doc, index, widthPx) {
        value = doc.render(index, widthPx)
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bmp.asImageBitmap(),
            contentDescription = "صفحة ${index + 1}",
            contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth().aspectRatio(bmp.width.toFloat() / bmp.height),
        )
    } else {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f / fallbackRatio).background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Text("${index + 1}", color = Th.Muted)
        }
    }
}
