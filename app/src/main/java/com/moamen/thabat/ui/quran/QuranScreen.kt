package com.moamen.thabat.ui.quran

import android.app.Application
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moamen.thabat.ThabatApp
import com.moamen.thabat.data.HifzPage
import com.moamen.thabat.domain.AppSettings
import com.moamen.thabat.domain.Dates
import com.moamen.thabat.domain.Quran
import com.moamen.thabat.ui.adhkar.AdhkarCategories
import com.moamen.thabat.ui.components.BigButton
import com.moamen.thabat.ui.components.HeroCard
import com.moamen.thabat.ui.components.PillButton
import com.moamen.thabat.ui.components.ProgressBar
import com.moamen.thabat.ui.components.RowDivider
import com.moamen.thabat.ui.components.ScreenTitle
import com.moamen.thabat.ui.components.StatusPill
import com.moamen.thabat.ui.components.TextInput
import com.moamen.thabat.ui.components.WhiteCard
import com.moamen.thabat.ui.theme.Th
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class QuranState(
    val date: LocalDate = LocalDate.now(),
    val pagesToday: Int = 0,
    val settings: AppSettings = AppSettings(),
    val hifz: List<HifzPage> = emptyList(),
)

class QuranViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as ThabatApp).repository
    private val today = LocalDate.now()

    val state: StateFlow<QuranState> = combine(
        repo.dao.readingBetween(today.toString(), today.toString()),
        repo.settings,
        repo.dao.hifzPages(),
    ) { r, s, h -> QuranState(today, r.firstOrNull()?.pages ?: 0, s, h) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QuranState())

    fun addPages(delta: Int) = viewModelScope.launch { repo.addPages(today, delta) }
    fun markMemorized() = viewModelScope.launch { repo.markMemorized(today) }
    fun addRange(from: Int, to: Int) = viewModelScope.launch { repo.addMemorizedRange(from, to, today) }
    fun review(pages: List<HifzPage>) = viewModelScope.launch { repo.reviewPages(pages, today) }
    fun cycleMastery(page: HifzPage) = viewModelScope.launch {
        repo.dao.upsertHifz(listOf(page.copy(mastery = (page.mastery + 1) % Quran.masteryLabels.size)))
    }
    fun delete(page: HifzPage) = viewModelScope.launch { repo.dao.deleteHifz(page) }
}

private fun masteryColors(m: Int): Pair<Color, Color> = when (m) {
    0 -> Th.Tint to Th.Primary
    1 -> Th.LateBg to Th.LateFg
    else -> Th.MissBg to Th.MissFg
}

