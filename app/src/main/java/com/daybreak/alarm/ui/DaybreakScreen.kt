package com.daybreak.alarm.ui

import android.app.Activity
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import com.daybreak.alarm.data.AlarmRepository
import com.daybreak.alarm.model.AlarmSchedule
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

@Composable
fun DaybreakScreen(repository: AlarmRepository, activity: Activity) {
    val alarms by repository.alarms.collectAsState()
    val sync by repository.sync.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var editor by remember { mutableStateOf<AlarmSchedule?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showAuth by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        scope.launch { snackbar.showSnackbar(if (granted) "Notifications are ready" else "Enable notifications in Android settings") }
    }
    LaunchedEffect(Unit) { while (true) { now = LocalDateTime.now(); kotlinx.coroutines.delay(1_000) } }

    val nextAlarm = remember(alarms, now.minute, now.hour, now.dayOfYear) {
        alarms.filter { it.enabled }.mapNotNull { alarm -> alarm.nextEpochMillis(now)?.let { alarm to it } }.minByOrNull { it.second }
    }
    val is24Hour = android.text.format.DateFormat.is24HourFormat(context)
    val timePattern = if (is24Hour) "HH:mm" else "h:mm"

    Scaffold(containerColor = MaterialTheme.colorScheme.background, snackbarHost = { SnackbarHost(snackbar) }) { insets ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(insets).padding(horizontal = 22.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 19.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(17.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFFEAF0E8)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.WbSunny, null, tint = Color(0xFF587660), modifier = Modifier.size(21.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("daybreak", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.7).sp)
                    Text(".", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { showSettings = true }) { Icon(Icons.Rounded.Settings, "Preferences", tint = Color(0xFF7D857C)) }
                }
            }
            item {
                Column(Modifier.padding(top = 11.dp, bottom = 2.dp)) {
                    Text(DateTimeFormatter.ofPattern("EEEE, MMMM d").format(now), color = Color(0xFF81877F), fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("A softer start,\nfor every day.", fontFamily = FontFamily.Serif, fontSize = 32.sp, lineHeight = 37.sp, letterSpacing = (-0.8).sp, color = Color(0xFF29362E))
                    Spacer(Modifier.height(7.dp))
                    Text(DateTimeFormatter.ofPattern(timePattern).format(now), fontFamily = FontFamily.Serif, fontSize = 21.sp, color = Color(0xFF788875))
                }
            }
            item {
                NextAlarmCard(nextAlarm, now, is24Hour)
            }
            item {
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 4.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("YOUR ROUTINE", fontSize = 10.sp, letterSpacing = 1.7.sp, color = Color(0xFF969D92), fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(5.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Alarms", fontFamily = FontFamily.Serif, fontSize = 25.sp, color = Color(0xFF29342D))
                            Spacer(Modifier.width(8.dp))
                            Surface(shape = CircleShape, color = Color(0xFFEBEEE8)) { Text("${alarms.size}", Modifier.padding(horizontal = 8.dp, vertical = 3.dp), color = Color(0xFF737C72), fontSize = 11.sp) }
                        }
                    }
                    Button(onClick = { editor = null; errorText = null; showEditor = true }, shape = RoundedCornerShape(12.dp), contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(4.dp)); Text("New alarm", fontSize = 12.sp)
                    }
                }
            }
            if (alarms.isEmpty()) {
                item { EmptyAlarms(onAdd = { editor = null; showEditor = true }) }
            } else {
                items(alarms.sortedWith(compareBy<AlarmSchedule>({ it.hour }, { it.minute }, { it.label })), key = { it.id }) { alarm ->
                    AlarmCard(alarm, is24Hour, onClick = { editor = alarm; errorText = null; showEditor = true }, onToggle = { repository.setEnabled(alarm.id, it) })
                }
            }
            item { SyncCard(sync.configured, sync.signedInAs, sync.message, onClick = {
                if (!sync.configured) showSettings = true
                else if (sync.signedInAs == null) showAuth = true
                else repository.signOut()
            }, busy = busy) }
            item { PermissionCard(onNotifications = {
                if (Build.VERSION.SDK_INT >= 33) permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                else scope.launch { snackbar.showSnackbar("Notifications are controlled in Android settings") }
            }, onFullScreen = {
                if (Build.VERSION.SDK_INT >= 34) context.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).setData(android.net.Uri.parse("package:${context.packageName}")))
                else scope.launch { snackbar.showSnackbar("Full-screen alarms use Android's alarm notification") }
            }) }
            item { Text("PRIVATE BY DESIGN  ·  ALARMS STAY ON THIS PHONE", modifier = Modifier.fillMaxWidth().padding(top = 5.dp), color = Color(0xFFA1A79E), fontSize = 9.sp, letterSpacing = 1.sp) }
        }
    }

    if (errorText != null) AlertDialog(
        onDismissRequest = { errorText = null },
        title = { Text("Couldn't finish that") },
        text = { Text(errorText.orEmpty()) },
        confirmButton = { TextButton(onClick = { errorText = null }) { Text("OK") } },
    )

    if (showEditor) AlarmEditor(
        initial = editor,
        onDismiss = { showEditor = false },
        onSave = { alarm ->
            if (alarms.size >= 100 && editor == null) { errorText = "You can add up to 100 alarms."; showEditor = false }
            else { repository.upsert(alarm); showEditor = false }
        },
        onDelete = { id -> repository.delete(id); showEditor = false },
    )
    if (showSettings) PreferencesDialog(onDismiss = { showSettings = false }, syncText = sync.message)
    if (showAuth) AuthDialog(repository, activity, onDismiss = { showAuth = false }, onSignedIn = { showAuth = false }, onError = { errorText = it })
}

