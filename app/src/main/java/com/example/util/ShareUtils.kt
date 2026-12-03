package com.example.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.example.data.calendar.GoogleCalendarService
import com.example.data.model.Appointment
import com.example.data.model.ClinicMasterProfile
import com.example.data.model.Patient
import com.example.data.model.Payment
import com.example.data.model.Prescription

object ShareUtils {
  fun buildPrescriptionText(
    patient: Patient,
    rx: Prescription,
    clinicProfile: ClinicMasterProfile = ClinicMasterProfile(),
  ): String =
    buildString {
      appendLine("${clinicProfile.clinicName.ifBlank { "Dentist App" }}")
      if (clinicProfile.tagline.isNotBlank()) {
        appendLine(clinicProfile.tagline)
      }
      if (clinicProfile.address.isNotBlank()) {
        appendLine("Address: ${clinicProfile.address}")
      }
      clinicProfile.resolveMapUrl()?.let { mapUrl ->
        appendLine("Map: $mapUrl")
      }
      appendLine("--------------------------------")
      appendLine("DENTAL PRESCRIPTION (${rx.rxCode})")
      appendLine("Date: ${DateUtils.formatTimestamp(rx.issuedAt)}")
      appendLine("Patient: ${patient.fullName} (${patient.phone})")
      if (patient.allergies.isNotBlank()) {
        appendLine("Allergies: ${patient.allergies}")
      }
      appendLine("Diagnosis: ${rx.diagnosis}")
      appendLine()
      appendLine("Medications:")
      rx.medications.forEachIndexed { idx, med ->
        appendLine("${idx + 1}. ${med.name} ${med.dosage}")
        appendLine("   ${med.frequency} for ${med.duration}")
        if (med.instructions.isNotBlank()) {
          appendLine("   Note: ${med.instructions}")
        }
      }
      if (rx.doctorNotes.isNotBlank()) {
        appendLine()
        appendLine("Post-Care Instructions:")
        appendLine(rx.doctorNotes)
      }
    }.trim()

  fun buildReceiptText(
    patient: Patient,
    payment: Payment,
    clinicProfile: ClinicMasterProfile = ClinicMasterProfile(),
  ): String =
    buildString {
      appendLine("${clinicProfile.clinicName.ifBlank { "Dentist App" }}")
      if (clinicProfile.address.isNotBlank()) {
        appendLine("Address: ${clinicProfile.address}")
      }
      clinicProfile.resolveMapUrl()?.let { mapUrl ->
        appendLine("Map: $mapUrl")
      }
      appendLine("--------------------------------")
      appendLine("DENTAL RECEIPT (${payment.invoiceNumber})")
      appendLine("Date: ${DateUtils.formatTimestamp(payment.paidAt)}")
      appendLine("Patient: ${patient.fullName} (${patient.phone})")
      appendLine("Treatment: ${payment.treatmentDescription}")
      appendLine("--------------------------------")
      appendLine("Total Fee: ${DateUtils.formatCurrency(payment.totalAmount)}")
      if (payment.discountAmount > 0.0) {
        appendLine("Discount: -${DateUtils.formatCurrency(payment.discountAmount)}")
      }
      appendLine("Net Amount: ${DateUtils.formatCurrency(payment.netTotal)}")
      appendLine("Amount Paid: ${DateUtils.formatCurrency(payment.paidAmount)} (${payment.methodEnum.label})")
      appendLine("Balance Due: ${DateUtils.formatCurrency(payment.balanceDue)}")
      appendLine("Status: ${payment.statusEnum.label}")
      if (payment.notes.isNotBlank()) {
        appendLine("Notes: ${payment.notes}")
      }
    }.trim()

