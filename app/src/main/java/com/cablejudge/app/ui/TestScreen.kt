package com.cablejudge.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cablejudge.app.TestState
import com.cablejudge.app.battery.BatteryStatus
import com.cablejudge.app.battery.ChargeStatus
import com.cablejudge.app.battery.Heat
import com.cablejudge.app.battery.PlugType
import com.cablejudge.app.judge.Grade
import com.cablejudge.app.judge.Judge
import com.cablejudge.app.ui.theme.CableJudgeTheme

@Composable
fun TestScreen(
    battery: BatteryStatus,
    test: TestState,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onSave: (name: String) -> Unit,
    onShare: (name: String, result: TestState.Done) -> Unit,
    alarmOn: Boolean = false,
    onAlarmChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (test is TestState.Running) KeepScreenOn()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Cable Judge", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        LiveCard(battery)
        battery.temperatureC?.let {
            TemperatureCard(it)
            HeatAlarmCard(alarmOn, onAlarmChange)
        }
        Warnings(battery)

        when (test) {
            TestState.Idle -> IdleSection(battery, onStart)
            is TestState.Running -> RunningSection(test, onCancel)
            is TestState.Done -> ResultSection(test, onSave, onShare, onRetest = onStart)
            is TestState.Failed -> FailedSection(test, onRetry = onStart)
        }
    }
}

@Composable
private fun LiveCard(battery: BatteryStatus) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Right now", style = MaterialTheme.typography.labelLarge)
            if (battery.plug == null) {
                Text("Not plugged in", style = MaterialTheme.typography.titleLarge)
                Text("Plug in a charger and the cable you want to judge.")
            } else {
                val watts = battery.watts
                Text(
                    text = if (watts != null) "%.1f W".format(watts) else "Not charging",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                )
                val details = buildList {
                    add(battery.plug.label)
                    if (battery.levelPercent >= 0) add("battery ${battery.levelPercent}%")
                    if (battery.currentMa != null && battery.status == ChargeStatus.CHARGING) {
                        add("${battery.currentMa} mA at %.2f V".format(battery.voltageMv / 1000.0))
                    }
                }
                Text(details.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun Warnings(battery: BatteryStatus) {
    val warnings = buildList {
        if (battery.currentMa == null) add("This phone doesn't report charging current, so it can't measure cables.")
        if (battery.plug != null && battery.levelPercent >= 75) {
            add("Battery is above 75%. Phones slow down charging when nearly full, so cables will score lower than they deserve.")
        }
        if (battery.plug == PlugType.WIRELESS) add("You're on wireless charging, so this measures the pad, not a cable.")
        if (battery.heat == Heat.HOT) {
            add("The battery is hot. Phones charge slower when hot, so let it cool down before judging a cable.")
        }
    }
    warnings.forEach { warning ->
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("⚠️ $warning", Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onTertiaryContainer)
        }
    }
}

@Composable
private fun IdleSection(battery: BatteryStatus, onStart: () -> Unit) {
    Button(
        onClick = onStart,
        enabled = battery.plug != null && battery.currentMa != null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Judge this cable")
    }
    Text(
        "For a fair fight: use the same charger for every cable, keep this screen open, " +
            "and leave the phone alone for the ${Judge.TEST_SECONDS}-second test.",
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun RunningSection(test: TestState.Running, onCancel: () -> Unit) {
    val progress = 1f - test.secondsLeft / Judge.TEST_SECONDS.toFloat()
    Text("Judging… ${test.secondsLeft}s left", style = MaterialTheme.typography.titleMedium)
    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
    val current = Judge.summarize(test.samples)
    Text(
        if (current != null) "So far: %.1f W".format(current) else "Warming up…",
        style = MaterialTheme.typography.bodyMedium,
    )
    OutlinedButton(onClick = onCancel) { Text("Cancel") }
}

@Composable
private fun ResultSection(
    result: TestState.Done,
    onSave: (String) -> Unit,
    onShare: (String, TestState.Done) -> Unit,
    onRetest: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GradeBadge(result.grade, size = 96.dp)
            Text("%.1f W".format(result.watts), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(result.grade.verdict, style = MaterialTheme.typography.bodyLarge)
        }
    }

    OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Name this cable") },
        placeholder = { Text("Blue one from the drawer") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { onSave(name) }) { Text("Save") }
        OutlinedButton(onClick = { onShare(name, result) }) { Text("Share") }
        TextButton(onClick = onRetest) { Text("Test again") }
    }
}

@Composable
private fun FailedSection(test: TestState.Failed, onRetry: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(test.reason, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onErrorContainer)
    }
    Button(onClick = onRetry) { Text("Try again") }
}

/** Stops the screen from sleeping while this is on screen (Android lowers charging when the screen changes state). */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

// ---------- Previews: open this file in Android Studio and pick "Split" view to see them ----------

private val previewBattery = BatteryStatus(PlugType.AC, ChargeStatus.CHARGING, 54, 4100, 2300, temperatureC = 31.4)

@Preview(showBackground = true)
@Composable
private fun IdlePreview() {
    CableJudgeTheme { TestScreen(previewBattery, TestState.Idle, {}, {}, {}, { _, _ -> }) }
}

@Preview(showBackground = true)
@Composable
private fun ResultPreview() {
    CableJudgeTheme { TestScreen(previewBattery, TestState.Done(3.1, Grade.D), {}, {}, {}, { _, _ -> }) }
}
