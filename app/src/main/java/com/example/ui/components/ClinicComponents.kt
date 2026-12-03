package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppointmentWithPatient
import com.example.data.model.BannerBackgroundStyle
import com.example.data.model.ClinicMasterProfile
import com.example.data.model.Patient
import com.example.data.model.Payment
import com.example.data.model.PaymentStatus
import com.example.data.model.Prescription
import com.example.data.model.VisitStatus
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.ui.theme.StatusRose
import com.example.ui.theme.StatusRoseBg
import com.example.ui.theme.StatusSlate
import com.example.ui.theme.StatusSlateBg
import com.example.util.DateUtils
import java.io.File

@Composable
fun ClinicBannerBackground(
  clinicProfile: ClinicMasterProfile,
  modifier: Modifier = Modifier,
) {
  val customFile =
    remember(clinicProfile.customBackgroundPath) {
      clinicProfile.customBackgroundPath.takeIf { it.isNotBlank() }?.let { File(it) }
    }
  val hasValidCustomFile = customFile?.exists() == true

  Box(modifier = modifier) {
    when {
      clinicProfile.backgroundEnum == BannerBackgroundStyle.CUSTOM_PHOTO && hasValidCustomFile -> {
        AsyncImage(
          model = customFile,
          contentDescription = stringResource(R.string.clinic_banner_desc),
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
      clinicProfile.backgroundEnum == BannerBackgroundStyle.DENTAL_CARE -> {
        Image(
          painter = painterResource(id = R.drawable.img_dental_care),
          contentDescription = stringResource(R.string.clinic_banner_desc),
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
      clinicProfile.backgroundEnum == BannerBackgroundStyle.TEAL_GRADIENT -> {
        Box(
          modifier =
            Modifier.fillMaxSize().background(
              Brush.linearGradient(
                colors = listOf(Color(0xFF0B4F4A), Color(0xFF0F766E), Color(0xFF14B8A6))
              )
            )
        )
      }
      clinicProfile.backgroundEnum == BannerBackgroundStyle.SLATE_GRADIENT -> {
        Box(
          modifier =
            Modifier.fillMaxSize().background(
              Brush.linearGradient(
                colors = listOf(Color(0xFF1E293B), Color(0xFF334155), Color(0xFF475569))
              )
            )
        )
      }
      else -> {
        Image(
          painter = painterResource(id = R.drawable.img_clinic_banner),
          contentDescription = stringResource(R.string.clinic_banner_desc),
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }

    Box(
      modifier =
        Modifier.fillMaxSize().background(
          Brush.verticalGradient(colors = listOf(Color(0x330B3B37), Color(0xCC0A2E2B)))
        )
    )
  }
}

@Composable
fun PatientAvatar(
  fullName: String,
  size: Dp = 44.dp,
  modifier: Modifier = Modifier,
) {
  val initials =
    fullName
      .trim()
      .split(" ")
      .filter { it.isNotBlank() }
      .take(2)
      .mapNotNull { it.firstOrNull()?.uppercaseChar() }
      .joinToString("")
      .ifBlank { "PT" }

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
  ) {
    Text(
      text = initials,
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.onPrimaryContainer,
      fontWeight = FontWeight.Bold,
    )
  }
}

@Composable
fun VisitStatusBadge(status: VisitStatus, modifier: Modifier = Modifier) {
  val (bg, fg) =
    when (status) {
      VisitStatus.SCHEDULED -> StatusSlateBg to StatusSlate
      VisitStatus.CHECKED_IN -> StatusAmberBg to StatusAmber
      VisitStatus.IN_CHAIR -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
      VisitStatus.COMPLETED -> StatusEmeraldBg to StatusEmerald
      VisitStatus.CANCELLED -> StatusRoseBg to StatusRose
    }
  Surface(color = bg, shape = RoundedCornerShape(999.dp), modifier = modifier) {
    Text(
      text = status.label,
      style = MaterialTheme.typography.labelSmall,
      color = fg,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
    )
  }
}

@Composable
fun AppointmentQueueCard(
  item: AppointmentWithPatient,
  onClick: () -> Unit,
  onAdvanceStage: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val appt = item.appointment
  val pat = item.patient
  val nextStage = appt.visitStatus.nextStage()

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    shape = RoundedCornerShape(18.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
        .testTag("visit_card_${appt.id}"),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        PatientAvatar(fullName = pat.fullName, size = 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = pat.fullName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${DateUtils.formatShortDate(appt.dateIso)} • ${appt.timeSlot} (${appt.durationMinutes}m)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        VisitStatusBadge(status = appt.visitStatus)
      }

      Spacer(Modifier.height(8.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = appt.treatmentType,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (appt.toothNumbers.isNotBlank()) {
            Text(
              text = "Teeth: ${appt.toothNumbers}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        if (nextStage != null) {
          FilledTonalButton(
            onClick = onAdvanceStage,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("advance_visit_${appt.id}"),
          ) {
            Text(nextStage.label)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
          }
        }
      }
    }
  }
}

@Composable
fun EmptyClinicCard(
  title: String,
  subtitle: String,
  actionLabel: String,
  onAction: () -> Unit,
  actionTestTag: String = "",
  modifier: Modifier = Modifier,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    shape = RoundedCornerShape(20.dp),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.fillMaxWidth().padding(20.dp),
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_dental_care),
        contentDescription = stringResource(R.string.empty_illustration_desc),
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(96.dp).clip(RoundedCornerShape(18.dp)),
      )
      Spacer(Modifier.height(12.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(14.dp))
      Button(
        onClick = onAction,
        modifier =
          Modifier
            .minimumInteractiveComponentSize()
            .let { if (actionTestTag.isNotBlank()) it.testTag(actionTestTag) else it },
      ) {
        Text(actionLabel)
      }
    }
  }
}

@Composable
fun PrescriptionCard(
  patient: Patient,
  rx: Prescription,
  onShare: () -> Unit,
  onWhatsApp: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    shape = RoundedCornerShape(18.dp),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${rx.rxCode} • ${patient.fullName}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "${rx.diagnosis} • ${DateUtils.formatTimestamp(rx.issuedAt)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
          Icon(Icons.Default.DeleteOutline, contentDescription = "Delete prescription")
        }
      }

      Spacer(Modifier.height(8.dp))
      rx.medications.forEach { med ->
        Text(
          text = "• ${med.name} ${med.dosage} — ${med.frequency} (${med.duration})",
          style = MaterialTheme.typography.bodyMedium,
        )
      }

      if (rx.doctorNotes.isNotBlank()) {
        Spacer(Modifier.height(6.dp))
        Text(
          text = "Advice: ${rx.doctorNotes}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Spacer(Modifier.height(10.dp))
      HorizontalDivider()
      Spacer(Modifier.height(8.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = onShare,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
        ) {
          Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Share Rx")
        }
        FilledTonalButton(
          onClick = onWhatsApp,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
        ) {
          Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("WhatsApp")
        }
      }
    }
  }
}

@Composable
fun PaymentInvoiceCard(
  patient: Patient,
  payment: Payment,
  onCollectBalance: () -> Unit,
  onShare: () -> Unit,
  onWhatsApp: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val (statusBg, statusFg) =
    when (payment.statusEnum) {
      PaymentStatus.PAID -> StatusEmeraldBg to StatusEmerald
      PaymentStatus.PARTIAL -> StatusAmberBg to StatusAmber
      PaymentStatus.PENDING -> StatusRoseBg to StatusRose
    }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    shape = RoundedCornerShape(18.dp),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${payment.invoiceNumber} • ${patient.fullName}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = payment.treatmentDescription,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Surface(color = statusBg, shape = RoundedCornerShape(999.dp)) {
          Text(
            text = payment.statusEnum.label,
            style = MaterialTheme.typography.labelSmall,
            color = statusFg,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      Spacer(Modifier.height(10.dp))
      Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Column {
          Text("Net Fee", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text(DateUtils.formatCurrency(payment.netTotal), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text("Paid (${payment.methodEnum.label})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text(DateUtils.formatCurrency(payment.paidAmount), style = MaterialTheme.typography.bodyMedium, color = StatusEmerald, fontWeight = FontWeight.SemiBold)
        }
        Column(horizontalAlignment = Alignment.End) {
          Text("Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text(
            DateUtils.formatCurrency(payment.balanceDue),
            style = MaterialTheme.typography.bodyMedium,
            color = if (payment.balanceDue > 0.0) StatusRose else MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
          )
        }
      }

      Spacer(Modifier.height(10.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        if (payment.balanceDue > 0.0) {
          Button(
            onClick = onCollectBalance,
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
          ) {
            Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Collect")
          }
        }
        OutlinedButton(
          onClick = onShare,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
        ) {
          Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Receipt")
        }
        FilledTonalButton(
          onClick = onWhatsApp,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
        ) {
          Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("WA")
        }
      }
    }
  }
}