@Composable
private fun AuthDialog(
    repository: AlarmRepository,
    activity: Activity,
    onDismiss: () -> Unit,
    onSignedIn: () -> Unit,
    onError: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var method by remember { mutableStateOf("Email") }
    var createAccount by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var phoneMessage by remember { mutableStateOf<String?>(null) }

    fun report(error: Throwable) {
        busy = false
        onError("Sign-in could not be completed. Check your details and connection, then try again.")
    }
    fun acceptPhoneCredential(credential: PhoneAuthCredential) {
        scope.launch {
            busy = true
            runCatching { repository.completePhoneSignIn(credential) }
                .onSuccess { busy = false; onSignedIn() }
                .onFailure { report(it) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sync your alarms", fontFamily = FontFamily.Serif, fontSize = 24.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Google", "Email", "Phone").forEach { option ->
                        FilterChip(selected = method == option, onClick = { method = option }, label = { Text(option, fontSize = 11.sp) })
                    }
                }
                when (method) {
                    "Google" -> {
                        Text("Continue with your Google account to sync alarms across your devices.", color = Color(0xFF737C72), fontSize = 12.sp)
                        Button(enabled = !busy, onClick = {
                            busy = true
                            scope.launch {
                                runCatching { repository.signIn(activity) }
                                    .onSuccess { busy = false; onSignedIn() }
                                    .onFailure { report(it) }
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Please wait…" else "Continue with Google") }
                    }
                    "Email" -> {
                        OutlinedTextField(email, { email = it.take(254) }, label = { Text("Email") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(password, { password = it.take(128) }, label = { Text("Password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
                        Text("No email code is sent. Use an address you can recover if you forget your password.", color = Color(0xFF737C72), fontSize = 10.sp)
                        Button(enabled = !busy && email.isNotBlank() && password.isNotBlank(), onClick = {
                            if (AlarmRepository.isDisposableEmail(email)) {
                                onError("Temporary email services aren't supported. Use a regular email address.")
                                return@Button
                            }
                            busy = true
                            scope.launch {
                                runCatching { if (createAccount) repository.createEmailAccount(email, password) else repository.signInWithEmail(email, password) }
                                    .onSuccess { busy = false; onSignedIn() }
                                    .onFailure { report(it) }
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Please wait…" else if (createAccount) "Create account" else "Sign in") }
                        TextButton(onClick = { createAccount = !createAccount }) { Text(if (createAccount) "Already have an account? Sign in" else "New here? Create an account") }
                    }
                    else -> {
                        Text("Phone sign-in is not enabled for this Firebase project yet. Firebase requires a billing account for SMS, and charges per message. Email sign-in is available without SMS billing.", color = Color(0xFF8A6B42), fontSize = 10.sp)
                        if (verificationId == null) {
                            OutlinedTextField(phone, { phone = it.take(20) }, label = { Text("Phone number") }, placeholder = { Text("+61 400 000 000") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                            Text("Use international format, including country code. Firebase sends an SMS code; carrier charges may apply.", color = Color(0xFF737C72), fontSize = 10.sp)
                            Button(enabled = !busy && phone.startsWith("+") && phone.length >= 8, onClick = {
                                busy = true; phoneMessage = null
                                repository.startPhoneSignIn(activity, phone,
                                    onCodeSent = { id, _ -> verificationId = id; busy = false; phoneMessage = "Code sent. Enter it below." },
                                    onCompleted = { acceptPhoneCredential(it) },
                                    onFailure = {
                                        busy = false
                                        phoneMessage = if (it is com.google.firebase.auth.FirebaseAuthException && it.errorCode == "ERROR_OPERATION_NOT_ALLOWED")
                                            "Phone sign-in is currently disabled in Firebase. It needs a billing account and SMS is charged per message."
                                        else "Couldn't send an SMS code. Check the number and try again."
                                    },
                                )
                            }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Sending…" else "Send SMS code") }
                        } else {
                            Text("Enter the code sent to $phone", color = Color(0xFF737C72), fontSize = 12.sp)
                            OutlinedTextField(code, { code = it.filter(Char::isDigit).take(6) }, label = { Text("6-digit code") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
                            Button(enabled = !busy && code.length == 6, onClick = {
                                busy = true
                                scope.launch {
                                    runCatching { repository.confirmPhoneCode(verificationId.orEmpty(), code) }
                                        .onSuccess { busy = false; onSignedIn() }
                                        .onFailure { report(it) }
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Verifying…" else "Verify and sign in") }
                            TextButton(onClick = { verificationId = null; code = "" }) { Text("Change number") }
                        }
                        phoneMessage?.let { Text(it, color = Color(0xFF62806A), fontSize = 11.sp) }
                    }
                }
                if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun NextAlarmCard(next: Pair<AlarmSchedule, Long>?, now: LocalDateTime, is24Hour: Boolean) {
    val dark = Color(0xFF34483D)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(dark).padding(horizontal = 20.dp, vertical = 19.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(24.dp).clip(CircleShape).background(Color(0x22FFFFFF)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.WbSunny, null, tint = Color(0xFFE9CB94), modifier = Modifier.size(15.dp)) }
                Spacer(Modifier.width(8.dp)); Text("UP NEXT", color = Color(0xFFC6D1C2), fontSize = 9.sp, letterSpacing = 1.5.sp)
            }
            Spacer(Modifier.height(13.dp))
            Text(next?.first?.label?.ifBlank { "Alarm" } ?: "Make tomorrow yours", color = Color(0xFFF8F6EE), fontFamily = FontFamily.Serif, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            val detail = next?.let { pair ->
                val date = java.time.Instant.ofEpochMilli(pair.second).atZone(java.time.ZoneId.systemDefault())
                "${date.format(DateTimeFormatter.ofPattern("EEEE"))}  ·  ${pair.first.repeatText}"
            } ?: "Set a one-time alarm or make a weekly rhythm"
            Text(detail, color = Color(0xFFC4D0C5), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(next?.let { formatClock(it.first, is24Hour) } ?: "—:—", color = Color(0xFFF8F6EE), fontFamily = FontFamily.Serif, fontSize = 32.sp, letterSpacing = (-1.5).sp)
            Text(next?.let { "in ${untilText(Duration.between(now, LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(it.second), java.time.ZoneId.systemDefault())))}" } ?: "No alarm set", color = Color(0xFFC1CEBF), fontSize = 10.sp)
        }
    }
}

@Composable
private fun AlarmCard(alarm: AlarmSchedule, is24Hour: Boolean, onClick: () -> Unit, onToggle: (Boolean) -> Unit) {
    Card(onClick = onClick, shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFFCFCFA)), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE7E9E3))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(formatClock(alarm, is24Hour), fontFamily = FontFamily.Serif, fontSize = 31.sp, color = if (alarm.enabled) Color(0xFF29342D) else Color(0xFF9BA198), letterSpacing = (-1.2).sp)
                    if (!is24Hour) { Spacer(Modifier.width(5.dp)); Text(alarm.period, color = Color(0xFF7B8979), fontSize = 11.sp, modifier = Modifier.padding(bottom = 5.dp)) }
                }
                Spacer(Modifier.height(2.dp))
                Text(alarm.label.ifBlank { "Alarm" }, color = Color(0xFF465148), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text("${alarm.repeatText}  ·  ${alarm.tone}  ·  ${alarm.snoozeMinutes} min snooze", color = Color(0xFF899087), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Switch(checked = alarm.enabled, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun EmptyAlarms(onAdd: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFFFCFCFA)).padding(vertical = 25.dp, horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(50.dp).clip(CircleShape).background(Color(0xFFEDF1E9)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.WbSunny, null, tint = Color(0xFF72866E), modifier = Modifier.size(24.dp)) }
        Spacer(Modifier.height(12.dp))
        Text("Your mornings, on your time.", fontFamily = FontFamily.Serif, fontSize = 18.sp)
        Spacer(Modifier.height(5.dp))
        Text("Start with one alarm. Make it yours.", color = Color(0xFF8D938A), fontSize = 11.sp)
        Spacer(Modifier.height(9.dp))
        TextButton(onClick = onAdd) { Text("Create your first alarm", fontSize = 12.sp) }
    }
}

@Composable
private fun SyncCard(configured: Boolean, email: String?, message: String, onClick: () -> Unit, busy: Boolean) {
    Card(shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFEEF2EB))) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(Color.White), contentAlignment = Alignment.Center) { Icon(if (email == null) Icons.Rounded.Shield else Icons.Rounded.CloudDone, null, tint = Color(0xFF64816A), modifier = Modifier.size(18.dp)) }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(if (!configured) "Sync across devices" else email ?: "Sync across devices", color = Color(0xFF34443A), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp)); Text(message, color = Color(0xFF7B867A), fontSize = 10.sp)
            }
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            else Text(if (!configured) "SET UP" else if (email == null) "SIGN IN" else "SIGN OUT", color = Color(0xFF64816A), fontSize = 9.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PermissionCard(onNotifications: () -> Unit, onFullScreen: () -> Unit) {
    val context = LocalContext.current
    val notificationsOk = Build.VERSION.SDK_INT < 33 || NotificationManagerCompat.from(context).areNotificationsEnabled()
    val fullscreenOk = Build.VERSION.SDK_INT < 34 || context.getSystemService(android.app.NotificationManager::class.java).canUseFullScreenIntent()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!notificationsOk) PermissionRow("Allow alarm notifications", "Needed so Android can show the ringing screen", Icons.Rounded.NotificationsActive, onNotifications)
        if (!fullscreenOk) PermissionRow("Allow full-screen alarm", "Lets a ringing alarm wake the screen", Icons.Rounded.Alarm, onFullScreen)
    }
}

@Composable
private fun PermissionRow(title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Card(onClick = onClick, shape = RoundedCornerShape(13.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E9))) {
        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Color(0xFF9E8155), modifier = Modifier.size(20.dp)); Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) { Text(title, fontSize = 11.sp, fontWeight = FontWeight.SemiBold); Text(detail, color = Color(0xFF8C877B), fontSize = 9.sp) }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = Color(0xFF9E8155), modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
private fun AlarmEditor(initial: AlarmSchedule?, onDismiss: () -> Unit, onSave: (AlarmSchedule) -> Unit, onDelete: (String) -> Unit) {
    val context = LocalContext.current
    var hour by remember(initial?.id) { mutableStateOf(initial?.hour ?: 7) }
    var minute by remember(initial?.id) { mutableStateOf(initial?.minute ?: 0) }
    var label by remember(initial?.id) { mutableStateOf(initial?.label ?: "Wake up") }
    var days by remember(initial?.id) { mutableStateOf(initial?.days?.toSet() ?: emptySet()) }
    var tone by remember(initial?.id) { mutableStateOf(initial?.tone ?: "Dawn") }
    var snooze by remember(initial?.id) { mutableStateOf(initial?.snoozeMinutes ?: 9) }
    var vibrate by remember(initial?.id) { mutableStateOf(initial?.vibrate ?: true) }
    var gentleRise by remember(initial?.id) { mutableStateOf(initial?.gentleRise ?: true) }
    var toneMenu by remember { mutableStateOf(false) }
    var snoozeMenu by remember { mutableStateOf(false) }
    val timePattern = if (android.text.format.DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "A new beginning" else "Edit alarm", fontFamily = FontFamily.Serif, fontSize = 24.sp) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.height(450.dp)) {
                item {
                    Surface(onClick = {
                        TimePickerDialog(context, { _, h, m -> hour = h; minute = m }, hour, minute, android.text.format.DateFormat.is24HourFormat(context)).show()
                    }, shape = RoundedCornerShape(13.dp), color = Color(0xFFEEF2EB)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Schedule, null, tint = Color(0xFF62806A)); Spacer(Modifier.width(10.dp))
                            Text(LocalTime.of(hour, minute).format(DateTimeFormatter.ofPattern(timePattern)), fontFamily = FontFamily.Serif, fontSize = 29.sp, color = Color(0xFF35463A))
                            Spacer(Modifier.weight(1f)); Text("CHANGE", fontSize = 9.sp, letterSpacing = 1.sp, color = Color(0xFF67806A))
                        }
                    }
                }
                item { OutlinedTextField(value = label, onValueChange = { label = it.take(64) }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item {
                    Column {
                        Text("REPEAT", color = Color(0xFF899087), fontWeight = FontWeight.SemiBold, fontSize = 9.sp, letterSpacing = 1.2.sp)
                        Spacer(Modifier.height(4.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            AlarmSchedule.DAY_ORDER.forEach { (day, short) ->
                                FilterChip(selected = day in days, onClick = { days = if (day in days) days - day else days + day }, label = { Text(short, fontSize = 10.sp) })
                            }
                        }
                        Text(if (days.isEmpty()) "One time" else repeatLabel(days), color = Color(0xFF92988F), fontSize = 10.sp)
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(Modifier.weight(1f)) {
                            OptionButton("Sound", tone, Icons.Rounded.NotificationsActive) { toneMenu = true }
                            DropdownMenu(expanded = toneMenu, onDismissRequest = { toneMenu = false }) {
                                listOf("Dawn", "Soft chime", "Birdsong").forEach { value -> DropdownMenuItem(text = { Text(value) }, onClick = { tone = value; toneMenu = false }) }
                            }
                        }
                        Box(Modifier.weight(1f)) {
                            OptionButton("Snooze", "$snooze min", Icons.Rounded.Snooze) { snoozeMenu = true }
                            DropdownMenu(expanded = snoozeMenu, onDismissRequest = { snoozeMenu = false }) {
                                listOf(5, 9, 10, 15).forEach { value -> DropdownMenuItem(text = { Text("$value minutes") }, onClick = { snooze = value; snoozeMenu = false }) }
                            }
                        }
                    }
                }
                item { SwitchRow("Vibration", "Add a gentle vibration", Icons.Rounded.Vibration, vibrate) { vibrate = it } }
                item { SwitchRow("Gentle rise", "Fade the alarm volume in", Icons.Rounded.WbSunny, gentleRise) { gentleRise = it } }
            }
        },
        confirmButton = { Button(onClick = { onSave(AlarmSchedule(id = initial?.id ?: UUID.randomUUID().toString(), hour = hour, minute = minute, label = label, days = days.toList().sorted(), enabled = initial?.enabled ?: true, tone = tone, snoozeMinutes = snooze, vibrate = vibrate, gentleRise = gentleRise)) }) { Icon(Icons.Rounded.Check, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(4.dp)); Text("Save alarm") } },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (initial != null) TextButton(onClick = { onDelete(initial.id) }) { Text("Delete", color = Color(0xFFA3554F)) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun OptionButton(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(11.dp), color = Color(0xFFF1F3EE)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Color(0xFF738373), modifier = Modifier.size(16.dp)); Spacer(Modifier.width(7.dp))
            Column(Modifier.weight(1f)) { Text(label.uppercase(), fontSize = 8.sp, letterSpacing = 1.sp, color = Color(0xFF90978D)); Text(value, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            Icon(Icons.Rounded.ArrowDropDown, null, tint = Color(0xFF899087), modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun SwitchRow(title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Icon(icon, null, tint = Color(0xFF738373), modifier = Modifier.size(18.dp)); Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) { Text(title, fontSize = 11.sp, fontWeight = FontWeight.Medium); Text(detail, color = Color(0xFF90978D), fontSize = 9.sp) }
        Switch(checked, onChange)
    }
}

@Composable
private fun PreferencesDialog(onDismiss: () -> Unit, syncText: String) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Preferences", fontFamily = FontFamily.Serif, fontSize = 24.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                Text("Daybreak works offline. Alarm schedules are saved on this phone and restored after restart.", fontSize = 12.sp, color = Color(0xFF737C72))
                Text(syncText, fontSize = 11.sp, color = Color(0xFF737C72))
                Text("Alarms use Android's exact alarm service. Notification and full-screen access let the phone show the ringing screen.", fontSize = 11.sp, color = Color(0xFF737C72))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

private fun formatClock(alarm: AlarmSchedule, is24Hour: Boolean): String = LocalTime.of(alarm.hour, alarm.minute).format(DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm"))
private fun untilText(duration: Duration): String {
    val minutes = duration.toMinutes().coerceAtLeast(1)
    return when {
        minutes >= 1440 -> "${minutes / 1440}d ${(minutes % 1440) / 60}h"
        minutes >= 60 -> "${minutes / 60}h ${minutes % 60}m"
        else -> "${minutes}m"
    }
}
private fun repeatLabel(days: Set<Int>): String = when {
    days.size == 7 -> "Every day"
    days == setOf(2, 3, 4, 5, 6) -> "Weekdays"
    days == setOf(1, 7) -> "Weekends"
    else -> AlarmSchedule.DAY_ORDER.filter { it.first in days }.joinToString(" · ") { it.second }
}
