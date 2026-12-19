package com.moamen.thabat.ui.goals

import android.app.Application
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import com.moamen.thabat.data.Goal
import com.moamen.thabat.data.GoalTaskCount
import com.moamen.thabat.data.PeriodItem
import com.moamen.thabat.data.PeriodReview
import com.moamen.thabat.domain.Dates
import com.moamen.thabat.domain.Domain
import com.moamen.thabat.ui.components.BigButton
import com.moamen.thabat.ui.components.CheckRow
import com.moamen.thabat.ui.components.Chip
import com.moamen.thabat.ui.components.EmptyNote
import com.moamen.thabat.ui.components.HeroCard
import com.moamen.thabat.ui.components.PillButton
import com.moamen.thabat.ui.components.ProgressBar
import com.moamen.thabat.ui.components.RowDivider
import com.moamen.thabat.ui.components.ScreenTitle
import com.moamen.thabat.ui.components.SectionHeader
import com.moamen.thabat.ui.components.TextInput
import com.moamen.thabat.ui.components.WhiteCard
import com.moamen.thabat.ui.theme.Th
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class GoalsState(
    val weekly: Boolean = true,
    val periodKey: String = "",
    val periodTitle: String = "",
    val periodSub: String = "",
    val dayOfPeriod: Int = 1,
    val periodLength: Int = 7,
    val score: Int = 0,
    val items: List<PeriodItem> = emptyList(),
    val review: PeriodReview? = null,
    val goals: List<Goal> = emptyList(),
    val taskCounts: List<GoalTaskCount> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class GoalsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as ThabatApp).repository
    private val today = LocalDate.now()
    private val weekly = MutableStateFlow(true)

    val state: StateFlow<GoalsState> = weekly.flatMapLatest { w ->
        val start = if (w) Dates.weekStart(today) else Dates.monthStart(today)
        val end = if (w) Dates.weekEnd(today) else Dates.monthEnd(today)
        val type = if (w) "W" else "M"
        val key = if (w) start.toString() else Dates.monthKey(today)
        val header = combine(
            repo.dao.periodItems(type, key),
            repo.dao.periodReview(type, key),
            repo.dayStatsBetween(start, today),
        ) { items, review, stats -> Triple(items, review, stats) }
        combine(header, repo.dao.goals(), repo.dao.goalTaskCounts()) { h, goals, counts ->
            val stats = h.third
            val score = if (stats.isEmpty()) 0 else stats.sumOf { it.score } / stats.size
            val title = if (w) {
                if (Dates.isTrial(today)) "أسبوع تجريبي" else "الأسبوع " + Dates.weekNumber(today)
            } else Dates.monthName(today)
            val sub = if (w) "من " + Dates.dayNames[0] + " " + Dates.shortDate(start) + " إلى " + Dates.dayNames[6] + " " + Dates.shortDate(end)
            else "من 1 إلى " + end.dayOfMonth + " " + Dates.months[today.monthValue - 1]
            GoalsState(
                weekly = w,
                periodKey = key,
                periodTitle = title,
                periodSub = sub,
                dayOfPeriod = ChronoUnit.DAYS.between(start, today).toInt() + 1,
                periodLength = ChronoUnit.DAYS.between(start, end).toInt() + 1,
                score = score,
                items = h.first,
                review = h.second,
                goals = goals,
                taskCounts = counts,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GoalsState())

    fun setWeekly(value: Boolean) {
        weekly.value = value
    }

    private fun type() = if (weekly.value) "W" else "M"

    fun addItem(text: String) = viewModelScope.launch {
        if (text.isBlank()) return@launch
        repo.dao.upsertPeriodItem(PeriodItem(periodType = type(), periodKey = state.value.periodKey, text = text.trim()))
    }

    fun toggleItem(item: PeriodItem) = viewModelScope.launch { repo.dao.upsertPeriodItem(item.copy(done = !item.done)) }
    fun deleteItem(item: PeriodItem) = viewModelScope.launch { repo.dao.deletePeriodItem(item) }

    fun saveReview(wentWell: String, postponed: String, rating: Int) = viewModelScope.launch {
        repo.dao.upsertReview(PeriodReview(type(), state.value.periodKey, wentWell, postponed, rating))
    }

    fun saveGoal(goal: Goal) = viewModelScope.launch { repo.dao.upsertGoal(goal) }
    fun deleteGoal(goal: Goal) = viewModelScope.launch { repo.dao.deleteGoal(goal) }
}

@Composable
fun GoalsScreen(vm: GoalsViewModel = viewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    var addingItem by remember { mutableStateOf(false) }
    var reviewing by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<Goal?>(null) }
    var newGoal by remember { mutableStateOf(false) }
    var itemMenu by remember { mutableStateOf<PeriodItem?>(null) }

    LazyColumn(
        Modifier.fillMaxSize().background(Th.Ground),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            ScreenTitle("المتابعة من 1 يناير 2027", "الأهداف") {
                PillButton("+ هدف جديد", onClick = { newGoal = true })
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Th.Tint).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(true to "الأسبوع", false to "الشهر").forEach { (w, label) ->
                    val on = st.weekly == w
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (on) Color.White else Color.Transparent)
                            .clickable { vm.setWeekly(w) }
                            .heightIn(min = 40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (on) Th.Primary else Th.Muted)
                    }
                }
            }
        }

        item {
            HeroCard {
                Text(st.periodTitle + " · " + st.periodSub, color = Th.Pale, fontSize = 13.sp)
                Text((if (st.weekly) "درجة الأسبوع" else "درجة الشهر") + " حتى الآن ${st.score}%", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                ProgressBar(st.score / 100f, color = Th.Amber, track = Th.OnPrimarySoft)
                Text("اليوم ${st.dayOfPeriod} من ${st.periodLength}", color = Th.Pale, fontSize = 13.sp)
            }
        }

        item {
            Column {
                SectionHeader(if (st.weekly) "أولويات الأسبوع" else "أولويات الشهر", "+ أولوية") { addingItem = true }
                WhiteCard(Modifier.padding(top = 10.dp)) {
                    if (st.items.isEmpty()) EmptyNote("حدد 3 أولويات بالكتير للفترة دي.")
                    st.items.forEachIndexed { i, item ->
                        if (i > 0) RowDivider()
                        CheckRow(item.text, null, item.done, onToggle = { vm.toggleItem(item) }, onLongClick = { itemMenu = item })
                    }
                }
                val reviewLabel = when {
                    st.review != null -> "عدّل المراجعة (تقييمك ${st.review?.rating ?: 0} من 5)"
                    st.weekly -> "مراجعة نهاية الأسبوع"
                    else -> "مراجعة نهاية الشهر"
                }
                BigButton(
                    reviewLabel, { reviewing = true }, Color.White, Th.Primary,
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    border = BorderStroke(1.dp, Th.Primary),
                )
            }
        }

        item { SectionHeader("الأهداف الكبيرة") }

        if (st.goals.isEmpty()) {
            item { WhiteCard { EmptyNote("ضيف أهدافك الكبيرة، واربط بيها المهام من شاشة اليوم.") } }
        }

        st.goals.forEach { g ->
            item(key = "goal-${g.id}") {
                val counts = st.taskCounts.firstOrNull { it.goalId == g.id }
                WhiteCard(Modifier.clickable { editingGoal = g }, padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(g.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Th.Ink, modifier = Modifier.weight(1f))
                        Text("${g.progress}%", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Th.Primary)
                    }
                    ProgressBar(g.progress / 100f, Modifier.padding(vertical = 8.dp), color = Domain.of(g.domain).color, track = Th.LineSoft, height = 6.dp)
                    val taskText = if (counts != null) " · ${counts.done} من ${counts.total} مهمة" else ""
                    Text(Domain.of(g.domain).label + taskText + if (g.note.isNotBlank()) " · " + g.note else "", fontSize = 12.sp, color = Th.Muted)
                }
            }
        }
    }

    if (addingItem) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addingItem = false },
            title = { Text(if (st.weekly) "أولوية للأسبوع" else "أولوية للشهر") },
            text = { TextInput(text, { text = it }, "الأولوية") },
            confirmButton = {
                TextButton(onClick = {
                    vm.addItem(text)
                    addingItem = false
                }, enabled = text.isNotBlank()) { Text("إضافة") }
            },
            dismissButton = { TextButton(onClick = { addingItem = false }) { Text("إلغاء") } },
        )
    }

    itemMenu?.let { item ->
        AlertDialog(
            onDismissRequest = { itemMenu = null },
            title = { Text(item.text) },
            text = { Text("تحذف الأولوية دي؟") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteItem(item)
                    itemMenu = null
                }) { Text("احذفها") }
            },
            dismissButton = { TextButton(onClick = { itemMenu = null }) { Text("إلغاء") } },
        )
    }

    if (reviewing) {
        ReviewDialog(
            weekly = st.weekly,
            initial = st.review,
            onDismiss = { reviewing = false },
            onSave = { a, b, r ->
                vm.saveReview(a, b, r)
                reviewing = false
            },
        )
    }

    if (newGoal || editingGoal != null) {
        GoalDialog(
            initial = editingGoal,
            onDismiss = {
                newGoal = false
                editingGoal = null
            },
            onSave = {
                vm.saveGoal(it)
                newGoal = false
                editingGoal = null
            },
            onDelete = editingGoal?.let { g ->
                {
                    vm.deleteGoal(g)
                    editingGoal = null
                }
            },
        )
    }
}

