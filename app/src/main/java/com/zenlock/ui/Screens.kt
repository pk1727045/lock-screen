@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.zenlock.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.net.Uri
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.*
import androidx.lifecycle.repeatOnLifecycle
import com.zenlock.domain.*
import com.zenlock.platform.*
import kotlinx.coroutines.delay
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Light = lightColorScheme(primary = Color(0xFF305F54), onPrimary = Color.White, background = Color(0xFFF8F6F0), surface = Color(0xFFF8F6F0), surfaceContainer = Color(0xFFEFEEE7), onSurface = Color(0xFF202B27), onSurfaceVariant = Color(0xFF4C5751), outlineVariant = Color(0xFFD6DCD3))
private val Dark = darkColorScheme(primary = Color(0xFFA8D4C3), onPrimary = Color(0xFF12382E), background = Color(0xFF111916), surface = Color(0xFF111916), surfaceContainer = Color(0xFF1D2823), onSurface = Color(0xFFE5EDE5), onSurfaceVariant = Color(0xFFB9C8BD), outlineVariant = Color(0xFF3E4D44))
@Composable fun ZenTheme(theme: String, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (theme == "Dark" || (theme == "System" && isSystemInDarkTheme())) Dark else Light,
        shapes = Shapes(medium = RoundedCornerShape(24.dp), large = RoundedCornerShape(28.dp)), content = content)
}
@Composable private fun Page(title: String, subtitle: String, back: (() -> Unit)? = null, action: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    if (back != null) TextButton(onClick = back, contentPadding = PaddingValues(0.dp)) { Text("‹  Back") }
                    Text(title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                action?.invoke()
            }
            content()
            Spacer(Modifier.height(16.dp))
        }
    }
}
@Composable private fun CalmCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}
@Composable private fun Message(text: String) { Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
@Composable fun MainApp(vm: FocusViewModel, activity: ComponentActivity) {
    var page by rememberSaveableString("Home")
    val revision = vm.revision
    val session by vm.repo.sessions.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refresh() }
    val admin = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { vm.refresh() }
    val exact = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { vm.alarms.restore(); vm.refresh() }
    fun launchSafe(intent: Intent) { try { activity.startActivity(intent) } catch (e: RuntimeException) { vm.report("This system settings screen is not available on this device.") } }
    val grantAdmin: () -> Unit = { try { admin.launch(vm.controller.grantIntent()) } catch (e: RuntimeException) { vm.report("Device Administrator activation is unavailable on this device.") } }
    val grantNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        else launchSafe(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
    }
    val grantExact: () -> Unit = {
        if (Build.VERSION.SDK_INT >= 31) try { exact.launch(vm.alarms.requestIntent()) } catch (e: RuntimeException) { vm.report("Exact alarm settings are unavailable. Schedules will use inexact alarms.") }
    }
    val openLock: () -> Unit = { launchSafe(Intent(activity, LockSessionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)) }
    androidx.activity.compose.BackHandler(page != "Home") { page = "Home" }
    // Reading revision causes permission status rows to refresh after returning from system Settings.
    key(revision) {
        if (!vm.onboarded) {
            Page("Make room\nfor what matters.", "WELCOME TO ZENLOCK") {
                CalmCard {
                    Text("A quiet boundary for your day.", style = MaterialTheme.typography.titleLarge)
                    Message("Choose a duration. ZenLock uses Android's real screen lock and re-locks early unlock attempts until your timer ends.")
                    Message("100% offline. No ads, accounts, analytics, or network permissions. Calls remain available.")
                    Message("Device Administrator is needed for the force-lock policy only. It does not make this app tamper-proof: force-stop, safe mode, and revoking admin can interrupt enforcement.")
                }
                Button(onClick = { vm.onboard(); grantAdmin() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Enable Device Administrator") }
                TextButton(onClick = vm::onboard, modifier = Modifier.fillMaxWidth()) { Text("Skip to Home") }
            }
        } else when (page) {
            "Home" -> HomeScreen(vm, session.isActive && vm.repo.remaining() > 0, grantAdmin, grantNotifications, openLock, { page = "Schedules" }, { page = "Settings" })
            "Schedules" -> SchedulesScreen(vm, { page = "Home" }, grantExact)
            "Settings" -> SettingsScreen(vm, { page = "Home" }, grantAdmin, grantNotifications, grantExact) {
                launchSafe(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }
        }
    }
}
@Composable private fun rememberSaveableString(initial: String) = androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initial) }

@Composable private fun HomeScreen(vm: FocusViewModel, active: Boolean, admin: () -> Unit, notifications: () -> Unit, openLock: () -> Unit, schedules: () -> Unit, settings: () -> Unit) {
    var duration by androidx.compose.runtime.saveable.rememberSaveable { mutableLongStateOf(30 * 60000L) }
    var custom by remember { mutableStateOf(false) }
    val view = LocalView.current
    Page("ZenLock", "Offline Focus Lock", action = { IconButton(onClick = settings) { Icon(androidx.compose.ui.res.painterResource(com.zenlock.R.drawable.ic_settings), contentDescription = "Settings") } }) {
        Text("Less noise.\nMore presence.", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Light)
        if (!vm.controller.isAdminActive()) CalmCard {
            Text("A real lock needs your permission", style = MaterialTheme.typography.titleMedium)
            Message("Enable Device Administrator so Android can switch the screen off and enforce your timer. ZenLock requests only force-lock.")
            Button(onClick = admin) { Text("Enable Device Admin") }
        }
        if (active) CalmCard {
            Text("Your focus session is active", style = MaterialTheme.typography.titleLarge)
            Text(DurationMath.format(vm.repo.remaining()), style = MaterialTheme.typography.headlineMedium)
            Button(onClick = openLock) { Text("Return to countdown") }
        } else {
            CalmCard {
                Text("YOUR TIME, PROTECTED", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(DurationMath.format(duration), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Medium)
                Message("Screen off immediately. Early unlocks will be re-locked. Calls and emergency access stay available.")
                Button(onClick = {
                    if (vm.haptics) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    if (!vm.controller.isAdminActive()) admin() else if (vm.start(duration)) openLock()
                }, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp), shape = RoundedCornerShape(22.dp)) { Text("Lock Device", style = MaterialTheme.typography.titleLarge) }
            }
            Text("Choose your space", style = MaterialTheme.typography.titleMedium)
            listOf(listOf(15, 30, 60), listOf(120, 180, 360)).forEach { group ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    group.forEach { min -> FilterChip(selected = duration == min * 60000L, onClick = { duration = min * 60000L }, label = { Text(if (min < 60) "${min}m" else "${min / 60}h") }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) }
                }
            }
            OutlinedButton(onClick = { custom = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Custom duration · up to 30 days") }
        }
        if (!SessionNotifications.allowed(LocalContext.current)) CalmCard {
            Text("Status notification is hidden", style = MaterialTheme.typography.titleMedium)
            Message("Locking still works. Allow notifications to see the timer and open the lock screen while a session is active.")
            TextButton(onClick = notifications) { Text("Allow notifications") }
        }
        CalmCard {
            Text("Next Scheduled Lock", style = MaterialTheme.typography.titleMedium)
            val next = vm.schedules.filter { it.enabled }.minByOrNull { it.next(Instant.now(), ZoneId.systemDefault()).toInstant() }
            Message(next?.next(Instant.now(), ZoneId.systemDefault())?.format(DateTimeFormatter.ofPattern("EEE, d MMM · HH:mm", Locale.getDefault())) ?: "No schedules yet. Build a gentle routine.")
            TextButton(onClick = schedules) { Text("Manage schedules  →") }
        }
        if (vm.tasks.isNotEmpty()) AfterTimerTasksCard(vm, allowAdd = false, compact = true)
        vm.error?.let { CalmCard { Text(it, color = MaterialTheme.colorScheme.error) } }
        Message("Offline by design. Your time stays yours.")
    }
    if (custom) DurationDialog(duration, { custom = false }) { duration = it; custom = false }
}

@Composable private fun NumericField(value: String, change: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    OutlinedTextField(value, { if (it.length <= 5 && it.all(Char::isDigit)) change(it) }, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = modifier.fillMaxWidth())
}
@Composable private fun DurationInputs(days: String, hours: String, minutes: String, d: (String) -> Unit, h: (String) -> Unit, m: (String) -> Unit) {
    // Vertical fields deliberately support 200% font scale on narrow phones.
    NumericField(days, d, "Days")
    NumericField(hours, h, "Hours")
    NumericField(minutes, m, "Minutes")
    Message("1 minute to 30 days total (720 hours). No daily cap.")
}
@Composable private fun DurationDialog(initial: Long, dismiss: () -> Unit, save: (Long) -> Unit) {
    var days by remember { mutableStateOf((initial / 86400000).toString()) }
    var hours by remember { mutableStateOf((initial / 3600000 % 24).toString()) }
    var minutes by remember { mutableStateOf((initial / 60000 % 60).toString()) }
    val valid = DurationMath.parse(days, hours, minutes)
    AlertDialog(onDismissRequest = dismiss, title = { Text("Your focus duration") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) { DurationInputs(days, hours, minutes, { days = it }, { hours = it }, { minutes = it }); if (valid == null) Text("Enter a duration from 1 minute to 30 days.", color = MaterialTheme.colorScheme.error) }
    }, confirmButton = { TextButton(onClick = { valid?.let(save) }, enabled = valid != null) { Text("Use duration") } }, dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } })
}

