package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.backup.ClinicStaffEmails
import com.example.data.backup.HourlyWhatsAppSchedule
import com.example.data.calendar.CalendarInviteResult
import com.example.data.calendar.GoogleCalendarService
import com.example.data.model.Appointment
import com.example.data.model.ClinicMasterProfile
import com.example.data.model.Patient
import com.example.data.reminder.ClinicNotificationHelper
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.util.DateUtils
import com.example.util.ShareUtils
import kotlinx.coroutines.launch

private tailrec fun Context.findActivityOrNull(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityOrNull()
    else -> null
  }

private enum class PendingNotificationAction {
  MOBILE_APPOINTMENT,
  HOURLY_WHATSAPP,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SendCalendarAndWhatsAppSheet(
  patient: Patient,
  appointment: Appointment? = null,
  initialMessage: String? = null,
  clinicProfile: ClinicMasterProfile = ClinicMasterProfile(),
  staffEmails: ClinicStaffEmails = ClinicStaffEmails(),
  hourlySchedule: HourlyWhatsAppSchedule = HourlyWhatsAppSchedule(),
  onSaveStaffEmails: (doctorEmail: String, compounderEmail: String) -> Unit = { _, _ -> },
  onScheduleMobileReminder: (Appointment, Patient, String) -> Unit = { _, _, _ -> },
  onStartHourlyWhatsApp: (Patient, String?, String, String) -> Unit = { _, _, _, _ -> },
  onStopHourlyWhatsApp: () -> Unit = {},
  onUpdatePatientContact: (Patient) -> Unit,
  onFeedback: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val activity = remember(context) { context.findActivityOrNull() }
  val scope = rememberCoroutineScope()
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var emailInput by remember(patient.id) { mutableStateOf(patient.email) }
  var doctorEmailInput by remember { mutableStateOf(staffEmails.doctorEmail) }
  var compounderEmailInput by remember { mutableStateOf(staffEmails.compounderEmail) }
  var staffFieldsEdited by remember { mutableStateOf(false) }

  LaunchedEffect(staffEmails) {
    if (!staffFieldsEdited) {
      doctorEmailInput = staffEmails.doctorEmail
      compounderEmailInput = staffEmails.compounderEmail
    }
  }

  var phoneInput by remember(patient.id) { mutableStateOf(patient.phone) }
  var createdCalendarLink by remember(appointment?.id, clinicProfile) {
    mutableStateOf<String?>(
      if (appointment != null)
        GoogleCalendarService.buildGoogleCalendarTemplateUrl(
          patient = patient,
          appointment = appointment,
          patientEmail = emailInput,
          doctorEmail = doctorEmailInput,
          compounderEmail = compounderEmailInput,
          clinicProfile = clinicProfile,
        )
      else null
    )
  }
  var messageText by remember(patient.id, appointment?.id, initialMessage, clinicProfile) {
    mutableStateOf(
      initialMessage
        ?: if (appointment != null) {
          ShareUtils.buildAppointmentWhatsAppMessage(
            patient = patient,
            appointment = appointment,
            calendarUrl = createdCalendarLink,
            clinicProfile = clinicProfile,
          )
        } else {
          buildString {
            val clinicName = clinicProfile.clinicName.ifBlank { "your dental clinic" }
            append("Hello ${patient.fullName}, this is a message from $clinicName.")
            if (clinicProfile.address.isNotBlank()) {
              append("\nAddress: ${clinicProfile.address}")
            }
            clinicProfile.resolveMapUrl()?.let { mapUrl ->
              append("\nLocation in Map: $mapUrl")
            }
          }
        }
    )
  }

  var isSendingCalendar by remember { mutableStateOf(false) }
  var calendarSuccessMessage by remember { mutableStateOf<String?>(null) }
  var calendarError by remember { mutableStateOf<String?>(null) }
  var whatsAppError by remember { mutableStateOf<String?>(null) }
  var mobileReminderNote by remember { mutableStateOf<String?>(null) }
  var pendingNotificationAction by remember { mutableStateOf<PendingNotificationAction?>(null) }

  fun applyCalendarResult(result: CalendarInviteResult) {
    when (result) {
      is CalendarInviteResult.Success -> {
        isSendingCalendar = false
        calendarError = null
        createdCalendarLink = result.eventLink
        if (appointment != null) {
          messageText =
            ShareUtils.buildAppointmentWhatsAppMessage(
              patient = patient,
              appointment = appointment,
              calendarUrl = result.eventLink,
              clinicProfile = clinicProfile,
            )
        }
        val invited =
          GoogleCalendarService.collectAttendeeEmails(
            patientEmail = emailInput,
            doctorEmail = doctorEmailInput,
            compounderEmail = compounderEmailInput,
          )
        calendarSuccessMessage =
          if (result.inviteEmailed && invited.isNotEmpty()) {
            "Google Calendar invite & reminders sent to ${invited.joinToString(", ")}"
          } else {
            "Event & reminders added to your Google Calendar"
          }
        onFeedback(calendarSuccessMessage!!)
      }
      is CalendarInviteResult.Error -> {
        isSendingCalendar = false
        calendarError = result.message
      }
      is CalendarInviteResult.NeedsConsent -> Unit
    }
  }

  val consentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
      if (appointment == null || activity == null) {
        isSendingCalendar = false
        return@rememberLauncherForActivityResult
      }
      if (res.resultCode == Activity.RESULT_OK) {
        scope.launch {
          val result =
            GoogleCalendarService.handleConsentResultAndSendInvite(
              activity = activity,
              intentData = res.data,
              patient = patient,
              appointment = appointment,
              recipientEmail = emailInput,
              doctorEmail = doctorEmailInput,
              compounderEmail = compounderEmailInput,
              clinicProfile = clinicProfile,
            )
          applyCalendarResult(result)
        }
      } else {
        isSendingCalendar = false
        calendarError = GoogleCalendarService.describeConsentCancellation(activity, res.data)
      }
    }

