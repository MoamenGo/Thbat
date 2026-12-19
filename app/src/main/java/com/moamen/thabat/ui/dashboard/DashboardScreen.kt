package com.moamen.thabat.ui.dashboard

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moamen.thabat.ThabatApp
import com.moamen.thabat.domain.DayStats
import com.moamen.thabat.domain.Dates
import com.moamen.thabat.domain.Domain
import com.moamen.thabat.ui.components.Chip
import com.moamen.thabat.ui.components.ProgressBar
import com.moamen.thabat.ui.components.ScreenTitle
import com.moamen.thabat.ui.components.WhiteCard
import com.moamen.thabat.ui.theme.Th
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

class DashboardViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as ThabatApp).repository
    val today: LocalDate = LocalDate.now()
    private val from: LocalDate = minOf(Dates.monthStart(today), today.minusDays(6))

    /** Every day from the earlier of (month start, 6 days ago) up to today. */
    val stats: StateFlow<List<DayStats>> = repo.dayStatsBetween(from, today)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

private data class Kpi(val label: String, val value: String, val sub: String)

private fun streak(days: List<DayStats>, threshold: Int = 60): Int {
    var count = 0
    var list = days.sortedByDescending { it.date }
    if (list.isNotEmpty() && list[0].score < threshold) list = list.drop(1)
    for (d in list) if (d.score >= threshold) count++ else break
    return count
}

private fun heatColor(score: Int): Pair<Color, Color> = when {
    score >= 90 -> Th.Primary to Color.White
    score >= 75 -> Th.Purple to Color.White
    score >= 50 -> Th.LightPurple to Th.Ink
    else -> Th.Pale to Th.Ink
}