@Composable
private fun ReviewDialog(weekly: Boolean, initial: PeriodReview?, onDismiss: () -> Unit, onSave: (String, String, Int) -> Unit) {
    var wentWell by remember { mutableStateOf(initial?.wentWell ?: "") }
    var postponed by remember { mutableStateOf(initial?.postponed ?: "") }
    var rating by remember { mutableIntStateOf(initial?.rating ?: 3) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (weekly) "مراجعة الأسبوع" else "مراجعة الشهر") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TextInput(wentWell, { wentWell = it }, "إيه اللي اتعمل كويس؟", singleLine = false)
                TextInput(postponed, { postponed = it }, "إيه اللي اتأجل وليه؟", singleLine = false)
                Text("تقييمك للفترة", fontSize = 13.sp, color = Th.Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..5).forEach { n -> Chip("$n", rating == n, { rating = n }) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(wentWell, postponed, rating) }) { Text("حفظ") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalDialog(initial: Goal?, onDismiss: () -> Unit, onSave: (Goal) -> Unit, onDelete: (() -> Unit)?) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var domain by remember { mutableStateOf(initial?.domain ?: Domain.LEARN.key) }
    var progress by remember { mutableFloatStateOf((initial?.progress ?: 0).toFloat()) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "هدف جديد" else "تعديل الهدف") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TextInput(title, { title = it }, "الهدف")
                Text("المجال", fontSize = 13.sp, color = Th.Muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Domain.entries.forEach { d -> Chip(d.label, domain == d.key, { domain = d.key }) }
                }
                Text("نسبة التقدم: ${progress.toInt()}%", fontSize = 13.sp, color = Th.Muted)
                Slider(
                    value = progress,
                    onValueChange = { progress = it },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = Th.Primary, activeTrackColor = Th.Primary, inactiveTrackColor = Th.Tint),
                )
                TextInput(note, { note = it }, "ملاحظة (اختياري)")
                if (onDelete != null) PillButton("احذف الهدف", onClick = onDelete, filled = false)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val base = initial ?: Goal(title = "", domain = domain, createdAt = LocalDate.now().toString())
                    onSave(base.copy(title = title.trim(), domain = domain, progress = progress.toInt(), note = note.trim()))
                },
                enabled = title.isNotBlank(),
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}
