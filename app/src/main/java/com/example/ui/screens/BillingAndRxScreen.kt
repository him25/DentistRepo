package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ClinicMasterProfile
import com.example.data.model.Payment
import com.example.data.model.PaymentStatus
import com.example.data.model.PaymentWithPatient
import com.example.data.model.PrescriptionWithPatient
import com.example.ui.components.EmptyClinicCard
import com.example.ui.components.PaymentInvoiceCard
import com.example.ui.components.PrescriptionCard
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusRose
import com.example.util.DateUtils
import com.example.util.ShareUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillingAndRxScreen(
  payments: List<PaymentWithPatient>,
  prescriptions: List<PrescriptionWithPatient>,
  clinicProfile: ClinicMasterProfile = ClinicMasterProfile(),
  onNewPaymentClick: () -> Unit,
  onNewRxClick: () -> Unit,
  onCollectBalance: (Payment) -> Unit,
  onDeletePrescription: (String) -> Unit,
  onWhatsAppPatient: (com.example.data.model.Patient, String) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var selectedSection by remember { mutableIntStateOf(0) }
  var paymentFilter by remember { mutableStateOf<PaymentStatus?>(null) }

  val filteredPayments =
    remember(payments, paymentFilter) {
      if (paymentFilter == null) payments
      else payments.filter { it.payment.statusEnum == paymentFilter }
    }

  val totalCollected = remember(payments) { payments.sumOf { it.payment.paidAmount } }
  val totalPending = remember(payments) { payments.sumOf { it.payment.balanceDue } }

  Box(contentAlignment = Alignment.TopCenter, modifier = modifier.fillMaxSize()) {
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
    ) {
      item {
        Text(text = "Billing & Prescriptions", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(10.dp))
        SecondaryTabRow(selectedTabIndex = selectedSection) {
          Tab(
            selected = selectedSection == 0,
            onClick = { selectedSection = 0 },
            text = { Text("Payments (${payments.size})") },
            modifier = Modifier.testTag("tab_payments"),
          )
          Tab(
            selected = selectedSection == 1,
            onClick = { selectedSection = 1 },
            text = { Text("Prescriptions (${prescriptions.size})") },
            modifier = Modifier.testTag("tab_prescriptions"),
          )
        }
      }

      if (selectedSection == 0) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth().padding(16.dp),
            ) {
              Column {
                Text(
                  text = "Revenue Collected",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = DateUtils.formatCurrency(totalCollected),
                  style = MaterialTheme.typography.headlineSmall,
                  fontWeight = FontWeight.Bold,
                  color = StatusEmerald,
                )
              }
              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = "Outstanding Balance",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = DateUtils.formatCurrency(totalPending),
                  style = MaterialTheme.typography.headlineSmall,
                  fontWeight = FontWeight.Bold,
                  color = if (totalPending > 0.0) StatusRose else MaterialTheme.colorScheme.onSurface,
                )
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
              selected = paymentFilter == null,
              onClick = { paymentFilter = null },
              label = { Text("All") },
            )
            PaymentStatus.entries.forEach { st ->
              FilterChip(
                selected = paymentFilter == st,
                onClick = { paymentFilter = if (paymentFilter == st) null else st },
                label = { Text(st.label) },
              )
            }
          }
        }

        if (filteredPayments.isEmpty()) {
          item {
            EmptyClinicCard(
              title = "No payment invoices",
              subtitle = "Record a patient payment or partial deposit for dental treatments.",
              actionLabel = "Record Payment",
              onAction = onNewPaymentClick,
              actionTestTag = "billing_empty_pay_btn",
            )
          }
        } else {
          items(filteredPayments, key = { it.payment.id }) { item ->
            PaymentInvoiceCard(
              patient = item.patient,
              payment = item.payment,
              onCollectBalance = { onCollectBalance(item.payment) },
              onShare = { ShareUtils.shareReceipt(context, item.patient, item.payment, clinicProfile) },
              onWhatsApp = {
                onWhatsAppPatient(
                  item.patient,
                  ShareUtils.buildReceiptText(item.patient, item.payment, clinicProfile),
                )
              },
            )
          }
        }
      } else {
        if (prescriptions.isEmpty()) {
          item {
            EmptyClinicCard(
              title = "No prescriptions issued",
              subtitle = "Create a digital Rx with preset dental medications and share it with patients.",
              actionLabel = "Issue Prescription",
              onAction = onNewRxClick,
              actionTestTag = "rx_empty_add_btn",
            )
          }
        } else {
          items(prescriptions, key = { it.prescription.id }) { item ->
            PrescriptionCard(
              patient = item.patient,
              rx = item.prescription,
              onShare = { ShareUtils.sharePrescription(context, item.patient, item.prescription, clinicProfile) },
              onWhatsApp = {
                onWhatsAppPatient(
                  item.patient,
                  ShareUtils.buildPrescriptionText(item.patient, item.prescription, clinicProfile),
                )
              },
              onDelete = { onDeletePrescription(item.prescription.id) },
            )
          }
        }
      }

      item { Spacer(Modifier.height(80.dp)) }
    }

    FloatingActionButton(
      onClick = if (selectedSection == 0) onNewPaymentClick else onNewRxClick,
      containerColor = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
      modifier =
        Modifier
          .align(Alignment.BottomEnd)
          .padding(16.dp)
          .testTag("fab_billing_rx"),
    ) {
      Icon(
        Icons.Default.Add,
        contentDescription = if (selectedSection == 0) "Record payment" else "Issue prescription",
      )
    }
  }
}
