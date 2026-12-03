package com.example.data.model

import java.net.URLEncoder

enum class VisitStatus(val label: String, val stepOrder: Int) {
  SCHEDULED("Scheduled", 0),
  CHECKED_IN("Checked In", 1),
  IN_CHAIR("In Chair", 2),
  COMPLETED("Completed", 3),
  CANCELLED("Cancelled", 4);

  fun nextStage(): VisitStatus? =
    when (this) {
      SCHEDULED -> CHECKED_IN
      CHECKED_IN -> IN_CHAIR
      IN_CHAIR -> COMPLETED
      COMPLETED, CANCELLED -> null
    }

  companion object {
    fun fromString(raw: String?): VisitStatus =
      enumValues<VisitStatus>().firstOrNull { it.name == raw } ?: SCHEDULED
  }
}

enum class PaymentMethod(val label: String) {
  CASH("Cash"),
  CARD("Card"),
  UPI_TRANSFER("UPI / Transfer"),
  INSURANCE("Insurance");

  companion object {
    fun fromString(raw: String?): PaymentMethod =
      enumValues<PaymentMethod>().firstOrNull { it.name == raw } ?: CASH
  }
}

enum class PaymentStatus(val label: String) {
  PAID("Paid"),
  PARTIAL("Partial"),
  PENDING("Pending");

  companion object {
    fun fromString(raw: String?): PaymentStatus =
      enumValues<PaymentStatus>().firstOrNull { it.name == raw } ?: PENDING
  }
}

enum class BannerBackgroundStyle(val label: String) {
  CLINIC_LOUNGE("Clinic Lounge"),
  DENTAL_CARE("Dental Care"),
  TEAL_GRADIENT("Teal Studio"),
  SLATE_GRADIENT("Slate Clean"),
  CUSTOM_PHOTO("Custom Photo");

  companion object {
    fun fromString(raw: String?): BannerBackgroundStyle =
      enumValues<BannerBackgroundStyle>().firstOrNull { it.name == raw } ?: CLINIC_LOUNGE
  }
}

data class ClinicMasterProfile(
  val clinicName: String = "Dentist App",
  val tagline: String = "",
  val address: String = "",
  val mapLocation: String = "",
  val backgroundStyle: String = BannerBackgroundStyle.CLINIC_LOUNGE.name,
  val customBackgroundPath: String = "",
) {
  val backgroundEnum: BannerBackgroundStyle
    get() = BannerBackgroundStyle.fromString(backgroundStyle)

  val hasLocationInfo: Boolean
    get() = address.isNotBlank() || mapLocation.isNotBlank()

  fun resolveMapUrl(): String? {
    val rawLoc = mapLocation.trim()
    if (
      rawLoc.startsWith("http://", ignoreCase = true) ||
        rawLoc.startsWith("https://", ignoreCase = true)
    ) {
      return rawLoc
    }
    if (rawLoc.startsWith("geo:", ignoreCase = true)) {
      val queryPart =
        rawLoc.substringAfter("q=", "").ifBlank {
          rawLoc.removePrefix("geo:").substringBefore("?")
        }
      if (queryPart.isNotBlank()) {
        return "https://www.google.com/maps/search/?api=1&query=${URLEncoder.encode(queryPart, "UTF-8")}"
      }
    }
    val query =
      when {
        rawLoc.isNotBlank() -> rawLoc
        address.isNotBlank() ->
          listOf(clinicName.trim(), address.trim()).filter { it.isNotBlank() }.joinToString(", ")
        else -> return null
      }
    return "https://www.google.com/maps/search/?api=1&query=${URLEncoder.encode(query, "UTF-8")}"
  }

  fun formattedCalendarLocation(): String =
    when {
      address.isNotBlank() -> address.trim()
      mapLocation.isNotBlank() &&
        !mapLocation.trim().startsWith("http://", ignoreCase = true) &&
        !mapLocation.trim().startsWith("https://", ignoreCase = true) -> mapLocation.trim()
      else -> clinicName.trim()
    }
}

data class PrescriptionMedication(
  val name: String = "",
  val dosage: String = "",
  val frequency: String = "",
  val duration: String = "",
  val instructions: String = "",
)

