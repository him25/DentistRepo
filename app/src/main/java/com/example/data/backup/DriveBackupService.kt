package com.example.data.backup

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import com.example.data.model.Appointment
import com.example.data.model.BannerBackgroundStyle
import com.example.data.model.ClinicMasterProfile
import com.example.data.model.Patient
import com.example.data.model.Payment
import com.example.data.model.Prescription
import com.example.data.model.PrescriptionMedication
import com.example.data.repository.ClinicBackupSnapshot
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

sealed interface DriveBackupResult {
  data class Success(val summary: String, val timestampMillis: Long) : DriveBackupResult

  data class Restored(val snapshot: ClinicBackupSnapshot, val summary: String) : DriveBackupResult

  data class NeedsConsent(val intentSender: IntentSender) : DriveBackupResult

  data class Error(val message: String) : DriveBackupResult
}

object DriveBackupService {
  const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
  private const val BACKUP_FILE_NAME = "dentist_app_backup.json"
  private const val FILES_LIST_URL =
    "https://www.googleapis.com/drive/v3/files?q=name%3D%27dentist_app_backup.json%27+and+trashed%3Dfalse&orderBy=modifiedTime+desc&fields=files(id,name,modifiedTime)&spaces=drive"

  private val httpClient by lazy { OkHttpClient() }

  fun serializeSnapshot(snapshot: ClinicBackupSnapshot): String {
    val root = JSONObject()
    root.put("version", 2)
    root.put("exportedAtMillis", snapshot.exportedAtMillis)
    snapshot.clinicProfile?.let { profile ->
      root.put(
        "clinicProfile",
        JSONObject().apply {
          put("clinicName", profile.clinicName)
          put("tagline", profile.tagline)
          put("address", profile.address)
          put("mapLocation", profile.mapLocation)
          put(
            "backgroundStyle",
            if (profile.backgroundEnum == BannerBackgroundStyle.CUSTOM_PHOTO) {
              BannerBackgroundStyle.CLINIC_LOUNGE.name
            } else {
              profile.backgroundStyle
            },
          )
        },
      )
    }

    val patientsArr = JSONArray()
    snapshot.patients.forEach { p ->
      patientsArr.put(
        JSONObject().apply {
          put("id", p.id)
          put("fullName", p.fullName)
          put("phone", p.phone)
          put("email", p.email)
          put("age", p.age)
          put("gender", p.gender)
          put("allergies", p.allergies)
          put("medicalNotes", p.medicalNotes)
          put("createdAt", p.createdAt)
          put("updatedAt", p.updatedAt)
        }
      )
    }
    root.put("patients", patientsArr)

    val apptsArr = JSONArray()
    snapshot.appointments.forEach { a ->
      apptsArr.put(
        JSONObject().apply {
          put("id", a.id)
          put("patientId", a.patientId)
          put("patientName", a.patientName)
          put("dateIso", a.dateIso)
          put("timeSlot", a.timeSlot)
          put("durationMinutes", a.durationMinutes)
          put("treatmentType", a.treatmentType)
          put("toothNumbers", a.toothNumbers)
          put("clinicalNotes", a.clinicalNotes)
          put("status", a.status)
          put("estimatedFee", a.estimatedFee)
          put("createdAt", a.createdAt)
          put("updatedAt", a.updatedAt)
        }
      )
    }
    root.put("appointments", apptsArr)

    val rxArr = JSONArray()
    snapshot.prescriptions.forEach { rx ->
      val medsArr = JSONArray()
      rx.medications.forEach { m ->
        medsArr.put(
          JSONObject().apply {
            put("name", m.name)
            put("dosage", m.dosage)
            put("frequency", m.frequency)
            put("duration", m.duration)
            put("instructions", m.instructions)
          }
        )
      }
      rxArr.put(
        JSONObject().apply {
          put("id", rx.id)
          put("patientId", rx.patientId)
          if (rx.appointmentId != null) put("appointmentId", rx.appointmentId)
          put("rxCode", rx.rxCode)
          put("diagnosis", rx.diagnosis)
          put("medications", medsArr)
          put("doctorNotes", rx.doctorNotes)
          put("issuedAt", rx.issuedAt)
        }
      )
    }
    root.put("prescriptions", rxArr)

    val payArr = JSONArray()
    snapshot.payments.forEach { pay ->
      payArr.put(
        JSONObject().apply {
          put("id", pay.id)
          put("patientId", pay.patientId)
          if (pay.appointmentId != null) put("appointmentId", pay.appointmentId)
          put("invoiceNumber", pay.invoiceNumber)
          put("treatmentDescription", pay.treatmentDescription)
          put("totalAmount", pay.totalAmount)
          put("discountAmount", pay.discountAmount)
          put("paidAmount", pay.paidAmount)
          put("paymentMethod", pay.paymentMethod)
          put("paymentStatus", pay.paymentStatus)
          put("notes", pay.notes)
          put("createdAt", pay.createdAt)
          put("paidAt", pay.paidAt)
        }
      )
    }
    root.put("payments", payArr)

    return root.toString(2)
  }

