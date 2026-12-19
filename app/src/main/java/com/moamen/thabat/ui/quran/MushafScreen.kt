package com.moamen.thabat.ui.quran

import android.app.Application
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moamen.thabat.ThabatApp
import com.moamen.thabat.data.Ayah
import com.moamen.thabat.data.QuranText
import com.moamen.thabat.domain.Quran
import com.moamen.thabat.ui.components.PillButton
import com.moamen.thabat.ui.components.TextInput
import com.moamen.thabat.ui.theme.Th
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

class MushafViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as ThabatApp).repository
    var loaded by mutableStateOf(QuranText.isLoaded)
        private set

    /** Pages already counted toward today's wird, so a page is never counted twice in a day. */
    private val counted = HashSet<String>()

    init {
        viewModelScope.launch {
            QuranText.load(getApplication())
            loaded = true
        }
    }

    fun onPageShown(page: Int) = viewModelScope.launch { repo.saveLastPage(page) }

    fun onPageRead(page: Int) = viewModelScope.launch {
        val today = LocalDate.now()
        if (counted.add("$today:$page")) repo.readMushafPage(today, page)
    }
}

private sealed interface Block {
    data class Header(val surah: Int) : Block
    data class Verses(val text: AnnotatedString) : Block
}

private fun arabicDigits(n: Int): String = n.toString().map { c -> '\u0660' + (c - '0') }.joinToString("")

private fun buildBlocks(ayahs: List<Ayah>): List<Block> {
    val blocks = ArrayList<Block>()
    var builder: AnnotatedString.Builder? = null
    fun flush() {
        builder?.let { blocks.add(Block.Verses(it.toAnnotatedString())) }
        builder = null
    }
    for (a in ayahs) {
        if (a.ayah == 1) {
            flush()
            blocks.add(Block.Header(a.surah))
        }
        val b = builder ?: AnnotatedString.Builder().also { builder = it }
        b.append(a.text)
        b.withStyle(SpanStyle(color = Th.Purple)) { append(" \uFD3F" + arabicDigits(a.ayah) + "\uFD3E ") }
    }
    flush()
    return blocks
}

private fun juzOf(page: Int): Int {
    val starts = intArrayOf(1, 22, 42, 62, 82, 102, 121, 142, 162, 182, 201, 222, 242, 262, 282, 302, 322, 342, 362, 382, 402, 422, 442, 462, 482, 502, 522, 542, 562, 582)
    var juz = 1
    for (i in starts.indices) if (starts[i] <= page) juz = i + 1
    return juz
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MushafScreen(startPage: Int, onBack: () -> Unit, vm: MushafViewModel = viewModel()) {
    val pagerState = rememberPagerState(initialPage = (startPage - 1).coerceIn(0, Quran.PAGES - 1)) { Quran.PAGES }
    val scope = rememberCoroutineScope()
    var showIndex by remember { mutableStateOf(false) }
    var showGoTo by remember { mutableStateOf(false) }
    val page = pagerState.currentPage + 1

    LaunchedEffect(page) {
        vm.onPageShown(page)
        // A page counts as read after 20 seconds on it.
        delay(20_000)
        vm.onPageRead(page)
    }

    Column(Modifier.fillMaxSize().background(Color(0xFFFFFDF7))) {
        Row(
            Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowForward, contentDescription = "رجوع", tint = Th.Ink) }
            Column(Modifier.weight(1f)) {
                val first = if (vm.loaded) QuranText.page(page).firstOrNull() else null
                Text(first?.let { "سورة " + QuranText.surahName(it.surah) } ?: "المصحف", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Th.Ink)
                Text("الجزء ${juzOf(page)} · صفحة $page", fontSize = 12.sp, color = Th.Muted)
            }
            PillButton("الفهرس", onClick = { showIndex = true }, filled = false)
            PillButton("صفحة", onClick = { showGoTo = true }, filled = false, modifier = Modifier.padding(horizontal = 8.dp))
        }

        if (!vm.loaded) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("جاري تحميل المصحف…", color = Th.Muted)
            }
        } else {
            HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { index ->
                val blocks = remember(index) { buildBlocks(QuranText.page(index + 1)) }
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    blocks.forEach { block ->
                        when (block) {
                            is Block.Header -> SurahHeader(block.surah)
                            is Block.Verses -> Text(
                                block.text,
                                fontSize = 23.sp,
                                lineHeight = 46.sp,
                                color = Th.Ink,
                                textAlign = TextAlign.Justify,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    Text(
                        arabicDigits(index + 1),
                        fontSize = 14.sp,
                        color = Th.Muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
            }
        }
    }

    if (showIndex) {
        AlertDialog(
            onDismissRequest = { showIndex = false },
            title = { Text("فهرس السور") },
            text = {
                Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                    (1..114).forEach { s ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showIndex = false
                                    scope.launch { pagerState.scrollToPage(QuranText.startPage(s) - 1) }
                                }
                                .padding(vertical = 12.dp),
                        ) {
                            Text("$s. " + QuranText.surahName(s), fontSize = 15.sp, color = Th.Ink, modifier = Modifier.weight(1f))
                            Text("ص ${QuranText.startPage(s)}", fontSize = 13.sp, color = Th.Muted)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showIndex = false }) { Text("إغلاق") } },
        )
    }

    if (showGoTo) {
        var value by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showGoTo = false },
            title = { Text("اذهب لصفحة") },
            text = { TextInput(value, { value = it.filter(Char::isDigit) }, "رقم الصفحة (1–604)", numeric = true) },
            confirmButton = {
                TextButton(onClick = {
                    value.toIntOrNull()?.let { p -> scope.launch { pagerState.scrollToPage(p.coerceIn(1, Quran.PAGES) - 1) } }
                    showGoTo = false
                }) { Text("اذهب") }
            },
            dismissButton = { TextButton(onClick = { showGoTo = false }) { Text("إلغاء") } },
        )
    }
}

@Composable
private fun SurahHeader(surah: Int) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Th.Tint)
                .border(1.dp, Th.LightPurple, RoundedCornerShape(12.dp))
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("سورة " + QuranText.surahName(surah), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Th.Primary)
        }
        if (surah != 1 && surah != 9) {
            Text("بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ", fontSize = 21.sp, color = Th.Ink, textAlign = TextAlign.Center)
        }
    }
}