data class Patient(
  val id: String = "",
  val fullName: String = "",
  val phone: String = "",
  val email: String = "",
  val age: Long = 0L,
  val gender: String = "Female",
  val allergies: String = "",
  val medicalNotes: String = "",
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

data class Appointment(
  val id: String = "",
  val patientId: String = "",
  val patientName: String = "",
  val dateIso: String = "",
  val timeSlot: String = "",
  val durationMinutes: Long = 30L,
  val treatmentType: String = "",
  val toothNumbers: String = "",
  val clinicalNotes: String = "",
  val status: String = VisitStatus.SCHEDULED.name,
  val estimatedFee: Double = 0.0,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
) {
  val visitStatus: VisitStatus
    get() = VisitStatus.fromString(status)
}

data class Prescription(
  val id: String = "",
  val patientId: String = "",
  val appointmentId: String? = null,
  val rxCode: String = "",
  val diagnosis: String = "",
  val medications: List<PrescriptionMedication> = emptyList(),
  val doctorNotes: String = "",
  val issuedAt: Long = System.currentTimeMillis(),
)

data class Payment(
  val id: String = "",
  val patientId: String = "",
  val appointmentId: String? = null,
  val invoiceNumber: String = "",
  val treatmentDescription: String = "",
  val totalAmount: Double = 0.0,
  val discountAmount: Double = 0.0,
  val paidAmount: Double = 0.0,
  val paymentMethod: String = PaymentMethod.CASH.name,
  val paymentStatus: String = PaymentStatus.PENDING.name,
  val notes: String = "",
  val createdAt: Long = System.currentTimeMillis(),
  val paidAt: Long = System.currentTimeMillis(),
) {
  val methodEnum: PaymentMethod
    get() = PaymentMethod.fromString(paymentMethod)

  val statusEnum: PaymentStatus
    get() = PaymentStatus.fromString(paymentStatus)

  val netTotal: Double
    get() = (totalAmount - discountAmount).coerceAtLeast(0.0)

  val balanceDue: Double
    get() = (netTotal - paidAmount).coerceAtLeast(0.0)
}

data class AppointmentWithPatient(
  val appointment: Appointment,
  val patient: Patient,
)

data class PrescriptionWithPatient(
  val prescription: Prescription,
  val patient: Patient,
)

data class PaymentWithPatient(
  val payment: Payment,
  val patient: Patient,
)

data class TreatmentPreset(
  val name: String,
  val defaultDurationMin: Int,
  val defaultFee: Double,
  val category: String,
)

object DentalCatalog {
  val treatments =
    listOf(
      TreatmentPreset("Routine Consultation & Exam", 30, 50.0, "Diagnostic"),
      TreatmentPreset("Scaling & Polishing", 45, 95.0, "Preventive"),
      TreatmentPreset("Composite Filling", 45, 140.0, "Restorative"),
      TreatmentPreset("Root Canal Therapy", 60, 380.0, "Endodontics"),
      TreatmentPreset("Crown Preparation", 60, 450.0, "Prosthodontics"),
      TreatmentPreset("Simple Extraction", 30, 120.0, "Oral Surgery"),
      TreatmentPreset("Wisdom Tooth Extraction", 60, 260.0, "Oral Surgery"),
      TreatmentPreset("Teeth Whitening", 60, 220.0, "Cosmetic"),
      TreatmentPreset("Orthodontic Adjustment", 30, 85.0, "Orthodontics"),
    )

  val medicationPresets =
    listOf(
      PrescriptionMedication("Amoxicillin", "500 mg", "Every 8 hrs", "5 days", "Take after meals"),
      PrescriptionMedication("Ibuprofen", "400 mg", "Every 8 hrs (PRN)", "3 days", "Take with food for pain"),
      PrescriptionMedication("Metronidazole", "400 mg", "Twice daily", "5 days", "Avoid alcohol"),
      PrescriptionMedication("Paracetamol", "500 mg", "Every 6 hrs (PRN)", "3 days", "For pain or fever"),
      PrescriptionMedication("Chlorhexidine 0.12%", "15 ml rinse", "Twice daily", "7 days", "Swish 30s, do not swallow"),
      PrescriptionMedication("Ketorolac", "10 mg", "Every 6 hrs (PRN)", "3 days", "Max 4 tablets/day"),
    )

  val timeSlots =
    listOf(
      "09:00 AM",
      "09:30 AM",
      "10:00 AM",
      "10:30 AM",
      "11:00 AM",
      "11:30 AM",
      "12:00 PM",
      "02:00 PM",
      "02:30 PM",
      "03:00 PM",
      "03:30 PM",
      "04:00 PM",
      "04:30 PM",
      "05:00 PM",
      "05:30 PM",
    )

  val adultTeethUpper =
    listOf("18", "17", "16", "15", "14", "13", "12", "11", "21", "22", "23", "24", "25", "26", "27", "28")

  val adultTeethLower =
    listOf("48", "47", "46", "45", "44", "43", "42", "41", "31", "32", "33", "34", "35", "36", "37", "38")
}
