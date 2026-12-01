package com.cablejudge.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.cablejudge.app.ui.CableJudgeApp
import com.cablejudge.app.ui.theme.CableJudgeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CableJudgeTheme {
                CableJudgeApp()
            }
        }
    }
}
