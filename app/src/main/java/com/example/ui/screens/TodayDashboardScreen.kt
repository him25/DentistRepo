package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.backup.BackupStatusState
import com.example.data.model.Appointment
import com.example.data.model.AppointmentWithPatient
import com.example.data.model.ClinicMasterProfile
import com.example.data.model.VisitStatus
import com.example.ui.DashboardStats
import com.example.ui.components.AppointmentQueueCard
import com.example.ui.components.ClinicBannerBackground
import com.example.ui.components.EmptyClinicCard
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusRose
import com.example.util.DateUtils

@Composable
fun TodayDashboardScreen(
  stats: DashboardStats,
  todayAppointments: List<AppointmentWithPatient>,
  upcomingAppointments: List<AppointmentWithPatient> = emptyList(),
  clinicProfile: ClinicMasterProfile = ClinicMasterProfile(),
  backupStatus: BackupStatusState,
  onOpenClinicProfileClick: () -> Unit = {},
  onOpenMapLocation: (String) -> Unit = {},
  onOpenBackupClick: () -> Unit,
  onOpenVisit: (String) -> Unit,
  onAdvanceStage: (Appointment) -> Unit,
  onNewPatientClick: () -> Unit,
  onBookAppointmentClick: () -> Unit,
  onNewRxClick: () -> Unit,
  onRecordPaymentClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedFilter by remember { mutableStateOf<VisitStatus?>(null) }

  val activeToday =
    remember(todayAppointments) {
      todayAppointments.filter { it.appointment.visitStatus != VisitStatus.CANCELLED }
    }

  val filteredAppointments =
    remember(activeToday, selectedFilter) {
      if (selectedFilter == null) activeToday
      else activeToday.filter { it.appointment.visitStatus == selectedFilter }
    }

  Box(contentAlignment = Alignment.TopCenter, modifier = modifier.fillMaxSize()) {
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
    ) {
      item {
        ClinicHeroBanner(
          clinicProfile = clinicProfile,
          todayCount = stats.todayAppointmentsCount,
          patientCount = stats.totalPatientsCount,
          backupStatus = backupStatus,
          onOpenClinicProfileClick = onOpenClinicProfileClick,
          onOpenMapLocation = onOpenMapLocation,
          onOpenBackupClick = onOpenBackupClick,
        )
      }

      item {
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
          QuickActionChip(
            label = "New Patient",
            icon = Icons.Default.PersonAdd,
            onClick = onNewPatientClick,
            testTag = "quick_new_patient",
          )
          QuickActionChip(
            label = "Book Visit",
            icon = Icons.Default.CalendarMonth,
            onClick = onBookAppointmentClick,
            testTag = "quick_book_visit",
          )
          QuickActionChip(
            label = "Write Rx",
            icon = Icons.Default.Medication,
            onClick = onNewRxClick,
            testTag = "quick_write_rx",
          )
          QuickActionChip(
            label = "Record Pay",
            icon = Icons.Default.AccountBalanceWallet,
            onClick = onRecordPaymentClick,
            testTag = "quick_record_pay",
          )
          QuickActionChip(
            label = "Clinic Info",
            icon = Icons.Default.Storefront,
            onClick = onOpenClinicProfileClick,
            testTag = "quick_clinic_profile",
          )
          QuickActionChip(
            label = "Drive Backup",
            icon = Icons.Default.CloudUpload,
            onClick = onOpenBackupClick,
            testTag = "quick_drive_backup",
          )
        }
      }

      item {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        ) {
          Text(
            text = "Today's Scheduled Visits (${activeToday.size})",
            style = MaterialTheme.typography.titleLarge,
          )
          Text(
            text = DateUtils.formatDisplayDate(DateUtils.todayIso()),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Spacer(Modifier.height(6.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
          FilterChip(
            selected = selectedFilter == null,
            onClick = { selectedFilter = null },
            label = { Text("All (${activeToday.size})") },
          )
          listOf(
            VisitStatus.SCHEDULED,
            VisitStatus.CHECKED_IN,
            VisitStatus.IN_CHAIR,
            VisitStatus.COMPLETED,
          ).forEach { stage ->
            val count = activeToday.count { it.appointment.visitStatus == stage }
            FilterChip(
              selected = selectedFilter == stage,
              onClick = { selectedFilter = if (selectedFilter == stage) null else stage },
              label = { Text("${stage.label} ($count)") },
            )
          }
        }
      }

      if (filteredAppointments.isEmpty()) {
        item {
          EmptyClinicCard(
            title =
              if (stats.totalPatientsCount == 0) "Welcome to Dentist App"
              else "No visits in this stage today",
            subtitle =
              if (stats.totalPatientsCount == 0)
                "Start by registering your first patient or booking a visit to manage check-in, chairside care, Rx, and billing."
              else "Book a new dental appointment for today or switch filter stages above.",
            actionLabel =
              if (stats.totalPatientsCount == 0) "Register First Patient" else "Book Today's Visit",
            onAction =
              if (stats.totalPatientsCount == 0) onNewPatientClick else onBookAppointmentClick,
            actionTestTag = "today_empty_cta",
          )
        }
      } else {
        items(filteredAppointments, key = { it.appointment.id }) { item ->
          AppointmentQueueCard(
            item = item,
            onClick = { onOpenVisit(item.appointment.id) },
            onAdvanceStage = { onAdvanceStage(item.appointment) },
          )
        }
      }

      item {
        Text(
          text = "Clinic Overview",
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            KpiStatCard(
              title = "Today's Visits",
              value = stats.todayAppointmentsCount.toString(),
              subtitle = "${stats.completedTodayCount} completed",
              icon = Icons.Default.EventAvailable,
              accentColor = MaterialTheme.colorScheme.primary,
              modifier = Modifier.weight(1f),
            )
            KpiStatCard(
              title = "In Flow Now",
              value = stats.waitingOrInChairCount.toString(),
              subtitle = "Checked in or chair",
              icon = Icons.Default.MedicalServices,
              accentColor = StatusAmber,
              modifier = Modifier.weight(1f),
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            KpiStatCard(
              title = "Collected",
              value = DateUtils.formatCurrency(stats.totalCollected),
              subtitle = "Total payments",
              icon = Icons.Default.AccountBalanceWallet,
              accentColor = StatusEmerald,
              modifier = Modifier.weight(1f),
            )
            KpiStatCard(
              title = "Pending Dues",
              value = DateUtils.formatCurrency(stats.totalPendingBalance),
              subtitle = "Open balances",
              icon = Icons.Default.People,
              accentColor =
                if (stats.totalPendingBalance > 0.0) StatusRose
                else MaterialTheme.colorScheme.secondary,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      if (upcomingAppointments.isNotEmpty()) {
        item {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
          ) {
            Text(
              text = "Upcoming Scheduled (${upcomingAppointments.size})",
              style = MaterialTheme.typography.titleMedium,
            )
          }
        }
        items(upcomingAppointments.take(5), key = { "upcoming_${it.appointment.id}" }) { item ->
          AppointmentQueueCard(
            item = item,
            onClick = { onOpenVisit(item.appointment.id) },
            onAdvanceStage = { onAdvanceStage(item.appointment) },
          )
        }
      }

      item { Spacer(Modifier.height(72.dp)) }
    }
  }
}

@Composable
private fun ClinicHeroBanner(
  clinicProfile: ClinicMasterProfile,
  todayCount: Int,
  patientCount: Int,
  backupStatus: BackupStatusState,
  onOpenClinicProfileClick: () -> Unit,
  onOpenMapLocation: (String) -> Unit,
  onOpenBackupClick: () -> Unit,
) {
  val statusPillText =
    when {
      backupStatus.lastBackupAtMillis > 0L ->
        if (backupStatus.autoBackupEnabled) "DRIVE BACKUP • 15-DAY AUTO" else "DRIVE BACKUP • MANUAL"
      backupStatus.autoBackupEnabled -> "15-DAY DRIVE BACKUP • ON"
      else -> "LOCAL CLINIC • BACKUP OFF"
    }
  val resolvedMapUrl = remember(clinicProfile) { clinicProfile.resolveMapUrl() }
  val bannerHeight = if (clinicProfile.hasLocationInfo || clinicProfile.tagline.isNotBlank()) 176.dp else 156.dp

  Box(modifier = Modifier.fillMaxWidth().height(bannerHeight).clip(RoundedCornerShape(22.dp))) {
    ClinicBannerBackground(
      clinicProfile = clinicProfile,
      modifier = Modifier.fillMaxSize(),
    )
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(16.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().align(Alignment.TopStart),
      ) {
        Surface(
          color = Color.White.copy(alpha = 0.2f),
          shape = RoundedCornerShape(10.dp),
          modifier =
            Modifier.clickable(onClick = onOpenBackupClick).testTag("drive_backup_status_pill"),
        ) {
          Text(
            text = statusPillText,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onOpenClinicProfileClick,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("edit_clinic_profile_btn"),
          ) {
            Icon(
              imageVector = Icons.Default.Edit,
              contentDescription = "Edit clinic master data",
              tint = Color.White,
            )
          }
          IconButton(
            onClick = onOpenBackupClick,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("drive_backup_button"),
          ) {
            Icon(
              imageVector =
                if (backupStatus.lastBackupAtMillis > 0L) Icons.Default.CloudDone
                else Icons.Default.CloudUpload,
              contentDescription = "Google Drive backup",
              tint = Color.White,
            )
          }
        }
      }

      Column(modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()) {
        Text(
          text = clinicProfile.clinicName.ifBlank { "Dentist App" },
          style = MaterialTheme.typography.headlineMedium,
          color = Color.White,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (clinicProfile.tagline.isNotBlank()) {
          Text(
            text = clinicProfile.tagline,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(Modifier.height(2.dp))
        Text(
          text = "$todayCount scheduled today • $patientCount registered patients",
          style = MaterialTheme.typography.bodyMedium,
          color = Color.White.copy(alpha = 0.92f),
        )
        if (clinicProfile.hasLocationInfo || resolvedMapUrl != null) {
          Spacer(Modifier.height(6.dp))
          Surface(
            color = Color.White.copy(alpha = 0.18f),
            shape = RoundedCornerShape(10.dp),
            modifier =
              Modifier
                .clickable {
                  if (resolvedMapUrl != null) {
                    onOpenMapLocation(resolvedMapUrl)
                  } else {
                    onOpenClinicProfileClick()
                  }
                }
                .testTag("hero_clinic_location_pill"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
              Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = "Clinic map location",
                tint = Color.White,
                modifier = Modifier.size(14.dp),
              )
              Spacer(Modifier.width(5.dp))
              Text(
                text =
                  clinicProfile.address.ifBlank {
                    clinicProfile.mapLocation.ifBlank { "Open Clinic Map" }
                  },
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun KpiStatCard(
  title: String,
  value: String,
  subtitle: String,
  icon: ImageVector,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    shape = RoundedCornerShape(16.dp),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = accentColor,
          modifier = Modifier.size(18.dp),
        )
      }
      Spacer(Modifier.height(6.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun QuickActionChip(
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    color = MaterialTheme.colorScheme.primaryContainer,
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier.clickable(onClick = onClick).minimumInteractiveComponentSize().testTag(testTag),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.size(18.dp),
      )
      Spacer(Modifier.width(8.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
      )
    }
  }
}
