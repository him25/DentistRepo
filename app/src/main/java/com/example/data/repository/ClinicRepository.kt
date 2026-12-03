package com.example.data.repository

import com.example.data.local.ClinicDao
import com.example.data.local.toEntity
import com.example.data.model.Appointment
import com.example.data.model.ClinicMasterProfile
import com.example.data.model.Patient
import com.example.data.model.Payment
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.Prescription
import com.example.data.model.PrescriptionMedication
import com.example.data.model.VisitStatus
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class ClinicBackupSnapshot(
  val exportedAtMillis: Long,
  val patients: List<Patient>,
  val appointments: List<Appointment>,
  val prescriptions: List<Prescription>,
  val payments: List<Payment>,
  val clinicProfile: ClinicMasterProfile? = null,
)

class ClinicRepository(private val dao: ClinicDao) {

  fun observePatients(): Flow<List<Patient>> =
    dao.observePatients().map { list -> list.map { it.toDomain() } }

  fun observeAllAppointments(): Flow<List<Appointment>> =
    dao.observeAllAppointments().map { list -> list.map { it.toDomain() } }

  fun observeAllPrescriptions(): Flow<List<Prescription>> =
    dao.observeAllPrescriptions().map { list -> list.map { it.toDomain() } }

  fun observeAllPayments(): Flow<List<Payment>> =
    dao.observeAllPayments().map { list -> list.map { it.toDomain() } }

