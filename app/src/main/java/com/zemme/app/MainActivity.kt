package com.zemme.app

import android.os.Bundle
import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
import com.ibm.icu.util.PersianCalendar
import com.ibm.icu.util.Calendar as IcuCalendar
import android.icu.text.SimpleDateFormat as IcuSimpleDateFormat
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.compositionLocalOf
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.zemme.app.data.ActivityEntity
import com.zemme.app.data.CommitmentEntity
import com.zemme.app.data.PlanEntity
import com.zemme.app.ui.ZemmeViewModel
import com.zemme.app.domain.FinancialProgress
import com.zemme.app.notifications.ReminderScheduler
import dagger.hilt.android.AndroidEntryPoint
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Calendar

private data class ZemmePalette(
    val background: Color, val surface: Color, val green: Color, val text: Color,
    val muted: Color, val line: Color, val softGreen: Color
)
private val LightPalette = ZemmePalette(
    Color(0xFFF7F5EE), Color.White, Color(0xFF12483D), Color(0xFF242923),
    Color(0xFF888A80), Color(0xFFEAE7DE), Color(0xFFE8EFEA)
)
private val DarkPalette = ZemmePalette(
    Color(0xFF171F1C), Color(0xFF222D28), Color(0xFF78B6A1), Color(0xFFE8EEE9),
    Color(0xFFA3ADA6), Color(0xFF39463F), Color(0xFF2B4037)
)
private val LocalZemmePalette = compositionLocalOf { LightPalette }
private val LocalPersianDigits = compositionLocalOf { true }

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.statusBarColor = android.graphics.Color.rgb(247, 245, 238)
        window.navigationBarColor = android.graphics.Color.rgb(247, 245, 238)
        val preferences = getSharedPreferences("zemme_preferences", MODE_PRIVATE)
        ReminderScheduler.sync(this, preferences.getBoolean("reminders", true) && preferences.getBoolean("notifications", false))
        setContent { ZemmeApp() }
    }
}

@Composable
fun ZemmeApp(vm: ZemmeViewModel = hiltViewModel()) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exportBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val root = org.json.JSONObject(vm.createBackupJson())
                val prefs = context.getSharedPreferences("zemme_preferences", android.content.Context.MODE_PRIVATE)
                val settings = org.json.JSONObject()
                    .put("reminders", prefs.getBoolean("reminders", true))
                    .put("notifications", prefs.getBoolean("notifications", false))
                    .put("jalali_calendar", prefs.getBoolean("jalali_calendar", true))
                    .put("persian_digits", prefs.getBoolean("persian_digits", true))
                    .put("dark_theme", prefs.getBoolean("dark_theme", false))
                root.put("settings", settings)
                val output = context.contentResolver.openOutputStream(uri) ?: error("امکان ذخیره فایل وجود ندارد.")
                output.bufferedWriter(Charsets.UTF_8).use { it.write(root.toString(2)) }
            }.onSuccess { Toast.makeText(context, "نسخه پشتیبان ذخیره شد.", Toast.LENGTH_LONG).show() }
             .onFailure { Toast.makeText(context, it.message ?: "خطا در تهیه نسخه پشتیبان", Toast.LENGTH_LONG).show() }
        }
    }
    val importBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("امکان خواندن فایل وجود ندارد.")
                vm.restoreBackupJson(json)
                val root = org.json.JSONObject(json)
                if (root.has("settings")) {
                    val settings = root.getJSONObject("settings")
                    val prefs = context.getSharedPreferences("zemme_preferences", android.content.Context.MODE_PRIVATE)
                    prefs.edit()
                        .putBoolean("reminders", settings.optBoolean("reminders", true))
                        .putBoolean("notifications", settings.optBoolean("notifications", false))
                        .putBoolean("jalali_calendar", settings.optBoolean("jalali_calendar", true))
                        .putBoolean("persian_digits", settings.optBoolean("persian_digits", true))
                        .putBoolean("dark_theme", settings.optBoolean("dark_theme", false))
                        .apply()
                    ReminderScheduler.sync(context, settings.optBoolean("reminders", true) && settings.optBoolean("notifications", false))
                }
            }.onSuccess { Toast.makeText(context, "اطلاعات و تنظیمات پشتیبان بازیابی شد. برای اعمال تنظیمات نمایشی، برنامه را دوباره باز کنید.", Toast.LENGTH_LONG).show() }
             .onFailure { Toast.makeText(context, it.message ?: "فایل پشتیبان معتبر نیست.", Toast.LENGTH_LONG).show() }
        }
    }
    val active by vm.active.collectAsStateWithLifecycle()
    val all by vm.all.collectAsStateWithLifecycle()
    val activities by vm.activities.collectAsStateWithLifecycle()
    val plans by vm.plans.collectAsStateWithLifecycle()
    var jalaliCalendar by remember { mutableStateOf(context.getSharedPreferences("zemme_preferences", android.content.Context.MODE_PRIVATE).getBoolean("jalali_calendar", true)) }
    var persianDigits by remember { mutableStateOf(context.getSharedPreferences("zemme_preferences", android.content.Context.MODE_PRIVATE).getBoolean("persian_digits", true)) }
    var darkTheme by remember { mutableStateOf(context.getSharedPreferences("zemme_preferences", android.content.Context.MODE_PRIVATE).getBoolean("dark_theme", false)) }
    val palette = if (darkTheme) DarkPalette else LightPalette
    val openActive = remember(active, activities) { active.filterNot { isCommitmentComplete(it, activities) } }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "home"
    val selectedTab = when {
        route.startsWith("commitments") || route.startsWith("detail") || route.startsWith("new") || route.startsWith("activity") || route.startsWith("history") -> "commitments"
        route.startsWith("planner") -> "planner"
        route.startsWith("journey") -> "journey"
        route.startsWith("profile") -> "profile"
        else -> "home"
    }

    MaterialTheme(colorScheme = if (darkTheme) darkColorScheme(primary = palette.green, background = palette.background, surface = palette.surface, onSurface = palette.text) else lightColorScheme(primary = palette.green, background = palette.background, surface = palette.surface, onSurface = palette.text)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalPersianDigits provides persianDigits, LocalZemmePalette provides palette) {
            Scaffold(
                containerColor = LocalZemmePalette.current.background,
                bottomBar = {
                    BottomNavigation(selectedTab) { tab ->
                        val destination = when (tab) { "home" -> "home"; "commitments" -> "commitments"; "planner" -> "planner"; "journey" -> "journey"; else -> "profile" }
                        nav.navigate(destination) { launchSingleTop = true; popUpTo("home") { saveState = true }; restoreState = true }
                    }
                }
            ) { padding ->
                NavHost(navController = nav, startDestination = "home", modifier = Modifier.padding(padding)) {
                    composable("home") { HomeScreen(openActive, activities, plans, all.isNotEmpty(), onNew = { nav.navigate("new") }, onOpen = { nav.navigate("detail/${it.id}") }, onCommitments = { nav.navigate("commitments") }, onPlanner = { nav.navigate("planner") }) }
                    composable("empty") { EmptyHomeScreen(onNew = { nav.navigate("new") }) }
                    composable("commitments") { CommitmentsScreen(openActive, activities, onNew = { nav.navigate("new") }, onOpen = { nav.navigate("detail/${it.id}") }, onHistory = { nav.navigate("history/completed") }, onArchived = { nav.navigate("history/archived") }) }
                    composable("new") { NewCommitmentScreen(onBack = { nav.popBackStack() }, onSave = { title, type, count, note, amount, breakdown -> vm.addCommitment(title, type, count, note, amount, breakdown); nav.popBackStack() }) }
                    composable("detail/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { backStack ->
                        val id = backStack.arguments?.getLong("id") ?: -1L
                        val item = all.firstOrNull { it.id == id }
                        if (item != null) CommitmentDetailScreen(item, activities.filter { it.commitmentId == id }, onBack = { nav.popBackStack() }, onRecord = { nav.navigate("activity/$id") }, onArchive = { vm.archive(id); nav.popBackStack() })
                    }
                    composable("activity/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { backStack ->
                        val id = backStack.arguments?.getLong("id") ?: -1L
                        val item = all.firstOrNull { it.id == id }
                        if (item != null) {
                            val progress = FinancialProgress.from(item.amountToman, activities.filter { it.commitmentId == id && it.isPayment }.map { it.amountToman })
                            ActivityEntryScreen(item, progress.remaining, (item.targetCount - activities.filter { it.commitmentId == id && !it.isPayment }.sumOf { it.quantity }).coerceAtLeast(0), onBack = { nav.popBackStack() }, onSave = { qty, amount, note, payment, breakdown -> vm.addActivity(id, qty, amount, note, payment, breakdown); nav.popBackStack() })
                        }
                    }
                    composable("history/{tab}", arguments = listOf(navArgument("tab") { type = NavType.StringType })) { backStack -> HistoryScreen(all, activities, initialTab = if (backStack.arguments?.getString("tab") == "archived") "بایگانی‌شده" else "تکمیل‌شده", onBack = { nav.popBackStack() }, onOpen = { nav.navigate("detail/${it.id}") }) }
                    composable("planner") { PlannerScreen(plans, onAdd = { title, date, time -> vm.addPlan(title, date, time) }, onToggle = vm::togglePlan) }
                    composable("journey") { JourneyScreen(all, activities, jalaliCalendar) }
                    composable("profile") { ProfileScreen(onExport = { exportBackup.launch("zemme-backup.json") }, onImport = { importBackup.launch(arrayOf("application/json", "text/json")) }, calendar = jalaliCalendar, onCalendarChange = { enabled -> jalaliCalendar = enabled; context.getSharedPreferences("zemme_preferences", android.content.Context.MODE_PRIVATE).edit().putBoolean("jalali_calendar", enabled).apply() }, persianDigits = persianDigits, onPersianDigitsChange = { enabled -> persianDigits = enabled; context.getSharedPreferences("zemme_preferences", android.content.Context.MODE_PRIVATE).edit().putBoolean("persian_digits", enabled).apply() }, darkTheme = darkTheme, onDarkThemeChange = { enabled -> darkTheme = enabled; context.getSharedPreferences("zemme_preferences", android.content.Context.MODE_PRIVATE).edit().putBoolean("dark_theme", enabled).apply() }) }
                }
            }
        }
    }
}

