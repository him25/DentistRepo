package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Appointment
import com.example.data.model.AppointmentWithPatient
import com.example.data.model.ClinicMasterProfile
import com.example.data.model.DentalCatalog
import com.example.data.model.Patient
import com.example.data.model.Payment
import com.example.data.model.Prescription
import com.example.data.model.VisitStatus
import com.example.ui.components.PatientAvatar
import com.example.ui.components.PaymentInvoiceCard
import com.example.ui.components.PrescriptionCard
import com.example.ui.components.VisitStatusBadge
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.util.DateUtils
import com.example.util.ShareUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisitDetailScreen(
  visit: AppointmentWithPatient?,
  prescriptions: List<Prescription>,
  payments: List<Payment>,
  clinicProfile: ClinicMasterProfile = ClinicMasterProfile(),
  onBack: () -> Unit,
  onOpenPatient: (String) -> Unit,
  onSetStatus: (String, VisitStatus) -> Unit,
  onSaveClinicalDetails: (
    appointment: Appointment,
    treatmentType: String,
    toothNumbers: String,
    clinicalNotes: String,
    estimatedFee: Double,
  ) -> Unit,
  onDeleteVisit: (String) -> Unit,
  onWriteRxForVisit: (patientId: String, appointmentId: String, defaultDiagnosis: String) -> Unit,
  onRecordPaymentForVisit: (
    patientId: String,
    appointmentId: String,
    defaultDescription: String,
    defaultAmount: Double,
  ) -> Unit,
  onCollectBalance: (Payment) -> Unit,
  onDeletePrescription: (String) -> Unit,
  onScheduleFollowUp: (String) -> Unit,
  onEditAppointment: (Appointment) -> Unit = {},
  onOpenNotifySheet: (Appointment, Patient) -> Unit = { _, _ -> },
  onWhatsAppPatient: (Patient, String) -> Unit = { _, _ -> },
) {
  val context = LocalContext.current
  var showDeleteDialog by remember { mutableStateOf(false) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Visit Treatment Room") },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("visit_back_btn"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (visit != null) {
            IconButton(
              onClick = { showDeleteDialog = true },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("delete_visit_btn"),
            ) {
              Icon(Icons.Default.DeleteOutline, contentDescription = "Delete visit")
            }
          }
        },
      )
    }
  ) { innerPadding ->
    if (visit == null) {
      Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        Text("Appointment not found", style = MaterialTheme.typography.bodyLarge)
      }
      return@Scaffold
    }

    val appt = visit.appointment
    val patient = visit.patient
    val currentStatus = appt.visitStatus
    val isLocked = currentStatus == VisitStatus.COMPLETED || currentStatus == VisitStatus.CANCELLED

    var treatmentType by remember(appt.id, appt.treatmentType) { mutableStateOf(appt.treatmentType) }
    var clinicalNotes by remember(appt.id, appt.clinicalNotes) { mutableStateOf(appt.clinicalNotes) }
    var feeText by remember(appt.id, appt.estimatedFee) {
      mutableStateOf(if (appt.estimatedFee > 0.0) appt.estimatedFee.toInt().toString() else "0")
    }
    val selectedTeeth = remember(appt.id, appt.toothNumbers) {
      mutableStateListOf<String>().apply {
        addAll(
          appt.toothNumbers
            .split(",")
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotBlank() }
        )
      }
    }

    Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
      ) {
        // 1. End-to-End Stage Pipeline Stepper
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(text = "End-to-End Visit Stage", style = MaterialTheme.typography.titleMedium)
                  Text(
                    text = "${DateUtils.formatDisplayDate(appt.dateIso)} • ${appt.timeSlot} (${appt.durationMinutes}m)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (!isLocked) {
                  IconButton(
                    onClick = { onEditAppointment(appt) },
                    modifier =
                      Modifier.minimumInteractiveComponentSize().testTag("edit_visit_schedule_btn"),
                  ) {
                    Icon(
                      imageVector = Icons.Default.EditCalendar,
                      contentDescription = "Edit date & time",
                      tint = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
                VisitStatusBadge(status = currentStatus)
              }

              Spacer(Modifier.height(12.dp))
              Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
              ) {
                listOf(
                  VisitStatus.SCHEDULED,
                  VisitStatus.CHECKED_IN,
                  VisitStatus.IN_CHAIR,
                  VisitStatus.COMPLETED,
                ).forEach { stage ->
                  val active = currentStatus == stage
                  val passed =
                    currentStatus != VisitStatus.CANCELLED && currentStatus.stepOrder > stage.stepOrder
                  FilterChip(
                    selected = active || passed,
                    enabled = !isLocked,
                    onClick = { onSetStatus(appt.id, stage) },
                    leadingIcon =
                      if (passed || active) {
                        {
                          Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                          )
                        }
                      } else null,
                    label = { Text(stage.label) },
                    modifier = Modifier.testTag("visit_stage_${stage.name}"),
                  )
                }
              }

              if (isLocked) {
                Spacer(Modifier.height(10.dp))
                Surface(
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                    Icon(
                      imageVector = Icons.Default.Lock,
                      contentDescription = "Locked",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                      text = "Visit ${currentStatus.label.lowercase()}. Clinical chart is locked; you can still issue Rx, record payments, or book a follow-up.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }

        // 2. Patient Card & Allergy Banner
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(18.dp),
            modifier =
              Modifier
                .fillMaxWidth()
                .clickable { onOpenPatient(patient.id) }
                .testTag("visit_patient_card"),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                PatientAvatar(fullName = patient.fullName, size = 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(text = patient.fullName, style = MaterialTheme.typography.titleMedium)
                  Text(
                    text = patient.phone + if (patient.age > 0L) " • ${patient.age} yrs" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Text(
                  text = "View Profile",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.primary,
                )
              }

              if (patient.allergies.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(color = StatusAmberBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                      text = "Allergies: ${patient.allergies}",
                      style = MaterialTheme.typography.labelLarge,
                      color = StatusAmber,
                    )
                  }
                }
              }
            }
          }
        }

        // 2b. Google Calendar & WhatsApp Notification Actions
        item {
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            FilledTonalButton(
              onClick = { onOpenNotifySheet(appt, patient) },
              modifier =
                Modifier.weight(1f).minimumInteractiveComponentSize().testTag("visit_google_calendar_btn"),
            ) {
              Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Google Calendar")
            }
            FilledTonalButton(
              onClick = { onOpenNotifySheet(appt, patient) },
              modifier =
                Modifier.weight(1f).minimumInteractiveComponentSize().testTag("visit_whatsapp_btn"),
            ) {
              Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("WhatsApp")
            }
          }
        }

        // 3. Chairside Treatment & Tooth Chart Selector
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Text(text = "Chairside Treatment & Tooth Chart", style = MaterialTheme.typography.titleMedium)
              Spacer(Modifier.height(10.dp))

              Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                  value = treatmentType,
                  onValueChange = { treatmentType = it },
                  enabled = !isLocked,
                  label = { Text("Procedure") },
                  singleLine = true,
                  modifier = Modifier.weight(2f).testTag("visit_treatment_input"),
                )
                OutlinedTextField(
                  value = feeText,
                  onValueChange = { feeText = it.filter { c -> c.isDigit() || c == '.' } },
                  enabled = !isLocked,
                  label = { Text("Fee") },
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                  singleLine = true,
                  modifier = Modifier.weight(1f).testTag("visit_fee_input"),
                )
              }

              Spacer(Modifier.height(12.dp))
              Text(text = "Tap Treated Teeth (FDI Notation)", style = MaterialTheme.typography.labelLarge)
              Spacer(Modifier.height(6.dp))
              Text(text = "Upper Arch", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
              ) {
                DentalCatalog.adultTeethUpper.forEach { tooth ->
                  val picked = selectedTeeth.contains(tooth)
                  FilterChip(
                    selected = picked,
                    enabled = !isLocked,
                    onClick = { if (picked) selectedTeeth.remove(tooth) else selectedTeeth.add(tooth) },
                    label = { Text("#$tooth") },
                  )
                }
              }
              Text(text = "Lower Arch", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
              ) {
                DentalCatalog.adultTeethLower.forEach { tooth ->
                  val picked = selectedTeeth.contains(tooth)
                  FilterChip(
                    selected = picked,
                    enabled = !isLocked,
                    onClick = { if (picked) selectedTeeth.remove(tooth) else selectedTeeth.add(tooth) },
                    label = { Text("#$tooth") },
                  )
                }
              }

              Spacer(Modifier.height(10.dp))
              OutlinedTextField(
                value = clinicalNotes,
                onValueChange = { clinicalNotes = it },
                enabled = !isLocked,
                label = { Text("Clinical Findings & Procedure Notes") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("visit_clinical_notes_input"),
              )

              if (!isLocked) {
                Spacer(Modifier.height(12.dp))
                Button(
                  onClick = {
                    val formattedTeeth = selectedTeeth.joinToString(", ") { "#$it" }
                    onSaveClinicalDetails(
                      appt,
                      treatmentType.trim().ifBlank { appt.treatmentType },
                      formattedTeeth,
                      clinicalNotes.trim(),
                      feeText.toDoubleOrNull() ?: appt.estimatedFee,
                    )
                  },
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .minimumInteractiveComponentSize()
                      .testTag("save_clinical_notes_btn"),
                ) {
                  Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(8.dp))
                  Text("Save Treatment & Chart")
                }
              }
            }
          }
        }

        // 4. Visit Prescriptions Section
        item {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(text = "Prescriptions (Rx)", style = MaterialTheme.typography.titleLarge)
            FilledTonalButton(
              onClick = {
                val teethSummary =
                  if (selectedTeeth.isNotEmpty()) " (${selectedTeeth.joinToString(", ") { "#$it" }})"
                  else ""
                onWriteRxForVisit(patient.id, appt.id, "$treatmentType$teethSummary")
              },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("visit_add_rx_btn"),
            ) {
              Icon(Icons.Default.Medication, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Issue Rx")
            }
          }
        }

        if (prescriptions.isEmpty()) {
          item {
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "No prescriptions issued for this visit yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else {
          items(prescriptions, key = { it.id }) { rx ->
            PrescriptionCard(
              patient = patient,
              rx = rx,
              onShare = { ShareUtils.sharePrescription(context, patient, rx, clinicProfile) },
              onWhatsApp = {
                onWhatsAppPatient(patient, ShareUtils.buildPrescriptionText(patient, rx, clinicProfile))
              },
              onDelete = { onDeletePrescription(rx.id) },
            )
          }
        }

        // 5. Visit Payment & Invoice Section
        item {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(text = "Billing & Payment", style = MaterialTheme.typography.titleLarge)
            FilledTonalButton(
              onClick = {
                onRecordPaymentForVisit(
                  patient.id,
                  appt.id,
                  treatmentType,
                  feeText.toDoubleOrNull() ?: appt.estimatedFee,
                )
              },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("visit_add_payment_btn"),
            ) {
              Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Record Pay")
            }
          }
        }

        if (payments.isEmpty()) {
          item {
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "No payment recorded for this visit yet. Tap 'Record Pay' to generate an invoice.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else {
          items(payments, key = { it.id }) { pay ->
            PaymentInvoiceCard(
              patient = patient,
              payment = pay,
              onCollectBalance = { onCollectBalance(pay) },
              onShare = { ShareUtils.shareReceipt(context, patient, pay, clinicProfile) },
              onWhatsApp = {
                onWhatsAppPatient(patient, ShareUtils.buildReceiptText(patient, pay, clinicProfile))
              },
            )
          }
        }

        // 6. Follow-up & Cancel Actions
        item {
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
              onClick = { onScheduleFollowUp(patient.id) },
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("schedule_followup_btn"),
            ) {
              Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Follow-Up", fontWeight = FontWeight.SemiBold)
            }
            if (!isLocked) {
              OutlinedButton(
                onClick = { onSetStatus(appt.id, VisitStatus.CANCELLED) },
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("cancel_visit_btn"),
              ) {
                Text("Cancel Visit", color = MaterialTheme.colorScheme.error)
              }
            }
          }
        }

        item { Spacer(Modifier.height(32.dp)) }
      }
    }
  }

  if (showDeleteDialog && visit != null) {
    AlertDialog(
      onDismissRequest = { showDeleteDialog = false },
      title = { Text("Delete Appointment?") },
      text = { Text("Are you sure you want to remove this visit from the schedule?") },
      confirmButton = {
        TextButton(
          onClick = {
            showDeleteDialog = false
            onDeleteVisit(visit.appointment.id)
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
