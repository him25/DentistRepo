package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BannerBackgroundStyle
import com.example.data.model.ClinicMasterProfile
import com.example.ui.components.ClinicBannerBackground
import com.example.util.ShareUtils
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClinicProfileSheet(
  initialProfile: ClinicMasterProfile,
  onSaveProfile: (ClinicMasterProfile) -> Unit,
  onFeedback: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var clinicName by remember(initialProfile) { mutableStateOf(initialProfile.clinicName) }
  var tagline by remember(initialProfile) { mutableStateOf(initialProfile.tagline) }
  var address by remember(initialProfile) { mutableStateOf(initialProfile.address) }
  var mapLocation by remember(initialProfile) { mutableStateOf(initialProfile.mapLocation) }
  var backgroundStyle by remember(initialProfile) { mutableStateOf(initialProfile.backgroundStyle) }
  var customBackgroundPath by remember(initialProfile) { mutableStateOf(initialProfile.customBackgroundPath) }
  var errorText by remember { mutableStateOf<String?>(null) }

  val draftProfile =
    ClinicMasterProfile(
      clinicName = clinicName.ifBlank { "Dentist App" },
      tagline = tagline,
      address = address,
      mapLocation = mapLocation,
      backgroundStyle = backgroundStyle,
      customBackgroundPath = customBackgroundPath,
    )

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
      if (uri == null) return@rememberLauncherForActivityResult
      scope.launch {
        try {
          val savedPath =
            withContext(Dispatchers.IO) {
              val destFile = File(context.filesDir, "clinic_banner_${System.currentTimeMillis()}.jpg")
              context.filesDir
                .listFiles()
                ?.filter { it.name.startsWith("clinic_banner_") && it.name.endsWith(".jpg") }
                ?.forEach { old -> runCatching { old.delete() } }
              context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { out -> input.copyTo(out) }
              } ?: error("Could not read selected photo")
              destFile.absolutePath
            }
          customBackgroundPath = savedPath
          backgroundStyle = BannerBackgroundStyle.CUSTOM_PHOTO.name
          errorText = null
        } catch (e: Exception) {
          onFeedback(e.localizedMessage ?: "Failed to load selected photo")
        }
      }
    }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .navigationBarsPadding()
          .imePadding(),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Storefront,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(28.dp),
        )
        Column {
          Text(
            text = "Clinic Master Data",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "Customize app name, banner background, clinic address, and map pin",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Live preview card of dashboard header
      Box(modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(18.dp))) {
        ClinicBannerBackground(clinicProfile = draftProfile, modifier = Modifier.fillMaxSize())
        Column(
          modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
        ) {
          Text(
            text = draftProfile.clinicName,
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (draftProfile.tagline.isNotBlank()) {
            Text(
              text = draftProfile.tagline,
              style = MaterialTheme.typography.bodySmall,
              color = Color.White.copy(alpha = 0.9f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (draftProfile.address.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(14.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text(
                text = draftProfile.address,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.92f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      OutlinedTextField(
        value = clinicName,
        onValueChange = {
          clinicName = it
          errorText = null
        },
        label = { Text("App / Clinic Name *") },
        placeholder = { Text("e.g., SmileCare Dental Studio") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("master_clinic_name_input"),
      )

      OutlinedTextField(
        value = tagline,
        onValueChange = { tagline = it },
        label = { Text("Doctor Name / Clinic Tagline (Optional)") },
        placeholder = { Text("e.g., Dr. Verma • Family & Implant Dentistry") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("master_clinic_tagline_input"),
      )

      Text(
        text = "Dashboard Background Image",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
      )
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState()),
      ) {
        listOf(
          BannerBackgroundStyle.CLINIC_LOUNGE,
          BannerBackgroundStyle.DENTAL_CARE,
          BannerBackgroundStyle.TEAL_GRADIENT,
          BannerBackgroundStyle.SLATE_GRADIENT,
        ).forEach { style ->
          FilterChip(
            selected = backgroundStyle == style.name,
            onClick = { backgroundStyle = style.name },
            label = { Text(style.label) },
          )
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = {
            photoPickerLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          },
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("pick_bg_photo_btn"),
        ) {
          Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(
            if (backgroundStyle == BannerBackgroundStyle.CUSTOM_PHOTO.name && customBackgroundPath.isNotBlank())
              "Change Photo"
            else "Pick Background Photo"
          )
        }
        if (customBackgroundPath.isNotBlank() || backgroundStyle != BannerBackgroundStyle.CLINIC_LOUNGE.name) {
          TextButton(
            onClick = {
              backgroundStyle = BannerBackgroundStyle.CLINIC_LOUNGE.name
              customBackgroundPath = ""
            },
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Reset")
          }
        }
      }

      OutlinedTextField(
        value = address,
        onValueChange = { address = it },
        label = { Text("Clinic Address") },
        placeholder = { Text("Suite 204, Medical Arts Plaza, MG Road") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth().testTag("master_clinic_address_input"),
      )

      OutlinedTextField(
        value = mapLocation,
        onValueChange = { mapLocation = it },
        label = { Text("Location in Map (Google Maps Link or Lat,Lng)") },
        placeholder = { Text("https://maps.google.com/?q=... or 28.6139, 77.2090") },
        supportingText = {
          Text("Leave blank to auto-generate a Google Maps search link from your clinic name & address.")
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("master_clinic_map_input"),
      )

      val resolvedMapUrl = draftProfile.resolveMapUrl()
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth().padding(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = Icons.Default.Map,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column {
              Text(
                text = if (resolvedMapUrl != null) "Google Maps Directions Ready" else "Map Preview",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text =
                  resolvedMapUrl
                    ?: "Enter an address or Google Maps link above, or open Maps to find your clinic pin.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          Spacer(Modifier.width(8.dp))
          OutlinedButton(
            onClick = {
              val target =
                resolvedMapUrl ?: "https://www.google.com/maps"
              val opened = ShareUtils.openMapLocation(context, target)
              if (!opened) {
                onFeedback("Could not open Maps or browser on this device")
              }
            },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("open_clinic_map_btn"),
          ) {
            Text(if (resolvedMapUrl != null) "Open Map" else "Find Pin")
          }
        }
      }

      if (errorText != null) {
        Text(
          text = errorText!!,
          color = MaterialTheme.colorScheme.error,
          style = MaterialTheme.typography.bodySmall,
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = onDismiss,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
        ) {
          Text("Cancel")
        }
        Button(
          onClick = {
            if (clinicName.trim().isEmpty()) {
              errorText = "Please enter an app or clinic name."
              return@Button
            }
            onSaveProfile(
              ClinicMasterProfile(
                clinicName = clinicName.trim(),
                tagline = tagline.trim(),
                address = address.trim(),
                mapLocation = mapLocation.trim(),
                backgroundStyle = backgroundStyle,
                customBackgroundPath = customBackgroundPath,
              )
            )
          },
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("save_clinic_profile_btn"),
        ) {
          Text("Save Master Data")
        }
      }
      Spacer(Modifier.height(16.dp))
    }
  }
}