@Composable
private fun BottomNavigation(selected: String, onSelect: (String) -> Unit) {
    Surface(color = LocalZemmePalette.current.surface, shadowElevation = 5.dp) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(62.dp), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
            val items = listOf(Triple("home", "⌂", "خانه"), Triple("commitments", "▤", "تعهدات"), Triple("planner", "▦", "برنامه‌ریزی"), Triple("journey", "⌁", "مسیر من"), Triple("profile", "♙", "پروفایل"))
            items.forEach { (key, glyph, label) ->
                val chosen = selected == key
                Column(Modifier.weight(1f).fillMaxHeight().clickable { onSelect(key) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(glyph, color = if (chosen) LocalZemmePalette.current.green else LocalZemmePalette.current.muted, fontSize = 21.sp)
                    Text(label, color = if (chosen) LocalZemmePalette.current.green else LocalZemmePalette.current.muted, fontSize = 10.sp, fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
private fun Page(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxSize().background(LocalZemmePalette.current.background).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp), content = content)
}

@Composable
private fun Header(title: String, trailing: String? = null, onBack: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) Text("‹", Modifier.clickable { onBack() }.padding(end = 12.dp), color = LocalZemmePalette.current.text, fontSize = 28.sp)
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = LocalZemmePalette.current.text)
        }
        if (trailing != null) Text(trailing, color = LocalZemmePalette.current.green, fontSize = 13.sp)
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = LocalZemmePalette.current.surface), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = LocalZemmePalette.current.green)) { Text(text, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun Field(label: String, value: String, onValue: (String) -> Unit, hint: String = "", numeric: Boolean = false, singleLine: Boolean = true) {
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Text(label, color = LocalZemmePalette.current.text, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 7.dp))
        OutlinedTextField(value = value, onValueChange = onValue, modifier = Modifier.fillMaxWidth(), placeholder = { Text(hint, fontSize = 13.sp, color = LocalZemmePalette.current.muted) }, singleLine = singleLine, shape = RoundedCornerShape(11.dp), keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = LocalZemmePalette.current.green, unfocusedBorderColor = LocalZemmePalette.current.line, focusedContainerColor = LocalZemmePalette.current.surface, unfocusedContainerColor = LocalZemmePalette.current.surface))
    }
}

@Composable
private fun SectionTitle(text: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = LocalZemmePalette.current.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        if (action != null) Text(action, Modifier.clickable { onAction?.invoke() }, color = LocalZemmePalette.current.green, fontSize = 12.sp)
    }
}