@Composable fun LockScreen(vm: FocusViewModel, onCall: (String) -> Unit, onClose: () -> Unit) {
    val session by vm.repo.sessions.collectAsStateWithLifecycle()
    var remaining by remember { mutableLongStateOf(vm.repo.remaining()) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(session, lifecycle) {
        lifecycle.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) { remaining = vm.repo.remaining(); now = System.currentTimeMillis(); delay(1000) }
        }
    }
    val complete = !session.isActive || remaining <= 0
    val failure = vm.repo.error()
    var callSheet by remember { mutableStateOf(false) }
    Page(if (failure != null) "Session interrupted." else if (complete) "Space, reclaimed." else "Stay with this moment.", if (failure != null) "LOCK NOT ENFORCED" else if (complete) "SESSION COMPLETE" else "FOCUS IN PROGRESS") {
        CalmCard {
            Text(failure ?: if (complete) "Well done. Take a breath before moving on." else "Nothing you need to rush back to.", style = MaterialTheme.typography.titleMedium)
            Text(if (failure != null) "Stopped" else if (complete) "Complete" else DurationMath.format(remaining), style = TextStyle(fontSize = 44.sp, fontWeight = FontWeight.Light, fontFeatureSettings = "tnum"), modifier = Modifier.fillMaxWidth().semantics { contentDescription = if (complete) "Session complete" else "Time remaining: ${DurationMath.format(remaining)}" })
            LinearProgressIndicator(progress = { if (session.totalMs <= 0) 1f else (1f - remaining.toFloat() / session.totalMs).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(2.dp))
            if (!complete) {
                val formatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()).withZone(ZoneId.systemDefault())
                if (vm.clock) Message("Now ${formatter.format(Instant.ofEpochMilli(now))}")
                Message("Ends at ${formatter.format(Instant.ofEpochMilli(now + remaining))}")
                Message("Your device credential is always required to unlock. ZenLock does not bypass it when this timer ends.")
            }
        }
        if (complete) Button(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Close") }
        if (!SessionNotifications.allowed(LocalContext.current) && !complete) Message("Status notification is hidden. Locking still works.")
        Button(onClick = { callSheet = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)) { Text("Call Anyone", style = MaterialTheme.typography.titleLarge) }
        Message("45 seconds to open the Phone app. Calls keep re-locking paused; it resumes 5 seconds after the call ends. Android may ask for your device credential.")
        AfterTimerTasksCard(vm, allowAdd = !complete)
        vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    if (callSheet) CallAnyoneSheet({ callSheet = false }) { number -> callSheet = false; onCall(number) }
}

@Composable private fun AfterTimerTasksCard(vm: FocusViewModel, allowAdd: Boolean, compact: Boolean = false) {
    var input by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    val phase by vm.repo.states.collectAsStateWithLifecycle()
    // The phase stream invalidates even when Compose skips unchanged parent arguments.
    // The synchronous deadline check also handles zero before deferred alarm cleanup.
    val state = if (vm.repo.remaining() <= 0) vm.repo.state() else phase
    val canAdd = allowAdd && AfterTimerTaskRules.canAdd(state)
    val canManage = AfterTimerTaskRules.canManage(state)
    LaunchedEffect(canAdd) { if (!canAdd) input = "" }
    fun add() { if (input.isNotBlank()) { vm.addTask(input); input = "" } }
    CalmCard {
        Text("After-Timer Tasks", style = MaterialTheme.typography.titleLarge)
        Message(if (canAdd) "Jot it down for later. Add-only until your timer ends." else "Your intentions, saved for when you're ready.")
        val shown = if (compact && !expanded) vm.tasks.take(3) else vm.tasks
        if (vm.tasks.isEmpty()) Message("Nothing to remember yet.")
        shown.forEach { task ->
            Column(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (canManage) Checkbox(task.done, { vm.checkTask(task.id, it) }, modifier = Modifier.semantics { contentDescription = "Mark ${task.text} done" })
                    Text("• ${task.text}", modifier = Modifier.weight(1f), textDecoration = if (task.done) androidx.compose.ui.text.style.TextDecoration.LineThrough else null)
                }
                if (canManage) TextButton(onClick = { vm.removeTask(task.id) }) { Text("Remove") }
            }
        }
        if (compact && vm.tasks.size > 3) TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Show less" else "Show all ${vm.tasks.size} tasks") }
        if (canAdd) {
            OutlinedTextField(input, { input = it.take(200) }, label = { Text("Add a task to do after timer...") }, singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { add() }), modifier = Modifier.fillMaxWidth())
            Button(onClick = { add() }, enabled = input.isNotBlank(), modifier = Modifier.heightIn(min = 48.dp)) { Text("Add") }
        }
        if (canManage && vm.tasks.isNotEmpty()) TextButton(onClick = vm::clearTasks) { Text("Clear All") }
    }
}

