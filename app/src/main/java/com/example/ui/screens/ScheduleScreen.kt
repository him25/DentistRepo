package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Appointment
import com.example.data.model.AppointmentWithPatient
import com.example.data.model.VisitStatus
import com.example.ui.components.AppointmentQueueCard
import com.example.ui.components.EmptyClinicCard
import com.example.util.DateUtils

@Composable
fun ScheduleScreen(
  appointments: List<AppointmentWithPatient>,
  onOpenVisit: (String) -> Unit,
  onAdvanceStage: (Appointment) -> Unit,
  onBookAppointment: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val dateChips = remember { DateUtils.upcomingDateChips(14) }
  var selectedDateIso by remember { mutableStateOf(DateUtils.todayIso()) }
  var showAllDates by remember { mutableStateOf(false) }
  var selectedStatus by remember { mutableStateOf<VisitStatus?>(null) }

  val filtered =
    remember(appointments, selectedDateIso, showAllDates, selectedStatus) {
      appointments.filter { item ->
        val dateOk = showAllDates || item.appointment.dateIso == selectedDateIso
        val statusOk = selectedStatus == null || item.appointment.visitStatus == selectedStatus
        dateOk && statusOk
      }
    }

  Box(contentAlignment = Alignment.TopCenter, modifier = modifier.fillMaxSize()) {
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
    ) {
      item {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(text = "Appointment Schedule", style = MaterialTheme.typography.headlineMedium)
          FilterChip(
            selected = showAllDates,
            onClick = { showAllDates = !showAllDates },
            label = { Text(if (showAllDates) "All Dates" else "By Date") },
          )
        }
        Spacer(Modifier.height(8.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
          dateChips.forEach { chip ->
            val selected = !showAllDates && chip.dateIso == selectedDateIso
            Surface(
              color =
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surface,
              border =
                BorderStroke(
                  1.dp,
                  if (selected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                ),
              shape = RoundedCornerShape(14.dp),
              modifier =
                Modifier
                  .clickable {
                    showAllDates = false
                    selectedDateIso = chip.dateIso
                  }
                  .minimumInteractiveComponentSize()
                  .testTag("schedule_date_${chip.dateIso}"),
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              ) {
                Text(
                  text = if (chip.isToday) "Today" else chip.dayShort,
                  style = MaterialTheme.typography.labelSmall,
                  color =
                    if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = chip.dayNumber,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color =
                    if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = chip.monthShort,
                  style = MaterialTheme.typography.labelSmall,
                  color =
                    if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      item {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
          FilterChip(
            selected = selectedStatus == null,
            onClick = { selectedStatus = null },
            label = { Text("All (${filtered.size})") },
          )
          VisitStatus.entries.forEach { st ->
            FilterChip(
              selected = selectedStatus == st,
              onClick = { selectedStatus = if (selectedStatus == st) null else st },
              label = { Text(st.label) },
            )
          }
        }
      }

      if (filtered.isEmpty()) {
        item {
          EmptyClinicCard(
            title = "No appointments for ${if (showAllDates) "clinic" else DateUtils.formatDisplayDate(selectedDateIso)}",
            subtitle = "Book a new dental visit or switch dates above.",
            actionLabel = "Book Visit",
            onAction = { onBookAppointment(selectedDateIso) },
            actionTestTag = "schedule_empty_book_btn",
          )
        }
      } else {
        items(filtered, key = { it.appointment.id }) { item ->
          AppointmentQueueCard(
            item = item,
            onClick = { onOpenVisit(item.appointment.id) },
            onAdvanceStage = { onAdvanceStage(item.appointment) },
          )
        }
      }

      item { Spacer(Modifier.height(80.dp)) }
    }

    FloatingActionButton(
      onClick = { onBookAppointment(selectedDateIso) },
      containerColor = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
      modifier =
        Modifier
          .align(Alignment.BottomEnd)
          .padding(16.dp)
          .testTag("fab_schedule_book"),
    ) {
      Icon(Icons.Default.Add, contentDescription = "Book appointment")
    }
  }
}
