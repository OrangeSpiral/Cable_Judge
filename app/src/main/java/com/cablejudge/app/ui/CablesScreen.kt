package com.cablejudge.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cablejudge.app.data.SavedCable
import com.cablejudge.app.judge.Grade
import com.cablejudge.app.ui.theme.CableJudgeTheme
import java.text.DateFormat
import java.util.Date

@Composable
fun CablesScreen(
    cables: List<SavedCable>,
    onDelete: (id: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (cables.isEmpty()) {
        Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(
                "No cables judged yet.\nTest one on the Test tab and save it.",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        return
    }

    var pendingDelete by remember { mutableStateOf<SavedCable?>(null) }
    val ranked = cables.sortedByDescending { it.watts }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text("My cables", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Fastest first", style = MaterialTheme.typography.bodyMedium)
        }
        itemsIndexed(ranked, key = { _, cable -> cable.id }) { index, cable ->
            CableRow(
                rank = index + 1,
                cable = cable,
                isSlowest = ranked.size > 1 && index == ranked.lastIndex,
                onDelete = { pendingDelete = cable },
            )
        }
    }

    pendingDelete?.let { cable ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete \"${cable.name}\"?") },
            text = { Text("Its test result will be removed.") },
            confirmButton = {
                TextButton(onClick = { onDelete(cable.id); pendingDelete = null }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Keep") }
            },
        )
    }
}

@Composable
private fun CableRow(rank: Int, cable: SavedCable, isSlowest: Boolean, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("#$rank", style = MaterialTheme.typography.titleMedium)
            GradeBadge(cable.grade)
            Column(Modifier.weight(1f)) {
                Text(cable.name, style = MaterialTheme.typography.titleMedium)
                val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(cable.testedAt))
                Text("%.1f W · %s".format(cable.watts, date), style = MaterialTheme.typography.bodySmall)
                if (isSlowest) {
                    Text("🐢 The slow one", style = MaterialTheme.typography.labelMedium, color = gradeColor(Grade.F))
                }
            }
            TextButton(onClick = onDelete) { Text("Delete") }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CablesPreview() {
    val now = System.currentTimeMillis()
    CableJudgeTheme {
        CablesScreen(
            listOf(
                SavedCable(1, "Anker braided", 19.4, Grade.S, now),
                SavedCable(2, "Blue one from the drawer", 2.6, Grade.D, now),
                SavedCable(3, "Phone box cable", 11.2, Grade.B, now),
            ),
            onDelete = {},
        )
    }
}
