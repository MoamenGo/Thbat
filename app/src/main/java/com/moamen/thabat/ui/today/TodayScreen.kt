package com.moamen.thabat.ui.today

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moamen.thabat.data.Book
import com.moamen.thabat.data.Goal
import com.moamen.thabat.data.TaskItem
import com.moamen.thabat.domain.Dates
import com.moamen.thabat.domain.Domain
import com.moamen.thabat.ui.components.Chip
import com.moamen.thabat.ui.components.CheckRow
import com.moamen.thabat.ui.components.EmptyNote
import com.moamen.thabat.ui.components.HeroCard
import com.moamen.thabat.ui.components.PillButton
import com.moamen.thabat.ui.components.ProgressBar
import com.moamen.thabat.ui.components.RowDivider
import com.moamen.thabat.ui.components.ScoreRing
import com.moamen.thabat.ui.components.SectionHeader
import com.moamen.thabat.ui.components.TextInput
import com.moamen.thabat.ui.components.WhiteCard
import com.moamen.thabat.ui.reading.PagesDialog
import com.moamen.thabat.ui.reading.openBook
import com.moamen.thabat.ui.theme.Th
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun TodayScreen(onOpenSettings: () -> Unit, onOpenAdhkar: (String) -> Unit, onOpenReading: () -> Unit, onOpenPdf: (Long) -> Unit, vm: TodayViewModel = viewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    var addingTask by remember { mutableStateOf(false) }
    var taskMenu by remember { mutableStateOf<TaskItem?>(null) }
    var bookPages by remember { mutableStateOf<Book?>(null) }
    val context = LocalContext.current
    val isToday = st.date == LocalDate.now()

    LazyColumn(
        Modifier.fillMaxSize().background(Th.Ground),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item { Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val week = Dates.weekNumber(st.date)
                    val sub = Dates.fullDate(st.date) + if (Dates.isTrial(st.date)) " · فترة تجربة" else " · الأسبوع $week"
                    Text(sub, color = Th.Muted, fontSize = 13.sp)
                    Text(if (isToday) "يومك" else "يوم " + Dates.shortDate(st.date), color = Th.Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = { vm.shiftDay(-1) }) { Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "اليوم السابق", tint = Th.Ink) }
                IconButton(onClick = { vm.shiftDay(1) }) { Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = "اليوم التالي", tint = Th.Ink) }
                IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, contentDescription = "الإعدادات", tint = Th.Muted) }
            }
            if (!isToday) {
                PillButton("رجوع للنهارده", onClick = { vm.goToday() }, filled = false, modifier = Modifier.padding(top = 8.dp))
            }
        } }

        if (Dates.isTrial(st.date)) {
            item {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Th.LateBg).padding(14.dp),
                ) {
                    Text(
                        "التتبع الفعلي بيبدأ الجمعة 1 يناير 2027. جرّب براحتك، وقبل البداية تقدر تمسح بيانات التجربة من الإعدادات.",
                        color = Th.LateFg, fontSize = 13.sp,
                    )
                }
            }
        }

        item {
            val stats = st.stats
            HeroCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    ScoreRing(stats?.score ?: 0)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("درجة الالتزام", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text("أنجزت ${stats?.done ?: 0} من ${stats?.planned ?: 0} بند", color = Th.Pale, fontSize = 13.sp)
                        nextPrayerLabel(st)?.let {
                            Box(
                                Modifier.clip(RoundedCornerShape(999.dp)).background(Th.OnPrimarySoft)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) { Text(it, color = Color.White, fontSize = 13.sp) }
                        }
                    }
                }
            }
        }

        item { Column {
            SectionHeader("الصلوات")
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                st.prayers.forEach { p ->
                    val on = p.status == 1
                    val logged = p.status in 1..3
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (on) Th.Primary else if (logged) Th.Tint else Color.White)
                            .border(1.dp, if (on) Th.Primary else Th.Border, RoundedCornerShape(14.dp))
                            .clickable { vm.togglePrayer(p) }
                            .heightIn(min = 64.dp)
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(p.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else Th.Ink)
                        Text(Dates.time12(p.time), fontSize = 11.sp, color = if (on) Th.Pale else Th.Muted)
                    }
                }
            }
        } }

        item {
            val target = st.settings.wirdTarget
            WhiteCard(padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("ورد القرآن", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Th.Ink, modifier = Modifier.weight(1f))
                    Text("${st.pages} من $target صفحات", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Th.Primary)
                }
                ProgressBar(if (target > 0) st.pages / target.toFloat() else 0f, Modifier.padding(vertical = 10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("+ صفحة", onClick = { vm.addPages(1) }, filled = false)
                    PillButton("+ 5 صفحات", onClick = { vm.addPages(5) })
                    PillButton("− صفحة", onClick = { vm.addPages(-1) }, filled = false)
                }
            }
        }

        item { Column {
            SectionHeader("القراءة", "المكتبة", onOpenReading)
            WhiteCard(Modifier.padding(top = 10.dp)) {
                if (st.reading.isEmpty()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("مفيش كتاب بتقرأه دلوقتي", fontSize = 13.sp, color = Th.Muted, modifier = Modifier.weight(1f))
                        PillButton("اختار كتاب", onClick = onOpenReading)
                    }
                }
                st.reading.forEachIndexed { i, b ->
                    if (i > 0) RowDivider()
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(b.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Th.Ink)
                        if (b.totalPages > 0) {
                            ProgressBar(b.pagesRead / b.totalPages.toFloat(), height = 6.dp)
                            Text("${b.pagesRead} من ${b.totalPages} صفحة", fontSize = 12.sp, color = Th.Muted)
                        } else {
                            Text("قريت ${b.pagesRead} صفحة", fontSize = 12.sp, color = Th.Muted)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PillButton("+ صفحات", onClick = { bookPages = b })
                            if (b.localPath != null) {
                                PillButton("اقرأ" + (b.lastPage?.let { " · ص $it" } ?: ""), onClick = { onOpenPdf(b.id) }, filled = false)
                            } else if (b.url.isNotBlank()) {
                                PillButton("افتح", onClick = { openBook(context, b.url) }, filled = false)
                            }
                        }
                    }
                }
            }
        } }

        item { Column {
            SectionHeader("العادات", "إدارة العادات", onOpenSettings)
            WhiteCard(Modifier.padding(top = 10.dp)) {
                if (st.habits.isEmpty()) EmptyNote("مفيش عادات النهارده. ضيف عاداتك من الإعدادات.")
                st.habits.forEachIndexed { i, h ->
                    if (i > 0) RowDivider()
                    val counted = h.habit.target > 1
                    val sub = buildString {
                        if (counted) append("${h.value} من ${h.habit.target} ${h.habit.unit}".trim())
                        if (h.streak > 0) {
                            if (isNotEmpty()) append(" · ")
                            append("سلسلة ${h.streak} يوم")
                        }
                    }
                    CheckRow(
                        title = h.habit.name,
                        subtitle = sub,
                        checked = h.done,
                        onToggle = { vm.toggleHabit(h) },
                        trailing = when {
                            h.habit.id == st.settings.adhkarMorningHabit -> {
                                { PillButton("اقرأ", onClick = { onOpenAdhkar("morning") }, filled = false) }
                            }
                            h.habit.id == st.settings.adhkarEveningHabit -> {
                                { PillButton("اقرأ", onClick = { onOpenAdhkar("evening") }, filled = false) }
                            }
                            counted -> {
                                { PillButton("+1", onClick = { vm.stepHabit(h, 1) }, filled = false) }
                            }
                            else -> null
                        },
                    )
                }
            }
        } }

        item { Column {
            SectionHeader("المهام", "+ مهمة جديدة") { addingTask = true }
            WhiteCard(Modifier.padding(top = 10.dp)) {
                if (st.tasks.isEmpty()) EmptyNote("مفيش مهام لليوم ده.")
                st.tasks.forEachIndexed { i, t ->
                    if (i > 0) RowDivider()
                    val goal = st.goals.firstOrNull { it.id == t.goalId }
                    CheckRow(
                        title = t.title,
                        subtitle = if (goal != null) "هدف: ${goal.title}" else Domain.of(t.domain).label,
                        checked = t.done,
                        round = true,
                        onToggle = { vm.toggleTask(t) },
                        onLongClick = { taskMenu = t },
                    )
                }
            }
            Text("اضغط مطولًا على مهمة لتعديلها أو تأجيلها أو حذفها.", color = Th.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        } }
    }

    bookPages?.let { b ->
        PagesDialog(b, onDismiss = { bookPages = null }) { n ->
            vm.addBookPages(b, n)
            bookPages = null
        }
    }

    if (addingTask) {
        TaskDialog(
            goals = st.goals,
            initial = null,
            onDismiss = { addingTask = false },
            onSave = { title, goal ->
                vm.addTask(title, goal)
                addingTask = false
            },
        )
    }

    taskMenu?.let { task ->
        TaskDialog(
            goals = st.goals,
            initial = task,
            onDismiss = { taskMenu = null },
            onSave = { title, goal ->
                vm.updateTask(task.copy(title = title.trim(), goalId = goal?.id, domain = goal?.domain ?: task.domain))
                taskMenu = null
            },
            onDelete = {
                vm.deleteTask(task)
                taskMenu = null
            },
            onTomorrow = {
                vm.moveTaskToTomorrow(task)
                taskMenu = null
            },
        )
    }
}