@Composable
private fun EmptyState(message: String, detail: String, button: String? = null, onClick: (() -> Unit)? = null) {
    Panel(Modifier.padding(top = 28.dp)) {
        Spacer(Modifier.height(22.dp))
        Text(message, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = LocalZemmePalette.current.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(detail, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 18.dp), textAlign = TextAlign.Center, color = LocalZemmePalette.current.muted, fontSize = 12.sp, lineHeight = 20.sp)
        if (button != null && onClick != null) PrimaryButton(button, onClick)
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun HomeScreen(items: List<CommitmentEntity>, activities: List<ActivityEntity>, plans: List<PlanEntity>, hasAnyCommitments: Boolean, onNew: () -> Unit, onOpen: (CommitmentEntity) -> Unit, onCommitments: () -> Unit, onPlanner: () -> Unit) {
    Page {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column {
                Text("ذمّه", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = LocalZemmePalette.current.text)
                Text("سلام، خوش آمدید", color = LocalZemmePalette.current.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
            }
            Text("♙", color = LocalZemmePalette.current.green, fontSize = 23.sp)
        }
        Text("باقی، اندازه دارد", Modifier.fillMaxWidth().padding(top = 22.dp), textAlign = TextAlign.End, color = LocalZemmePalette.current.text, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text("قدم‌های کوچک، با آرامش و پیوستگی", Modifier.fillMaxWidth(), textAlign = TextAlign.End, color = LocalZemmePalette.current.muted, fontSize = 12.sp)
        if (!hasAnyCommitments) {
            EmptyState("هنوز تعهدی ثبت نکرده‌اید.", "می‌توانید از اینجا تعهدات خود را ثبت و پیگیری کنید.", "ثبت اولین تعهد", onNew)
        } else {
        if (items.isEmpty()) Panel(Modifier.padding(top = 18.dp)) { Text("در حال حاضر تعهد فعالی ندارید.", color = LocalZemmePalette.current.muted, fontSize = 12.sp) }
        val todayKey = jalaliDateKey(0)
        val todayPlans = plans.count { it.dateKey == todayKey && !it.completed }
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("تعهدات باز", items.size.toString(), "▤", Modifier.weight(1f), onCommitments)
            StatTile("برنامه‌های امروز", todayPlans.toString(), "▦", Modifier.weight(1f), onPlanner)
        }
        val prayer = items.filter { it.type == "نماز قضا" }
        val fasting = items.filter { it.type == "روزه قضا" }
        if (prayer.isNotEmpty()) {
            Panel(Modifier.padding(top = 14.dp)) {
                Text("نماز قضا", Modifier.fillMaxWidth(), textAlign = TextAlign.End, color = LocalZemmePalette.current.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                prayer.forEach { item ->
                    val targets = parsePrayerBreakdown(item.breakdown)
                    val recorded = activities.filter { it.commitmentId == item.id && !it.isPayment }
                        .flatMap { parsePrayerBreakdown(it.breakdown).entries }
                        .groupBy({ it.key }, { it.value }).mapValues { entry -> entry.value.sum() }
                    listOf("صبح", "ظهر", "عصر", "مغرب", "عشا").forEach { prayerName ->
                        val target = targets[prayerName] ?: 0
                        val done = recorded[prayerName] ?: 0
                        val remaining = (target - done).coerceAtLeast(0)
                        Row(Modifier.fillMaxWidth().clickable { onOpen(item) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(prayerName, color = LocalZemmePalette.current.text, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("انجام ${formatPersianNumber(done)}", color = LocalZemmePalette.current.muted, fontSize = 11.sp)
                                    Text("باقی ${formatPersianNumber(remaining)}", color = LocalZemmePalette.current.muted, fontSize = 11.sp)
                                }
                                LinearProgressIndicator(progress = { if (target > 0) done.toFloat().div(target).coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth().padding(top = 7.dp), color = LocalZemmePalette.current.green, trackColor = LocalZemmePalette.current.line)
                            }
                            Text("ثبت", color = LocalZemmePalette.current.green, fontSize = 11.sp, modifier = Modifier.background(LocalZemmePalette.current.background, RoundedCornerShape(10.dp)).clickable { onOpen(item) }.padding(10.dp))
                        }
                        Divider(color = LocalZemmePalette.current.line)
                    }
                }
            }
        }
        if (fasting.isNotEmpty()) {
            Panel(Modifier.padding(top = 14.dp)) {
                Text("روزه قضا", Modifier.fillMaxWidth(), textAlign = TextAlign.End, color = LocalZemmePalette.current.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                fasting.forEach { item ->
                    val done = activities.filter { it.commitmentId == item.id && !it.isPayment }.sumOf { it.quantity }
                    val remaining = (item.targetCount - done).coerceAtLeast(0)
                    Row(Modifier.fillMaxWidth().clickable { onOpen(item) }.padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("باقی $remaining", color = LocalZemmePalette.current.text, fontWeight = FontWeight.Bold)
                        Text("از ${item.targetCount} روز", color = LocalZemmePalette.current.muted, fontSize = 12.sp)
                    }
                    LinearProgressIndicator(progress = { if (item.targetCount > 0) done.toFloat().div(item.targetCount).coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), color = LocalZemmePalette.current.green, trackColor = LocalZemmePalette.current.line)
                }
            }
        }
        SectionTitle("برنامه امروز", "برنامه‌ریزی", onPlanner)
        val todaysItems = plans.filter { it.dateKey == todayKey }
        if (todaysItems.isEmpty()) {
            Panel { Text("هنوز برنامه‌ای برای امروز ثبت نشده است.", color = LocalZemmePalette.current.muted, fontSize = 12.sp) }
        } else {
            todaysItems.forEach { plan ->
                Panel(Modifier.padding(bottom = 7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(plan.timeLabel, color = LocalZemmePalette.current.green, fontSize = 12.sp)
                        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                            Text(plan.title, color = LocalZemmePalette.current.text, fontWeight = FontWeight.Medium)
                            Text(if (plan.completed) "انجام شده" else "در انتظار انجام", color = LocalZemmePalette.current.muted, fontSize = 10.sp)
                        }
                        if (plan.completed) Text("✓", color = LocalZemmePalette.current.green)
                    }
                }
            }
        }
        SectionTitle("دیگر تعهدات", "همه تعهدات", onCommitments)
        val otherTypes = listOf("نذر", "کفاره", "خمس", "زکات", "حق الناس", "سایر واجبات")
        otherTypes.chunked(3).forEach { group ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                group.forEach { type ->
                    val count = items.count { it.type == type || (type == "سایر واجبات" && it.type == "حق الناس") }
                    Column(Modifier.weight(1f).padding(bottom = 8.dp).background(LocalZemmePalette.current.surface, RoundedCornerShape(15.dp)).clickable { onCommitments() }.padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(when(type) { "خمس" -> "◉"; "کفاره" -> "♡"; "نذر" -> "♧"; "زکات" -> "✧"; "حق الناس" -> "♙"; else -> "✣" }, color = LocalZemmePalette.current.green, fontSize = 21.sp)
                        Text(type, color = LocalZemmePalette.current.text, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 9.dp))
                        Text("$count باز", color = LocalZemmePalette.current.muted, fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                }
                repeat(3 - group.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            PrimaryButton("تعهد جدید +", onNew, Modifier.weight(1f))
            OutlinedButton(onClick = { if (items.isNotEmpty()) onOpen(items.first()) else onNew() }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(12.dp)) { Text("ثبت فعالیت", color = LocalZemmePalette.current.green, fontSize = 11.sp) }
            OutlinedButton(onClick = onPlanner, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(12.dp)) { Text("برنامه جدید", color = LocalZemmePalette.current.green, fontSize = 11.sp) }
        }
        }
    }
}

@Composable
private fun StatTile(title: String, value: String, glyph: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.background(LocalZemmePalette.current.surface, RoundedCornerShape(17.dp)).clickable { onClick() }.padding(15.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(title, color = LocalZemmePalette.current.muted, fontSize = 11.sp); Text(glyph, color = LocalZemmePalette.current.green, fontSize = 18.sp) }
        Text(value, color = LocalZemmePalette.current.text, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.padding(top = 5.dp))
    }
}

@Composable
private fun Metric(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(value, color = LocalZemmePalette.current.green, fontSize = 18.sp, fontWeight = FontWeight.Bold); Text(label, color = LocalZemmePalette.current.muted, fontSize = 10.sp) }
}

@Composable
private fun EmptyHomeScreen(onNew: () -> Unit) {
    Page { Header("خانه"); Spacer(Modifier.height(90.dp)); EmptyState("هنوز تعهدی ثبت نکرده‌اید.", "می‌توانید از اینجا تعهدات خود را ثبت و پیگیری کنید.", "ثبت اولین تعهد", onNew) }
}

@Composable
private fun CommitmentsScreen(items: List<CommitmentEntity>, activities: List<ActivityEntity>, onNew: () -> Unit, onOpen: (CommitmentEntity) -> Unit, onHistory: () -> Unit, onArchived: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("همه") }
    var newestFirst by remember { mutableStateOf(true) }
    var sortExpanded by remember { mutableStateOf(false) }
    val visible = items.filter { item ->
        val matchesType = when (filter) {
            "همه" -> true
            "نماز و روزه" -> item.type in listOf("نماز قضا", "روزه قضا")
            "مالی" -> item.amountToman > 0
            "سایر" -> item.type !in listOf("نماز قضا", "روزه قضا") && item.amountToman == 0L
            else -> true
        }
        item.title.contains(query.trim(), true) && matchesType
    }.sortedWith(if (newestFirst) compareByDescending<CommitmentEntity> { it.createdAt } else compareBy { it.createdAt })

    Page {
        Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("+", Modifier.clickable { onNew() }.padding(6.dp), color = LocalZemmePalette.current.green, fontSize = 26.sp)
            Text("تعهدات من", color = LocalZemmePalette.current.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Text("${formatPersianNumber(items.size)} تعهد باز", color = LocalZemmePalette.current.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text("فقط تعهدات فعال در این فهرست نمایش داده می‌شوند", color = LocalZemmePalette.current.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp, bottom = 14.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("جستجوی تعهد", color = LocalZemmePalette.current.muted) },
            leadingIcon = { Text("⌕", fontSize = 22.sp, color = LocalZemmePalette.current.muted) },
            singleLine = true, shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = LocalZemmePalette.current.green,
                unfocusedBorderColor = LocalZemmePalette.current.line,
                focusedContainerColor = LocalZemmePalette.current.surface,
                unfocusedContainerColor = LocalZemmePalette.current.surface
            )
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 12.dp)
                .background(LocalZemmePalette.current.softGreen, RoundedCornerShape(14.dp)).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            listOf("همه", "نماز و روزه", "مالی", "سایر").forEach { tag ->
                Box(
                    Modifier.weight(1f)
                        .background(if (filter == tag) LocalZemmePalette.current.surface else Color.Transparent, RoundedCornerShape(11.dp))
                        .clickable { filter = tag }.padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(tag, fontSize = 10.sp, color = if (filter == tag) LocalZemmePalette.current.text else LocalZemmePalette.current.muted, fontWeight = if (filter == tag) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Box {
                OutlinedButton(onClick = { sortExpanded = true }, shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp)) {
                    Text(if (newestFirst) "جدیدترین" else "قدیمی‌ترین", color = LocalZemmePalette.current.text, fontSize = 12.sp)
                    Text("⌄", color = LocalZemmePalette.current.muted, modifier = Modifier.padding(start = 8.dp))
                }
                DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                    DropdownMenuItem(text = { Text("جدیدترین") }, onClick = { newestFirst = true; sortExpanded = false })
                    DropdownMenuItem(text = { Text("قدیمی‌ترین") }, onClick = { newestFirst = false; sortExpanded = false })
                }
            }
            Text("مرتب‌سازی", color = LocalZemmePalette.current.muted, fontSize = 12.sp)
        }
        if (visible.isEmpty()) {
            EmptyState("تعهدی برای نمایش وجود ندارد", "برای شروع، تعهد جدید خود را ثبت کنید.", "تعهد جدید", onNew)
        } else {
            visible.forEach { item ->
                val records = activities.filter { it.commitmentId == item.id }
                val financial = FinancialProgress.from(item.amountToman, records.filter { it.isPayment }.map { it.amountToman })
                val done = records.filter { !it.isPayment }.sumOf { it.quantity }
                Column(
                    Modifier.fillMaxWidth().clickable { onOpen(item) }.padding(vertical = 15.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("›", color = LocalZemmePalette.current.muted, fontSize = 22.sp, modifier = Modifier.padding(end = 14.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text(item.title, color = LocalZemmePalette.current.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("فعال", color = LocalZemmePalette.current.green, fontSize = 10.sp)
                            }
                            Text(
                                when {
                                    item.amountToman > 0 -> "باقی ${formatToman(financial.remaining)} تومان"
                                    item.targetCount > 0 -> "${formatPersianNumber(done)} انجام، ${formatPersianNumber((item.targetCount - done).coerceAtLeast(0))} باقی"
                                    else -> "بدون هدف مقداری"
                                },
                                color = LocalZemmePalette.current.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp)
                            )
                        }
                        Text(item.type, color = LocalZemmePalette.current.muted, fontSize = 11.sp)
                    }
                    if (item.amountToman > 0) {
                        LinearProgressIndicator(progress = { financial.fractionPaid }, modifier = Modifier.fillMaxWidth().padding(start = 35.dp, top = 9.dp), color = LocalZemmePalette.current.green, trackColor = LocalZemmePalette.current.line)
                    } else if (item.targetCount > 0) {
                        LinearProgressIndicator(progress = { (done.toFloat() / item.targetCount).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(start = 35.dp, top = 9.dp), color = LocalZemmePalette.current.green, trackColor = LocalZemmePalette.current.line)
                    }
                }
                Divider(color = LocalZemmePalette.current.line)
            }
        }
        OutlinedButton(onClick = onHistory, modifier = Modifier.fillMaxWidth().padding(top = 14.dp), shape = RoundedCornerShape(13.dp)) {
            Text("تاریخچه تعهدات تکمیل‌شده  ›", color = LocalZemmePalette.current.text)
        }
        OutlinedButton(onClick = onArchived, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(13.dp)) {
            Text("تعهدات بایگانی‌شده  ›", color = LocalZemmePalette.current.text)
        }
        PrimaryButton("تعهد جدید", onNew, Modifier.padding(top = 12.dp, bottom = 8.dp))
    }
}

@Composable
private fun CommitmentCard(item: CommitmentEntity, records: List<ActivityEntity>, onClick: () -> Unit, status: String = "فعال") {
    val financialProgress = FinancialProgress.from(item.amountToman, records.filter { it.isPayment }.map { it.amountToman })
    val paid = financialProgress.paid
    val amountLeft = financialProgress.remaining
    Card(Modifier.fillMaxWidth().padding(bottom = 10.dp).clickable { onClick() }, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = LocalZemmePalette.current.surface)) {
        Column(Modifier.padding(15.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(item.title, fontWeight = FontWeight.Bold, color = LocalZemmePalette.current.text); Text(status, color = if (status == "فعال") LocalZemmePalette.current.green else LocalZemmePalette.current.muted, fontSize = 10.sp, modifier = Modifier.background(LocalZemmePalette.current.softGreen, CircleShape).padding(horizontal = 9.dp, vertical = 4.dp)) }
            Text(item.type, color = LocalZemmePalette.current.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
            if (item.amountToman > 0) {
                Text("مانده: ${formatToman(amountLeft)} تومان", color = LocalZemmePalette.current.green, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                LinearProgressIndicator(progress = { if (item.amountToman > 0) financialProgress.fractionPaid else 0f }, modifier = Modifier.fillMaxWidth().padding(top = 7.dp), color = LocalZemmePalette.current.green, trackColor = LocalZemmePalette.current.softGreen)
            } else if (item.targetCount > 0) Text("هدف: ${item.targetCount} ${item.unit}", color = LocalZemmePalette.current.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun NewCommitmentScreen(onBack: () -> Unit, onSave: (String, String, Int, String, Long, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("نماز قضا") }
    var count by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var fajr by remember { mutableStateOf("") }; var dhuhr by remember { mutableStateOf("") }; var asr by remember { mutableStateOf("") }; var maghrib by remember { mutableStateOf("") }; var isha by remember { mutableStateOf("") }
    var monetaryRight by remember { mutableStateOf(false) }
    val breakdown = "صبح:$fajr|ظهر:$dhuhr|عصر:$asr|مغرب:$maghrib|عشا:$isha"
    val prayerTotal = listOf(fajr, dhuhr, asr, maghrib, isha).sumOf { it.toIntOrNullLocalized() ?: 0 }
    val canBeMonetary = type == "حق الناس" || type == "نذر"
    val financial = type in ZemmeViewModel.financialTypes || (canBeMonetary && monetaryRight)
    Page {
        Header("تعهد جدید", onBack = onBack)
        Text("نوع تعهد", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = LocalZemmePalette.current.text)
        var expanded by remember { mutableStateOf(false) }
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(11.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalZemmePalette.current.text)) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(type); Text("⌄") } }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) { ZemmeViewModel.types.forEach { DropdownMenuItem(text = { Text(it) }, onClick = { type = it; expanded = false }) } }
        }
        Field("عنوان تعهد", title, { title = it }, "عنوان را وارد کنید")
        if (canBeMonetary) { Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = monetaryRight, onCheckedChange = { monetaryRight = it }, colors = CheckboxDefaults.colors(checkedColor = LocalZemmePalette.current.green)); Text("این تعهد مالی است و با تومان ثبت می‌شود", color = LocalZemmePalette.current.text, fontSize = 12.sp) } }
        if (financial) Field("مبلغ کل (تومان)", amount, { amount = it }, "مثلاً ۵۰۰۰۰۰", true)
        else if (type == "نماز قضا") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { Column(Modifier.weight(1f)) { Field("صبح", fajr, { fajr = it }, "تعداد نماز صبح", true); Field("عصر", asr, { asr = it }, "تعداد نماز عصر", true); Field("عشا", isha, { isha = it }, "تعداد نماز عشا", true) }; Column(Modifier.weight(1f)) { Field("ظهر", dhuhr, { dhuhr = it }, "تعداد نماز ظهر", true); Field("مغرب", maghrib, { maghrib = it }, "تعداد نماز مغرب", true) } }
        } else Field("تعداد / مقدار", count, { count = it }, "تعداد مورد تعهد", true)
        Field("یادداشت (اختیاری)", note, { note = it }, "یادداشت خود را بنویسید", singleLine = false)
        Text("تاریخ ثبت: امروز", color = LocalZemmePalette.current.muted, fontSize = 11.sp, modifier = Modifier.padding(vertical = 8.dp))
        Spacer(Modifier.height(8.dp))
        PrimaryButton("ذخیره تعهد", onClick = { onSave(title, type, if (type == "نماز قضا") prayerTotal else count.toIntOrNullLocalized() ?: 0, note, amount.toLongOrNullLocalized() ?: 0L, breakdown) }, enabled = title.isNotBlank() && (!financial || (amount.toLongOrNullLocalized() ?: 0L) > 0) && (if (type == "نماز قضا") prayerTotal > 0 else financial || (count.toIntOrNullLocalized() ?: 0) > 0))
        Text("انصراف", Modifier.fillMaxWidth().clickable { onBack() }.padding(14.dp), textAlign = TextAlign.Center, color = LocalZemmePalette.current.muted)
    }
}

@Composable
private fun CommitmentDetailScreen(item: CommitmentEntity, records: List<ActivityEntity>, onBack: () -> Unit, onRecord: () -> Unit, onArchive: () -> Unit) {
    val financialProgress = FinancialProgress.from(item.amountToman, records.filter { it.isPayment }.map { it.amountToman })
    val paid = financialProgress.paid
    val balance = financialProgress.remaining
    val quantityDone = records.filter { !it.isPayment }.sumOf { it.quantity }
    Page {
        Header(item.title, onBack = onBack)
        Text(item.type, color = LocalZemmePalette.current.green, fontSize = 12.sp, modifier = Modifier.background(LocalZemmePalette.current.softGreen, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp))
        Panel(Modifier.padding(top = 14.dp)) {
            Text("پیشرفت کلی", color = LocalZemmePalette.current.text, fontWeight = FontWeight.Bold)
            if (item.amountToman > 0) {
                Row(Modifier.fillMaxWidth().padding(vertical = 15.dp), horizontalArrangement = Arrangement.SpaceBetween) { Metric(formatToman(item.amountToman), "مبلغ کل (تومان)"); Metric(formatToman(paid), "پرداخت‌شده"); Metric(formatToman(balance), "باقی‌مانده") }
                LinearProgressIndicator(progress = { financialProgress.fractionPaid }, modifier = Modifier.fillMaxWidth(), color = LocalZemmePalette.current.green, trackColor = LocalZemmePalette.current.softGreen)
            } else {
                Text("${quantityDone} از ${item.targetCount} ${item.unit} انجام شده", color = LocalZemmePalette.current.muted, modifier = Modifier.padding(vertical = 12.dp))
                LinearProgressIndicator(progress = { if (item.targetCount > 0) quantityDone.toFloat().div(item.targetCount).coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth(), color = LocalZemmePalette.current.green, trackColor = LocalZemmePalette.current.softGreen)
                if (item.type == "نماز قضا") {
                    val targets = parsePrayerBreakdown(item.breakdown)
                    val recorded = records.filter { !it.isPayment }
                        .flatMap { parsePrayerBreakdown(it.breakdown).entries }
                        .groupBy({ it.key }, { it.value }).mapValues { entry -> entry.value.sum() }
                    Column(Modifier.padding(top = 12.dp)) {
                        listOf("صبح", "ظهر", "عصر", "مغرب", "عشا").forEach { prayerName ->
                            val target = targets[prayerName] ?: 0
                            val done = recorded[prayerName] ?: 0
                            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(prayerName, color = LocalZemmePalette.current.text, fontSize = 12.sp)
                                Text("انجام ${formatPersianNumber(done)}  •  باقی ${formatPersianNumber((target - done).coerceAtLeast(0))}", color = LocalZemmePalette.current.muted, fontSize = 11.sp)
                            }
                            Divider(color = LocalZemmePalette.current.line)
                        }
                    }
                }
            }
        }
        SectionTitle(if (item.amountToman > 0) "تاریخچه پرداخت‌ها" else "فعالیت‌های ثبت‌شده")
        if (records.isEmpty()) Text("هنوز فعالیتی ثبت نشده است.", color = LocalZemmePalette.current.muted, fontSize = 12.sp)
        records.forEach { record ->
            Panel(Modifier.padding(bottom = 8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (record.isPayment) "پرداخت ثبت‌شده" else "فعالیت ثبت‌شده", color = LocalZemmePalette.current.text, fontWeight = FontWeight.Medium)
                    Text(if (record.isPayment) "${formatToman(record.amountToman)} تومان" else "${record.quantity} مورد", color = LocalZemmePalette.current.green)
                }
                if (record.breakdown.isNotBlank()) Text(record.breakdown.replace("|", "  •  "), color = LocalZemmePalette.current.muted, fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))
                if (record.note.isNotBlank()) Text(record.note, color = LocalZemmePalette.current.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
        val isComplete = if (item.amountToman > 0) balance <= 0L else item.targetCount > 0 && quantityDone >= item.targetCount
        if (isComplete) Text("این تعهد تکمیل شده است.", Modifier.fillMaxWidth().padding(vertical = 14.dp), textAlign = TextAlign.Center, color = LocalZemmePalette.current.green, fontWeight = FontWeight.Medium)
        else PrimaryButton(if (item.amountToman > 0) "ثبت پرداخت / فعالیت" else "ثبت فعالیت", onRecord)
        Text("بایگانی تعهد", Modifier.fillMaxWidth().clickable { onArchive() }.padding(15.dp), textAlign = TextAlign.Center, color = LocalZemmePalette.current.muted)
    }
}

@Composable
private fun ActivityEntryScreen(item: CommitmentEntity, remainingBalance: Long, remainingQuantity: Int, onBack: () -> Unit, onSave: (Int, Long, String, Boolean, String) -> Unit) {
    var qty by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var fajr by remember { mutableStateOf("") }
    var dhuhr by remember { mutableStateOf("") }
    var asr by remember { mutableStateOf("") }
    var maghrib by remember { mutableStateOf("") }
    var isha by remember { mutableStateOf("") }
    val prayerTotal = listOf(fajr, dhuhr, asr, maghrib, isha).sumOf { it.toIntOrNullLocalized() ?: 0 }
    val breakdown = "صبح:$fajr|ظهر:$dhuhr|عصر:$asr|مغرب:$maghrib|عشا:$isha"
    var payment by remember { mutableStateOf(item.amountToman > 0) }
    val financial = item.amountToman > 0
    val prayer = item.type == "نماز قضا"
    val category = when (item.type) {
        "نماز قضا" -> "نماز قضا"
        "روزه قضا" -> "روزه قضا"
        "خمس", "زکات", "نذر", "کفاره", "حق الناس" -> "تعهد مالی"
        else -> "سایر تعهدات"
    }
    Page {
        Header("ثبت فعالیت", onBack = onBack)
        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(item.title, color = LocalZemmePalette.current.text, fontWeight = FontWeight.Bold)
                    Text(if (financial) "باقی‌مانده: ${formatToman(remainingBalance)} تومان" else "باقی‌مانده: ${formatPersianNumber(remainingQuantity)} ${item.unit}", color = LocalZemmePalette.current.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
                }
                Text(category, color = LocalZemmePalette.current.green, fontSize = 11.sp, modifier = Modifier.background(LocalZemmePalette.current.softGreen, CircleShape).padding(horizontal = 10.dp, vertical = 6.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("نماز قضا", "روزه قضا", "تعهد مالی", "سایر تعهدات").forEach { label ->
                val selected = label == category
                Surface(shape = CircleShape, color = if (selected) LocalZemmePalette.current.softGreen else LocalZemmePalette.current.surface, border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) LocalZemmePalette.current.green else LocalZemmePalette.current.line)) {
                    Text(label, color = if (selected) LocalZemmePalette.current.green else LocalZemmePalette.current.muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                }
            }
        }
        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("امروز", color = LocalZemmePalette.current.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                Text("تاریخ فعالیت", color = LocalZemmePalette.current.muted, fontSize = 12.sp)
                Text("▦", color = LocalZemmePalette.current.green, fontSize = 18.sp, modifier = Modifier.padding(start = 8.dp))
            }
        }
        if (financial) {
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = payment, onClick = { payment = true }, label = { Text("ثبت پرداخت") })
                FilterChip(selected = !payment, onClick = { payment = false }, label = { Text("ثبت فعالیت") })
            }
            if (payment) {
                Field("مبلغ پرداخت (تومان)", amount, { amount = it }, "مبلغ را وارد کنید", true)
                Text("حداکثر مبلغ قابل ثبت: ${formatToman(remainingBalance)} تومان", color = LocalZemmePalette.current.muted, fontSize = 10.sp)
            } else Field("تعداد / مقدار", qty, { qty = it }, "مقدار", true)
        } else if (prayer) {
            SectionTitle("تعداد نمازهای انجام‌شده")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Field("صبح", fajr, { fajr = it }, "تعداد", true)
                    Field("عصر", asr, { asr = it }, "تعداد", true)
                    Field("عشا", isha, { isha = it }, "تعداد", true)
                }
                Column(Modifier.weight(1f)) {
                    Field("ظهر", dhuhr, { dhuhr = it }, "تعداد", true)
                    Field("مغرب", maghrib, { maghrib = it }, "تعداد", true)
                }
            }
            Text("مجموع ثبت‌شده: ${formatPersianNumber(prayerTotal)} نماز", color = LocalZemmePalette.current.green, fontSize = 11.sp, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), textAlign = TextAlign.End)
        } else Field(if (item.type == "روزه قضا") "تعداد روزه انجام‌شده" else "تعداد انجام‌شده", qty, { qty = it }, "تعداد", true)
        Field("یادداشت (اختیاری)", note, { note = it.take(500) }, "توضیحات فعالیت (حداکثر ۵۰۰ حرف)", singleLine = false)
        Text("${formatPersianNumber(note.length)} / ۵۰۰", color = LocalZemmePalette.current.muted, fontSize = 10.sp, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), textAlign = TextAlign.Start)
        val entered = if (prayer) prayerTotal else qty.toIntOrNullLocalized() ?: 0
        val valid = when {
            financial && payment -> (amount.toLongOrNullLocalized() ?: 0L) in 1..remainingBalance
            prayer -> prayerTotal > 0 && prayerTotal <= remainingQuantity
            else -> entered > 0 && entered <= remainingQuantity
        }
        PrimaryButton("ثبت فعالیت", onClick = { onSave(entered, amount.toLongOrNullLocalized() ?: 0L, note, payment && financial, breakdown) }, enabled = valid)
        Text("انصراف", Modifier.fillMaxWidth().clickable { onBack() }.padding(14.dp), textAlign = TextAlign.Center, color = LocalZemmePalette.current.muted)
    }
}

