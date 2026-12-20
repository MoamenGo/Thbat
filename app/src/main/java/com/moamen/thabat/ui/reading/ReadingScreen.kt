package com.moamen.thabat.ui.reading

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.provider.OpenableColumns
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moamen.thabat.ThabatApp
import com.moamen.thabat.data.Book
import com.moamen.thabat.data.BookFiles
import com.moamen.thabat.data.BookLog
import com.moamen.thabat.domain.Dates
import com.moamen.thabat.ui.components.Chip
import com.moamen.thabat.ui.components.PillButton
import com.moamen.thabat.ui.components.ProgressBar
import com.moamen.thabat.ui.components.StatBox
import com.moamen.thabat.ui.components.TextInput
import com.moamen.thabat.ui.theme.Th
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class ReadingState(
    val books: List<Book> = emptyList(),
    val weekLogs: List<BookLog> = emptyList(),
)

class ReadingViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as ThabatApp).repository
    private val today = LocalDate.now()

    val state: StateFlow<ReadingState> = combine(
        repo.dao.books(),
        repo.dao.bookLogsBetween(Dates.weekStart(today).toString(), today.toString()),
    ) { b, l -> ReadingState(b, l) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReadingState())

    fun start(book: Book, totalPages: Int) = viewModelScope.launch {
        repo.dao.upsertBook(book.copy(status = 1, totalPages = if (totalPages > 0) totalPages else book.totalPages))
    }

    fun addPages(book: Book, pages: Int) = viewModelScope.launch { repo.addBookPages(book, pages, LocalDate.now()) }
    fun setStatus(book: Book, status: Int) = viewModelScope.launch { repo.setBookStatus(book, status, LocalDate.now()) }
    fun delete(book: Book) = viewModelScope.launch {
        BookFiles.deleteLocal(getApplication(), book)
        repo.deleteBook(book)
    }

    /** Download progress per book id: percent 0–100, or -1 while the size is unknown. */
    val downloads = mutableStateMapOf<Long, Int>()

    fun download(book: Book, onReady: (Long) -> Unit) {
        val url = BookFiles.pdfUrl(book) ?: return
        if (downloads.containsKey(book.id)) return
        downloads[book.id] = -1
        viewModelScope.launch {
            try {
                val path = BookFiles.download(getApplication(), book, url) { done, total ->
                    downloads[book.id] = if (total > 0) (done * 100 / total).toInt() else -1
                }
                val fresh = repo.dao.bookOnce(book.id) ?: book
                repo.dao.upsertBook(fresh.copy(localPath = path, status = if (fresh.status == 0) 1 else fresh.status))
                onReady(book.id)
            } catch (e: Exception) {
                Toast.makeText(getApplication(), "مقدرتش أنزّل الكتاب: ${e.message ?: "اتأكد من النت"}", Toast.LENGTH_LONG).show()
            } finally {
                downloads.remove(book.id)
            }
        }
    }

    fun attachFile(book: Book, uri: Uri, onReady: (Long) -> Unit) = viewModelScope.launch {
        BookFiles.keepAccess(getApplication(), uri)
        val fresh = repo.dao.bookOnce(book.id) ?: book
        repo.dao.upsertBook(fresh.copy(localPath = uri.toString(), status = if (fresh.status == 0) 1 else fresh.status))
        onReady(book.id)
    }

    fun addFromFile(uri: Uri, onReady: (Long) -> Unit) = viewModelScope.launch {
        val app = getApplication<Application>()
        BookFiles.keepAccess(app, uri)
        var name = "كتاب"
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) name = c.getString(0)?.removeSuffix(".pdf")?.removeSuffix(".PDF") ?: name
        }
        val id = repo.dao.insertBook(
            Book(title = name, author = "", category = "ملفاتي", url = "", status = 1, addedAt = LocalDate.now().toString(), localPath = uri.toString()),
        )
        onReady(id)
    }
    fun save(book: Book) = viewModelScope.launch { repo.dao.upsertBook(book) }
}

/** Opens a book's page (read online or download the PDF) in the browser. */
fun openBook(context: Context, url: String) {
    if (url.isBlank()) return
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        Toast.makeText(context, "مفيش برنامج يفتح الرابط", Toast.LENGTH_SHORT).show()
    }
}

