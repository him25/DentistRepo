package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.People
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import android.net.Uri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.model.Appointment
import com.example.data.model.Patient
import com.example.data.model.Payment
import com.example.ui.screens.BillingAndRxScreen
import com.example.ui.screens.BookAppointmentSheet
import com.example.ui.screens.ClinicProfileSheet
import com.example.ui.screens.DriveBackupSheet
import com.example.ui.screens.PatientDetailScreen
import com.example.ui.screens.PatientEditorSheet
import com.example.ui.screens.PatientsScreen
import com.example.ui.screens.PaymentEditorSheet
import com.example.ui.screens.PrescriptionEditorSheet
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SendCalendarAndWhatsAppSheet
import com.example.ui.screens.SettleBalanceSheet
import com.example.ui.screens.TodayDashboardScreen
import com.example.ui.screens.VisitDetailScreen
import com.example.util.DateUtils
import com.example.util.ShareUtils

private object ClinicRoutes {
  const val TODAY = "today"
  const val SCHEDULE = "schedule"
  const val PATIENTS = "patients"
  const val BILLING_RX = "billing_rx"
  const val PATIENT_DETAIL = "patient/{patientId}"
  const val VISIT_DETAIL = "visit/{appointmentId}"

  fun patientDetail(patientId: String) = "patient/${Uri.encode(patientId)}"

  fun visitDetail(appointmentId: String) = "visit/${Uri.encode(appointmentId)}"
}

