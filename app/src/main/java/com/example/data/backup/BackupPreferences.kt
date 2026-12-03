package com.example.data.backup

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BannerBackgroundStyle
import com.example.data.model.ClinicMasterProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.backupDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "clinic_backup_prefs")

data class BackupStatusState(
  val autoBackupEnabled: Boolean = true,
  val lastBackupAtMillis: Long = 0L,
  val lastBackupStatus: String = "15-day Google Drive backup enabled",
  val lastBackupSummary: String = "",
)

data class ClinicStaffEmails(
  val doctorEmail: String = "",
  val compounderEmail: String = "",
)

data class HourlyWhatsAppSchedule(
  val active: Boolean = false,
  val patientId: String = "",
  val patientName: String = "",
  val phone: String = "",
  val message: String = "",
  val appointmentId: String = "",
  val startedAtMillis: Long = 0L,
  val lastNotifiedAtMillis: Long = 0L,
  val notifyCount: Int = 0,
)

class BackupPreferences(private val context: Context) {
  private object Keys {
    val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
    val LAST_BACKUP_AT = longPreferencesKey("last_backup_at_millis")
    val LAST_BACKUP_STATUS = stringPreferencesKey("last_backup_status")
    val LAST_BACKUP_SUMMARY = stringPreferencesKey("last_backup_summary")
    val DOCTOR_EMAIL = stringPreferencesKey("doctor_reminder_email")
    val COMPOUNDER_EMAIL = stringPreferencesKey("compounder_reminder_email")

    val CLINIC_NAME = stringPreferencesKey("clinic_master_name")
    val CLINIC_TAGLINE = stringPreferencesKey("clinic_master_tagline")
    val CLINIC_ADDRESS = stringPreferencesKey("clinic_master_address")
    val CLINIC_MAP_LOCATION = stringPreferencesKey("clinic_master_map_location")
    val CLINIC_BG_STYLE = stringPreferencesKey("clinic_master_bg_style")
    val CLINIC_BG_CUSTOM_PATH = stringPreferencesKey("clinic_master_bg_custom_path")

    val WA_HOURLY_ACTIVE = booleanPreferencesKey("wa_hourly_active")
    val WA_HOURLY_PATIENT_ID = stringPreferencesKey("wa_hourly_patient_id")
    val WA_HOURLY_PATIENT_NAME = stringPreferencesKey("wa_hourly_patient_name")
    val WA_HOURLY_PHONE = stringPreferencesKey("wa_hourly_phone")
    val WA_HOURLY_MESSAGE = stringPreferencesKey("wa_hourly_message")
    val WA_HOURLY_APPT_ID = stringPreferencesKey("wa_hourly_appt_id")
    val WA_HOURLY_STARTED_AT = longPreferencesKey("wa_hourly_started_at")
    val WA_HOURLY_LAST_NOTIFIED_AT = longPreferencesKey("wa_hourly_last_notified_at")
    val WA_HOURLY_COUNT = intPreferencesKey("wa_hourly_count")
  }

  val clinicProfileFlow: Flow<ClinicMasterProfile> =
    context.backupDataStore.data.map { prefs ->
      ClinicMasterProfile(
        clinicName = prefs[Keys.CLINIC_NAME]?.takeIf { it.isNotBlank() } ?: "Dentist App",
        tagline = prefs[Keys.CLINIC_TAGLINE] ?: "",
        address = prefs[Keys.CLINIC_ADDRESS] ?: "",
        mapLocation = prefs[Keys.CLINIC_MAP_LOCATION] ?: "",
        backgroundStyle =
          prefs[Keys.CLINIC_BG_STYLE] ?: BannerBackgroundStyle.CLINIC_LOUNGE.name,
        customBackgroundPath = prefs[Keys.CLINIC_BG_CUSTOM_PATH] ?: "",
      )
    }

  suspend fun getClinicProfileOnce(): ClinicMasterProfile = clinicProfileFlow.first()

  suspend fun saveClinicProfile(profile: ClinicMasterProfile) {
    context.backupDataStore.edit { prefs ->
      prefs[Keys.CLINIC_NAME] = profile.clinicName.trim().ifBlank { "Dentist App" }
      prefs[Keys.CLINIC_TAGLINE] = profile.tagline.trim()
      prefs[Keys.CLINIC_ADDRESS] = profile.address.trim()
      prefs[Keys.CLINIC_MAP_LOCATION] = profile.mapLocation.trim()
      prefs[Keys.CLINIC_BG_STYLE] = profile.backgroundStyle
      prefs[Keys.CLINIC_BG_CUSTOM_PATH] = profile.customBackgroundPath
    }
  }