private val filters = listOf("بقرأه", "عايز أقرأه", "خلّصته", "الكل")

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReadingScreen(onBack: () -> Unit, onOpenPdf: (Long) -> Unit, vm: ReadingViewModel = viewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var filter by rememberSaveable { mutableIntStateOf(if (st.books.any { it.status == 1 }) 0 else 1) }
    var category by rememberSaveable { mutableStateOf("") }
    var pagesFor by remember { mutableStateOf<Book?>(null) }
    var startFor by remember { mutableStateOf<Book?>(null) }
    var editFor by remember { mutableStateOf<Book?>(null) }
    var adding by remember { mutableStateOf(false) }
    var attachTo by remember { mutableStateOf<Book?>(null) }

    val pickForBook = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val b = attachTo
        if (uri != null && b != null) vm.attachFile(b, uri, onOpenPdf)
        attachTo = null
    }
    val pickNew = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.addFromFile(uri, onOpenPdf)
    }

    /** Reads inside the app: opens the local PDF, downloads it first, or asks for the file. */
    fun readInApp(b: Book) {
        when {
            b.localPath != null -> onOpenPdf(b.id)
            BookFiles.pdfUrl(b) != null -> vm.download(b, onOpenPdf)
            else -> {
                attachTo = b
                pickForBook.launch(arrayOf("application/pdf"))
            }
        }
    }

    val categories = st.books.map { it.category }.filter { it.isNotBlank() }.distinct()
    val shown = st.books.filter { b ->
        val byStatus = when (filter) {
            0 -> b.status == 1
            1 -> b.status == 0
            2 -> b.status == 2
            else -> true
        }
        byStatus && (category.isEmpty() || b.category == category)
    }

    Column(Modifier.fillMaxSize().background(Th.Ground)) {
        Row(
            Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowForward, contentDescription = "رجوع", tint = Th.Ink) }
            Text("القراءة", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Th.Ink, modifier = Modifier.weight(1f))
            PillButton("+ PDF", onClick = { pickNew.launch(arrayOf("application/pdf")) }, filled = false)
            PillButton("+ كتاب", onClick = { adding = true }, modifier = Modifier.padding(horizontal = 8.dp))
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                val weekPages = st.weekLogs.sumOf { it.pages }
                val finished = st.books.count { it.status == 2 }
                val reading = st.books.count { it.status == 1 }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox("$weekPages", "صفحة الأسبوع ده", Modifier.weight(1f))
                    StatBox("$reading", "بقرأه دلوقتي", Modifier.weight(1f))
                    StatBox("$finished", "خلّصته", Modifier.weight(1f))
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        filters.forEachIndexed { i, f -> Chip(f, filter == i, { filter = i }) }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("كل المجالات", category.isEmpty(), { category = "" }, selectedBg = Th.Purple)
                        categories.forEach { c -> Chip(c, category == c, { category = c }, selectedBg = Th.Purple) }
                    }
                }
            }

            if (shown.isEmpty()) {
                item {
                    Text(
                        when (filter) {
                            0 -> "مفيش كتاب بتقرأه دلوقتي. اختار كتاب من «عايز أقرأه» واضغط «ابدأ»."
                            2 -> "لسه مخلّصتش كتب. أول كتاب هيظهر هنا."
                            else -> "مفيش كتب هنا."
                        },
                        color = Th.Muted, fontSize = 13.sp,
                    )
                }
            }

            items(shown, key = { it.id }) { b ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .border(1.dp, if (b.status == 1) Th.Primary else Th.Line, RoundedCornerShape(16.dp))
                        .combinedClickable(onClick = { readInApp(b) }, onLongClick = { editFor = b })
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(b.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Th.Ink)
                    val meta = listOf(b.author, b.category).filter { it.isNotBlank() }.joinToString(" · ")
                    if (meta.isNotEmpty()) Text(meta, fontSize = 12.sp, color = Th.Muted)
                    if (b.status == 1 || b.pagesRead > 0) {
                        val progress = if (b.totalPages > 0) "${b.pagesRead} من ${b.totalPages} صفحة" else "قريت ${b.pagesRead} صفحة"
                        Text(progress, fontSize = 13.sp, color = Th.Primary, fontWeight = FontWeight.SemiBold)
                        if (b.totalPages > 0) ProgressBar(b.pagesRead / b.totalPages.toFloat(), height = 6.dp)
                    }
                    if (b.status == 2 && b.finishedAt != null) {
                        Text("خلّصته " + Dates.shortDate(LocalDate.parse(b.finishedAt)), fontSize = 12.sp, color = Th.Muted)
                    }
                    val progress = vm.downloads[b.id]
                    if (progress != null) {
                        Text(
                            if (progress >= 0) "جاري التنزيل… $progress%" else "جاري التنزيل…",
                            fontSize = 12.sp, color = Th.Primary,
                        )
                        if (progress >= 0) ProgressBar(progress / 100f, height = 4.dp)
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val readLabel = when {
                            b.localPath != null -> "اقرأ" + (b.lastPage?.let { " · ص $it" } ?: "")
                            BookFiles.pdfUrl(b) != null -> "نزّل واقرأ"
                            else -> "اختار ملف PDF"
                        }
                        PillButton(readLabel, onClick = { readInApp(b) })
                        if (b.url.isNotBlank()) PillButton("صفحته على النت", onClick = { openBook(context, b.url) }, filled = false)
                        when (b.status) {
                            0 -> PillButton("ابدأ", onClick = { startFor = b }, filled = false)
                            1 -> {
                                PillButton("+ صفحات", onClick = { pagesFor = b })
                                PillButton("خلّصته", onClick = { vm.setStatus(b, 2) }, filled = false)
                            }
                            else -> PillButton("اقرأه تاني", onClick = { vm.setStatus(b, 1) }, filled = false)
                        }
                    }
                }
            }

            item {
                Text(
                    "الكتب المقترحة من مكتبة مؤسسة هنداوي المجانية. «نزّل واقرأ» بينزّل الـ PDF مرة واحدة وبعدها بيتفتح جوه التطبيق من غير نت. «+ PDF» بيضيف أي كتاب عندك على الموبايل. اضغط مطولًا على أي كتاب لتعديله أو حذفه.",
                    fontSize = 12.sp, color = Th.Muted,
                )
            }
        }
    }

    startFor?.let { b ->
        var total by remember { mutableStateOf(if (b.totalPages > 0) b.totalPages.toString() else "") }
        AlertDialog(
            onDismissRequest = { startFor = null },
            title = { Text("ابدأ «${b.title}»") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("عدد صفحات الكتاب (اختياري) عشان نحسب نسبة التقدم.", fontSize = 13.sp, color = Th.Muted)
                    TextInput(total, { total = it.filter(Char::isDigit) }, "عدد الصفحات", numeric = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.start(b, total.toIntOrNull() ?: 0)
                    filter = 0
                    startFor = null
                }) { Text("ابدأ") }
            },
            dismissButton = { TextButton(onClick = { startFor = null }) { Text("إلغاء") } },
        )
    }

    pagesFor?.let { b ->
        PagesDialog(b, onDismiss = { pagesFor = null }) { n ->
            vm.addPages(b, n)
            pagesFor = null
        }
    }

    if (adding || editFor != null) {
        BookDialog(
            initial = editFor,
            onDismiss = {
                adding = false
                editFor = null
            },
            onSave = {
                vm.save(it)
                adding = false
                editFor = null
            },
            onDelete = editFor?.let { b ->
                {
                    vm.delete(b)
                    editFor = null
                }
            },
        )
    }
}

