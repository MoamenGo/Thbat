package com.moamen.thabat.ui.adhkar

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moamen.thabat.ThabatApp
import com.moamen.thabat.data.AdhkarBook
import com.moamen.thabat.data.AdhkarData
import com.moamen.thabat.data.AdhkarGroup
import com.moamen.thabat.ui.components.PillButton
import com.moamen.thabat.ui.components.ProgressBar
import com.moamen.thabat.ui.theme.Th
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Category ids shown in the Quran tab and opened from Today and Prayer. */
object AdhkarCategories {
    val core = listOf(
        "morning" to "الصباح",
        "evening" to "المساء",
        "after_prayer" to "بعد الصلاة",
        "sleep" to "النوم",
        "waking" to "الاستيقاظ",
    )
    const val MISC = "misc"
}

class AdhkarViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as ThabatApp).repository
    var book by mutableStateOf<AdhkarBook?>(null)
        private set

    /** Remaining repetitions per "date|group|index". Kept while the app is open. */
    private val remaining = mutableStateMapOf<String, Int>()

    init {
        viewModelScope.launch { book = AdhkarData.load(getApplication()) }
    }

    private fun key(group: String, index: Int) = "${LocalDate.now()}|$group|$index"

    fun left(group: AdhkarGroup, index: Int): Int = remaining[key(group.id, index)] ?: group.items[index].count

    fun tap(group: AdhkarGroup, index: Int) {
        val k = key(group.id, index)
        val now = left(group, index)
        if (now <= 0) return
        remaining[k] = now - 1
        if (group.items.indices.all { left(group, it) == 0 }) {
            viewModelScope.launch { repo.completeAdhkar(group.id, LocalDate.now()) }
        }
    }

    fun reset(group: AdhkarGroup) {
        group.items.indices.forEach { remaining.remove(key(group.id, it)) }
    }
}

@Composable
fun AdhkarScreen(category: String, onBack: () -> Unit, vm: AdhkarViewModel = viewModel()) {
    val book = vm.book
    var miscIndex by rememberSaveable { mutableStateOf(-1) }

    val group: AdhkarGroup? = when {
        book == null -> null
        category == AdhkarCategories.MISC -> book.misc.getOrNull(miscIndex)
        else -> book.core.firstOrNull { it.id == category }
    }
    val title = group?.title ?: if (category == AdhkarCategories.MISC) "أذكار متنوعة" else "الأذكار"
    val back: () -> Unit = {
        if (category == AdhkarCategories.MISC && miscIndex >= 0) {
            miscIndex = -1
        } else {
            onBack()
        }
    }

    Column(Modifier.fillMaxSize().background(Th.Ground)) {
        Row(
            Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = back) { Icon(Icons.Filled.ArrowForward, contentDescription = "رجوع", tint = Th.Ink) }
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Th.Ink, modifier = Modifier.weight(1f))
            if (group != null && category != AdhkarCategories.MISC) {
                PillButton("ابدأ من جديد", onClick = { vm.reset(group) }, filled = false, modifier = Modifier.padding(end = 8.dp))
            }
        }

        when {
            book == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("جاري التحميل…", color = Th.Muted)
            }
            category == AdhkarCategories.MISC && group == null -> MiscIndex(book.misc) { miscIndex = it }
            group != null -> GroupReader(group, vm, counted = category != AdhkarCategories.MISC)
        }
    }
}

@Composable
private fun MiscIndex(groups: List<AdhkarGroup>, onOpen: (Int) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(groups) { i, g ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .border(1.dp, Th.Line, RoundedCornerShape(12.dp))
                    .clickable { onOpen(i) }
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(g.title, fontSize = 15.sp, color = Th.Ink, modifier = Modifier.weight(1f))
                Text("${g.items.size}", fontSize = 13.sp, color = Th.Muted)
            }
        }
    }
}

@Composable
private fun GroupReader(group: AdhkarGroup, vm: AdhkarViewModel, counted: Boolean) {
    val done = group.items.indices.count { vm.left(group, it) == 0 }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (counted) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (done == group.items.size) "خلصت الأذكار، تقبّل الله ✓" else "$done من ${group.items.size} · اضغط على الذكر بعد ما تقوله",
                        fontSize = 13.sp, color = if (done == group.items.size) Th.Primary else Th.Muted,
                    )
                    ProgressBar(done / group.items.size.toFloat(), color = Th.Primary, track = Th.Tint)
                }
            }
        }
        itemsIndexed(group.items) { i, d ->
            val left = vm.left(group, i)
            val finished = counted && left == 0
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (finished) Th.Tint else Color.White)
                    .border(1.dp, if (finished) Th.LightPurple else Th.Line, RoundedCornerShape(16.dp))
                    .clickable(enabled = counted && !finished) { vm.tap(group, i) }
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    d.text,
                    fontSize = 19.sp,
                    lineHeight = 36.sp,
                    color = if (finished) Th.Muted else Th.Ink,
                    textAlign = TextAlign.Start,
                )
                if (d.note.isNotBlank()) Text(d.note, fontSize = 12.5.sp, color = Th.Muted)
                if (counted) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (d.count > 1) "التكرار: ${d.count}" else "مرة واحدة",
                            fontSize = 12.sp, color = Th.Muted, modifier = Modifier.weight(1f),
                        )
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (finished) Th.Amber else Th.Primary)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Text(
                                if (finished) "تم ✓" else "باقي $left",
                                fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                color = if (finished) Th.Ink else Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}