@Composable
private fun HistoryScreen(items: List<CommitmentEntity>, activities: List<ActivityEntity>, initialTab: String, onBack: () -> Unit, onOpen: (CommitmentEntity) -> Unit) {
    var tab by remember(initialTab) { mutableStateOf(initialTab) }
    val completed = items.filter { !it.archived && isCommitmentComplete(it, activities) }
    val visible = if (tab == "تکمیل‌شده") completed else items.filter { it.archived }
    Page {
        Header("تاریخچه تعهدات", onBack = onBack)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("تکمیل‌شده", "بایگانی‌شده").forEach { FilterChip(selected = tab == it, onClick = { tab = it }, label = { Text(it) }) }
        }
        if (visible.isEmpty()) EmptyState("هنوز تعهدی در این بخش ندارید.", "تعهدات تکمیل‌شده و بایگانی‌شده در این بخش نمایش داده می‌شوند.")
        else visible.forEach { item -> CommitmentCard(item, activities.filter { it.commitmentId == item.id }, onClick = { onOpen(item) }, status = if (item.archived) "بایگانی‌شده" else "تکمیل‌شده") }
    }
}

@Composable
private fun PlannerScreen(plans: List<PlanEntity>, onAdd: (String, String, String) -> Unit, onToggle: (Long, Boolean) -> Unit) {
    var title by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("08:00") }
    var selectedDay by remember { mutableIntStateOf(0) }
    val weekKeys = (0..6).map { jalaliDateKey(it) }
    val selectedDateKey = weekKeys[selectedDay]
    val selectedPlans = plans.filter { it.dateKey == selectedDateKey }.sortedBy { it.timeLabel }
    val activePlans = plans.filter { !it.completed }
    val groupedActive = activePlans.groupBy { it.title }.entries.sortedBy { entry ->
        entry.value.minOfOrNull { it.dateKey + it.timeLabel }.orEmpty()
    }

    Page {
        Header("برنامه‌ریزی")
        SectionTitle("برنامه‌های فعال")
        if (groupedActive.isEmpty()) {
            Panel { Text("برنامه فعالی ثبت نشده است.", color = LocalZemmePalette.current.muted, fontSize = 12.sp) }
        } else {
            groupedActive.forEach { (planTitle, occurrences) ->
                val first = occurrences.minByOrNull { it.dateKey + it.timeLabel }
                val schedule = occurrences.sortedWith(compareBy<PlanEntity> { it.dateKey }.thenBy { it.timeLabel })
                    .joinToString("، ") { "${it.dateKey} · ${it.timeLabel}" }
                Panel(Modifier.padding(bottom = 10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("فعال", color = LocalZemmePalette.current.green, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                            modifier = Modifier.background(LocalZemmePalette.current.softGreen, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp))
                        Spacer(Modifier.weight(1f))
                        Text(planTitle, color = LocalZemmePalette.current.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(schedule.ifBlank { first?.timeLabel.orEmpty() }, color = LocalZemmePalette.current.muted, fontSize = 12.sp,
                        lineHeight = 21.sp, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
                    Divider(color = LocalZemmePalette.current.line, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
                    occurrences.sortedBy { it.timeLabel }.forEach { occurrence ->
                        Row(Modifier.fillMaxWidth().clickable { onToggle(occurrence.id, true) }.padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("✓", color = LocalZemmePalette.current.green, fontSize = 16.sp)
                            Spacer(Modifier.weight(1f))
                            Text("${formatPersianDateKey(occurrence.dateKey)} · ${occurrence.timeLabel}", color = LocalZemmePalette.current.muted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        SectionTitle("برنامه امروز")
        val todayPlans = plans.filter { it.dateKey == jalaliDateKey(0) }.sortedBy { it.timeLabel }
        if (todayPlans.isEmpty()) {
            Panel {
                Text("برای امروز برنامه‌ای ثبت نشده است.", color = LocalZemmePalette.current.muted, fontSize = 12.sp)
            }
        } else {
            Panel {
                todayPlans.forEachIndexed { index, plan ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(plan.timeLabel, color = LocalZemmePalette.current.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.weight(1f))
                        Text(plan.title, color = LocalZemmePalette.current.text, fontSize = 14.sp)
                        Spacer(Modifier.width(12.dp))
                        Text(if (plan.completed) "انجام شد" else "زمان‌بندی‌شده",
                            color = if (plan.completed) LocalZemmePalette.current.green else LocalZemmePalette.current.muted,
                            fontSize = 10.sp, modifier = Modifier.background(LocalZemmePalette.current.softGreen, CircleShape).padding(horizontal = 9.dp, vertical = 6.dp))
                        Checkbox(checked = plan.completed, onCheckedChange = { onToggle(plan.id, it) },
                            colors = CheckboxDefaults.colors(checkedColor = LocalZemmePalette.current.green))
                    }
                    if (index != todayPlans.lastIndex) Divider(color = LocalZemmePalette.current.line)
                }
            }
        }

        SectionTitle("برنامه‌های هفتگی")
        Panel {
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("تعداد برنامه", color = LocalZemmePalette.current.muted, fontSize = 11.sp)
                Text("روز", color = LocalZemmePalette.current.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            weekKeys.forEachIndexed { offset, key ->
                val dayPlans = plans.filter { it.dateKey == key }
                val selected = selectedDay == offset
                Row(
                    Modifier.fillMaxWidth().background(if (selected) LocalZemmePalette.current.softGreen else Color.Transparent, RoundedCornerShape(10.dp))
                        .clickable { selectedDay = offset }.padding(horizontal = 10.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${formatPersianNumber(dayPlans.size)} برنامه", color = LocalZemmePalette.current.muted, fontSize = 11.sp)
                    Spacer(Modifier.weight(1f))
                    Text(if (offset == 0) "امروز" else weekdayLabel(offset), color = LocalZemmePalette.current.text, fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                    Spacer(Modifier.width(10.dp))
                    Text(formatPersianDateKey(key), color = LocalZemmePalette.current.muted, fontSize = 10.sp)
                }
            }
        }
        SectionTitle("افزودن برنامه")
        Field("عنوان برنامه", title, { title = it }, "مثلاً نماز صبح")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Field("زمان", time, { time = it }, "08:00")
            }
            Column(Modifier.weight(1f)) {
                Text("روز انتخاب‌شده", color = LocalZemmePalette.current.muted, fontSize = 11.sp)
                Text(if (selectedDay == 0) "امروز" else weekdayLabel(selectedDay), color = LocalZemmePalette.current.text,
                    fontSize = 14.sp, modifier = Modifier.fillMaxWidth().padding(top = 15.dp))
            }
        }
        val validTime = time.normalizedNumericInput().matches(Regex("([01]?\\d|2[0-3]):[0-5]\\d"))
        PrimaryButton("افزودن به برنامه", onClick = {
            onAdd(title.trim(), selectedDateKey, time.normalizedNumericInput())
            title = ""
        }, enabled = title.isNotBlank() && validTime)
        if (selectedPlans.isNotEmpty()) {
            Text("برنامه‌های روز انتخاب‌شده", color = LocalZemmePalette.current.text, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
            selectedPlans.forEach { plan ->
                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(plan.timeLabel, color = LocalZemmePalette.current.green, fontSize = 12.sp)
                    Spacer(Modifier.weight(1f))
                    Text(plan.title, color = LocalZemmePalette.current.text, fontSize = 12.sp)
                    Checkbox(checked = plan.completed, onCheckedChange = { onToggle(plan.id, it) },
                        colors = CheckboxDefaults.colors(checkedColor = LocalZemmePalette.current.green))
                }
            }
        }
    }
}

private fun weekdayLabel(dayOffset: Int): String {
    val calendar = PersianCalendar()
    calendar.add(Calendar.DAY_OF_MONTH, dayOffset)
    return listOf("یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه", "شنبه")[calendar.get(Calendar.DAY_OF_WEEK) - 1]
}

@Composable
private fun JourneyScreen(items: List<CommitmentEntity>, activities: List<ActivityEntity>, jalaliCalendar: Boolean) {
    var monthOffset by remember { mutableIntStateOf(0) }
    var selectedMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val monthCalendar = remember(monthOffset, jalaliCalendar) {
        val base: IcuCalendar = if (jalaliCalendar) PersianCalendar() else com.ibm.icu.util.GregorianCalendar()
        (base.clone() as IcuCalendar).apply {
            add(IcuCalendar.MONTH, monthOffset)
            set(IcuCalendar.DAY_OF_MONTH, 1)
        }
    }
    val year = monthCalendar.get(IcuCalendar.YEAR)
    val month = monthCalendar.get(IcuCalendar.MONTH)
    val daysInMonth = monthCalendar.getActualMaximum(IcuCalendar.DAY_OF_MONTH)
    val firstWeekdayOffset = if (jalaliCalendar) (monthCalendar.get(IcuCalendar.DAY_OF_WEEK) - IcuCalendar.SATURDAY + 7) % 7 else (monthCalendar.get(IcuCalendar.DAY_OF_WEEK) - IcuCalendar.SUNDAY + 7) % 7
    val monthLabel = remember(monthOffset, jalaliCalendar) {
        if (jalaliCalendar) IcuSimpleDateFormat("MMMM yyyy", Locale("fa", "IR")).format(monthCalendar.time)
        else SimpleDateFormat("MMMM yyyy", Locale("fa", "IR")).format(monthCalendar.time)
    }
    val selectedCalendar = remember(selectedMillis, jalaliCalendar) {
        (if (jalaliCalendar) PersianCalendar() else com.ibm.icu.util.GregorianCalendar()).apply { timeInMillis = selectedMillis }
    }
    val selectedYear = selectedCalendar.get(IcuCalendar.YEAR)
    val selectedMonth = selectedCalendar.get(IcuCalendar.MONTH)
    val selectedDay = selectedCalendar.get(IcuCalendar.DAY_OF_MONTH)
    val dayActivities = activities.filter { activity ->
        val date = (if (jalaliCalendar) PersianCalendar() else com.ibm.icu.util.GregorianCalendar()).apply { timeInMillis = activity.occurredAt }
        date.get(IcuCalendar.YEAR) == selectedYear &&
            date.get(IcuCalendar.MONTH) == selectedMonth &&
            date.get(IcuCalendar.DAY_OF_MONTH) == selectedDay
    }
    val slots = (List(firstWeekdayOffset) { 0 } + (1..daysInMonth)).chunked(7)

    Page {
        Header("مسیر من")
        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("‹", Modifier.clickable { monthOffset-- }.padding(8.dp), color = LocalZemmePalette.current.green, fontSize = 24.sp)
                Text(monthLabel, color = LocalZemmePalette.current.text, fontWeight = FontWeight.Bold)
                Text("›", Modifier.clickable { monthOffset++ }.padding(8.dp), color = LocalZemmePalette.current.green, fontSize = 24.sp)
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.SpaceAround) {
                (if (jalaliCalendar) listOf("ش", "ی", "د", "س", "چ", "پ", "ج") else listOf("ی", "د", "س", "چ", "پ", "ج", "ش")).forEach { Text(it, color = LocalZemmePalette.current.muted, fontSize = 11.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center) }
            }
            slots.forEach { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    week.forEach { day ->
                        if (day == 0) {
                            Box(Modifier.weight(1f).height(42.dp))
                        } else {
                            val dayCalendar = (monthCalendar.clone() as IcuCalendar).apply { set(IcuCalendar.DAY_OF_MONTH, day) }
                            val hasActivity = activities.any { activity ->
                                val d = (if (jalaliCalendar) PersianCalendar() else com.ibm.icu.util.GregorianCalendar()).apply { timeInMillis = activity.occurredAt }
                                d.get(IcuCalendar.YEAR) == year && d.get(IcuCalendar.MONTH) == month && d.get(IcuCalendar.DAY_OF_MONTH) == day
                            }
                            val selected = selectedYear == year && selectedMonth == month && selectedDay == day
                            Column(
                                Modifier.weight(1f).height(42.dp).clickable { selectedMillis = dayCalendar.timeInMillis },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    formatPersianNumber(day),
                                    modifier = Modifier.background(if (selected) LocalZemmePalette.current.green else Color.Transparent, CircleShape).padding(horizontal = 8.dp, vertical = 3.dp),
                                    color = if (selected) Color.White else LocalZemmePalette.current.text,
                                    fontSize = 12.sp
                                )
                                if (hasActivity) Box(Modifier.padding(top = 2.dp).size(4.dp).background(if (selected) LocalZemmePalette.current.green else Color(0xFF91AA9B), CircleShape))
                            }
                        }
                    }
                    repeat((7 - week.size).coerceAtLeast(0)) { Box(Modifier.weight(1f).height(42.dp)) }
                }
            }
        }
        SectionTitle("جزئیات روز انتخاب‌شده")
        Panel {
            val selectedMonthLabel = if (jalaliCalendar) IcuSimpleDateFormat("MMMM yyyy", Locale("fa", "IR")).format(selectedCalendar.time) else SimpleDateFormat("MMMM yyyy", Locale("fa", "IR")).format(selectedCalendar.time)
            Text("${formatPersianNumber(selectedDay)} $selectedMonthLabel", color = LocalZemmePalette.current.text, fontWeight = FontWeight.Bold)
            Text("${formatPersianNumber(dayActivities.size)} فعالیت در این روز ثبت شده است.", color = LocalZemmePalette.current.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        }
        if (dayActivities.isEmpty()) {
            SectionTitle("فعالیت نماز")
            EmptyState("هنوز فعالیتی ثبت نشده است.", "با ثبت فعالیت‌های روزانه، مسیر پیشرفت شما در این تقویم نمایش داده می‌شود.")
            SectionTitle("فعالیت روزه")
            Text("هنوز فعالیتی ثبت نشده است.", color = LocalZemmePalette.current.muted, fontSize = 12.sp)
            SectionTitle("سایر تعهدات")
            Text("هنوز فعالیتی ثبت نشده است.", color = LocalZemmePalette.current.muted, fontSize = 12.sp)
        } else {
            val prayerActivities = dayActivities.filter { activity -> items.firstOrNull { it.id == activity.commitmentId }?.type == "نماز قضا" }
            val fastingActivities = dayActivities.filter { activity -> items.firstOrNull { it.id == activity.commitmentId }?.type == "روزه قضا" }
            val otherActivities = dayActivities.filter { activity -> items.firstOrNull { it.id == activity.commitmentId }?.type !in listOf("نماز قضا", "روزه قضا") }
            SectionTitle("فعالیت نماز")
            if (prayerActivities.isEmpty()) Text("هنوز فعالیتی ثبت نشده است.", color = LocalZemmePalette.current.muted, fontSize = 12.sp)
            prayerActivities.forEach { activity ->
                val related = items.firstOrNull { it.id == activity.commitmentId }
                Panel(Modifier.padding(bottom = 8.dp)) {
                    Text(related?.title ?: "نماز قضا", color = LocalZemmePalette.current.text, fontWeight = FontWeight.Medium)
                    Text(activity.breakdown.replace("|", "  •  "), color = LocalZemmePalette.current.green, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
                    if (activity.note.isNotBlank()) Text(activity.note, color = LocalZemmePalette.current.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            SectionTitle("فعالیت روزه")
            if (fastingActivities.isEmpty()) Text("هنوز فعالیتی ثبت نشده است.", color = LocalZemmePalette.current.muted, fontSize = 12.sp)
            fastingActivities.forEach { activity ->
                val related = items.firstOrNull { it.id == activity.commitmentId }
                Panel(Modifier.padding(bottom = 8.dp)) {
                    Text(related?.title ?: "روزه قضا", color = LocalZemmePalette.current.text, fontWeight = FontWeight.Medium)
                    Text("${formatPersianNumber(activity.quantity)} روز", color = LocalZemmePalette.current.green, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
                    if (activity.note.isNotBlank()) Text(activity.note, color = LocalZemmePalette.current.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            SectionTitle("سایر تعهدات")
            if (otherActivities.isEmpty()) Text("هنوز فعالیتی ثبت نشده است.", color = LocalZemmePalette.current.muted, fontSize = 12.sp)
            otherActivities.forEach { activity ->
                val related = items.firstOrNull { it.id == activity.commitmentId }
                Panel(Modifier.padding(bottom = 8.dp)) {
                    Text(related?.title ?: "تعهد", color = LocalZemmePalette.current.text, fontWeight = FontWeight.Medium)
                    Text(if (activity.isPayment) "${formatToman(activity.amountToman)} تومان پرداخت" else "${formatPersianNumber(activity.quantity)} مورد فعالیت", color = LocalZemmePalette.current.green, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
                    if (activity.note.isNotBlank()) Text(activity.note, color = LocalZemmePalette.current.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

private fun parsePrayerBreakdown(value: String): Map<String, Int> =
    value.split("|").mapNotNull { part ->
        val pieces = part.split(":", limit = 2)
        if (pieces.size != 2) null else pieces[0].trim() to (pieces[1].trim().toIntOrNullLocalized() ?: 0)
    }.toMap()

private fun isCommitmentComplete(item: CommitmentEntity, activities: List<ActivityEntity>): Boolean {
    return if (item.amountToman > 0) {
        val paid = activities.asSequence().filter { it.commitmentId == item.id && it.isPayment }.sumOf { it.amountToman }
        paid >= item.amountToman
    } else {
        item.targetCount > 0 && activities.asSequence().filter { it.commitmentId == item.id && !it.isPayment }.sumOf { it.quantity } >= item.targetCount
    }
}

@Composable
private fun formatPersianNumber(value: Int): String =
    NumberFormat.getNumberInstance(if (LocalPersianDigits.current) Locale("fa", "IR") else Locale.US).format(value)

@Composable
private fun ProfileScreen(onExport: () -> Unit, onImport: () -> Unit, calendar: Boolean, onCalendarChange: (Boolean) -> Unit, persianDigits: Boolean, onPersianDigitsChange: (Boolean) -> Unit, darkTheme: Boolean, onDarkThemeChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("zemme_preferences", android.content.Context.MODE_PRIVATE) }
    var reminders by remember { mutableStateOf(preferences.getBoolean("reminders", true)) }
    var notifications by remember { mutableStateOf(preferences.getBoolean("notifications", false)) }
    val requestNotificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notifications = granted
        preferences.edit().putBoolean("notifications", granted).apply()
        if (!granted) {
            reminders = false
            preferences.edit().putBoolean("reminders", false).apply()
            Toast.makeText(context, "برای فعال‌سازی یادآوری، اجازه اعلان‌ها را فعال کنید.", Toast.LENGTH_LONG).show()
        }
        ReminderScheduler.sync(context, reminders && granted)
    }
    var confirmRestore by remember { mutableStateOf(false) }
    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            title = { Text("بازیابی نسخه پشتیبان") },
            text = { Text("اطلاعات فعلی برنامه با اطلاعات فایل پشتیبان جایگزین می‌شود. ادامه می‌دهید؟") },
            confirmButton = {
                TextButton(onClick = { confirmRestore = false; onImport() }) { Text("بله، بازیابی شود", color = LocalZemmePalette.current.green) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestore = false }) { Text("انصراف") }
            },
            containerColor = LocalZemmePalette.current.surface
        )
    }

    Page {
        Header("پروفایل")
        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("♙", color = LocalZemmePalette.current.green, fontSize = 34.sp, modifier = Modifier.padding(end = 14.dp))
                Column(Modifier.weight(1f)) {
                    Text("حساب کاربری", color = LocalZemmePalette.current.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("تنظیمات ذمّه", color = LocalZemmePalette.current.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp))
                }
            }
        }

        Panel(Modifier.padding(top = 14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = LocalZemmePalette.current.muted, fontSize = 24.sp)
                Spacer(Modifier.weight(1f))
                Text("◉", color = LocalZemmePalette.current.green, fontSize = 22.sp, modifier = Modifier.padding(start = 10.dp))
                Text("نمایش و پوسته", color = LocalZemmePalette.current.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 16.dp)
                    .background(LocalZemmePalette.current.background, RoundedCornerShape(14.dp)).padding(4.dp)
            ) {
                listOf(false to "روشن", true to "تیره").forEach { (isDark, label) ->
                    Box(
                        Modifier.weight(1f)
                            .background(if (darkTheme == isDark) LocalZemmePalette.current.surface else Color.Transparent, RoundedCornerShape(11.dp))
                            .clickable { onDarkThemeChange(isDark) }.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (darkTheme == isDark) LocalZemmePalette.current.text else LocalZemmePalette.current.muted, fontWeight = if (darkTheme == isDark) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
            Divider(color = LocalZemmePalette.current.line)
            SettingSwitch("یادآوری‌ها", "یادآوری برنامه‌های فعال", reminders, "♧") { enabled ->
                if (enabled && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    reminders = enabled
                    if (!enabled) notifications = false
                    else notifications = true
                    preferences.edit().putBoolean("reminders", enabled).putBoolean("notifications", enabled).apply()
                    ReminderScheduler.sync(context, enabled)
                }
            }
        }

        Panel(Modifier.padding(top = 14.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("▦", color = LocalZemmePalette.current.green, fontSize = 22.sp, modifier = Modifier.padding(start = 10.dp))
                Text("تقویم و نمایش اعداد", color = LocalZemmePalette.current.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Divider(color = LocalZemmePalette.current.line)
            SettingSwitch("تقویم شمسی", "", calendar, "▣", onCalendarChange)
            Divider(color = LocalZemmePalette.current.line)
            SettingSwitch("اعداد فارسی", "", persianDigits, "文", onPersianDigitsChange)
        }

        Panel(Modifier.padding(top = 14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("☁", color = LocalZemmePalette.current.green, fontSize = 22.sp, modifier = Modifier.padding(start = 10.dp))
                Column(Modifier.weight(1f)) {
                    Text("پشتیبان‌گیری", color = LocalZemmePalette.current.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("هنوز پشتیبانی ثبت نشده", color = LocalZemmePalette.current.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
                }
            }
            PrimaryButton("ایجاد نسخه پشتیبان", onClick = onExport, modifier = Modifier.padding(top = 16.dp))
            Divider(color = LocalZemmePalette.current.line, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
            Row(
                Modifier.fillMaxWidth().clickable { confirmRestore = true }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("‹", color = LocalZemmePalette.current.muted, fontSize = 24.sp)
                Spacer(Modifier.weight(1f))
                Text("↶", color = LocalZemmePalette.current.green, fontSize = 23.sp, modifier = Modifier.padding(start = 10.dp))
                Text("بازیابی", color = LocalZemmePalette.current.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }

        Panel(Modifier.padding(top = 14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = LocalZemmePalette.current.muted, fontSize = 24.sp)
                Spacer(Modifier.weight(1f))
                Text("♢", color = LocalZemmePalette.current.green, fontSize = 22.sp, modifier = Modifier.padding(start = 10.dp))
                Text("حریم خصوصی", color = LocalZemmePalette.current.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Text("مدیریت اطلاعات و شیوه استفاده از داده‌های شما", color = LocalZemmePalette.current.muted, fontSize = 12.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 8.dp))
            Divider(color = LocalZemmePalette.current.line, modifier = Modifier.padding(top = 16.dp, bottom = 12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = LocalZemmePalette.current.muted, fontSize = 24.sp)
                Spacer(Modifier.weight(1f))
                Text("ⓘ", color = LocalZemmePalette.current.green, fontSize = 22.sp, modifier = Modifier.padding(start = 10.dp))
                Column {
                    Text("درباره ذمّه", color = LocalZemmePalette.current.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("ذمّه · نسخه ۱.۱.۰", color = LocalZemmePalette.current.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, icon: String = "", onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = LocalZemmePalette.current.green))
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(title, color = LocalZemmePalette.current.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) Text(subtitle, color = LocalZemmePalette.current.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
        }
        if (icon.isNotBlank()) Text(icon, color = LocalZemmePalette.current.muted, fontSize = 21.sp, modifier = Modifier.padding(start = 10.dp))
    }
}

private fun String.normalizedNumericInput(): String = map { ch ->
    when (ch) {
        in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
        in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
        else -> ch
    }
}.joinToString("").filter { it.isDigit() || it == '-' }

private fun String.toIntOrNullLocalized(): Int? = normalizedNumericInput().toIntOrNull()
private fun String.toLongOrNullLocalized(): Long? = normalizedNumericInput().toLongOrNull()

private fun jalaliDateKey(dayOffset: Int): String {
    val calendar = PersianCalendar()
    calendar.add(Calendar.DAY_OF_MONTH, dayOffset)
    return "%04d/%02d/%02d".format(Locale.US, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1, calendar.get(Calendar.DAY_OF_MONTH))
}

@Composable
private fun formatPersianDateKey(key: String): String {
    val locale = if (LocalPersianDigits.current) Locale("fa", "IR") else Locale.US
    return key.split("/").mapNotNull { it.toIntOrNullLocalized() }.joinToString("/") { NumberFormat.getNumberInstance(locale).format(it) }
}

@Composable
private fun formatToman(value: Long): String = NumberFormat.getNumberInstance(if (LocalPersianDigits.current) Locale("fa", "IR") else Locale.US).format(value)
