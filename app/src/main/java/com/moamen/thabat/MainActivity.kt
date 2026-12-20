package com.moamen.thabat

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.moamen.thabat.notify.PrayerScheduler
import com.moamen.thabat.ui.components.NavIcons
import com.moamen.thabat.ui.adhkar.AdhkarScreen
import com.moamen.thabat.ui.dashboard.DashboardScreen
import com.moamen.thabat.ui.goals.GoalsScreen
import com.moamen.thabat.ui.prayer.PrayerScreen
import com.moamen.thabat.ui.quran.MushafScreen
import com.moamen.thabat.ui.quran.QuranScreen
import com.moamen.thabat.ui.reading.PdfReaderScreen
import com.moamen.thabat.ui.reading.ReadingScreen
import com.moamen.thabat.ui.settings.SettingsScreen
import com.moamen.thabat.ui.theme.Th
import com.moamen.thabat.ui.theme.ThabatTheme
import com.moamen.thabat.ui.today.TodayScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PrayerScheduler.scheduleNextAsync(this)
        setContent {
            ThabatTheme {
                ThabatRoot()
            }
        }
    }
}

enum class Tab(val label: String) {
    Today("اليوم"),
    Prayer("الصلاة"),
    Quran("القرآن"),
    Goals("الأهداف"),
    Dashboard("الداشبورد"),
}

private fun Tab.icon(): ImageVector = when (this) {
    Tab.Today -> NavIcons.today
    Tab.Prayer -> NavIcons.prayer
    Tab.Quran -> NavIcons.quran
    Tab.Goals -> NavIcons.goals
    Tab.Dashboard -> NavIcons.dashboard
}

@Composable
private fun ThabatRoot() {
    var tab by rememberSaveable { mutableStateOf(Tab.Today) }
    // Full-screen pages over the tabs: "settings", "reading", "pdf:<book>:<back>", "mushaf:<page>", "adhkar:<category>".
    var overlay by rememberSaveable { mutableStateOf("") }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    if (overlay.isNotEmpty()) {
        val close = { overlay = "" }
        BackHandler { close() }
        when {
            overlay == "settings" -> SettingsScreen(onBack = close)
            overlay.startsWith("mushaf:") -> MushafScreen(startPage = overlay.substringAfter(":").toIntOrNull() ?: 1, onBack = close)
            overlay.startsWith("adhkar:") -> AdhkarScreen(category = overlay.substringAfter(":"), onBack = close)
            overlay == "reading" -> ReadingScreen(onBack = close, onOpenPdf = { overlay = "pdf:$it:reading" })
            overlay.startsWith("pdf:") -> {
                // "pdf:<bookId>:<where to go back>"
                val parts = overlay.split(":")
                val back = parts.getOrNull(2).orEmpty()
                BackHandler { overlay = back }
                PdfReaderScreen(bookId = parts.getOrNull(1)?.toLongOrNull() ?: -1L, onBack = { overlay = back })
            }
            else -> overlay = ""
        }
        return
    }
    val openAdhkar: (String) -> Unit = { overlay = "adhkar:$it" }

    Scaffold(
        containerColor = Th.Ground,
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon(), contentDescription = null) },
                        label = {
                            Text(t.label, fontSize = 11.sp, fontWeight = if (tab == t) FontWeight.Bold else FontWeight.Medium)
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Th.Primary,
                            selectedTextColor = Th.Primary,
                            indicatorColor = Th.Tint,
                            unselectedIconColor = Th.Muted,
                            unselectedTextColor = Th.Muted,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                Tab.Today -> TodayScreen(onOpenSettings = { overlay = "settings" }, onOpenAdhkar = openAdhkar, onOpenReading = { overlay = "reading" }, onOpenPdf = { overlay = "pdf:$it:" })
                Tab.Prayer -> PrayerScreen(onOpenAdhkar = openAdhkar)
                Tab.Quran -> QuranScreen(onOpenMushaf = { overlay = "mushaf:$it" }, onOpenAdhkar = openAdhkar)
                Tab.Goals -> GoalsScreen()
                Tab.Dashboard -> DashboardScreen()
            }
        }
    }
}