  val statusFlow: Flow<BackupStatusState> =
    context.backupDataStore.data.map { prefs ->
      BackupStatusState(
        autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: true,
        lastBackupAtMillis = prefs[Keys.LAST_BACKUP_AT] ?: 0L,
        lastBackupStatus =
          prefs[Keys.LAST_BACKUP_STATUS] ?: "Connect Google Drive to start 15-day backups",
        lastBackupSummary = prefs[Keys.LAST_BACKUP_SUMMARY] ?: "",
      )
    }

  val staffEmailsFlow: Flow<ClinicStaffEmails> =
    context.backupDataStore.data.map { prefs ->
      ClinicStaffEmails(
        doctorEmail = prefs[Keys.DOCTOR_EMAIL] ?: "",
        compounderEmail = prefs[Keys.COMPOUNDER_EMAIL] ?: "",
      )
    }

  val hourlyWhatsAppFlow: Flow<HourlyWhatsAppSchedule> =
    context.backupDataStore.data.map { prefs ->
      HourlyWhatsAppSchedule(
        active = prefs[Keys.WA_HOURLY_ACTIVE] ?: false,
        patientId = prefs[Keys.WA_HOURLY_PATIENT_ID] ?: "",
        patientName = prefs[Keys.WA_HOURLY_PATIENT_NAME] ?: "",
        phone = prefs[Keys.WA_HOURLY_PHONE] ?: "",
        message = prefs[Keys.WA_HOURLY_MESSAGE] ?: "",
        appointmentId = prefs[Keys.WA_HOURLY_APPT_ID] ?: "",
        startedAtMillis = prefs[Keys.WA_HOURLY_STARTED_AT] ?: 0L,
        lastNotifiedAtMillis = prefs[Keys.WA_HOURLY_LAST_NOTIFIED_AT] ?: 0L,
        notifyCount = prefs[Keys.WA_HOURLY_COUNT] ?: 0,
      )
    }

  suspend fun saveStaffEmails(doctorEmail: String, compounderEmail: String) {
    context.backupDataStore.edit { prefs ->
      prefs[Keys.DOCTOR_EMAIL] = doctorEmail.trim()
      prefs[Keys.COMPOUNDER_EMAIL] = compounderEmail.trim()
    }
  }

  suspend fun saveHourlyWhatsAppSchedule(
    patientId: String,
    patientName: String,
    phone: String,
    message: String,
    appointmentId: String?,
  ) {
    val now = System.currentTimeMillis()
    context.backupDataStore.edit { prefs ->
      prefs[Keys.WA_HOURLY_ACTIVE] = true
      prefs[Keys.WA_HOURLY_PATIENT_ID] = patientId
      prefs[Keys.WA_HOURLY_PATIENT_NAME] = patientName
      prefs[Keys.WA_HOURLY_PHONE] = phone.trim()
      prefs[Keys.WA_HOURLY_MESSAGE] = message
      prefs[Keys.WA_HOURLY_APPT_ID] = appointmentId ?: ""
      prefs[Keys.WA_HOURLY_STARTED_AT] = now
      prefs[Keys.WA_HOURLY_LAST_NOTIFIED_AT] = 0L
      prefs[Keys.WA_HOURLY_COUNT] = 0
    }
  }

  suspend fun recordHourlyWhatsAppPing(timestampMillis: Long) {
    context.backupDataStore.edit { prefs ->
      prefs[Keys.WA_HOURLY_LAST_NOTIFIED_AT] = timestampMillis
      prefs[Keys.WA_HOURLY_COUNT] = (prefs[Keys.WA_HOURLY_COUNT] ?: 0) + 1
    }
  }

  suspend fun clearHourlyWhatsAppSchedule() {
    context.backupDataStore.edit { prefs ->
      prefs[Keys.WA_HOURLY_ACTIVE] = false
    }
  }

  suspend fun setAutoBackupEnabled(enabled: Boolean) {
    context.backupDataStore.edit { prefs -> prefs[Keys.AUTO_BACKUP_ENABLED] = enabled }
  }

  suspend fun recordBackupOutcome(
    timestampMillis: Long?,
    statusMessage: String,
    summary: String? = null,
  ) {
    context.backupDataStore.edit { prefs ->
      if (timestampMillis != null && timestampMillis > 0L) {
        prefs[Keys.LAST_BACKUP_AT] = timestampMillis
      }
      prefs[Keys.LAST_BACKUP_STATUS] = statusMessage
      if (summary != null) {
        prefs[Keys.LAST_BACKUP_SUMMARY] = summary
      }
    }
  }
}
