package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.backup.BackupPreferences
import com.example.data.backup.BackupStatusState
import com.example.data.backup.ClinicStaffEmails
import com.example.data.backup.DriveBackupScheduler
import com.example.data.backup.HourlyWhatsAppSchedule
import com.example.data.local.ClinicDatabase
import com.example.data.model.Appointment
import com.example.data.model.AppointmentWithPatient
import com.example.data.model.ClinicMasterProfile
import com.example.data.model.Patient
import com.example.data.model.Payment
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentWithPatient
import com.example.data.model.Prescription
import com.example.data.model.PrescriptionMedication
import com.example.data.model.PrescriptionWithPatient
import com.example.data.model.VisitStatus
import com.example.data.reminder.ClinicReminderScheduler
import com.example.data.repository.ClinicBackupSnapshot
import com.example.data.repository.ClinicRepository
import com.example.util.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardStats(
  val todayAppointmentsCount: Int = 0,
  val completedTodayCount: Int = 0,
  val waitingOrInChairCount: Int = 0,
  val totalCollected: Double = 0.0,
  val totalPendingBalance: Double = 0.0,
  val totalPatientsCount: Int = 0,
)

class ClinicViewModel(application: Application) : AndroidViewModel(application) {
  private val db = ClinicDatabase.getInstance(application)
  private val repository = ClinicRepository(db.clinicDao())
  private val backupPrefs = BackupPreferences(application)

  private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val messages = _messages.asSharedFlow()