  fun deserializeSnapshot(jsonRaw: String): ClinicBackupSnapshot {
    val root = JSONObject(jsonRaw)
    val exportedAt = root.optLong("exportedAtMillis", System.currentTimeMillis())

    val patientsArr = root.optJSONArray("patients") ?: JSONArray()
    val patients =
      (0 until patientsArr.length()).map { i ->
        val o = patientsArr.getJSONObject(i)
        Patient(
          id = o.optString("id"),
          fullName = o.optString("fullName"),
          phone = o.optString("phone"),
          email = o.optString("email"),
          age = o.optLong("age", 0L),
          gender = o.optString("gender", "Female"),
          allergies = o.optString("allergies"),
          medicalNotes = o.optString("medicalNotes"),
          createdAt = o.optLong("createdAt", System.currentTimeMillis()),
          updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
        )
      }

    val apptsArr = root.optJSONArray("appointments") ?: JSONArray()
    val appointments =
      (0 until apptsArr.length()).map { i ->
        val o = apptsArr.getJSONObject(i)
        Appointment(
          id = o.optString("id"),
          patientId = o.optString("patientId"),
          patientName = o.optString("patientName"),
          dateIso = o.optString("dateIso"),
          timeSlot = o.optString("timeSlot"),
          durationMinutes = o.optLong("durationMinutes", 30L),
          treatmentType = o.optString("treatmentType"),
          toothNumbers = o.optString("toothNumbers"),
          clinicalNotes = o.optString("clinicalNotes"),
          status = o.optString("status", "SCHEDULED"),
          estimatedFee = o.optDouble("estimatedFee", 0.0),
          createdAt = o.optLong("createdAt", System.currentTimeMillis()),
          updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
        )
      }

    val rxArr = root.optJSONArray("prescriptions") ?: JSONArray()
    val prescriptions =
      (0 until rxArr.length()).map { i ->
        val o = rxArr.getJSONObject(i)
        val medsArr = o.optJSONArray("medications") ?: JSONArray()
        val meds =
          (0 until medsArr.length()).map { j ->
            val m = medsArr.getJSONObject(j)
            PrescriptionMedication(
              name = m.optString("name"),
              dosage = m.optString("dosage"),
              frequency = m.optString("frequency"),
              duration = m.optString("duration"),
              instructions = m.optString("instructions"),
            )
          }
        Prescription(
          id = o.optString("id"),
          patientId = o.optString("patientId"),
          appointmentId = o.optString("appointmentId").takeIf { it.isNotBlank() },
          rxCode = o.optString("rxCode"),
          diagnosis = o.optString("diagnosis"),
          medications = meds,
          doctorNotes = o.optString("doctorNotes"),
          issuedAt = o.optLong("issuedAt", System.currentTimeMillis()),
        )
      }

    val payArr = root.optJSONArray("payments") ?: JSONArray()
    val payments =
      (0 until payArr.length()).map { i ->
        val o = payArr.getJSONObject(i)
        Payment(
          id = o.optString("id"),
          patientId = o.optString("patientId"),
          appointmentId = o.optString("appointmentId").takeIf { it.isNotBlank() },
          invoiceNumber = o.optString("invoiceNumber"),
          treatmentDescription = o.optString("treatmentDescription"),
          totalAmount = o.optDouble("totalAmount", 0.0),
          discountAmount = o.optDouble("discountAmount", 0.0),
          paidAmount = o.optDouble("paidAmount", 0.0),
          paymentMethod = o.optString("paymentMethod", "CASH"),
          paymentStatus = o.optString("paymentStatus", "PENDING"),
          notes = o.optString("notes"),
          createdAt = o.optLong("createdAt", System.currentTimeMillis()),
          paidAt = o.optLong("paidAt", System.currentTimeMillis()),
        )
      }

    val profileObj = root.optJSONObject("clinicProfile")
    val clinicProfile =
      if (profileObj != null) {
        ClinicMasterProfile(
          clinicName = profileObj.optString("clinicName").ifBlank { "Dentist App" },
          tagline = profileObj.optString("tagline"),
          address = profileObj.optString("address"),
          mapLocation = profileObj.optString("mapLocation"),
          backgroundStyle =
            profileObj.optString("backgroundStyle").ifBlank {
              BannerBackgroundStyle.CLINIC_LOUNGE.name
            },
        )
      } else null

    return ClinicBackupSnapshot(
      exportedAtMillis = exportedAt,
      patients = patients,
      appointments = appointments,
      prescriptions = prescriptions,
      payments = payments,
      clinicProfile = clinicProfile,
    )
  }