@Composable private fun CallAnyoneSheet(dismiss: () -> Unit, dial: (String) -> Unit) {
    var number by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = dismiss) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Call Anyone", style = MaterialTheme.typography.headlineMedium)
            Message("Dial a number directly — no unlock needed to type. Android may require your credential to open the Phone app. No call is placed automatically.")
            OutlinedTextField(number, onValueChange = { number = it }, readOnly = true, label = { Text("Phone number") }, modifier = Modifier.fillMaxWidth())
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("*", "0", "#")).forEach { keys ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    keys.forEach { key -> OutlinedButton(onClick = { if (number.length < 40) number += key }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text(key, fontSize = 22.sp) } }
                }
            }
            Row {
                TextButton(onClick = { if (number.isEmpty()) number = "+" }) { Text("+ prefix") }
                TextButton(onClick = { number = number.dropLast(1) }, enabled = number.isNotEmpty()) { Text("Backspace") }
                TextButton(onClick = { number = "" }, enabled = number.isNotEmpty()) { Text("Clear") }
            }
            Button(onClick = { dial(number) }, enabled = number.any(Char::isDigit), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Dial this number") }
            HorizontalDivider()
            OutlinedButton(onClick = { dial("") }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Open Phone App (Contacts / Recents)") }
            Message("Contacts and recents stay in your system Phone app. ZenLock never reads them. Android's emergency dialer remains available on the keyguard.")
        }
    }
}

