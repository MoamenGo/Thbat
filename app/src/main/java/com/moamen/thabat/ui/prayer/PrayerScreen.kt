package com.moamen.thabat.ui.prayer

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.moamen.thabat.data.PrayerLog
import com.moamen.thabat.data.PrayerSlot
import com.moamen.thabat.data.SunnahLog
import com.moamen.thabat.domain.AppSettings
import com.moamen.thabat.domain.Dates
import com.moamen.thabat.domain.Prayers
import com.moamen.thabat.ui.components.Chip
import com.moamen.thabat.ui.components.HeroCard
import com.moamen.thabat.ui.components.PillButton
import com.moamen.thabat.ui.components.RowDivider
import com.moamen.thabat.ui.components.ScreenTitle
import com.moamen.thabat.ui.components.SectionHeader
import com.moamen.thabat.ui.components.StatBox
import com.moamen.thabat.ui.components.StatusPill
import com.moamen.thabat.ui.components.WhiteCard
import com.moamen.thabat.ui.theme.Th
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class PrayerState(
    val date: LocalDate = LocalDate.now(),
    val slots: List<PrayerSlot> = emptyList(),
    val tomorrowFajr: LocalTime? = null,
    val sunrise: LocalTime? = null,
    val sunnah: Set<Int> = emptySet(),
    val monthLogs: List<PrayerLog> = emptyList(),
    val monthDays: Int = 1,
    val settings: AppSettings = AppSettings(),
)

class PrayerViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as ThabatApp).repository
    private val today = LocalDate.now()
    private val key = today.toString()

    val state: StateFlow<PrayerState> = combine(
        repo.prayerSlots(today),
        repo.dao.sunnahBetween(key, key),
        repo.dao.prayersBetween(Dates.monthStart(today).toString(), key),
        repo.settings,
    ) { slots, sunnah, month, s ->
        PrayerState(
            date = today,
            slots = slots,
            tomorrowFajr = repo.prayerTimes(today.plusDays(1), s).prayers[0],
            sunrise = repo.prayerTimes(today, s).sunrise,
            sunnah = sunnah.filter { it.done }.map { it.sunnah }.toSet(),
            monthLogs = month,
            monthDays = today.dayOfMonth,
            settings = s,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PrayerState())

    fun cycleStatus(slot: PrayerSlot) = viewModelScope.launch {
        repo.setPrayer(today, slot.index, (slot.status + 1) % Prayers.statuses.size, slot.jamaa)
    }

    fun toggleJamaa(slot: PrayerSlot) = viewModelScope.launch {
        // Praying in congregation implies the prayer was prayed on time.
        val status = if (!slot.jamaa && slot.status == 0) 1 else slot.status
        repo.setPrayer(today, slot.index, status, !slot.jamaa)
    }

    fun toggleSunnah(index: Int, done: Boolean) = viewModelScope.launch {
        repo.dao.upsertSunnah(SunnahLog(key, index, !done))
    }
}

private fun statusColors(status: Int): Pair<Color, Color> = when (status) {
    1 -> Th.Primary to Color.White
    2 -> Th.LateBg to Th.LateFg
    3 -> Th.QadaBg to Th.QadaFg
    4 -> Th.MissBg to Th.MissFg
    else -> Th.Ground to Th.Muted
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrayerScreen(onOpenAdhkar: (String) -> Unit, vm: PrayerViewModel = viewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = LocalDateTime.now()
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().background(Th.Ground),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item { ScreenTitle(st.settings.city.name + " · الهيئة المصرية العامة للمساحة", "الصلاة") }

        item {
            val upcoming = st.slots.firstOrNull { st.date.atTime(it.time).isAfter(now) }
            val name = upcoming?.name ?: Prayers.names[0]
            val tomorrowFajr = st.tomorrowFajr
            val at: LocalDateTime? = when {
                upcoming != null -> st.date.atTime(upcoming.time)
                tomorrowFajr != null -> st.date.plusDays(1).atTime(tomorrowFajr)
                else -> null
            }
            HeroCard {
                Text("الصلاة الجاية", color = Th.Pale, fontSize = 13.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (at != null) Text(Dates.time12(at.toLocalTime()), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                }
                if (at != null) {
                    val mins = Duration.between(now, at).toMinutes().coerceAtLeast(0)
                    Text("بعد " + Dates.durationText(mins), color = Th.Pale, fontSize = 14.sp)
                }
                val reminder = if (!st.settings.notifications) "التنبيهات مقفولة من الإعدادات"
                else if (st.settings.remindBefore > 0) "تنبيه قبلها بـ ${st.settings.remindBefore} دقائق وعند الأذان"
                else "تنبيه عند الأذان"
                Box(Modifier.clip(RoundedCornerShape(999.dp)).background(Th.OnPrimarySoft).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Text(reminder, color = Color.White, fontSize = 12.sp)
                }
            }
        }

        item {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("فروض اليوم", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Th.Ink, modifier = Modifier.weight(1f))
                    Text("اضغط الحالة لتغييرها", fontSize = 12.sp, color = Th.Muted)
                }
                WhiteCard(Modifier.padding(top = 10.dp)) {
                    st.slots.forEachIndexed { i, slot ->
                        if (i > 0) RowDivider()
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(slot.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Th.Ink)
                                Text(Dates.time12(slot.time), fontSize = 12.sp, color = Th.Muted)
                            }
                            val (bg, fg) = statusColors(slot.status)
                            StatusPill(Prayers.statuses[slot.status], bg, fg, onClick = { vm.cycleStatus(slot) }, modifier = Modifier.widthIn(min = 84.dp))
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (slot.jamaa) Th.Tint else Color.White)
                                    .border(1.dp, if (slot.jamaa) Th.Primary else Th.Border, RoundedCornerShape(999.dp))
                                    .clickable { vm.toggleJamaa(slot) }
                                    .heightIn(min = 36.dp)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("جماعة", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (slot.jamaa) Th.Primary else Th.Muted)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(st.sunrise?.let { "الشروق " + Dates.time12(it) } ?: "", fontSize = 12.sp, color = Th.Muted, modifier = Modifier.weight(1f))
                    PillButton("أذكار بعد الصلاة", onClick = { onOpenAdhkar("after_prayer") }, filled = false)
                }
            }
        }

        item {
            Column {
                SectionHeader("السنن الرواتب والنوافل")
                FlowRow(
                    Modifier.padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Prayers.sunan.forEachIndexed { i, name ->
                        val done = i in st.sunnah
                        Chip(name, done, { vm.toggleSunnah(i, done) })
                    }
                }
            }
        }

        item {
            val onTime = st.monthLogs.count { it.status == 1 }
            val jamaa = st.monthLogs.count { it.jamaa }
            WhiteCard(padding = 16.dp) {
                Text(Dates.months[st.date.monthValue - 1] + " حتى الآن", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Th.Ink)
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox("$onTime من ${st.monthDays * 5}", "في وقتها", Modifier.weight(1f))
                    StatBox("$jamaa", "جماعة", Modifier.weight(1f))
                    StatBox("${st.sunnah.size} من ${Prayers.sunan.size}", "سنن اليوم", Modifier.weight(1f))
                }
            }
        }
    }
}