  val backupStatus: StateFlow<BackupStatusState> =
    backupPrefs.statusFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000L),
      initialValue = BackupStatusState(),
    )

  val staffEmails: StateFlow<ClinicStaffEmails> =
    backupPrefs.staffEmailsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000L),
      initialValue = ClinicStaffEmails(),
    )

  val hourlyWhatsAppSchedule: StateFlow<HourlyWhatsAppSchedule> =
    backupPrefs.hourlyWhatsAppFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000L),
      initialValue = HourlyWhatsAppSchedule(),
    )

  val clinicProfile: StateFlow<ClinicMasterProfile> =
    backupPrefs.clinicProfileFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000L),
      initialValue = ClinicMasterProfile(),
    )

  val patients: StateFlow<List<Patient>> =
    repository
      .observePatients()
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
      )

  private val rawAppointments: Flow<List<Appointment>> = repository.observeAllAppointments()
  private val rawPrescriptions: Flow<List<Prescription>> = repository.observeAllPrescriptions()
  private val rawPayments: Flow<List<Payment>> = repository.observeAllPayments()

  val allAppointments: StateFlow<List<AppointmentWithPatient>> =
    combine(rawAppointments, patients) { appts, pats ->
      val byId = pats.associateBy { it.id }
      appts.mapNotNull { appt ->
        val pat = byId[appt.patientId] ?: return@mapNotNull null
        AppointmentWithPatient(appt, pat)
      }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000L),
      initialValue = emptyList(),
    )

  val todayAppointments: StateFlow<List<AppointmentWithPatient>> =
    allAppointments
      .map { list ->
        val today = DateUtils.todayIso()
        list.filter { it.appointment.dateIso == today }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
      )

  val upcomingAppointments: StateFlow<List<AppointmentWithPatient>> =
    allAppointments
      .map { list ->
        val today = DateUtils.todayIso()
        list.filter {
          it.appointment.dateIso > today &&
            it.appointment.visitStatus != VisitStatus.CANCELLED
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
      )

  val allPrescriptions: StateFlow<List<PrescriptionWithPatient>> =
    combine(rawPrescriptions, patients) { rxs, pats ->
      val byId = pats.associateBy { it.id }
      rxs.mapNotNull { rx ->
        val pat = byId[rx.patientId] ?: return@mapNotNull null
        PrescriptionWithPatient(rx, pat)
      }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000L),
      initialValue = emptyList(),
    )

  val allPayments: StateFlow<List<PaymentWithPatient>> =
    combine(rawPayments, patients) { pays, pats ->
      val byId = pats.associateBy { it.id }
      pays.mapNotNull { pay ->
        val pat = byId[pay.patientId] ?: return@mapNotNull null
        PaymentWithPatient(pay, pat)
      }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000L),
      initialValue = emptyList(),
    )

  val dashboardStats: StateFlow<DashboardStats> =
    combine(todayAppointments, allPayments, patients) { todayList, pays, pats ->
      val activeToday = todayList.filter { it.appointment.visitStatus != VisitStatus.CANCELLED }
      DashboardStats(
        todayAppointmentsCount = activeToday.size,
        completedTodayCount = activeToday.count { it.appointment.visitStatus == VisitStatus.COMPLETED },
        waitingOrInChairCount =
          activeToday.count {
            it.appointment.visitStatus == VisitStatus.CHECKED_IN ||
              it.appointment.visitStatus == VisitStatus.IN_CHAIR
          },
        totalCollected = pays.sumOf { it.payment.paidAmount },
        totalPendingBalance = pays.sumOf { it.payment.balanceDue },
        totalPatientsCount = pats.size,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000L),
      initialValue = DashboardStats(),
    )

  init {
    viewModelScope.launch {
      val status = backupPrefs.statusFlow.first()
      DriveBackupScheduler.syncSchedule(application, status.autoBackupEnabled)
    }
  }

  fun observePatient(patientId: String): Flow<Patient?> =
    patients.map { list -> list.firstOrNull { it.id == patientId } }

  fun observeAppointmentsForPatient(patientId: String): Flow<List<AppointmentWithPatient>> =
    allAppointments.map { list -> list.filter { it.appointment.patientId == patientId } }

  fun observePrescriptionsForPatient(patientId: String): Flow<List<PrescriptionWithPatient>> =
    allPrescriptions.map { list -> list.filter { it.prescription.patientId == patientId } }

  fun observePaymentsForPatient(patientId: String): Flow<List<PaymentWithPatient>> =
    allPayments.map { list -> list.filter { it.payment.patientId == patientId } }

  fun observeVisit(appointmentId: String): Flow<AppointmentWithPatient?> =
    allAppointments.map { list -> list.firstOrNull { it.appointment.id == appointmentId } }

  fun observeVisitPrescriptions(appointmentId: String): Flow<List<Prescription>> =
    rawPrescriptions.map { list -> list.filter { it.appointmentId == appointmentId } }

  fun observeVisitPayments(appointmentId: String): Flow<List<Payment>> =
    rawPayments.map { list -> list.filter { it.appointmentId == appointmentId } }

  fun showMessage(message: String) {
    _messages.tryEmit(message)
  }

  fun saveClinicProfile(profile: ClinicMasterProfile, onSaved: () -> Unit = {}) {
    viewModelScope.launch {
      backupPrefs.saveClinicProfile(profile)
      _messages.emit("Clinic master data saved")
      onSaved()
    }
  }

  fun savePatient(patient: Patient, onSaved: (String) -> Unit = {}) {
    viewModelScope.launch {
      repository
        .savePatient(patient)
        .onSuccess { id ->
          _messages.emit(if (patient.id.isBlank()) "Patient registered" else "Patient updated")
          onSaved(id)
        }
        .onFailure { _messages.emit(it.localizedMessage ?: "Could not save patient") }
    }
  }

  fun deletePatient(patientId: String, onDeleted: () -> Unit = {}) {
    viewModelScope.launch {
      repository
        .deletePatient(patientId)
        .onSuccess {
          _messages.emit("Patient record deleted")
          onDeleted()
        }
        .onFailure { _messages.emit(it.localizedMessage ?: "Failed to delete patient") }
    }
  }

  fun saveAppointment(appointment: Appointment, onSaved: (String) -> Unit = {}) {
    viewModelScope.launch {
      repository
        .saveAppointment(appointment)
        .onSuccess { id ->
          _messages.emit(
            if (appointment.id.isBlank()) "Appointment scheduled" else "Appointment updated"
          )
          onSaved(id)
        }
        .onFailure { _messages.emit(it.localizedMessage ?: "Failed to save appointment") }
    }
  }

  fun advanceVisitStage(appointment: Appointment) {
    val next = appointment.visitStatus.nextStage() ?: return
    setVisitStatus(appointment.id, next)
  }

  fun setVisitStatus(appointmentId: String, status: VisitStatus) {
    viewModelScope.launch {
      repository
        .updateAppointmentStatus(appointmentId, status)
        .onSuccess { _messages.emit("Visit marked ${status.label}") }
        .onFailure { _messages.emit(it.localizedMessage ?: "Status update failed") }
    }
  }

  fun updateVisitClinicalDetails(
    appointment: Appointment,
    treatmentType: String,
    toothNumbers: String,
    clinicalNotes: String,
    estimatedFee: Double,
  ) {
    val updated =
      appointment.copy(
        treatmentType = treatmentType,
        toothNumbers = toothNumbers,
        clinicalNotes = clinicalNotes,
        estimatedFee = estimatedFee,
      )
    viewModelScope.launch {
      repository
        .saveAppointment(updated)
        .onSuccess { _messages.emit("Treatment chart saved") }
        .onFailure { _messages.emit(it.localizedMessage ?: "Could not save treatment chart") }
    }
  }

  fun deleteAppointment(appointmentId: String, onDeleted: () -> Unit = {}) {
    viewModelScope.launch {
      repository
        .deleteAppointment(appointmentId)
        .onSuccess {
          _messages.emit("Appointment removed")
          onDeleted()
        }
        .onFailure { _messages.emit(it.localizedMessage ?: "Delete failed") }
    }
  }

  fun createPrescription(
    patientId: String,
    appointmentId: String?,
    diagnosis: String,
    medications: List<PrescriptionMedication>,
    doctorNotes: String,
    onSaved: () -> Unit = {},
  ) {
    viewModelScope.launch {
      repository
        .createPrescription(patientId, appointmentId, diagnosis, medications, doctorNotes)
        .onSuccess {
          _messages.emit("Prescription issued")
          onSaved()
        }
        .onFailure { _messages.emit(it.localizedMessage ?: "Could not issue Rx") }
    }
  }

  fun deletePrescription(prescriptionId: String) {
    viewModelScope.launch {
      repository
        .deletePrescription(prescriptionId)
        .onSuccess { _messages.emit("Prescription deleted") }
        .onFailure { _messages.emit(it.localizedMessage ?: "Delete failed") }
    }
  }

  fun recordPayment(
    patientId: String,
    appointmentId: String?,
    description: String,
    totalAmount: Double,
    discountAmount: Double,
    paidAmount: Double,
    method: PaymentMethod,
    notes: String,
    onSaved: () -> Unit = {},
  ) {
    viewModelScope.launch {
      repository
        .recordPayment(
          patientId,
          appointmentId,
          description,
          totalAmount,
          discountAmount,
          paidAmount,
          method,
          notes,
        )
        .onSuccess {
          _messages.emit("Payment invoice saved")
          onSaved()
        }
        .onFailure { _messages.emit(it.localizedMessage ?: "Could not save payment") }
    }
  }

  fun settlePaymentBalance(payment: Payment, additionalAmount: Double, method: PaymentMethod) {
    viewModelScope.launch {
      repository
        .settlePaymentBalance(payment, additionalAmount, method)
        .onSuccess { _messages.emit("Balance updated") }
        .onFailure { _messages.emit(it.localizedMessage ?: "Could not settle balance") }
    }
  }

  fun setAutoBackupEnabled(context: Context, enabled: Boolean) {
    viewModelScope.launch {
      backupPrefs.setAutoBackupEnabled(enabled)
      DriveBackupScheduler.syncSchedule(context, enabled)
      _messages.emit(
        if (enabled) "15-day automatic Google Drive backup enabled"
        else "15-day automatic backup paused"
      )
    }
  }

  suspend fun exportBackupSnapshot(): ClinicBackupSnapshot {
    val profile = backupPrefs.getClinicProfileOnce()
    return repository.exportBackupSnapshot().copy(clinicProfile = profile)
  }

  suspend fun restoreBackupSnapshot(snapshot: ClinicBackupSnapshot) {
    repository.restoreBackupSnapshot(snapshot)
    snapshot.clinicProfile?.let { restored ->
      val current = backupPrefs.getClinicProfileOnce()
      val merged =
        if (current.customBackgroundPath.isNotBlank() && restored.customBackgroundPath.isBlank()) {
          restored.copy(customBackgroundPath = current.customBackgroundPath)
        } else {
          restored
        }
      backupPrefs.saveClinicProfile(merged)
    }
  }

  suspend fun recordBackupOutcome(timestampMillis: Long?, statusMessage: String, summary: String?) {
    backupPrefs.recordBackupOutcome(timestampMillis, statusMessage, summary)
  }

  fun saveStaffEmails(doctorEmail: String, compounderEmail: String) {
    viewModelScope.launch {
      backupPrefs.saveStaffEmails(doctorEmail, compounderEmail)
    }
  }

  fun scheduleMobileAppointmentReminder(
    context: Context,
    appointment: Appointment,
    patient: Patient,
    whatsAppMessage: String,
  ) {
    val scheduled =
      ClinicReminderScheduler.scheduleAppointmentMobileReminder(
        context = context,
        appointment = appointment,
        patient = patient,
        whatsAppMessage = whatsAppMessage,
      )
    _messages.tryEmit(
      if (scheduled) "Mobile notification alert set for 30 min before visit"
      else "Appointment time has already passed"
    )
  }

  fun startHourlyWhatsAppReminder(
    context: Context,
    patient: Patient,
    appointmentId: String?,
    phone: String,
    message: String,
  ) {
    viewModelScope.launch {
      ClinicReminderScheduler.startHourlyWhatsAppReminder(
        context = context,
        patient = patient,
        appointmentId = appointmentId,
        phone = phone,
        message = message,
      )
      _messages.emit("Hourly WhatsApp reminder scheduled for ${patient.fullName}")
    }
  }

  fun stopHourlyWhatsAppReminder(context: Context) {
    viewModelScope.launch {
      ClinicReminderScheduler.stopHourlyWhatsAppReminder(context)
      _messages.emit("Hourly WhatsApp reminder stopped")
    }
  }
}