  fun persistContactAndStaff() {
    val cleanEmail = emailInput.trim()
    val cleanPhone = phoneInput.trim()
    if (cleanPhone.isNotEmpty() && (cleanEmail != patient.email || cleanPhone != patient.phone)) {
      onUpdatePatientContact(patient.copy(email = cleanEmail, phone = cleanPhone))
    }
    val cleanDoctor = doctorEmailInput.trim()
    val cleanCompounder = compounderEmailInput.trim()
    if (cleanDoctor != staffEmails.doctorEmail || cleanCompounder != staffEmails.compounderEmail) {
      onSaveStaffEmails(cleanDoctor, cleanCompounder)
    }
  }

  fun executeMobileReminder() {
    val appt = appointment ?: return
    persistContactAndStaff()
    onScheduleMobileReminder(appt, patient, messageText)
    mobileReminderNote = "Mobile notification alert scheduled 30 min before visit."
  }

  fun executeStartHourlyWhatsApp() {
    if (ShareUtils.normalizePhoneForWhatsApp(phoneInput).length < 7) {
      whatsAppError = "Enter a valid phone number with at least 7 digits."
      return
    }
    persistContactAndStaff()
    onStartHourlyWhatsApp(patient, appointment?.id, phoneInput, messageText)
    mobileReminderNote = "Hourly WhatsApp reminder active (alerts every 1 hour)."
  }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      val action = pendingNotificationAction
      pendingNotificationAction = null
      if (!granted) {
        mobileReminderNote =
          "Notification permission was denied. Allow notifications in Android Settings to receive mobile and hourly reminders."
        return@rememberLauncherForActivityResult
      }
      when (action) {
        PendingNotificationAction.MOBILE_APPOINTMENT -> executeMobileReminder()
        PendingNotificationAction.HOURLY_WHATSAPP -> executeStartHourlyWhatsApp()
        null -> Unit
      }
    }

  fun triggerWithNotificationPermission(action: PendingNotificationAction) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      !ClinicNotificationHelper.hasNotificationPermission(context)
    ) {
      pendingNotificationAction = action
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else {
      when (action) {
        PendingNotificationAction.MOBILE_APPOINTMENT -> executeMobileReminder()
        PendingNotificationAction.HOURLY_WHATSAPP -> executeStartHourlyWhatsApp()
      }
    }
  }

  val hasAnyRecipientEmail =
    remember(emailInput, doctorEmailInput, compounderEmailInput) {
      GoogleCalendarService.collectAttendeeEmails(
          emailInput,
          doctorEmailInput,
          compounderEmailInput,
        )
        .isNotEmpty()
    }

  val isHourlyActiveForThisPatient =
    hourlySchedule.active && hourlySchedule.patientId == patient.id

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .navigationBarsPadding()
          .imePadding()
    ) {
      Text(
        text = if (appointment != null) "Send Calendar & WhatsApp" else "Message Patient on WhatsApp",
        style = MaterialTheme.typography.headlineSmall,
      )
      Spacer(Modifier.height(4.dp))
      Text(
        text =
          if (appointment != null) {
            "${patient.fullName} • ${DateUtils.formatDisplayDate(appointment.dateIso)} at ${appointment.timeSlot}"
          } else {
            "${patient.fullName} • ${patient.phone}"
          },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (appointment != null) {
        Spacer(Modifier.height(14.dp))
        Surface(
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text("Google Calendar Invite & Reminders", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
              value = emailInput,
              onValueChange = {
                emailInput = it
                calendarError = null
              },
              label = { Text("Patient Email (for Calendar Invite)") },
              placeholder = { Text("patient@example.com") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("notify_email_input"),
            )

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
              value = doctorEmailInput,
              onValueChange = {
                staffFieldsEdited = true
                doctorEmailInput = it
                calendarError = null
              },
              label = { Text("Doctor's Email (for Reminder)") },
              placeholder = { Text("doctor@clinic.com") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("notify_doctor_email_input"),
            )

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
              value = compounderEmailInput,
              onValueChange = {
                staffFieldsEdited = true
                compounderEmailInput = it
                calendarError = null
              },
              label = { Text("Compounder's Email (for Reminder)") },
              placeholder = { Text("assistant@clinic.com") },
              supportingText = {
                Text("Doctor & compounder emails are saved automatically for future reminders (60 min email & 30 min mobile Calendar alert).")
              },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("notify_compounder_email_input"),
            )

            Spacer(Modifier.height(6.dp))
            Text(
              text =
                "Permission needed: Google Calendar (calendar.events) when prompted to create the event and send reminders. Or tap the external icon on the right to open Google Calendar directly.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (calendarSuccessMessage != null) {
              Spacer(Modifier.height(8.dp))
              Surface(
                color = StatusEmeraldBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                  Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = StatusEmerald,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(Modifier.width(8.dp))
                  Text(
                    text = calendarSuccessMessage!!,
                    style = MaterialTheme.typography.labelLarge,
                    color = StatusEmerald,
                  )
                }
              }
            }

            if (calendarError != null) {
              Spacer(Modifier.height(8.dp))
              Text(
                text = calendarError!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
              TextButton(
                onClick = {
                  persistContactAndStaff()
                  GoogleCalendarService.openDeviceOrWebCalendar(
                    context = context,
                    patient = patient,
                    appointment = appointment,
                    recipientEmail = emailInput,
                    doctorEmail = doctorEmailInput,
                    compounderEmail = compounderEmailInput,
                    clinicProfile = clinicProfile,
                  )
                },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Open Google Calendar App Instead")
              }
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              Button(
                onClick = {
                  if (activity == null) {
                    calendarError = "Unable to access Activity for Google Calendar authorization."
                    return@Button
                  }
                  persistContactAndStaff()
                  calendarError = null
                  calendarSuccessMessage = null
                  isSendingCalendar = true
                  scope.launch {
                    val result =
                      GoogleCalendarService.authorizeAndSendInvite(
                        activity = activity,
                        patient = patient,
                        appointment = appointment,
                        recipientEmail = emailInput,
                        doctorEmail = doctorEmailInput,
                        compounderEmail = compounderEmailInput,
                        clinicProfile = clinicProfile,
                      )
                    if (result is CalendarInviteResult.NeedsConsent) {
                      consentLauncher.launch(IntentSenderRequest.Builder(result.intentSender).build())
                    } else {
                      applyCalendarResult(result)
                    }
                  }
                },
                enabled = !isSendingCalendar,
                modifier =
                  Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("send_google_calendar_btn"),
              ) {
                if (isSendingCalendar) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                  )
                  Spacer(Modifier.width(8.dp))
                  Text("Sending...")
                } else {
                  Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text(if (hasAnyRecipientEmail) "Send Invite & Reminders" else "Add to Calendar")
                }
              }

              OutlinedButton(
                onClick = {
                  persistContactAndStaff()
                  val opened =
                    GoogleCalendarService.openDeviceOrWebCalendar(
                      context = context,
                      patient = patient,
                      appointment = appointment,
                      recipientEmail = emailInput,
                      doctorEmail = doctorEmailInput,
                      compounderEmail = compounderEmailInput,
                      clinicProfile = clinicProfile,
                    )
                  if (!opened) {
                    calendarError = "No Calendar app or browser found on this device."
                  }
                },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("open_calendar_app_btn"),
              ) {
                Icon(Icons.Default.OpenInNew, contentDescription = "Open Calendar app", modifier = Modifier.size(16.dp))
              }
            }
          }
        }
      }

      Spacer(Modifier.height(14.dp))
      HorizontalDivider()
      Spacer(Modifier.height(14.dp))

      Text(text = "WhatsApp Message", style = MaterialTheme.typography.titleMedium)
      Spacer(Modifier.height(8.dp))
      OutlinedTextField(
        value = phoneInput,
        onValueChange = {
          phoneInput = it
          whatsAppError = null
        },
        label = { Text("Patient Phone / WhatsApp Number *") },
        supportingText = { Text("Include country code (e.g. +91 or +1) if messaging internationally") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("notify_whatsapp_phone_input"),
      )

      Spacer(Modifier.height(8.dp))
      OutlinedTextField(
        value = messageText,
        onValueChange = { messageText = it },
        label = { Text("Message to Send") },
        minLines = 4,
        maxLines = 8,
        modifier = Modifier.fillMaxWidth().testTag("notify_whatsapp_message_input"),
      )

      if (whatsAppError != null) {
        Spacer(Modifier.height(6.dp))
        Text(
          text = whatsAppError!!,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      }

      Spacer(Modifier.height(12.dp))
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(14.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Default.NotificationsActive,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = "Mobile & Hourly WhatsApp Reminders",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
          }

          if (appointment != null) {
            OutlinedButton(
              onClick = {
                triggerWithNotificationPermission(PendingNotificationAction.MOBILE_APPOINTMENT)
              },
              modifier =
                Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("schedule_mobile_reminder_btn"),
            ) {
              Icon(Icons.Default.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(8.dp))
              Text("Set Mobile Alert (30 min before visit)")
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Schedule WhatsApp Every 1 Hour",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text =
                  "Sends a mobile alert every 1 hour with a 1-tap 'Send on WhatsApp' button pre-filled with this message.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
              checked = isHourlyActiveForThisPatient,
              onCheckedChange = { enabled ->
                if (enabled) {
                  triggerWithNotificationPermission(PendingNotificationAction.HOURLY_WHATSAPP)
                } else {
                  onStopHourlyWhatsApp()
                  mobileReminderNote = "Hourly WhatsApp reminder stopped."
                }
              },
              modifier =
                Modifier.minimumInteractiveComponentSize().testTag("hourly_whatsapp_switch"),
            )
          }

          if (hourlySchedule.active) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text =
                  "Active: ${hourlySchedule.patientName} • ${hourlySchedule.notifyCount} hourly alert(s) sent",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
              )
              if (!isHourlyActiveForThisPatient) {
                TextButton(onClick = onStopHourlyWhatsApp) {
                  Text("Stop")
                }
              }
            }
          }

          if (!mobileReminderNote.isNullOrBlank()) {
            Text(
              text = mobileReminderNote.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      Spacer(Modifier.height(14.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        TextButton(
          onClick = onDismiss,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
        ) {
          Text("Done")
        }
        Button(
          onClick = {
            if (ShareUtils.normalizePhoneForWhatsApp(phoneInput).length < 7) {
              whatsAppError = "Enter a valid phone number with at least 7 digits."
              return@Button
            }
            persistContactAndStaff()
            val launched = ShareUtils.sendWhatsAppMessage(context, phoneInput, messageText)
            if (launched) {
              onFeedback("Opening WhatsApp for ${patient.fullName}")
            } else {
              whatsAppError = "Could not open WhatsApp or browser on this device."
            }
          },
          modifier =
            Modifier
              .weight(1.6f)
              .minimumInteractiveComponentSize()
              .testTag("send_whatsapp_btn"),
        ) {
          Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Send WhatsApp")
        }
      }
      Spacer(Modifier.height(20.dp))
    }
  }
}
