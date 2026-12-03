package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.ClinicViewModel
import com.example.ui.DentistNavApp
import com.example.ui.theme.DentistAppTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      DentistAppTheme {
        val clinicViewModel: ClinicViewModel = viewModel()
        DentistNavApp(viewModel = clinicViewModel)
      }
    }
  }
}
