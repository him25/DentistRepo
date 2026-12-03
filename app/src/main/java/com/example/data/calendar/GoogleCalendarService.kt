package com.example.data.calendar

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.provider.CalendarContract
import com.example.data.model.Appointment
import com.example.data.model.ClinicMasterProfile
import com.example.data.model.Patient
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import com.example.data.backup.awaitTask
import com.example.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

sealed interface CalendarInviteResult {
  data class Success(val eventLink: String, val inviteEmailed: Boolean) : CalendarInviteResult

  data class NeedsConsent(val intentSender: IntentSender) : CalendarInviteResult

  data class Error(val message: String) : CalendarInviteResult
}

object GoogleCalendarService {
  private const val CALENDAR_EVENTS_SCOPE = "https://www.googleapis.com/auth/calendar.events"
  private const val CALENDAR_INSERT_URL =
    "https://www.googleapis.com/calendar/v3/calendars/primary/events?sendUpdates=all"

  private val httpClient by lazy { OkHttpClient() }

  fun computeStartEndMillis(appointment: Appointment): Pair<Long, Long> {
    val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val baseDate =
      try {
        dateFmt.parse(appointment.dateIso) ?: Date()
      } catch (_: Exception) {
        Date()
      }

    val (hourOfDay, minute) = DateUtils.parseHourMinute(appointment.timeSlot)
    val dateCal =
      Calendar.getInstance().apply {
        time = baseDate
        set(Calendar.HOUR_OF_DAY, hourOfDay)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }

    val startMillis = dateCal.timeInMillis
    val durationMs = appointment.durationMinutes.coerceIn(5L, 480L) * 60_000L
    return startMillis to (startMillis + durationMs)
  }

  private fun formatRfc3339Local(millis: Long, timeZone: TimeZone): String {
    val bodyFmt =
      SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { this.timeZone = timeZone }
    val offsetMillis = timeZone.getOffset(millis)
    val sign = if (offsetMillis >= 0) "+" else "-"
    val absMinutes = kotlin.math.abs(offsetMillis) / 60_000
    val hours = absMinutes / 60
    val minutes = absMinutes % 60
    return "${bodyFmt.format(Date(millis))}$sign${String.format(Locale.US, "%02d:%02d", hours, minutes)}"
  }

