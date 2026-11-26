package com.workerpay.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            WorkerPayTheme {
                val ctx = LocalContext.current
                val vm: AppViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { AppViewModel(ctx.applicationContext) }
                    }
                )
                NavRoot(vm)
            }
        }
    }
}

@Composable
fun WorkerPayTheme(content: @Composable () -> Unit) {
    content()
}