@Composable
fun QuranScreen(onOpenMushaf: (Int) -> Unit, onOpenAdhkar: (String) -> Unit, vm: QuranViewModel = viewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    var addingRange by remember { mutableStateOf(false) }
    var pageMenu by remember { mutableStateOf<HifzPage?>(null) }
    val todayIndex = Dates.dayIndex(st.date)
    val isReviewDay = todayIndex in st.settings.reviewDays
    val memorizedToday = st.hifz.any { it.memorizedOn == st.date.toString() && it.page == st.settings.hifzNext - 1 }

    LazyColumn(
        Modifier.fillMaxSize().background(Th.Ground),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            ScreenTitle(Dates.fullDate(st.date) + if (isReviewDay) " · يوم مراجعة" else " · يوم حفظ جديد", "القرآن")
        }

        item { Column {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton(
                    "افتح المصحف · صفحة ${st.settings.lastPage}",
                    { onOpenMushaf(st.settings.lastPage) },
                    Th.Primary, Color.White, Modifier.weight(1f),
                )
                BigButton("من الأول", { onOpenMushaf(1) }, Th.Tint, Th.Primary, Modifier.weight(0.5f))
            }
            Text(
                "الصفحة اللي تفضل عليها 20 ثانية بتتحسب في وردك تلقائي.",
                fontSize = 12.sp, color = Th.Muted, modifier = Modifier.padding(top = 6.dp),
            )
        } }

        item {
            WhiteCard(padding = 16.dp) {
                Text("الأذكار", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Th.Ink)
                Text("من حصن المسلم، مع عدّاد لكل ذكر", fontSize = 12.sp, color = Th.Muted, modifier = Modifier.padding(bottom = 10.dp))
                AdhkarCategories.core.chunked(3).forEach { row ->
                    Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (id, label) ->
                            BigButton(label, { onOpenAdhkar(id) }, Th.Tint, Th.Primary, Modifier.weight(1f))
                        }
                        repeat(3 - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
                BigButton("أذكار متنوعة (كل حصن المسلم)", { onOpenAdhkar(AdhkarCategories.MISC) }, Color.White, Th.Primary, Modifier.fillMaxWidth(), border = BorderStroke(1.dp, Th.Primary))
            }
        }

        item {
            val target = st.settings.wirdTarget
            WhiteCard(padding = 18.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("ورد التلاوة اليوم", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Th.Ink, modifier = Modifier.weight(1f))
                    Text("${st.pagesToday} من $target صفحات", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Th.Primary)
                }
                ProgressBar(if (target > 0) st.pagesToday / target.toFloat() else 0f, Modifier.padding(vertical = 12.dp), height = 10.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BigButton("+ صفحة", { vm.addPages(1) }, Th.Tint, Th.Primary, Modifier.weight(1f))
                    BigButton("+ 5 صفحات", { vm.addPages(5) }, Th.Primary, Color.White, Modifier.weight(1f))
                    BigButton("−", { vm.addPages(-1) }, Th.Tint, Th.Primary, Modifier.weight(0.5f))
                }
                RowDivider()
                Row(Modifier.padding(top = 12.dp)) {
                    Text("الختمة الحالية", fontSize = 13.sp, color = Th.Muted, modifier = Modifier.weight(1f))
                    Text("صفحة ${st.settings.khatmaPage} من ${Quran.PAGES}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Th.Ink)
                }
                ProgressBar(st.settings.khatmaPage / Quran.PAGES.toFloat(), Modifier.padding(top = 6.dp), color = Th.Amber, track = Th.LineSoft, height = 6.dp)
                if (st.settings.khatmaCount > 0) {
                    Text("ختمات مكتملة: ${st.settings.khatmaCount}", fontSize = 12.sp, color = Th.Muted, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }

        item {
            Column {
                Text("خطة الحفظ الأسبوعية", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Th.Ink)
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Dates.shortDays.forEachIndexed { i, name ->
                        val review = i in st.settings.reviewDays
                        val isToday = i == todayIndex
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (review) Th.LateBg else Color.White)
                                .border(2.dp, if (isToday) Th.Primary else if (review) Th.LateBg else Th.Line, RoundedCornerShape(12.dp))
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Th.Ink)
                            Text(if (review) "مراجعة" else "حفظ", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = if (review) Th.LateFg else Th.Primary)
                        }
                    }
                }
                Text(
                    "${7 - st.settings.reviewDays.size} أيام حفظ جديد و${st.settings.reviewDays.size} مراجعة. تقدر تغيّر الأيام من الإعدادات.",
                    fontSize = 12.sp, color = Th.Muted, modifier = Modifier.padding(top = 6.dp),
                )
            }
        }

        item {
            val weekStart = Dates.weekStart(st.date).toString()
            val weekPages = st.hifz.filter { it.memorizedOn >= weekStart }.sortedBy { it.page }
            HeroCard {
                if (isReviewDay) {
                    Text("مراجعة اليوم", color = Th.Pale, fontSize = 13.sp)
                    val toReview = weekPages.ifEmpty { st.hifz.sortedBy { it.lastReview ?: "" }.take(5).sortedBy { it.page } }
                    if (toReview.isEmpty()) {
                        Text("لسه مفيش صفحات محفوظة للمراجعة", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    } else {
                        val label = if (toReview.size == 1) "صفحة ${toReview[0].page}" else "صفحات ${toReview.first().page} إلى ${toReview.last().page}"
                        Text(label + " · " + Quran.surahOf(toReview.first().page), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        val reviewed = toReview.all { it.lastReview == st.date.toString() }
                        BigButton(
                            if (reviewed) "تمت المراجعة ✓" else "سجّل إنك راجعتها",
                            { vm.review(toReview) },
                            if (reviewed) Th.Amber else Color.White, if (reviewed) Th.Ink else Th.Primary,
                            Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    val page = st.settings.hifzNext
                    Text("حفظ اليوم", color = Th.Pale, fontSize = 13.sp)
                    if (memorizedToday) {
                        val done = page - 1
                        Text("صفحة $done · سورة ${Quran.surahOf(done)}", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        BigButton("تم الحفظ ✓", {}, Th.Amber, Th.Ink, Modifier.fillMaxWidth())
                    } else {
                        Text("صفحة $page · سورة ${Quran.surahOf(page)}", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BigButton("افتح الصفحة", { onOpenMushaf(page) }, Th.OnPrimarySoft, Color.White, Modifier.weight(1f))
                            BigButton("سجّل إنك حفظتها", { vm.markMemorized() }, Color.White, Th.Primary, Modifier.weight(1.4f))
                        }
                    }
                }
                Row {
                    Text("المحفوظ: ${st.hifz.size} صفحة", color = Th.Pale, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text("هذا الأسبوع: ${weekPages.size}", color = Th.Pale, fontSize = 13.sp)
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("درجة الإتقان", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Th.Ink, modifier = Modifier.weight(1f))
                PillButton("+ محفوظ سابق", onClick = { addingRange = true }, filled = false)
            }
        }

        item {
            WhiteCard {
                if (st.hifz.isEmpty()) {
                    Text(
                        "سجّل الصفحات اللي حافظها من قبل بزرار «محفوظ سابق»، وبعدها كل صفحة جديدة هتظهر هنا.",
                        color = Th.Muted, fontSize = 13.sp, modifier = Modifier.padding(16.dp),
                    )
                }
                st.hifz.take(60).forEachIndexed { i, p ->
                    if (i > 0) RowDivider()
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("صفحة ${p.page}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Th.Ink)
                            val last = p.lastReview?.let { "آخر مراجعة " + Dates.shortDate(LocalDate.parse(it)) } ?: "لسه متراجعتش"
                            Text(Quran.surahOf(p.page) + " · " + last, fontSize = 12.sp, color = Th.Muted)
                        }
                        val (bg, fg) = masteryColors(p.mastery)
                        StatusPill(Quran.masteryLabels[p.mastery.coerceIn(0, 2)], bg, fg, onClick = { vm.cycleMastery(p) })
                        PillButton("…", onClick = { pageMenu = p }, filled = false, modifier = Modifier.padding(start = 6.dp))
                    }
                }
                if (st.hifz.size > 60) {
                    Text("معروض آخر 60 صفحة من ${st.hifz.size}", color = Th.Muted, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
                }
            }
        }
    }

    if (addingRange) {
        var from by remember { mutableStateOf("") }
        var to by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addingRange = false },
            title = { Text("إضافة صفحات محفوظة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("الصفحات من 1 إلى 604 في مصحف المدينة.", fontSize = 13.sp, color = Th.Muted)
                    TextInput(from, { from = it.filter(Char::isDigit) }, "من صفحة", numeric = true)
                    TextInput(to, { to = it.filter(Char::isDigit) }, "إلى صفحة", numeric = true)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val a = from.toIntOrNull()
                        val b = to.toIntOrNull() ?: a
                        if (a != null && b != null) vm.addRange(a, b)
                        addingRange = false
                    },
                    enabled = from.toIntOrNull() != null,
                ) { Text("إضافة") }
            },
            dismissButton = { TextButton(onClick = { addingRange = false }) { Text("إلغاء") } },
        )
    }

    pageMenu?.let { page ->
        AlertDialog(
            onDismissRequest = { pageMenu = null },
            title = { Text("صفحة ${page.page}") },
            text = { Text("تشيل الصفحة دي من قائمة المحفوظ؟") },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(page)
                    pageMenu = null
                }) { Text("شيلها") }
            },
            dismissButton = { TextButton(onClick = { pageMenu = null }) { Text("إلغاء") } },
        )
    }
}