  suspend fun savePatient(patient: Patient): Result<String> {
    return try {
      val name = patient.fullName.trim().take(100)
      val phone = patient.phone.trim().take(40)
      require(name.isNotEmpty() && phone.isNotEmpty()) { "Name and phone are required" }

      val now = System.currentTimeMillis()
      val id = patient.id.ifBlank { UUID.randomUUID().toString() }
      val created = if (patient.id.isBlank()) now else patient.createdAt.takeIf { it > 0L } ?: now
      val entity =
        patient
          .copy(
            id = id,
            fullName = name,
            phone = phone,
            email = patient.email.trim().take(120),
            age = patient.age.coerceIn(0L, 130L),
            gender = patient.gender.ifBlank { "Female" },
            allergies = patient.allergies.trim().take(300),
            medicalNotes = patient.medicalNotes.trim().take(1000),
            createdAt = created,
            updatedAt = now,
          )
          .toEntity()
      dao.upsertPatient(entity)
      Result.success(id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun deletePatient(patientId: String): Result<Unit> {
    return try {
      require(patientId.isNotBlank())
      dao.deletePatientById(patientId)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun saveAppointment(appointment: Appointment): Result<String> {
    return try {
      require(appointment.patientId.isNotBlank()) { "Patient is required" }
      val tx = appointment.treatmentType.trim().take(120)
      require(tx.isNotEmpty()) { "Treatment procedure is required" }

      val now = System.currentTimeMillis()
      val id = appointment.id.ifBlank { UUID.randomUUID().toString() }
      val created =
        if (appointment.id.isBlank()) now else appointment.createdAt.takeIf { it > 0L } ?: now
      val entity =
        appointment
          .copy(
            id = id,
            patientName = appointment.patientName.trim().ifBlank { "Patient" }.take(100),
            timeSlot = appointment.timeSlot.take(30),
            durationMinutes = appointment.durationMinutes.coerceIn(5L, 480L),
            treatmentType = tx,
            toothNumbers = appointment.toothNumbers.trim().take(200),
            clinicalNotes = appointment.clinicalNotes.trim().take(2000),
            estimatedFee = appointment.estimatedFee.coerceIn(0.0, 1_000_000.0),
            createdAt = created,
            updatedAt = now,
          )
          .toEntity()
      dao.upsertAppointment(entity)
      Result.success(id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun updateAppointmentStatus(appointmentId: String, status: VisitStatus): Result<Unit> {
    return try {
      require(appointmentId.isNotBlank())
      dao.updateAppointmentStatus(appointmentId, status.name, System.currentTimeMillis())
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun deleteAppointment(appointmentId: String): Result<Unit> {
    return try {
      require(appointmentId.isNotBlank())
      dao.deleteAppointmentById(appointmentId)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun createPrescription(
    patientId: String,
    appointmentId: String?,
    diagnosis: String,
    medications: List<PrescriptionMedication>,
    doctorNotes: String,
  ): Result<String> {
    return try {
      val diag = diagnosis.trim().take(200)
      require(patientId.isNotBlank() && diag.isNotEmpty() && medications.isNotEmpty()) {
        "Patient, diagnosis, and medications are required"
      }

      val id = UUID.randomUUID().toString()
      val rx =
        Prescription(
          id = id,
          patientId = patientId,
          appointmentId = appointmentId?.takeIf { it.isNotBlank() },
          rxCode = "RX-${(1000..9999).random()}",
          diagnosis = diag,
          medications =
            medications.take(20).map { med ->
              PrescriptionMedication(
                name = med.name.trim(),
                dosage = med.dosage.trim(),
                frequency = med.frequency.trim(),
                duration = med.duration.trim(),
                instructions = med.instructions.trim(),
              )
            },
          doctorNotes = doctorNotes.trim().take(1000),
          issuedAt = System.currentTimeMillis(),
        )
      dao.upsertPrescription(rx.toEntity())
      Result.success(id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun deletePrescription(prescriptionId: String): Result<Unit> {
    return try {
      require(prescriptionId.isNotBlank())
      dao.deletePrescriptionById(prescriptionId)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun recordPayment(
    patientId: String,
    appointmentId: String?,
    treatmentDescription: String,
    totalAmount: Double,
    discountAmount: Double,
    paidAmount: Double,
    paymentMethod: PaymentMethod,
    notes: String,
  ): Result<String> {
    return try {
      val desc = treatmentDescription.trim().take(200)
      require(patientId.isNotBlank() && desc.isNotEmpty()) { "Patient and description required" }

      val total = totalAmount.coerceIn(0.0, 1_000_000.0)
      val discount = discountAmount.coerceIn(0.0, total)
      val net = (total - discount).coerceAtLeast(0.0)
      val clampedPaid = paidAmount.coerceIn(0.0, net)
      val status =
        when {
          clampedPaid >= net -> PaymentStatus.PAID
          clampedPaid > 0.0 -> PaymentStatus.PARTIAL
          else -> PaymentStatus.PENDING
        }

      val now = System.currentTimeMillis()
      val id = UUID.randomUUID().toString()
      val payment =
        Payment(
          id = id,
          patientId = patientId,
          appointmentId = appointmentId?.takeIf { it.isNotBlank() },
          invoiceNumber = "INV-${(10000..99999).random()}",
          treatmentDescription = desc,
          totalAmount = total,
          discountAmount = discount,
          paidAmount = clampedPaid,
          paymentMethod = paymentMethod.name,
          paymentStatus = status.name,
          notes = notes.trim().take(500),
          createdAt = now,
          paidAt = now,
        )
      dao.upsertPayment(payment.toEntity())
      Result.success(id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun settlePaymentBalance(
    payment: Payment,
    additionalAmount: Double,
    method: PaymentMethod,
  ): Result<Unit> {
    return try {
      require(payment.id.isNotBlank())
      val net = payment.netTotal
      val newPaid = (payment.paidAmount + additionalAmount).coerceIn(0.0, net)
      val status =
        when {
          newPaid >= net -> PaymentStatus.PAID
          newPaid > 0.0 -> PaymentStatus.PARTIAL
          else -> PaymentStatus.PENDING
        }
      dao.updatePaymentBalance(
        paymentId = payment.id,
        paidAmount = newPaid,
        method = method.name,
        status = status.name,
        paidAt = System.currentTimeMillis(),
      )
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun exportBackupSnapshot(): ClinicBackupSnapshot {
    return ClinicBackupSnapshot(
      exportedAtMillis = System.currentTimeMillis(),
      patients = dao.getAllPatientsOnce().map { it.toDomain() },
      appointments = dao.getAllAppointmentsOnce().map { it.toDomain() },
      prescriptions = dao.getAllPrescriptionsOnce().map { it.toDomain() },
      payments = dao.getAllPaymentsOnce().map { it.toDomain() },
    )
  }

  suspend fun restoreBackupSnapshot(snapshot: ClinicBackupSnapshot) {
    val validPatientIds = snapshot.patients.map { it.id }.toSet()
    dao.replaceAllFromBackup(
      patients = snapshot.patients.map { it.toEntity() },
      appointments = snapshot.appointments.filter { it.patientId in validPatientIds }.map { it.toEntity() },
      prescriptions =
        snapshot.prescriptions.filter { it.patientId in validPatientIds }.map { it.toEntity() },
      payments = snapshot.payments.filter { it.patientId in validPatientIds }.map { it.toEntity() },
    )
  }
}