  fun summarizeSnapshot(snapshot: ClinicBackupSnapshot): String =
    "${snapshot.patients.size} patients • ${snapshot.appointments.size} visits • ${snapshot.prescriptions.size} Rx • ${snapshot.payments.size} invoices"

  suspend fun authorizeAndUploadBackup(
    context: Context,
    snapshot: ClinicBackupSnapshot,
  ): DriveBackupResult {
    return try {
      val request =
        AuthorizationRequest.builder()
          .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
          .build()
      val authResult = Identity.getAuthorizationClient(context).authorize(request).awaitTask()
      if (authResult.hasResolution()) {
        val pending = authResult.pendingIntent
        if (pending != null) {
          DriveBackupResult.NeedsConsent(pending.intentSender)
        } else {
          DriveBackupResult.Error("Google Drive permission prompt could not be opened.")
        }
      } else {
        val token = authResult.accessToken
        if (token.isNullOrBlank()) {
          DriveBackupResult.Error("Google Drive access token unavailable.")
        } else {
          uploadBackupWithToken(token, snapshot)
        }
      }
    } catch (e: Exception) {
      DriveBackupResult.Error(e.localizedMessage ?: "Failed to authorize Google Drive")
    }
  }

  suspend fun authorizeAndRestoreBackup(context: Context): DriveBackupResult {
    return try {
      val request =
        AuthorizationRequest.builder()
          .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
          .build()
      val authResult = Identity.getAuthorizationClient(context).authorize(request).awaitTask()
      if (authResult.hasResolution()) {
        val pending = authResult.pendingIntent
        if (pending != null) {
          DriveBackupResult.NeedsConsent(pending.intentSender)
        } else {
          DriveBackupResult.Error("Google Drive permission prompt could not be opened.")
        }
      } else {
        val token = authResult.accessToken
        if (token.isNullOrBlank()) {
          DriveBackupResult.Error("Google Drive access token unavailable.")
        } else {
          downloadBackupWithToken(token)
        }
      }
    } catch (e: Exception) {
      DriveBackupResult.Error(e.localizedMessage ?: "Failed to authorize Google Drive")
    }
  }

  suspend fun handleConsentAndRunBackup(
    context: Context,
    intentData: Intent?,
    snapshot: ClinicBackupSnapshot,
  ): DriveBackupResult {
    return try {
      val authResult =
        Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(intentData)
      val token = authResult.accessToken
      if (token.isNullOrBlank()) {
        DriveBackupResult.Error("Google Drive access token missing after consent.")
      } else {
        uploadBackupWithToken(token, snapshot)
      }
    } catch (e: Exception) {
      DriveBackupResult.Error(e.localizedMessage ?: "Google Drive authorization cancelled")
    }
  }

  suspend fun handleConsentAndRestore(
    context: Context,
    intentData: Intent?,
  ): DriveBackupResult {
    return try {
      val authResult =
        Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(intentData)
      val token = authResult.accessToken
      if (token.isNullOrBlank()) {
        DriveBackupResult.Error("Google Drive access token missing after consent.")
      } else {
        downloadBackupWithToken(token)
      }
    } catch (e: Exception) {
      DriveBackupResult.Error(e.localizedMessage ?: "Google Drive authorization cancelled")
    }
  }

  fun describeConsentCancellation(context: Context, intentData: Intent?): String {
    if (intentData != null) {
      try {
        Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(intentData)
      } catch (e: com.google.android.gms.common.api.ApiException) {
        return when (e.statusCode) {
          10 ->
            "Google Drive API sign-in configuration mismatch (code 10). Use 'Save Backup File (Drive / Device)' below to save manually to Google Drive."
          16 ->
            "Google account re-authentication needed on device (code 16). Please re-verify your Google account in Android Settings or use 'Save Backup File' below."
          else ->
            "Google Drive permission (${DRIVE_FILE_SCOPE}) was not granted (code ${e.statusCode})."
        }
      } catch (_: Exception) {
        // Fall through to generic message
      }
    }
    return "Google Drive permission ('See, edit, create, and delete only the specific Google Drive files you use with this app') was not granted."
  }

