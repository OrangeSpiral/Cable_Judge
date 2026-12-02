package com.cablejudge.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cablejudge.app.CableJudgeViewModel
import com.cablejudge.app.TestState
import com.cablejudge.app.alarm.HeatAlarm

/** The whole app: two tabs (Test and My cables) under a bottom bar. */
@Composable
fun CableJudgeApp(vm: CableJudgeViewModel = viewModel()) {
    val battery by vm.battery.collectAsStateWithLifecycle()
    val test by vm.test.collectAsStateWithLifecycle()
    val cables by vm.cables.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current
    var alarmOn by remember { mutableStateOf(HeatAlarm.isEnabled(context)) }
    LaunchedEffect(Unit) { HeatAlarm.setUpNotifications(context) }

    // Android 13+ asks the user before an app may show notifications. The alarm is useless without them.
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            HeatAlarm.start(context)
            alarmOn = true
        } else {
            Toast.makeText(context, "Allow notifications for Cable Judge in Settings so the heat alarm can warn you.", Toast.LENGTH_LONG).show()
        }
    }
    val onAlarmChange: (Boolean) -> Unit = { on ->
        val needsPermission = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        when {
            !on -> {
                HeatAlarm.stop(context)
                alarmOn = false
            }
            needsPermission -> askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> {
                HeatAlarm.start(context)
                alarmOn = true
            }
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Text("⚡") },
                    label = { Text("Test") },
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Text("🔌") },
                    label = { Text("My cables (${cables.size})") },
                )
            }
        },
    ) { padding ->
        when (tab) {
            0 -> TestScreen(
                battery = battery,
                test = test,
                onStart = vm::startTest,
                onCancel = vm::cancelTest,
                onSave = { name ->
                    vm.saveResult(name)
                    tab = 1
                },
                onShare = { name, result -> shareResult(context, name, result) },
                alarmOn = alarmOn,
                onAlarmChange = onAlarmChange,
                modifier = Modifier.padding(padding),
            )
            else -> CablesScreen(
                cables = cables,
                onDelete = vm::deleteCable,
                modifier = Modifier.padding(padding),
            )
        }
    }
}

private fun shareResult(context: Context, name: String, result: TestState.Done) {
    val cable = name.trim().ifEmpty { "My cable" }
    val text = "$cable scored ${result.grade.name} on Cable Judge: %.1f W. ${result.grade.verdict}".format(result.watts)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, "Share result"))
}