private data class BottomTabItem(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private sealed interface ActiveClinicSheet {
  data class PatientEditor(val initialPatient: Patient? = null, val returnToBooking: Boolean = false) :
    ActiveClinicSheet

  data class BookAppointment(
    val preselectedPatientId: String? = null,
    val initialDateIso: String = DateUtils.todayIso(),
    val initialAppointment: Appointment? = null,
  ) : ActiveClinicSheet

  data class WriteRx(
    val preselectedPatientId: String? = null,
    val appointmentId: String? = null,
    val defaultDiagnosis: String = "",
  ) : ActiveClinicSheet

  data class RecordPayment(
    val preselectedPatientId: String? = null,
    val appointmentId: String? = null,
    val defaultDescription: String = "",
    val defaultAmount: Double = 0.0,
  ) : ActiveClinicSheet

  data class SettlePayment(val payment: Payment) : ActiveClinicSheet

  data class NotifyPatient(
    val patient: Patient,
    val appointment: Appointment? = null,
    val initialMessage: String? = null,
  ) : ActiveClinicSheet

  data object DriveBackup : ActiveClinicSheet

  data object ClinicProfile : ActiveClinicSheet
}

@Composable
fun DentistNavApp(viewModel: ClinicViewModel) {
  val context = LocalContext.current
  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }

  val stats by viewModel.dashboardStats.collectAsStateWithLifecycle()
  val patients by viewModel.patients.collectAsStateWithLifecycle()
  val allAppointments by viewModel.allAppointments.collectAsStateWithLifecycle()
  val todayAppointments by viewModel.todayAppointments.collectAsStateWithLifecycle()
  val upcomingAppointments by viewModel.upcomingAppointments.collectAsStateWithLifecycle()
  val allPrescriptions by viewModel.allPrescriptions.collectAsStateWithLifecycle()
  val allPayments by viewModel.allPayments.collectAsStateWithLifecycle()
  val backupStatus by viewModel.backupStatus.collectAsStateWithLifecycle()
  val staffEmails by viewModel.staffEmails.collectAsStateWithLifecycle()
  val hourlySchedule by viewModel.hourlyWhatsAppSchedule.collectAsStateWithLifecycle()
  val clinicProfile by viewModel.clinicProfile.collectAsStateWithLifecycle()

  var activeSheet by remember { mutableStateOf<ActiveClinicSheet?>(null) }

  LaunchedEffect(viewModel) {
    viewModel.messages.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  val topTabs = remember {
    listOf(
      BottomTabItem(
        route = ClinicRoutes.TODAY,
        labelRes = R.string.nav_today,
        selectedIcon = Icons.Filled.MedicalServices,
        unselectedIcon = Icons.Outlined.MedicalServices,
        testTag = "nav_today",
      ),
      BottomTabItem(
        route = ClinicRoutes.SCHEDULE,
        labelRes = R.string.nav_schedule,
        selectedIcon = Icons.Filled.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth,
        testTag = "nav_schedule",
      ),
      BottomTabItem(
        route = ClinicRoutes.PATIENTS,
        labelRes = R.string.nav_patients,
        selectedIcon = Icons.Filled.People,
        unselectedIcon = Icons.Outlined.People,
        testTag = "nav_patients",
      ),
      BottomTabItem(
        route = ClinicRoutes.BILLING_RX,
        labelRes = R.string.nav_billing_rx,
        selectedIcon = Icons.Filled.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        testTag = "nav_billing_rx",
      ),
    )
  }

  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route
  val isTopLevelRoute =
    currentRoute == null ||
      currentRoute == ClinicRoutes.TODAY ||
      currentRoute == ClinicRoutes.SCHEDULE ||
      currentRoute == ClinicRoutes.PATIENTS ||
      currentRoute == ClinicRoutes.BILLING_RX

  fun navigateTopTab(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 840.dp && isTopLevelRoute

    Row(modifier = Modifier.fillMaxSize()) {
      if (useNavRail) {
        NavigationRail {
          Spacer(Modifier.height(16.dp))
          topTabs.forEach { tab ->
            val selected = currentRoute == tab.route
            NavigationRailItem(
              selected = selected,
              onClick = { navigateTopTab(tab.route) },
              icon = {
                Icon(
                  imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                  contentDescription = stringResource(tab.labelRes),
                )
              },
              label = { Text(stringResource(tab.labelRes)) },
              modifier = Modifier.testTag(tab.testTag),
            )
          }
        }
      }

      Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
          if (!useNavRail && isTopLevelRoute) {
            NavigationBar {
              topTabs.forEach { tab ->
                val selected = currentRoute == tab.route
                NavigationBarItem(
                  selected = selected,
                  onClick = { navigateTopTab(tab.route) },
                  icon = {
                    Icon(
                      imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                      contentDescription = stringResource(tab.labelRes),
                    )
                  },
                  label = { Text(stringResource(tab.labelRes)) },
                  modifier = Modifier.testTag(tab.testTag),
                )
              }
            }
          }
        },
        modifier = Modifier.weight(1f),
      ) { innerPadding ->
        NavHost(
          navController = navController,
          startDestination = ClinicRoutes.TODAY,
          modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
          composable(ClinicRoutes.TODAY) {
            TodayDashboardScreen(
              stats = stats,
              todayAppointments = todayAppointments,
              upcomingAppointments = upcomingAppointments,
              clinicProfile = clinicProfile,
              backupStatus = backupStatus,
              onOpenClinicProfileClick = { activeSheet = ActiveClinicSheet.ClinicProfile },
              onOpenMapLocation = { mapTarget ->
                if (!ShareUtils.openMapLocation(context, mapTarget)) {
                  viewModel.showMessage("Could not open Maps or browser on this device")
                }
              },
              onOpenBackupClick = { activeSheet = ActiveClinicSheet.DriveBackup },
              onOpenVisit = { apptId -> navController.navigate(ClinicRoutes.visitDetail(apptId)) },
              onAdvanceStage = { appt -> viewModel.advanceVisitStage(appt) },
              onNewPatientClick = { activeSheet = ActiveClinicSheet.PatientEditor() },
              onBookAppointmentClick = {
                activeSheet = ActiveClinicSheet.BookAppointment(initialDateIso = DateUtils.todayIso())
              },
              onNewRxClick = { activeSheet = ActiveClinicSheet.WriteRx() },
              onRecordPaymentClick = { activeSheet = ActiveClinicSheet.RecordPayment() },
            )
          }

          composable(ClinicRoutes.SCHEDULE) {
            ScheduleScreen(
              appointments = allAppointments,
              onOpenVisit = { apptId -> navController.navigate(ClinicRoutes.visitDetail(apptId)) },
              onAdvanceStage = { appt -> viewModel.advanceVisitStage(appt) },
              onBookAppointment = { dateIso ->
                activeSheet = ActiveClinicSheet.BookAppointment(initialDateIso = dateIso)
              },
            )
          }

          composable(ClinicRoutes.PATIENTS) {
            PatientsScreen(
              patients = patients,
              onOpenPatient = { pid -> navController.navigate(ClinicRoutes.patientDetail(pid)) },
              onNewPatientClick = { activeSheet = ActiveClinicSheet.PatientEditor() },
            )
          }

          composable(ClinicRoutes.BILLING_RX) {
            BillingAndRxScreen(
              payments = allPayments,
              prescriptions = allPrescriptions,
              clinicProfile = clinicProfile,
              onNewPaymentClick = { activeSheet = ActiveClinicSheet.RecordPayment() },
              onNewRxClick = { activeSheet = ActiveClinicSheet.WriteRx() },
              onCollectBalance = { pay -> activeSheet = ActiveClinicSheet.SettlePayment(pay) },
              onDeletePrescription = { rxId -> viewModel.deletePrescription(rxId) },
              onWhatsAppPatient = { pat, msg ->
                activeSheet =
                  ActiveClinicSheet.NotifyPatient(patient = pat, initialMessage = msg)
              },
            )
          }

          composable(
            route = ClinicRoutes.PATIENT_DETAIL,
            arguments = listOf(navArgument("patientId") { type = NavType.StringType }),
          ) { entry ->
            val patientId = entry.arguments?.getString("patientId").orEmpty()
            val patient by
              remember(patientId) { viewModel.observePatient(patientId) }
                .collectAsStateWithLifecycle(initialValue = null)
            val patAppointments by
              remember(patientId) { viewModel.observeAppointmentsForPatient(patientId) }
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val patPrescriptions by
              remember(patientId) { viewModel.observePrescriptionsForPatient(patientId) }
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val patPayments by
              remember(patientId) { viewModel.observePaymentsForPatient(patientId) }
                .collectAsStateWithLifecycle(initialValue = emptyList())

            PatientDetailScreen(
              patient = patient,
              appointments = patAppointments,
              prescriptions = patPrescriptions,
              payments = patPayments,
              clinicProfile = clinicProfile,
              onBack = { navController.popBackStack() },
              onEditPatient = { p ->
                activeSheet = ActiveClinicSheet.PatientEditor(initialPatient = p)
              },
              onDeletePatient = { pid ->
                viewModel.deletePatient(pid) { navController.popBackStack() }
              },
              onBookVisitForPatient = { pid ->
                activeSheet = ActiveClinicSheet.BookAppointment(preselectedPatientId = pid)
              },
              onWriteRxForPatient = { pid ->
                activeSheet = ActiveClinicSheet.WriteRx(preselectedPatientId = pid)
              },
              onRecordPaymentForPatient = { pid ->
                activeSheet = ActiveClinicSheet.RecordPayment(preselectedPatientId = pid)
              },
              onOpenVisit = { apptId -> navController.navigate(ClinicRoutes.visitDetail(apptId)) },
              onAdvanceStage = { appt -> viewModel.advanceVisitStage(appt) },
              onCollectBalance = { pay -> activeSheet = ActiveClinicSheet.SettlePayment(pay) },
              onDeletePrescription = { rxId -> viewModel.deletePrescription(rxId) },
              onWhatsAppPatient = { pat, msg ->
                activeSheet =
                  ActiveClinicSheet.NotifyPatient(patient = pat, initialMessage = msg)
              },
            )
          }

          composable(
            route = ClinicRoutes.VISIT_DETAIL,
            arguments = listOf(navArgument("appointmentId") { type = NavType.StringType }),
          ) { entry ->
            val appointmentId = entry.arguments?.getString("appointmentId").orEmpty()
            val visit by
              remember(appointmentId) { viewModel.observeVisit(appointmentId) }
                .collectAsStateWithLifecycle(initialValue = null)
            val visitRx by
              remember(appointmentId) { viewModel.observeVisitPrescriptions(appointmentId) }
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val visitPayments by
              remember(appointmentId) { viewModel.observeVisitPayments(appointmentId) }
                .collectAsStateWithLifecycle(initialValue = emptyList())

            VisitDetailScreen(
              visit = visit,
              prescriptions = visitRx,
              payments = visitPayments,
              clinicProfile = clinicProfile,
              onBack = { navController.popBackStack() },
              onOpenPatient = { pid -> navController.navigate(ClinicRoutes.patientDetail(pid)) },
              onSetStatus = { id, status -> viewModel.setVisitStatus(id, status) },
              onSaveClinicalDetails = { appt, tx, teeth, notes, fee ->
                viewModel.updateVisitClinicalDetails(appt, tx, teeth, notes, fee)
              },
              onDeleteVisit = { id ->
                viewModel.deleteAppointment(id) { navController.popBackStack() }
              },
              onWriteRxForVisit = { pid, apptId, diag ->
                activeSheet =
                  ActiveClinicSheet.WriteRx(
                    preselectedPatientId = pid,
                    appointmentId = apptId,
                    defaultDiagnosis = diag,
                  )
              },
              onRecordPaymentForVisit = { pid, apptId, desc, amt ->
                activeSheet =
                  ActiveClinicSheet.RecordPayment(
                    preselectedPatientId = pid,
                    appointmentId = apptId,
                    defaultDescription = desc,
                    defaultAmount = amt,
                  )
              },
              onCollectBalance = { pay -> activeSheet = ActiveClinicSheet.SettlePayment(pay) },
              onDeletePrescription = { rxId -> viewModel.deletePrescription(rxId) },
              onScheduleFollowUp = { pid ->
                activeSheet =
                  ActiveClinicSheet.BookAppointment(
                    preselectedPatientId = pid,
                    initialDateIso = DateUtils.addDaysIso(7),
                  )
              },
              onEditAppointment = { appt ->
                activeSheet =
                  ActiveClinicSheet.BookAppointment(
                    preselectedPatientId = appt.patientId,
                    initialDateIso = appt.dateIso,
                    initialAppointment = appt,
                  )
              },
              onOpenNotifySheet = { appt, pat ->
                activeSheet = ActiveClinicSheet.NotifyPatient(patient = pat, appointment = appt)
              },
              onWhatsAppPatient = { pat, msg ->
                activeSheet =
                  ActiveClinicSheet.NotifyPatient(patient = pat, initialMessage = msg)
              },
            )
          }
        }
      }
    }
  }

  when (val sheet = activeSheet) {
    is ActiveClinicSheet.PatientEditor -> {
      PatientEditorSheet(
        initialPatient = sheet.initialPatient,
        onDismiss = { activeSheet = null },
        onSave = { patient ->
          viewModel.savePatient(patient) { savedId ->
            activeSheet =
              if (sheet.returnToBooking) {
                ActiveClinicSheet.BookAppointment(preselectedPatientId = savedId)
              } else {
                null
              }
          }
        },
      )
    }

    is ActiveClinicSheet.BookAppointment -> {
      BookAppointmentSheet(
        patients = patients,
        preselectedPatientId = sheet.preselectedPatientId,
        initialDateIso = sheet.initialDateIso,
        initialAppointment = sheet.initialAppointment,
        onDismiss = { activeSheet = null },
        onRequestNewPatient = {
          activeSheet = ActiveClinicSheet.PatientEditor(returnToBooking = true)
        },
        onSaveAppointment = { appointment ->
          viewModel.saveAppointment(appointment) {
            activeSheet = null
          }
        },
      )
    }

    is ActiveClinicSheet.WriteRx -> {
      PrescriptionEditorSheet(
        patients = patients,
        preselectedPatientId = sheet.preselectedPatientId,
        appointmentId = sheet.appointmentId,
        defaultDiagnosis = sheet.defaultDiagnosis,
        onDismiss = { activeSheet = null },
        onSavePrescription = { pid, apptId, diagnosis, meds, notes ->
          viewModel.createPrescription(pid, apptId, diagnosis, meds, notes) {
            activeSheet = null
          }
        },
      )
    }

    is ActiveClinicSheet.RecordPayment -> {
      PaymentEditorSheet(
        patients = patients,
        preselectedPatientId = sheet.preselectedPatientId,
        appointmentId = sheet.appointmentId,
        defaultDescription = sheet.defaultDescription,
        defaultAmount = sheet.defaultAmount,
        onDismiss = { activeSheet = null },
        onRecordPayment = { pid, apptId, desc, total, discount, paid, method, notes ->
          viewModel.recordPayment(pid, apptId, desc, total, discount, paid, method, notes) {
            activeSheet = null
          }
        },
      )
    }

    is ActiveClinicSheet.SettlePayment -> {
      SettleBalanceSheet(
        payment = sheet.payment,
        onDismiss = { activeSheet = null },
        onConfirm = { amount, method ->
          viewModel.settlePaymentBalance(sheet.payment, amount, method)
          activeSheet = null
        },
      )
    }

    is ActiveClinicSheet.NotifyPatient -> {
      SendCalendarAndWhatsAppSheet(
        patient = sheet.patient,
        appointment = sheet.appointment,
        initialMessage = sheet.initialMessage,
        clinicProfile = clinicProfile,
        staffEmails = staffEmails,
        hourlySchedule = hourlySchedule,
        onSaveStaffEmails = { doc, comp -> viewModel.saveStaffEmails(doc, comp) },
        onScheduleMobileReminder = { appt, pat, msg ->
          viewModel.scheduleMobileAppointmentReminder(context, appt, pat, msg)
        },
        onStartHourlyWhatsApp = { pat, apptId, phone, msg ->
          viewModel.startHourlyWhatsAppReminder(context, pat, apptId, phone, msg)
        },
        onStopHourlyWhatsApp = { viewModel.stopHourlyWhatsAppReminder(context) },
        onUpdatePatientContact = { updatedPatient -> viewModel.savePatient(updatedPatient) },
        onFeedback = { msg -> viewModel.showMessage(msg) },
        onDismiss = { activeSheet = null },
      )
    }

    is ActiveClinicSheet.DriveBackup -> {
      DriveBackupSheet(
        backupStatus = backupStatus,
        onToggleAutoBackup = { enabled -> viewModel.setAutoBackupEnabled(context, enabled) },
        onExportSnapshot = { viewModel.exportBackupSnapshot() },
        onRestoreSnapshot = { snap -> viewModel.restoreBackupSnapshot(snap) },
        onRecordOutcome = { ts, msg, sum -> viewModel.recordBackupOutcome(ts, msg, sum) },
        onFeedback = { msg -> viewModel.showMessage(msg) },
        onDismiss = { activeSheet = null },
      )
    }

    is ActiveClinicSheet.ClinicProfile -> {
      ClinicProfileSheet(
        initialProfile = clinicProfile,
        onSaveProfile = { updated ->
          viewModel.saveClinicProfile(updated) { activeSheet = null }
        },
        onFeedback = { msg -> viewModel.showMessage(msg) },
        onDismiss = { activeSheet = null },
      )
    }

    null -> Unit
  }
}