@Composable
fun DashboardScreen(vm: DashboardViewModel = viewModel()) {
    val all by vm.stats.collectAsStateWithLifecycle()
    var period by remember { mutableIntStateOf(2) } // 0 day, 1 last 7 days, 2 month
    val today = vm.today
    val monthStart = Dates.monthStart(today)
    val selected = when (period) {
        0 -> all.filter { it.date == today }
        1 -> all.filter { !it.date.isBefore(today.minusDays(6)) }
        else -> all.filter { !it.date.isBefore(monthStart) }
    }
    val periodLabel = listOf("النهارده", "آخر 7 أيام", Dates.monthName(today))[period]

    val avg = if (selected.isEmpty()) 0 else selected.sumOf { it.score } / selected.size
    val onTime = selected.sumOf { it.prayersOnTime }
    val jamaa = selected.sumOf { it.jamaa }
    val pages = selected.sumOf { it.pages }
    val kpis = listOf(
        Kpi("درجة الالتزام", "$avg%", periodLabel),
        Kpi("الصلوات في وقتها", "$onTime من ${selected.size * 5}", "$jamaa جماعة"),
        Kpi("صفحات القرآن", "$pages", "ورد التلاوة"),
        Kpi("سلسلة الالتزام", "${streak(all)} يوم", "أيام فوق 60%"),
    )

    LazyColumn(
        Modifier.fillMaxSize().background(Th.Ground),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            ScreenTitle(if (Dates.isTrial(today)) "فترة تجربة قبل يناير 2027" else "نظرة على التزامك", "الداشبورد")
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("اليوم", "آخر 7 أيام", "الشهر").forEachIndexed { i, label ->
                    Chip(label, period == i, { period = i })
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                kpis.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { k ->
                            WhiteCard(Modifier.weight(1f), padding = 14.dp) {
                                Text(k.label, fontSize = 12.5.sp, color = Th.Muted)
                                Text(k.value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Th.Primary)
                                Text(k.sub, fontSize = 11.5.sp, color = Th.Muted)
                            }
                        }
                    }
                }
            }
        }

        item {
            val week = all.filter { !it.date.isBefore(today.minusDays(6)) }.sortedBy { it.date }
            val maxValue = (week.maxOfOrNull { it.planned } ?: 1).coerceAtLeast(1)
            WhiteCard(padding = 16.dp) {
                Row {
                    Text("المخطط مقابل المنجز", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Th.Ink, modifier = Modifier.weight(1f))
                    Text("آخر 7 أيام", fontSize = 12.sp, color = Th.Muted)
                }
                Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Legend(Th.Border, "المخطط")
                    Legend(Th.Primary, "المنجز")
                }
                Row(
                    Modifier.fillMaxWidth().height(120.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    week.forEach { d ->
                        Row(Modifier.fillMaxHeight(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Bar(d.planned / maxValue.toFloat(), Th.Border)
                            Bar(d.done / maxValue.toFloat(), Th.Primary)
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Th.Line))
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    week.forEach { d ->
                        Text(Dates.shortDays[Dates.dayIndex(d.date)], fontSize = 11.sp, color = Th.Muted, textAlign = TextAlign.Center, modifier = Modifier.width(30.dp))
                    }
                }
            }
        }

        item {
            val totals = HashMap<String, Int>()
            selected.forEach { d -> d.byDomain.forEach { (k, v) -> totals[k] = (totals[k] ?: 0) + v } }
            val sum = totals.values.sum().coerceAtLeast(1)
            WhiteCard(padding = 16.dp) {
                Text("الإنجاز حسب المجال", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Th.Ink)
                if (totals.isEmpty()) {
                    Text("لسه مفيش إنجازات مسجّلة في الفترة دي.", fontSize = 13.sp, color = Th.Muted, modifier = Modifier.padding(top = 10.dp))
                }
                totals.entries.sortedByDescending { it.value }.forEach { (k, v) ->
                    val d = Domain.of(k)
                    val pct = v * 100 / sum
                    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(d.label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Th.Ink, modifier = Modifier.width(48.dp))
                        ProgressBar(pct / 100f, Modifier.weight(1f), color = d.color, track = Th.LineSoft, height = 10.dp)
                        Text("$pct%", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Th.Ink, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
                    }
                }
            }
        }

        item {
            val byDate = all.associateBy { it.date }
            val lead = Dates.dayIndex(monthStart)
            val cells = List(lead) { null as LocalDate? } + Dates.daysBetween(monthStart, Dates.monthEnd(today))
            WhiteCard(padding = 16.dp) {
                Row {
                    Text("الالتزام يوم بيوم", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Th.Ink, modifier = Modifier.weight(1f))
                    Text(Dates.monthName(today), fontSize = 12.sp, color = Th.Muted)
                }
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Dates.shortDays.forEach {
                        Text(it, fontSize = 10.5.sp, color = Th.Muted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    }
                }
                cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (0 until 7).forEach { i ->
                            val d = week.getOrNull(i)
                            val s = d?.let { byDate[it] }
                            val future = d != null && d.isAfter(today)
                            val (bg, fg) = if (s != null && !future) heatColor(s.score) else Color.White to Th.Muted
                            Box(
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (d == null) Color.Transparent else bg)
                                    .border(1.dp, if (d == null) Color.Transparent else if (s != null && !future) bg else Th.LineSoft, RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (d != null) Text("${d.dayOfMonth}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = fg)
                            }
                        }
                    }
                }
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("أقل", fontSize = 11.5.sp, color = Th.Muted)
                    listOf(Th.Pale, Th.LightPurple, Th.Purple, Th.Primary).forEach {
                        Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(it))
                    }
                    Text("أكثر", fontSize = 11.5.sp, color = Th.Muted)
                }
            }
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(label, fontSize = 12.sp, color = Th.Muted)
    }
}

@Composable
private fun Bar(fraction: Float, color: Color) {
    Box(
        Modifier
            .width(12.dp)
            .fillMaxHeight(fraction.coerceIn(0.02f, 1f))
            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
            .background(color),
    )
}