private fun nextPrayerLabel(st: TodayState): String? {
    if (st.date != LocalDate.now()) return null
    val now = LocalTime.now()
    val next = st.prayers.firstOrNull { it.time.isAfter(now) } ?: return null
    return "الصلاة الجاية: ${next.name} ${Dates.time12(next.time)}"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskDialog(
    goals: List<Goal>,
    initial: TaskItem?,
    onDismiss: () -> Unit,
    onSave: (String, Goal?) -> Unit,
    onDelete: (() -> Unit)? = null,
    onTomorrow: (() -> Unit)? = null,
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var goalId by remember { mutableStateOf(initial?.goalId) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "مهمة جديدة" else "تعديل المهمة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TextInput(title, { title = it }, "المهمة")
                if (goals.isNotEmpty()) {
                    Text("مرتبطة بهدف؟", fontSize = 13.sp, color = Th.Muted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("بدون", goalId == null, { goalId = null })
                        goals.forEach { g -> Chip(g.title, goalId == g.id, { goalId = g.id }) }
                    }
                }
                if (onTomorrow != null || onDelete != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (onTomorrow != null) PillButton("أجّلها لبكرة", onClick = onTomorrow, filled = false)
                        if (onDelete != null) PillButton("احذفها", onClick = onDelete, filled = false)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(title, goals.firstOrNull { it.id == goalId }) }, enabled = title.isNotBlank()) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}
