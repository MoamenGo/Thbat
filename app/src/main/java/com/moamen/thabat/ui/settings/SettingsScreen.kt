package com.moamen.thabat.ui.settings

import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.moamen.thabat.data.Backup
import com.moamen.thabat.data.Habit
import com.moamen.thabat.domain.AppSettings
import com.moamen.thabat.domain.Cities
import com.moamen.thabat.domain.Dates
import com.moamen.thabat.domain.Domain
import com.moamen.thabat.domain.Prayers
import com.moamen.thabat.domain.Quran
import com.moamen.thabat.notify.PrayerScheduler
import com.moamen.thabat.ui.components.Chip
import com.moamen.thabat.ui.components.EmptyNote
import com.moamen.thabat.ui.components.PillButton
import com.moamen.thabat.ui.components.RowDivider
import com.moamen.thabat.ui.components.TextInput
import com.moamen.thabat.ui.components.WhiteCard
import com.moamen.thabat.ui.theme.Th
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as ThabatApp).repository

    val settings: StateFlow<AppSettings> = repo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())
    val habits: StateFlow<List<Habit>> = repo.dao.habits()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun set(key: String, value: String, reschedule: Boolean = false) = viewModelScope.launch {
        repo.setSetting(key, value)
        if (reschedule) PrayerScheduler.scheduleNext(getApplication<Application>())
    }

    fun setCity(i: Int) = set(AppSettings.CITY, i.toString(), reschedule = true)
    fun setOffset(prayer: Int, delta: Int) {
        val list = settings.value.offsets.toMutableList()
        list[prayer] = (list[prayer] + delta).coerceIn(-30, 30)
        set(AppSettings.OFFSETS, list.joinToString(","), reschedule = true)
    }
    fun setRemind(minutes: Int) = set(AppSettings.REMIND, minutes.toString(), reschedule = true)
    fun setNotifications(on: Boolean) = set(AppSettings.NOTIFY, on.toString(), reschedule = true)
    fun setWird(target: Int) = set(AppSettings.WIRD, target.coerceIn(0, 60).toString())
    fun toggleReviewDay(i: Int) {
        val days = settings.value.reviewDays.toMutableSet()
        if (!days.add(i)) days.remove(i)
        set(AppSettings.REVIEW_DAYS, days.sorted().joinToString(","))
    }
    fun setHifzNext(page: Int) = set(AppSettings.HIFZ_NEXT, page.coerceIn(1, Quran.PAGES).toString())
    fun setKhatmaPage(page: Int) = set(AppSettings.KHATMA_PAGE, page.coerceIn(0, Quran.PAGES - 1).toString())
    fun setWeights(p: Int, h: Int, t: Int, q: Int) = set(AppSettings.WEIGHTS, listOf(p, h, t, q).joinToString(","))

    fun saveHabit(habit: Habit) = viewModelScope.launch { repo.saveHabit(habit) }
    fun deleteHabit(habit: Habit) = viewModelScope.launch { repo.deleteHabit(habit) }

    private suspend fun toast(text: String) = withContext(Dispatchers.Main) {
        Toast.makeText(getApplication<Application>(), text, Toast.LENGTH_LONG).show()
    }

    fun export(uri: Uri) = viewModelScope.launch {
        try {
            val json = Backup.export(repo.dao)
            withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
            }
            toast("اتحفظت النسخة الاحتياطية")
        } catch (e: Exception) {
            toast("حصلت مشكلة في الحفظ: ${e.message}")
        }
    }

    fun import(uri: Uri) = viewModelScope.launch {
        try {
            val text = withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            } ?: throw IllegalStateException("الملف فاضي")
            Backup.import(repo.dao, text)
            PrayerScheduler.scheduleNext(getApplication<Application>())
            toast("اترجعت البيانات من النسخة الاحتياطية")
        } catch (e: Exception) {
            toast("مقدرتش أقرا الملف: ${e.message}")
        }
    }

    fun resetAll() = viewModelScope.launch {
        repo.clearAll()
        repo.ensureAdhkarHabits()
        getApplication<ThabatApp>().seedBooks()
        toast("اتمسحت كل البيانات")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, vm: SettingsViewModel = viewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val habits by vm.habits.collectAsStateWithLifecycle()
    var editingHabit by remember { mutableStateOf<Habit?>(null) }
    var newHabit by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var editHifz by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.export(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.import(uri)
    }

    LazyColumn(
        Modifier.fillMaxSize().background(Th.Ground),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowForward, contentDescription = "رجوع", tint = Th.Ink) }
                Text("الإعدادات", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Th.Ink)
            }
        }

        item {
            Group("العادات") {
                if (habits.isEmpty()) EmptyNote("مفيش عادات لسه.")
                habits.forEachIndexed { i, h ->
                    if (i > 0) RowDivider()
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(h.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Th.Ink)
                            val days = if (h.daysMask == 127) "كل يوم" else Dates.shortDays.filterIndexed { d, _ -> (h.daysMask shr d) and 1 == 1 }.joinToString("، ")
                            val target = if (h.target > 1) " · ${h.target} ${h.unit}".trimEnd() else ""
                            Text(Domain.of(h.domain).label + " · " + days + target, fontSize = 12.sp, color = Th.Muted)
                        }
                        PillButton("تعديل", onClick = { editingHabit = h }, filled = false)
                    }
                }
                Row(Modifier.padding(16.dp)) { PillButton("+ عادة جديدة", onClick = { newHabit = true }) }
            }
        }

        item {
            Group("مواقيت الصلاة") {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("المدينة (طريقة الهيئة المصرية العامة للمساحة)", fontSize = 13.sp, color = Th.Muted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Cities.list.forEachIndexed { i, c -> Chip(c.name, s.cityIndex == i, { vm.setCity(i) }) }
                    }
                    Text("تعديل المواقيت بالدقائق لو فيه فرق عن تقويمك", fontSize = 13.sp, color = Th.Muted, modifier = Modifier.padding(top = 6.dp))
                    Prayers.names.forEachIndexed { i, name ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name, fontSize = 14.sp, color = Th.Ink, modifier = Modifier.weight(1f))
                            PillButton("−", onClick = { vm.setOffset(i, -1) }, filled = false)
                            val v = s.offsets.getOrElse(i) { 0 }
                            Text((if (v > 0) "+" else "") + v, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Th.Ink, textAlign = TextAlign.Center, modifier = Modifier.width(44.dp))
                            PillButton("+", onClick = { vm.setOffset(i, 1) }, filled = false)
                        }
                    }
                }
            }
        }

        item {
            Group("التنبيهات") {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("تنبيهات الصلاة", fontSize = 15.sp, color = Th.Ink, modifier = Modifier.weight(1f))
                        Switch(
                            checked = s.notifications,
                            onCheckedChange = { vm.setNotifications(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = Th.Primary, checkedThumbColor = Color.White),
                        )
                    }
                    Text("تنبيه قبل الصلاة بـ", fontSize = 13.sp, color = Th.Muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0, 5, 10, 15, 20).forEach { m ->
                            Chip(if (m == 0) "بدون" else "$m د", s.remindBefore == m, { vm.setRemind(m) })
                        }
                    }
                }
            }
        }

        item {
            Group("القرآن") {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("ورد التلاوة اليومي (صفحات)", fontSize = 14.sp, color = Th.Ink, modifier = Modifier.weight(1f))
                        PillButton("−", onClick = { vm.setWird(s.wirdTarget - 1) }, filled = false)
                        Text("${s.wirdTarget}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.width(44.dp))
                        PillButton("+", onClick = { vm.setWird(s.wirdTarget + 1) }, filled = false)
                    }
                    Text("أيام المراجعة (باقي الأيام حفظ جديد)", fontSize = 13.sp, color = Th.Muted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Dates.shortDays.forEachIndexed { i, d -> Chip(d, i in s.reviewDays, { vm.toggleReviewDay(i) }) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("صفحة الحفظ الجاية: ${s.hifzNext}", fontSize = 14.sp, color = Th.Ink)
                            Text("مكان الختمة الحالية: صفحة ${s.khatmaPage}", fontSize = 12.sp, color = Th.Muted)
                        }
                        PillButton("تعديل", onClick = { editHifz = true }, filled = false)
                    }
                }
            }
        }

        item {
            Group("أوزان درجة الالتزام") {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("صلاة ${s.weightPrayer}% · عادات ${s.weightHabits}% · مهام ${s.weightTasks}% · قرآن ${s.weightQuran}%", fontSize = 14.sp, color = Th.Ink)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("الافتراضي 30/25/25/20", s.weightPrayer == 30 && s.weightHabits == 25, { vm.setWeights(30, 25, 25, 20) })
                        Chip("العبادة أولًا 40/20/15/25", s.weightPrayer == 40, { vm.setWeights(40, 20, 15, 25) })
                        Chip("متساوي 25/25/25/25", s.weightPrayer == 25, { vm.setWeights(25, 25, 25, 25) })
                    }
                }
            }
        }

        item {
            Group("النسخ الاحتياطي") {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("احفظ كل بياناتك في ملف (مثلًا على Google Drive) عشان ترجعها لو غيّرت الموبايل.", fontSize = 13.sp, color = Th.Muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("حفظ نسخة", onClick = { exportLauncher.launch("thabat-backup-${LocalDate.now()}.json") })
                        PillButton("استرجاع نسخة", onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, filled = false)
                    }
                }
            }
        }

        item {
            Group("البيانات") {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("قبل 1 يناير 2027 امسح بيانات التجربة عشان التتبع يبدأ نضيف.", fontSize = 13.sp, color = Th.Muted)
                    PillButton("مسح كل البيانات", onClick = { confirmReset = true }, filled = false)
                }
            }
        }

        item {
            Group("مصادر المحتوى") {
                Text(
                    "نص المصحف بالرسم العثماني من الموسوعة القرآنية (QuranEnc) عن طريق quran-json، وتقسيم الصفحات حسب مصحف المدينة من quran-meta. " +
                        "الأذكار من كتاب حصن المسلم لسعيد بن وهف القحطاني عن طريق hisnul-muslim-data. " +
                        "الكتب المقترحة من مكتبة مؤسسة هنداوي المجانية (safahat.org).",
                    fontSize = 12.sp, color = Th.Muted, modifier = Modifier.padding(16.dp),
                )
            }
        }

        item { Text("ثبات · الإصدار 0.3.0", fontSize = 12.sp, color = Th.Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
    }

    if (newHabit || editingHabit != null) {
        HabitDialog(
            initial = editingHabit,
            onDismiss = {
                newHabit = false
                editingHabit = null
            },
            onSave = {
                vm.saveHabit(it)
                newHabit = false
                editingHabit = null
            },
            onDelete = editingHabit?.let { h ->
                {
                    vm.deleteHabit(h)
                    editingHabit = null
                }
            },
        )
    }

    if (editHifz) {
        var next by remember { mutableStateOf(s.hifzNext.toString()) }
        var khatma by remember { mutableStateOf(s.khatmaPage.toString()) }
        AlertDialog(
            onDismissRequest = { editHifz = false },
            title = { Text("الحفظ والختمة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextInput(next, { next = it.filter(Char::isDigit) }, "صفحة الحفظ الجاية (1–604)", numeric = true)
                    TextInput(khatma, { khatma = it.filter(Char::isDigit) }, "وصلت لصفحة كام في الختمة؟", numeric = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    next.toIntOrNull()?.let { vm.setHifzNext(it) }
                    khatma.toIntOrNull()?.let { vm.setKhatmaPage(it) }
                    editHifz = false
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { editHifz = false }) { Text("إلغاء") } },
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("مسح كل البيانات؟") },
            text = { Text("هيتمسح كل السجل والعادات والأهداف والإعدادات، ومفيش رجوع. لو عايز تحتفظ بيهم احفظ نسخة احتياطية الأول.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.resetAll()
                    confirmReset = false
                }) { Text("امسح", color = Th.MissFg) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("إلغاء") } },
        )
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Th.Ink)
        WhiteCard { content() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitDialog(initial: Habit?, onDismiss: () -> Unit, onSave: (Habit) -> Unit, onDelete: (() -> Unit)?) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var domain by remember { mutableStateOf(initial?.domain ?: Domain.DEEN.key) }
    var mask by remember { mutableStateOf(initial?.daysMask ?: 127) }
    var target by remember { mutableStateOf((initial?.target ?: 1).toString()) }
    var unit by remember { mutableStateOf(initial?.unit ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "عادة جديدة" else "تعديل العادة") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TextInput(name, { name = it }, "اسم العادة (مثلًا: قراءة)")
                Text("المجال", fontSize = 13.sp, color = Th.Muted)
                run {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Domain.entries.forEach { d -> Chip(d.label, domain == d.key, { domain = d.key }) }
                    }
                }
                Text("الأيام", fontSize = 13.sp, color = Th.Muted)
                run {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("كل يوم", mask == 127, { mask = 127 })
                        Dates.shortDays.forEachIndexed { i, d ->
                            val on = (mask shr i) and 1 == 1
                            Chip(d, on && mask != 127, {
                                val base = if (mask == 127) 0 else mask
                                val nextMask = base xor (1 shl i)
                                mask = if (nextMask == 0) 127 else nextMask
                            })
                        }
                    }
                }
                run {
                    Text("الهدف اليومي: 1 يعني تتعلّم تم أو لأ، وأكتر من 1 يعني عدد (صفحات، دقايق…)", fontSize = 12.sp, color = Th.Muted)
                }
                run {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) { TextInput(target, { target = it.filter(Char::isDigit) }, "الهدف", numeric = true) }
                        Column(Modifier.weight(1f)) { TextInput(unit, { unit = it }, "الوحدة") }
                    }
                }
                if (onDelete != null) {
                    PillButton("احذف العادة وسجلها", onClick = onDelete, filled = false)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val base = initial ?: Habit(name = "", domain = domain, createdAt = LocalDate.now().toString())
                    onSave(
                        base.copy(
                            name = name.trim(),
                            domain = domain,
                            daysMask = mask,
                            target = (target.toIntOrNull() ?: 1).coerceAtLeast(1),
                            unit = unit.trim(),
                        ),
                    )
                },
                enabled = name.isNotBlank(),
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}