  private suspend fun findExistingBackupFileId(accessToken: String): String? =
    withContext(Dispatchers.IO) {
      val req =
        Request.Builder()
          .url(FILES_LIST_URL)
          .addHeader("Authorization", "Bearer $accessToken")
          .get()
          .build()
      httpClient.newCall(req).execute().use { res ->
        if (!res.isSuccessful) return@use null
        val json = JSONObject(res.body?.string().orEmpty())
        val files = json.optJSONArray("files") ?: return@use null
        if (files.length() > 0) files.getJSONObject(0).optString("id").takeIf { it.isNotBlank() }
        else null
      }
    }

  private suspend fun uploadBackupWithToken(
    accessToken: String,
    snapshot: ClinicBackupSnapshot,
  ): DriveBackupResult =
    withContext(Dispatchers.IO) {
      try {
        val jsonBody = serializeSnapshot(snapshot)
        val existingId = findExistingBackupFileId(accessToken)
        val response =
          if (existingId != null) {
            val mediaType = "application/json; charset=utf-8".toMediaType()
            val req =
              Request.Builder()
                .url("https://www.googleapis.com/upload/drive/v3/files/$existingId?uploadType=media")
                .addHeader("Authorization", "Bearer $accessToken")
                .patch(jsonBody.toRequestBody(mediaType))
                .build()
            httpClient.newCall(req).execute()
          } else {
            val boundary = "dentist_backup_${System.currentTimeMillis()}"
            val metadata =
              JSONObject().apply {
                put("name", BACKUP_FILE_NAME)
                put("mimeType", "application/json")
              }
            val multipartPayload =
              buildString {
                append("--$boundary\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(metadata.toString())
                append("\r\n--$boundary\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(jsonBody)
                append("\r\n--$boundary--\r\n")
              }
            val mediaType = "multipart/related; boundary=$boundary".toMediaType()
            val req =
              Request.Builder()
                .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart")
                .addHeader("Authorization", "Bearer $accessToken")
                .post(multipartPayload.toRequestBody(mediaType))
                .build()
            httpClient.newCall(req).execute()
          }

        response.use { res ->
          val bodyStr = res.body?.string().orEmpty()
          if (res.isSuccessful) {
            DriveBackupResult.Success(
              summary = summarizeSnapshot(snapshot),
              timestampMillis = System.currentTimeMillis(),
            )
          } else {
            val apiMsg =
              try {
                JSONObject(bodyStr).optJSONObject("error")?.optString("message")
              } catch (_: Exception) {
                null
              }
            DriveBackupResult.Error(
              apiMsg?.takeIf { it.isNotBlank() } ?: "Google Drive returned HTTP ${res.code}"
            )
          }
        }
      } catch (e: Exception) {
        DriveBackupResult.Error(e.localizedMessage ?: "Failed to upload backup to Google Drive")
      }
    }

  private suspend fun downloadBackupWithToken(accessToken: String): DriveBackupResult =
    withContext(Dispatchers.IO) {
      try {
        val fileId =
          findExistingBackupFileId(accessToken)
            ?: return@withContext DriveBackupResult.Error(
              "No $BACKUP_FILE_NAME backup file found in your Google Drive yet."
            )

        val req =
          Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
            .addHeader("Authorization", "Bearer $accessToken")
            .get()
            .build()
        httpClient.newCall(req).execute().use { res ->
          val bodyStr = res.body?.string().orEmpty()
          if (res.isSuccessful) {
            val snapshot = deserializeSnapshot(bodyStr)
            DriveBackupResult.Restored(
              snapshot = snapshot,
              summary = summarizeSnapshot(snapshot),
            )
          } else {
            DriveBackupResult.Error("Google Drive download failed (HTTP ${res.code})")
          }
        }
      } catch (e: Exception) {
        DriveBackupResult.Error(e.localizedMessage ?: "Failed to download backup from Google Drive")
      }
    }
}

internal suspend fun <T> Task<T>.awaitTask(): T =
  suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result ->
      if (cont.isActive) cont.resume(result)
    }
    addOnFailureListener { e ->
      if (cont.isActive) cont.resumeWithException(e)
    }
    addOnCanceledListener {
      cont.cancel()
    }
  }
