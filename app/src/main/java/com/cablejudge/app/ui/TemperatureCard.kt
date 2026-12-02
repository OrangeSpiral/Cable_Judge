package com.cablejudge.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cablejudge.app.alarm.HeatAlarm
import com.cablejudge.app.battery.Heat
import com.cablejudge.app.ui.theme.CableJudgeTheme

/** The bar runs from 20 °C (empty) to 50 °C (full). */
private const val BAR_MIN_C = 20.0
private const val BAR_MAX_C = 50.0

fun heatColor(heat: Heat): Color = when (heat) {
    Heat.COOL -> Color(0xFF2E7D32)
    Heat.WARM -> Color(0xFFF9A825)
    Heat.HOT -> Color(0xFFC62828)
}

@Composable
fun TemperatureCard(celsius: Double) {
    val heat = Heat.of(celsius)
    val color = heatColor(heat)
    val progress = ((celsius - BAR_MIN_C) / (BAR_MAX_C - BAR_MIN_C)).toFloat().coerceIn(0f, 1f)

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Battery temperature", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("%.1f °C".format(celsius), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(heat.label, style = MaterialTheme.typography.titleMedium, color = color)
            }
            LinearProgressIndicator(
                progress = { progress },
                color = color,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp),
            )
        }
    }
}

/** On/off switch for the background heat alarm. */
@Composable
fun HeatAlarmCard(on: Boolean, onChange: (Boolean) -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Heat alarm", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Alert me when the battery hits %.0f °C while charging, even with the app closed. Checks every %d minutes."
                        .format(HeatAlarm.ALARM_AT, HeatAlarm.CHECK_EVERY_MINUTES),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Switch(checked = on, onCheckedChange = onChange)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TemperatureCardPreview() {
    CableJudgeTheme {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TemperatureCard(29.5)
            TemperatureCard(37.2)
            TemperatureCard(42.8)
            HeatAlarmCard(on = true, onChange = {})
        }
    }
}