  fun buildAppointmentWhatsAppMessage(
    patient: Patient,
    appointment: Appointment,
    calendarUrl: String? = null,
    clinicProfile: ClinicMasterProfile = ClinicMasterProfile(),
  ): String =
    buildString {
      val clinicTitle = clinicProfile.clinicName.ifBlank { "Dentist App" }
      appendLine("Hello ${patient.fullName},")
      appendLine()
      appendLine("Your dental appointment at $clinicTitle is confirmed:")
      appendLine("Date: ${DateUtils.formatDisplayDate(appointment.dateIso)}")
      appendLine("Time: ${appointment.timeSlot} (${appointment.durationMinutes} min)")
      appendLine("Treatment: ${appointment.treatmentType}")
      if (appointment.toothNumbers.isNotBlank()) {
        appendLine("Teeth: ${appointment.toothNumbers}")
      }
      if (appointment.estimatedFee > 0.0) {
        appendLine("Estimated Fee: ${DateUtils.formatCurrency(appointment.estimatedFee)}")
      }
      if (clinicProfile.address.isNotBlank()) {
        appendLine("Clinic Address: ${clinicProfile.address}")
      }
      clinicProfile.resolveMapUrl()?.let { mapUrl ->
        appendLine("Location in Map: $mapUrl")
      }
      val link =
        calendarUrl?.takeIf { it.isNotBlank() }
          ?: GoogleCalendarService.buildGoogleCalendarTemplateUrl(
            patient = patient,
            appointment = appointment,
            clinicProfile = clinicProfile,
          )
      appendLine()
      appendLine("Add to Google Calendar:")
      appendLine(link)
    }.trim()

  fun sharePrescription(
    context: Context,
    patient: Patient,
    rx: Prescription,
    clinicProfile: ClinicMasterProfile = ClinicMasterProfile(),
  ) {
    shareText(
      context,
      "Prescription ${rx.rxCode} - ${patient.fullName}",
      buildPrescriptionText(patient, rx, clinicProfile),
    )
  }

  fun shareReceipt(
    context: Context,
    patient: Patient,
    payment: Payment,
    clinicProfile: ClinicMasterProfile = ClinicMasterProfile(),
  ) {
    shareText(
      context,
      "Receipt ${payment.invoiceNumber} - ${patient.fullName}",
      buildReceiptText(patient, payment, clinicProfile),
    )
  }

  fun openMapLocation(context: Context, rawLocationOrUrl: String): Boolean {
    val trimmed = rawLocationOrUrl.trim()
    if (trimmed.isEmpty()) return false
    val targetUrl =
      if (
        trimmed.startsWith("http://", ignoreCase = true) ||
          trimmed.startsWith("https://", ignoreCase = true) ||
          trimmed.startsWith("geo:", ignoreCase = true)
      ) {
        trimmed
      } else {
        "https://www.google.com/maps/search/?api=1&query=${Uri.encode(trimmed)}"
      }

    val mapsIntent =
      Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
        setPackage("com.google.android.apps.maps")
        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return try {
      context.startActivity(mapsIntent)
      true
    } catch (_: Exception) {
      val browserIntent =
        Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
          if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      try {
        context.startActivity(browserIntent)
        true
      } catch (_: Exception) {
        false
      }
    }
  }

  fun normalizePhoneForWhatsApp(rawPhone: String): String {
    val trimmed = rawPhone.trim()
    val digitsOnly = trimmed.filter { it.isDigit() }
    return if (trimmed.startsWith("00") && digitsOnly.length > 2) {
      digitsOnly.drop(2)
    } else {
      digitsOnly
    }
  }

  fun buildWhatsAppIntent(
    context: Context,
    rawPhone: String,
    message: String,
  ): Intent? {
    val digits = normalizePhoneForWhatsApp(rawPhone)
    if (digits.length < 7) return null
    val waUri = Uri.parse("https://wa.me/$digits?text=${Uri.encode(message)}")
    val pm = context.packageManager

    val installedPackage =
      listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
        isPackageInstalled(pm, pkg)
      }

    return Intent(Intent.ACTION_VIEW, waUri).apply {
      if (installedPackage != null) {
        setPackage(installedPackage)
      }
      if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
  }

  fun sendWhatsAppMessage(
    context: Context,
    rawPhone: String,
    message: String,
  ): Boolean {
    val digits = normalizePhoneForWhatsApp(rawPhone)
    if (digits.length < 7) return false
    val waUri = Uri.parse("https://wa.me/$digits?text=${Uri.encode(message)}")
    val intent = buildWhatsAppIntent(context, rawPhone, message) ?: return false

    return try {
      context.startActivity(intent)
      true
    } catch (_: Exception) {
      val fallbackIntent =
        Intent(Intent.ACTION_VIEW, waUri).apply {
          if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      try {
        context.startActivity(fallbackIntent)
        true
      } catch (_: Exception) {
        false
      }
    }
  }

  private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean =
    try {
      pm.getPackageInfo(packageName, 0)
      true
    } catch (_: Exception) {
      false
    }

  private fun shareText(context: Context, subject: String, text: String) {
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(Intent.createChooser(intent, subject))
  }
}
