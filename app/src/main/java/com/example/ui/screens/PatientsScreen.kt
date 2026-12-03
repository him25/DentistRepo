package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Patient
import com.example.ui.components.EmptyClinicCard
import com.example.ui.components.PatientAvatar
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg

@Composable
fun PatientsScreen(
  patients: List<Patient>,
  onOpenPatient: (String) -> Unit,
  onNewPatientClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var searchQuery by remember { mutableStateOf("") }

  val filtered =
    remember(patients, searchQuery) {
      if (searchQuery.isBlank()) patients
      else {
        val q = searchQuery.trim().lowercase()
        patients.filter {
          it.fullName.lowercase().contains(q) ||
            it.phone.lowercase().contains(q) ||
            it.allergies.lowercase().contains(q)
        }
      }
    }

  Box(contentAlignment = Alignment.TopCenter, modifier = modifier.fillMaxSize()) {
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
    ) {
      item {
        Text(
          text = "Patients (${patients.size})",
          style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          placeholder = { Text("Search name, phone, or allergy...") },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().testTag("patients_search_input"),
        )
      }

      if (filtered.isEmpty()) {
        item {
          EmptyClinicCard(
            title = if (patients.isEmpty()) "No patients registered" else "No matching patients",
            subtitle = "Register patients with allergies and dental medical history for quick chairside access.",
            actionLabel = "Register Patient",
            onAction = onNewPatientClick,
            actionTestTag = "patients_empty_add_btn",
          )
        }
      } else {
        items(filtered, key = { it.id }) { patient ->
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(18.dp),
            modifier =
              Modifier
                .fillMaxWidth()
                .clickable { onOpenPatient(patient.id) }
                .testTag("patient_row_${patient.id}"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(14.dp),
            ) {
              PatientAvatar(fullName = patient.fullName, size = 46.dp)
              Spacer(Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = patient.fullName,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text =
                    patient.phone +
                      if (patient.age > 0L) " • ${patient.age} yrs • ${patient.gender}" else " • ${patient.gender}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (patient.allergies.isNotBlank()) {
                  Spacer(Modifier.height(4.dp))
                  Surface(color = StatusAmberBg, shape = RoundedCornerShape(8.dp)) {
                    Text(
                      text = "Allergy: ${patient.allergies}",
                      style = MaterialTheme.typography.labelSmall,
                      color = StatusAmber,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }

      item { Spacer(Modifier.height(80.dp)) }
    }

    FloatingActionButton(
      onClick = onNewPatientClick,
      containerColor = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
      modifier =
        Modifier
          .align(Alignment.BottomEnd)
          .padding(16.dp)
          .testTag("fab_add_patient"),
    ) {
      Icon(Icons.Default.Add, contentDescription = "Add patient")
    }
  }
}