@Composable
fun PagesDialog(book: Book, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var value by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("قريت كام صفحة النهارده؟") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(book.title, fontSize = 13.sp, color = Th.Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 20, 30).forEach { n -> Chip("$n", value == n.toString(), { value = n.toString() }) }
                }
                TextInput(value, { value = it.filter(Char::isDigit) }, "عدد الصفحات", numeric = true)
            }
        },
        confirmButton = {
            TextButton(onClick = { value.toIntOrNull()?.let(onSave) }, enabled = (value.toIntOrNull() ?: 0) > 0) { Text("سجّل") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

@Composable
private fun BookDialog(initial: Book?, onDismiss: () -> Unit, onSave: (Book) -> Unit, onDelete: (() -> Unit)?) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var author by remember { mutableStateOf(initial?.author ?: "") }
    var url by remember { mutableStateOf(initial?.url ?: "") }
    var total by remember { mutableStateOf(initial?.totalPages?.takeIf { it > 0 }?.toString() ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "كتاب جديد" else "تعديل الكتاب") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextInput(title, { title = it }, "اسم الكتاب")
                TextInput(author, { author = it }, "المؤلف (اختياري)")
                TextInput(category, { category = it }, "المجال (اختياري)")
                TextInput(url, { url = it.trim() }, "رابط الكتاب أو الـ PDF (اختياري)")
                TextInput(total, { total = it.filter(Char::isDigit) }, "عدد الصفحات (اختياري)", numeric = true)
                if (onDelete != null) PillButton("احذف الكتاب", onClick = onDelete, filled = false)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val base = initial ?: Book(title = "", author = "", category = "", url = "", addedAt = LocalDate.now().toString())
                    onSave(
                        base.copy(
                            title = title.trim(),
                            author = author.trim(),
                            category = category.trim(),
                            url = url,
                            totalPages = total.toIntOrNull() ?: 0,
                        ),
                    )
                },
                enabled = title.isNotBlank(),
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}