@Composable private fun SchedulesScreen(vm: FocusViewModel, back: () -> Unit, requestExact: () -> Unit) {
    var editor by remember { mutableStateOf<FocusSchedule?>(null) }
    Page("Your rhythm", "RECURRING FOCUS", back) {
        Message("Daily or selected weekdays. When sessions overlap, only the later ending time wins. DST gaps shift forward; repeated hours run once, at the earlier offset.")
        if (!vm.alarms.exactAllowed()) CalmCard {
            Text("Schedules are not exact", style = MaterialTheme.typography.titleMedium)
            Message("Android can delay locks and deadline cleanup in Doze. Background start may be blocked. Enable exact alarms for reliable timing.")
            TextButton(onClick = requestExact) { Text("Allow exact alarms") }
        }
        Button(onClick = { editor = FocusSchedule((vm.schedules.maxOfOrNull { it.id } ?: 0) + 1, 21, 0, 1800000, (1..7).toSet()) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Add schedule") }
        if (vm.schedules.isEmpty()) CalmCard { Text("Leave room in your routine.", style = MaterialTheme.typography.titleLarge); Message("A quiet morning, a screen-free evening. Your next ritual starts here.") }
        vm.schedules.sortedBy { it.hour * 60 + it.minute }.forEach { s ->
            CalmCard {
                Text("%02d:%02d".format(s.hour, s.minute), style = MaterialTheme.typography.headlineMedium)
                Message("${dayLabels(s.days)} · ${DurationMath.format(s.durationMs)}")
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (s.enabled) "Enabled" else "Paused", Modifier.weight(1f)); Switch(s.enabled, { vm.saveSchedule(s.copy(enabled = it)) })
                }
                Row { TextButton(onClick = { editor = s }) { Text("Edit") }; TextButton(onClick = { vm.deleteSchedule(s) }) { Text("Delete") } }
            }
        }
        vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    editor?.let { initial -> ScheduleEditor(initial, { editor = null }) { saved ->
        vm.saveSchedule(saved); editor = null
        if (!vm.store.alarmPrompted && !vm.alarms.exactAllowed()) { vm.store.alarmPrompted = true; requestExact() }
    } }
}
private fun dayLabels(days: Set<Int>) = if (days.size == 7) "Every day" else days.sorted().joinToString(" · ") { DayOfWeek.of(it).getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()) }
@Composable private fun ScheduleEditor(initial: FocusSchedule, dismiss: () -> Unit, save: (FocusSchedule) -> Unit) {
    var hour by remember { mutableStateOf(initial.hour.toString()) }; var minute by remember { mutableStateOf(initial.minute.toString()) }
    var days by remember { mutableStateOf(initial.days) }
    var d by remember { mutableStateOf((initial.durationMs / 86400000).toString()) }
    var h by remember { mutableStateOf((initial.durationMs / 3600000 % 24).toString()) }
    var m by remember { mutableStateOf((initial.durationMs / 60000 % 60).toString()) }
    val duration = DurationMath.parse(d, h, m)
    val valid = hour.toIntOrNull() in 0..23 && minute.toIntOrNull() in 0..59 && days.isNotEmpty() && duration != null
    AlertDialog(onDismissRequest = dismiss, title = { Text("Schedule a little space") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NumericField(hour, { hour = it }, "Hour (0–23)"); NumericField(minute, { minute = it }, "Minute (0–59)")
            Text("Repeat on", style = MaterialTheme.typography.titleMedium)
            (1..7).forEach { day ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { days = if (day in days) days - day else days + day }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(day in days, null)
                    Text(DayOfWeek.of(day).getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault()), Modifier.padding(start = 12.dp))
                }
            }
            Text("Duration", style = MaterialTheme.typography.titleMedium)
            DurationInputs(d, h, m, { d = it }, { h = it }, { m = it })
            if (!valid) Text("Enter a valid time, at least one weekday, and a valid duration.", color = MaterialTheme.colorScheme.error)
        }
    }, confirmButton = { TextButton(onClick = { if (valid) save(initial.copy(hour = hour.toInt(), minute = minute.toInt(), days = days, durationMs = duration!!)) }, enabled = valid) { Text("Save schedule") } }, dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } })
}

