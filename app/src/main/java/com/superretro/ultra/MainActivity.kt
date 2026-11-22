package com.superretro.ultra

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.superretro.ultra.ui.SuperRetroViewModel
import com.superretro.ultra.ui.navigation.SuperRetroAppShell

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: SuperRetroViewModel = viewModel()
            SuperRetroAppShell(viewModel = vm)
        }
    }
}