  private fun formatUtcCompact(millis: Long): String {
    val fmt =
      SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
      }
    return fmt.format(Date(millis))
  }

  fun buildEventTitle(
    patient: Patient,
    appointment: Appointment,
    clinicProfile: ClinicMasterProfile = ClinicMasterProfile(),
  ): String {
    val clinic = clinicProfile.clinicName.trim()
    val base = "Dental Visit: ${appointment.treatmentType} — ${patient.fullName}"
    return if (clinic.isNotBlank() && !clinic.equals("Dentist App", ignoreCase = true)) {
      "$base ($clinic)"
    } else {
      base
    }
  }

  fun buildEventDescription(
    patient: Patient,
    appointment: Appointment,
    clinicProfile: ClinicMasterProfile = ClinicMasterProfile(),
  ): String =
    buildString {
      appendLine("Clinic: ${clinicProfile.clinicName.ifBlank { "Dentist App" }}")
      if (clinicProfile.address.isNotBlank()) {
        appendLine("Address: ${clinicProfile.address}")
      }
      clinicProfile.resolveMapUrl()?.let { mapUrl ->
        appendLine("Map: $mapUrl")
      }
      appendLine("Patient: ${patient.fullName}")
      if (patient.phone.isNotBlank()) appendLine("Phone: ${patient.phone}")
      appendLine("Procedure: ${appointment.treatmentType}")
      if (appointment.toothNumbers.isNotBlank()) {
        appendLine("Treated Teeth (FDI): ${appointment.toothNumbers}")
      }
      if (appointment.clinicalNotes.isNotBlank()) {
        appendLine("Notes: ${appointment.clinicalNotes}")
      }
      appendLine("Booked via ${clinicProfile.clinicName.ifBlank { "Dentist App" }}")
    }.trim()

  data class AttendeeEntry(val email: String, val displayName: String?)

  fun collectAttendeeEmails(
    patientEmail: String,
    doctorEmail: String = "",
    compounderEmail: String = "",
  ): List<String> {
    val splitPattern = Regex("[,;\\s]+")
    val rawList =
      listOf(patientEmail, doctorEmail, compounderEmail)
        .flatMap { it.split(splitPattern) }
        .map { it.trim() }
        .filter { it.contains("@") && it.contains(".") }
    return rawList.distinctBy { it.lowercase(Locale.US) }
  }

  private fun collectAttendeeEntries(
    patientName: String,
    patientEmail: String,
    doctorEmail: String,
    compounderEmail: String,
  ): List<AttendeeEntry> {
    val splitPattern = Regex("[,;\\s]+")
    val entries = mutableListOf<AttendeeEntry>()
    val seen = mutableSetOf<String>()

    fun addRaw(raw: String, label: String?) {
      raw
        .split(splitPattern)
        .map { it.trim() }
        .filter { it.contains("@") && it.contains(".") }
        .forEach { email ->
          val key = email.lowercase(Locale.US)
          if (seen.add(key)) {
            entries.add(AttendeeEntry(email = email, displayName = label))
          }
        }
    }

    addRaw(patientEmail, patientName.takeIf { it.isNotBlank() })
    addRaw(doctorEmail, "Doctor")
    addRaw(compounderEmail, "Clinic Compounder")
    return entries
  }

  fun buildGoogleCalendarTemplateUrl(
    patient: Patient,
    appointment: Appointment,
    patientEmail: String = patient.email,
    doctorEmail: String = "",
    compounderEmail: String = "",
    clinicProfile: ClinicMasterProfile = ClinicMasterProfile(),
  ): String {
    val (startMillis, endMillis) = computeStartEndMillis(appointment)
    val title = Uri.encode(buildEventTitle(patient, appointment, clinicProfile))
    val details = Uri.encode(buildEventDescription(patient, appointment, clinicProfile))
    val dates = "${formatUtcCompact(startMillis)}/${formatUtcCompact(endMillis)}"
    val locationParam =
      clinicProfile.formattedCalendarLocation().takeIf { it.isNotBlank() }?.let {
        "&location=${Uri.encode(it)}"
      } ?: ""
    val attendeesQuery =
      collectAttendeeEmails(patientEmail, doctorEmail, compounderEmail)
        .joinToString("") { "&add=${Uri.encode(it)}" }
    return "https://calendar.google.com/calendar/render?action=TEMPLATE&text=$title&dates=$dates&details=$details$locationParam$attendeesQuery"
  }

  suspend fun authorizeAndSendInvite(
    activity: Activity,
    patient: Patient,
    appointment: Appointment,
    recipientEmail: String,
    doctorEmail: String = "",
    compounderEmail: String = "",
    clinicProfile: ClinicMasterProfile = ClinicMasterProfile(),
  ): CalendarInviteResult {
    return try {
      val request =
        AuthorizationRequest.builder()
          .setRequestedScopes(listOf(Scope(CALENDAR_EVENTS_SCOPE)))
          .build()
      val authResult = Identity.getAuthorizationClient(activity).authorize(request).awaitTask()
      if (authResult.hasResolution()) {
        val pendingIntent = authResult.pendingIntent
        if (pendingIntent != null) {
          CalendarInviteResult.NeedsConsent(pendingIntent.intentSender)
        } else {
          CalendarInviteResult.Error("Google Calendar permission dialog could not be started.")
        }
      } else {
        val token = authResult.accessToken
        if (token.isNullOrBlank()) {
          CalendarInviteResult.Error("No Google Calendar access token returned.")
        } else {
          createCalendarEventWithToken(
            accessToken = token,
            patient = patient,
            appointment = appointment,
            recipientEmail = recipientEmail,
            doctorEmail = doctorEmail,
            compounderEmail = compounderEmail,
            clinicProfile = clinicProfile,
          )
        }
      }
    } catch (e: Exception) {
      CalendarInviteResult.Error(e.localizedMessage ?: "Failed to authorize Google Calendar")
    }
  }

  suspend fun handleConsentResultAndSendInvite(
    activity: Activity,
    intentData: Intent?,
    patient: Patient,
    appointment: Appointment,
    recipientEmail: String,
    doctorEmail: String = "",
    compounderEmail: String = "",
    clinicProfile: ClinicMasterProfile = ClinicMasterProfile(),
  ): CalendarInviteResult {
    return try {
      val authResult =
        Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(intentData)
      val token = authResult.accessToken
      if (token.isNullOrBlank()) {
        CalendarInviteResult.Error("Google Calendar access token missing after consent.")
      } else {
        createCalendarEventWithToken(
          accessToken = token,
          patient = patient,
          appointment = appointment,
          recipientEmail = recipientEmail,
          doctorEmail = doctorEmail,
          compounderEmail = compounderEmail,
          clinicProfile = clinicProfile,
        )
      }
    } catch (e: Exception) {
      CalendarInviteResult.Error(e.localizedMessage ?: "Google Calendar authorization cancelled")
    }
  }

  fun describeConsentCancellation(activity: Activity, intentData: Intent?): String {
    if (intentData != null) {
      try {
        Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(intentData)
      } catch (e: com.google.android.gms.common.api.ApiException) {
        return when (e.statusCode) {
          10 ->
            "Google Calendar OAuth permission (calendar.events) failed configuration check (code 10). Tap 'Open Calendar App' on the right to send the invite directly."
          16 ->
            "Google account re-authentication needed on device (code 16). Tap 'Open Calendar App' on the right to send the invite without OAuth."
          else ->
            "Google Calendar permission (View & edit events on your calendars: calendar.events) was not granted (code ${e.statusCode})."
        }
      } catch (_: Exception) {
        // Fall through to default explanation
      }
    }
    return "Google Calendar permission needed: Allow 'See, edit, share, and permanently delete all the calendars you can access using Google Calendar' (calendar.events) when prompted, or tap 'Open Calendar App' on the right."
  }

  private suspend fun createCalendarEventWithToken(
    accessToken: String,
    patient: Patient,
    appointment: Appointment,
    recipientEmail: String,
    doctorEmail: String = "",
    compounderEmail: String = "",
    clinicProfile: ClinicMasterProfile = ClinicMasterProfile(),
  ): CalendarInviteResult =
    withContext(Dispatchers.IO) {
      try {
        val tz = TimeZone.getDefault()
        val (startMillis, endMillis) = computeStartEndMillis(appointment)
        val attendees =
          collectAttendeeEntries(
            patientName = patient.fullName,
            patientEmail = recipientEmail,
            doctorEmail = doctorEmail,
            compounderEmail = compounderEmail,
          )

        val payload =
          JSONObject().apply {
            put("summary", buildEventTitle(patient, appointment, clinicProfile))
            put("description", buildEventDescription(patient, appointment, clinicProfile))
            val loc = clinicProfile.formattedCalendarLocation()
            if (loc.isNotBlank()) {
              put("location", loc)
            }
            put(
              "start",
              JSONObject().apply {
                put("dateTime", formatRfc3339Local(startMillis, tz))
                put("timeZone", tz.id)
              },
            )
            put(
              "end",
              JSONObject().apply {
                put("dateTime", formatRfc3339Local(endMillis, tz))
                put("timeZone", tz.id)
              },
            )
            put(
              "reminders",
              JSONObject().apply {
                put("useDefault", false)
                put(
                  "overrides",
                  JSONArray().apply {
                    put(
                      JSONObject().apply {
                        put("method", "email")
                        put("minutes", 60)
                      }
                    )
                    put(
                      JSONObject().apply {
                        put("method", "popup")
                        put("minutes", 30)
                      }
                    )
                  },
                )
              },
            )
            if (attendees.isNotEmpty()) {
              put(
                "attendees",
                JSONArray().apply {
                  attendees.forEach { entry ->
                    put(
                      JSONObject().apply {
                        put("email", entry.email)
                        if (!entry.displayName.isNullOrBlank()) {
                          put("displayName", entry.displayName)
                        }
                      }
                    )
                  }
                },
              )
            }
          }

        val mediaType = "application/json; charset=utf-8".toMediaType()
        val request =
          Request.Builder()
            .url(CALENDAR_INSERT_URL)
            .addHeader("Authorization", "Bearer $accessToken")
            .post(payload.toString().toRequestBody(mediaType))
            .build()

        httpClient.newCall(request).execute().use { response ->
          val bodyStr = response.body?.string().orEmpty()
          if (response.isSuccessful) {
            val json = JSONObject(bodyStr)
            val htmlLink =
              json.optString("htmlLink").ifBlank {
                buildGoogleCalendarTemplateUrl(
                  patient = patient,
                  appointment = appointment,
                  patientEmail = recipientEmail,
                  doctorEmail = doctorEmail,
                  compounderEmail = compounderEmail,
                  clinicProfile = clinicProfile,
                )
              }
            CalendarInviteResult.Success(
              eventLink = htmlLink,
              inviteEmailed = attendees.isNotEmpty(),
            )
          } else {
            val apiMsg =
              try {
                JSONObject(bodyStr).optJSONObject("error")?.optString("message")
              } catch (_: Exception) {
                null
              }
            CalendarInviteResult.Error(
              apiMsg?.takeIf { it.isNotBlank() }
                ?: "Google Calendar API returned HTTP ${response.code}"
            )
          }
        }
      } catch (e: Exception) {
        CalendarInviteResult.Error(e.localizedMessage ?: "Unable to reach Google Calendar")
      }
    }

  fun openDeviceOrWebCalendar(
    context: Context,
    patient: Patient,
    appointment: Appointment,
    recipientEmail: String,
    doctorEmail: String = "",
    compounderEmail: String = "",
    clinicProfile: ClinicMasterProfile = ClinicMasterProfile(),
  ): Boolean {
    val (startMillis, endMillis) = computeStartEndMillis(appointment)
    val allEmails = collectAttendeeEmails(recipientEmail, doctorEmail, compounderEmail)
    val insertIntent =
      Intent(Intent.ACTION_INSERT).apply {
        data = CalendarContract.Events.CONTENT_URI
        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
        putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
        putExtra(CalendarContract.Events.TITLE, buildEventTitle(patient, appointment, clinicProfile))
        putExtra(CalendarContract.Events.DESCRIPTION, buildEventDescription(patient, appointment, clinicProfile))
        val loc = clinicProfile.formattedCalendarLocation()
        if (loc.isNotBlank()) {
          putExtra(CalendarContract.Events.EVENT_LOCATION, loc)
        }
        if (allEmails.isNotEmpty()) {
          putExtra(Intent.EXTRA_EMAIL, allEmails.joinToString(","))
        }
        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return try {
      context.startActivity(insertIntent)
      true
    } catch (_: Exception) {
      val webUrl =
        buildGoogleCalendarTemplateUrl(
          patient = patient,
          appointment = appointment,
          patientEmail = recipientEmail,
          doctorEmail = doctorEmail,
          compounderEmail = compounderEmail,
          clinicProfile = clinicProfile,
        )
      val webIntent =
        Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)).apply {
          if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      try {
        context.startActivity(webIntent)
        true
      } catch (_: Exception) {
        false
      }
    }
  }
}