@Composable private fun SettingsScreen(vm: FocusViewModel, back: () -> Unit, admin: () -> Unit, notifications: () -> Unit, exact: () -> Unit, notificationSettings: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    Page("A quieter setup", "SETTINGS", back) {
        CalmCard {
            Text("Appearance", style = MaterialTheme.typography.titleLarge)
            listOf("System", "Light", "Dark").forEach { mode ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { vm.updateTheme(mode) }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(vm.theme == mode, onClick = null); Text(mode, Modifier.padding(start = 12.dp))
                }
            }
        }
        CalmCard {
            ToggleRow("Show current time on lock screen", vm.clock, vm::updateClock)
            ToggleRow("Subtle haptic feedback", vm.haptics, vm::updateHaptics)
        }
        CalmCard {
            Text("System access", style = MaterialTheme.typography.titleLarge)
            Text("Device Administrator · ${if (vm.controller.isAdminActive()) "Active" else "Not enabled"}")
            TextButton(onClick = admin) { Text("Device Administrator settings") }
            Text("Notifications · ${if (SessionNotifications.allowed(LocalContext.current)) "Allowed" else "Hidden"}")
            TextButton(onClick = if (SessionNotifications.allowed(LocalContext.current)) notificationSettings else notifications) { Text("Notification settings") }
            Text("Exact alarms · ${if (vm.alarms.exactAllowed()) "Allowed" else "Not allowed"}")
            TextButton(onClick = exact, enabled = Build.VERSION.SDK_INT >= 31) { Text("Exact alarm settings") }
        }
        CalmCard {
            Text("Your device, your choice", style = MaterialTheme.typography.titleLarge)
            Message("Outside an active session, deactivate the administrator before uninstalling ZenLock. Force-stop, safe mode, OEM battery controls, or manual revocation can interrupt enforcement.")
            OutlinedButton(onClick = { confirm = true }, enabled = vm.repo.remaining() <= 0 && vm.controller.isAdminActive()) { Text("Deactivate Device Admin (to Uninstall)") }
        }
        CalmCard {
            Text("Offline. Always.", style = MaterialTheme.typography.titleLarge)
            Message("100% offline, zero network permissions. No accounts, ads, tracking, analytics, or cloud backup. Schedules, preferences, and focus tasks are stored only on this device. Device-protected local storage supports reboot recovery; avoid sensitive task content.")
            Message("ZenLock 1.1.0 · Made for moments that matter.")
        }
        vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Deactivate Device Administrator?") }, text = { Text("You can uninstall ZenLock afterward. Enable it again before starting another focus session.") }, confirmButton = { TextButton(onClick = { vm.deactivate(); confirm = false }) { Text("Deactivate") } }, dismissButton = { TextButton(onClick = { confirm = false }) { Text("Keep enabled") } })
}
@Composable private fun ToggleRow(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).padding(end = 12.dp)); Switch(checked, change)
    }
}
