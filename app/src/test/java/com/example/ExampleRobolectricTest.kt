package com.example

import com.example.data.backup.DriveBackupService
import com.example.data.calendar.GoogleCalendarService
import com.example.data.model.Appointment
import com.example.data.model.BannerBackgroundStyle
import com.example.data.model.ClinicMasterProfile
import com.example.data.model.Patient
import com.example.data.model.Payment
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.Prescription
import com.example.data.model.PrescriptionMedication
import com.example.data.model.VisitStatus
import com.example.data.reminder.ClinicReminderScheduler
import com.example.data.repository.ClinicBackupSnapshot
import com.example.util.DateUtils
import com.example.util.ShareUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleRobolectricTest {
  @Test
  fun `clinic master profile resolves map urls and calendar location cleanly`() {
    val emptyProfile = ClinicMasterProfile()
    assertNull(emptyProfile.resolveMapUrl())
    assertEquals("Dentist App", emptyProfile.formattedCalendarLocation())

    val addressProfile =
      ClinicMasterProfile(
        clinicName = "SmileCare Dental",
        address = "Suite 204, MG Road, Bengaluru",
      )
    val addressMap = addressProfile.resolveMapUrl()
    assertNotNull(addressMap)
    assertTrue(addressMap!!.startsWith("https://www.google.com/maps/search/?api=1&query="))
    assertEquals("Suite 204, MG Road, Bengaluru", addressProfile.formattedCalendarLocation())

    val directLinkProfile =
      ClinicMasterProfile(
        clinicName = "SmileCare Dental",
        mapLocation = "https://maps.google.com/?q=12.9716,77.5946",
      )
    assertEquals("https://maps.google.com/?q=12.9716,77.5946", directLinkProfile.resolveMapUrl())

    val geoProfile = ClinicMasterProfile(mapLocation = "geo:12.9716,77.5946?q=SmileCare")
    assertEquals(
      "https://www.google.com/maps/search/?api=1&query=SmileCare",
      geoProfile.resolveMapUrl(),
    )
  }

  @Test
  fun `clinic records, sharing text, calendar description, and reminders work cleanly`() {
    val profile =
      ClinicMasterProfile(
        clinicName = "Pearl Dental Studio",
        tagline = "Dr. Rao • Endodontics",
        address = "12 Park Street",
        mapLocation = "https://maps.google.com/?q=12.97,77.59",
        backgroundStyle = BannerBackgroundStyle.TEAL_GRADIENT.name,
      )
    val patient = Patient(id = "pat_1", fullName = "Sara Lin", phone = "+1 555-0192", age = 32L)
    val appointment =
      Appointment(
        id = "apt_1",
        patientId = "pat_1",
        patientName = "Sara Lin",
        dateIso = "2026-12-03",
        timeSlot = "10:15 AM",
        durationMinutes = 45L,
        treatmentType = "Composite Filling",
        toothNumbers = "#36",
        status = VisitStatus.IN_CHAIR.name,
        estimatedFee = 160.0,
      )
    assertEquals(VisitStatus.IN_CHAIR, appointment.visitStatus)
    assertEquals(VisitStatus.COMPLETED, appointment.visitStatus.nextStage())

    val rx =
      Prescription(
        id = "rx_1",
        patientId = "pat_1",
        appointmentId = "apt_1",
        rxCode = "RX-1042",
        diagnosis = "Caries #36",
        medications = listOf(PrescriptionMedication("Ibuprofen", "400 mg", "Every 8 hrs", "3 days", "After meals")),
      )
    val payment =
      Payment(
        id = "pay_1",
        patientId = "pat_1",
        appointmentId = "apt_1",
        invoiceNumber = "INV-1001",
        treatmentDescription = "Composite Filling #36",
        totalAmount = 160.0,
        discountAmount = 20.0,
        paidAmount = 70.0,
        paymentMethod = PaymentMethod.CARD.name,
        paymentStatus = PaymentStatus.PARTIAL.name,
      )
    assertEquals(140.0, payment.netTotal, 0.01)
    assertEquals(70.0, payment.balanceDue, 0.01)

    val snapshot =
      ClinicBackupSnapshot(
        exportedAtMillis = 1_700_000_000_000L,
        patients = listOf(patient),
        appointments = listOf(appointment),
        prescriptions = listOf(rx),
        payments = listOf(payment),
        clinicProfile = profile,
      )
    assertTrue(DriveBackupService.summarizeSnapshot(snapshot).contains("1 patients"))

    val rxText = ShareUtils.buildPrescriptionText(patient, rx, profile)
    assertTrue(rxText.contains("Pearl Dental Studio"))
    assertTrue(rxText.contains("12 Park Street"))
    assertTrue(rxText.contains("https://maps.google.com/?q=12.97,77.59"))

    val receiptText = ShareUtils.buildReceiptText(patient, payment, profile)
    assertTrue(receiptText.contains("Pearl Dental Studio"))
    assertTrue(receiptText.contains("12 Park Street"))

    assertEquals("15550192", ShareUtils.normalizePhoneForWhatsApp(patient.phone))

    val eventTitle = GoogleCalendarService.buildEventTitle(patient, appointment, profile)
    assertTrue(eventTitle.contains("Pearl Dental Studio"))

    val eventDesc = GoogleCalendarService.buildEventDescription(patient, appointment, profile)
    assertTrue(eventDesc.contains("Pearl Dental Studio"))
    assertTrue(eventDesc.contains("12 Park Street"))

    assertEquals(10, DateUtils.todayIso().length)
    assertNotNull(ClinicReminderScheduler.computeMobileReminderDelayMillis(nowMillis = 1000L, appointmentStartMillis = 60L * 60_000L))
    assertNull(ClinicReminderScheduler.computeMobileReminderDelayMillis(nowMillis = 4L * 60L * 60_000L, appointmentStartMillis = 1000L))
  }
}
