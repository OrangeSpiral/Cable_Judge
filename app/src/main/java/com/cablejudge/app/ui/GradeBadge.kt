package com.cablejudge.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cablejudge.app.judge.Grade

fun gradeColor(grade: Grade): Color = when (grade) {
    Grade.S -> Color(0xFF6A3DE8)
    Grade.A -> Color(0xFF2E7D32)
    Grade.B -> Color(0xFF689F38)
    Grade.C -> Color(0xFFF9A825)
    Grade.D -> Color(0xFFEF6C00)
    Grade.F -> Color(0xFFC62828)
}

/** A coloured circle with the grade letter in it. */
@Composable
fun GradeBadge(grade: Grade, size: Dp = 48.dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(gradeColor(grade)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = grade.name,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.5f).sp,
        )
    }
}
