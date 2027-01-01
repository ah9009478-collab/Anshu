package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.ui.VyroxApp
import com.example.ui.theme.VyroxTheme
import com.example.viewmodel.VyroxViewModel
import com.example.viewmodel.VyroxViewModelFactory

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val factory = VyroxViewModelFactory(application)
    val viewModel = ViewModelProvider(this, factory)[VyroxViewModel::class.java]

    setContent {
      VyroxTheme {
        VyroxApp(viewModel = viewModel)
      }
    }
  }
}
