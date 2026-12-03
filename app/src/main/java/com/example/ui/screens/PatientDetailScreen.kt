package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.Appointment
import com.example.data.model.AppointmentWithPatient
import com.example.data.model.ClinicMasterProfile
import com.example.data.model.Patient
import com.example.data.model.Payment
import com.example.data.model.PaymentWithPatient
import com.example.data.model.PrescriptionWithPatient
import com.example.ui.components.AppointmentQueueCard
import com.example.ui.components.EmptyClinicCard
import com.example.ui.components.PatientAvatar
import com.example.ui.components.PaymentInvoiceCard
import com.example.ui.components.PrescriptionCard
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusRose
import com.example.util.DateUtils
import com.example.util.ShareUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PatientDetailScreen(
  patient: Patient?,
  appointments: List<AppointmentWithPatient>,
  prescriptions: List<PrescriptionWithPatient>,
  payments: List<PaymentWithPatient>,
  clinicProfile: ClinicMasterProfile = ClinicMasterProfile(),
  onBack: () -> Unit,
  onEditPatient: (Patient) -> Unit,
  onDeletePatient: (String) -> Unit,
  onBookVisitForPatient: (String) -> Unit,
  onWriteRxForPatient: (String) -> Unit,
  onRecordPaymentForPatient: (String) -> Unit,
  onOpenVisit: (String) -> Unit,
  onAdvanceStage: (Appointment) -> Unit,
  onCollectBalance: (Payment) -> Unit,
  onDeletePrescription: (String) -> Unit,
  onWhatsAppPatient: (Patient, String?) -> Unit = { _, _ -> },
) {
  val context = LocalContext.current
  var selectedTab by remember { mutableIntStateOf(0) }
  var showDeleteDialog by remember { mutableStateOf(false) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(patient?.fullName ?: "Patient Profile") },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("patient_back_btn"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (patient != null) {
            IconButton(
              onClick = { onEditPatient(patient) },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("edit_patient_btn"),
            ) {
              Icon(Icons.Default.Edit, contentDescription = "Edit patient")
            }
            IconButton(
              onClick = { showDeleteDialog = true },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("delete_patient_btn"),
            ) {
              Icon(Icons.Default.DeleteOutline, contentDescription = "Delete patient")
            }
          }
        },
      )
    }
  ) { innerPadding ->
    if (patient == null) {
      Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        Text("Patient record not found", style = MaterialTheme.typography.bodyLarge)
      }
      return@Scaffold
    }

    val totalBilled = payments.sumOf { it.payment.netTotal }
    val balanceDue = payments.sumOf { it.payment.balanceDue }

    Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
      ) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                PatientAvatar(fullName = patient.fullName, size = 56.dp)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(text = patient.fullName, style = MaterialTheme.typography.titleLarge)
                  Text(
                    text = patient.phone + if (patient.email.isNotBlank()) " • ${patient.email}" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  if (patient.age > 0L) {
                    Text(
                      text = "${patient.age} years • ${patient.gender}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }

              if (patient.allergies.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Surface(color = StatusAmberBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                    Icon(
                      imageVector = Icons.Default.WarningAmber,
                      contentDescription = "Allergy alert",
                      tint = StatusAmber,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                      text = "Allergy Alert: ${patient.allergies}",
                      style = MaterialTheme.typography.labelLarge,
                      color = StatusAmber,
                    )
                  }
                }
              }

              if (patient.medicalNotes.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                  text = "Medical Notes: ${patient.medicalNotes}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              Spacer(Modifier.height(14.dp))
              Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column {
                  Text("Visits", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text("${appointments.size}", style = MaterialTheme.typography.titleMedium)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  Text("Total Billed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text(DateUtils.formatCurrency(totalBilled), style = MaterialTheme.typography.titleMedium)
                }
                Column(horizontalAlignment = Alignment.End) {
                  Text("Balance Due", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text(
                    DateUtils.formatCurrency(balanceDue),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (balanceDue > 0.0) StatusRose else MaterialTheme.colorScheme.primary,
                  )
                }
              }
              Spacer(Modifier.height(12.dp))
              OutlinedButton(
                onClick = { onWhatsAppPatient(patient, null) },
                modifier =
                  Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("patient_whatsapp_btn"),
              ) {
                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("WhatsApp ${patient.phone}")
              }
            }
          }
        }

        item {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FilledTonalButton(
              onClick = { onBookVisitForPatient(patient.id) },
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("patient_book_btn"),
            ) {
              Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Visit")
            }
            FilledTonalButton(
              onClick = { onWriteRxForPatient(patient.id) },
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("patient_rx_btn"),
            ) {
              Icon(Icons.Default.Medication, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Rx")
            }
            FilledTonalButton(
              onClick = { onRecordPaymentForPatient(patient.id) },
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("patient_pay_btn"),
            ) {
              Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Pay")
            }
          }
        }

        item {
          SecondaryTabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Visits (${appointments.size})") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Rx (${prescriptions.size})") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Billing (${payments.size})") })
          }
        }

        when (selectedTab) {
          0 -> {
            if (appointments.isEmpty()) {
              item {
                EmptyClinicCard(
                  title = "No visits yet",
                  subtitle = "Schedule a dental appointment for ${patient.fullName}.",
                  actionLabel = "Book Visit",
                  onAction = { onBookVisitForPatient(patient.id) },
                )
              }
            } else {
              items(appointments, key = { it.appointment.id }) { appt ->
                AppointmentQueueCard(
                  item = appt,
                  onClick = { onOpenVisit(appt.appointment.id) },
                  onAdvanceStage = { onAdvanceStage(appt.appointment) },
                )
              }
            }
          }
          1 -> {
            if (prescriptions.isEmpty()) {
              item {
                EmptyClinicCard(
                  title = "No prescriptions yet",
                  subtitle = "Issue a digital prescription for ${patient.fullName}.",
                  actionLabel = "Write Prescription",
                  onAction = { onWriteRxForPatient(patient.id) },
                )
              }
            } else {
              items(prescriptions, key = { it.prescription.id }) { item ->
                PrescriptionCard(
                  patient = item.patient,
                  rx = item.prescription,
                  onShare = { ShareUtils.sharePrescription(context, item.patient, item.prescription, clinicProfile) },
                  onWhatsApp = {
                    onWhatsAppPatient(
                      item.patient,
                      ShareUtils.buildPrescriptionText(item.patient, item.prescription, clinicProfile),
                    )
                  },
                  onDelete = { onDeletePrescription(item.prescription.id) },
                )
              }
            }
          }
          2 -> {
            if (payments.isEmpty()) {
              item {
                EmptyClinicCard(
                  title = "No invoices yet",
                  subtitle = "Record a treatment payment or invoice for ${patient.fullName}.",
                  actionLabel = "Record Payment",
                  onAction = { onRecordPaymentForPatient(patient.id) },
                )
              }
            } else {
              items(payments, key = { it.payment.id }) { item ->
                PaymentInvoiceCard(
                  patient = item.patient,
                  payment = item.payment,
                  onCollectBalance = { onCollectBalance(item.payment) },
                  onShare = { ShareUtils.shareReceipt(context, item.patient, item.payment, clinicProfile) },
                  onWhatsApp = {
                    onWhatsAppPatient(
                      item.patient,
                      ShareUtils.buildReceiptText(item.patient, item.payment, clinicProfile),
                    )
                  },
                )
              }
            }
          }
        }

        item { Spacer(Modifier.height(32.dp)) }
      }
    }
  }

  if (showDeleteDialog && patient != null) {
    AlertDialog(
      onDismissRequest = { showDeleteDialog = false },
      title = { Text("Delete Patient Record?") },
      text = {
        Text("This removes ${patient.fullName} and all linked appointments, prescriptions, and billing entries.")
      },
      confirmButton = {
        TextButton(
          onClick = {
            showDeleteDialog = false
            onDeletePatient(patient.id)
          }
        ) {
          Text("Delete", color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
      },
    )
  }
}
