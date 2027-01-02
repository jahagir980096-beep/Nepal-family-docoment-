package com.example.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.security.IntruderAlertManager
import com.example.security.IntruderAlertRecord
import com.example.security.IntruderCameraHelper
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusExpired
import com.example.ui.theme.StatusExpiredBg
import com.example.ui.theme.StatusExpiring
import com.example.ui.theme.StatusExpiringBg
import com.example.ui.theme.StatusValid
import java.io.File
import java.text.DateFormat
import java.util.Date

@Composable
fun IntruderAlertsDialog(
    alerts: List<IntruderAlertRecord>,
    isNepali: Boolean,
    onDeleteAlert: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var hasCameraPerm by remember {
        mutableStateOf(IntruderCameraHelper.hasCameraPermission(context))
    }
    val camLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPerm = granted }

    var previewPhotoPath by remember { mutableStateOf<String?>(null) }
    val nowMillis = remember(alerts) { System.currentTimeMillis() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Security,
                    contentDescription = null,
                    tint = CrimsonPrimary
                )
                Column {
                    Text(
                        text = if (isNepali) "गलत पिन र घुसपैठ अलर्ट" else "Intruder & Wrong PIN Log",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isNepali) "१२ घण्टापछि फोटो र लग स्वतः डिलिट हुन्छ"
                        else "Photos & typed PINs auto-delete after 12 hours",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!hasCameraPerm) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusExpiringBg,
                        border = BorderStroke(1.dp, StatusExpiring.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.CameraAlt,
                                    contentDescription = null,
                                    tint = StatusExpiring,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isNepali) "सेल्फी फोटोको लागि क्यामेरा अनुमति आवश्यक छ"
                                    else "Camera permission needed to snap intruder selfies",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF78350F)
                                )
                            }
                            OutlinedButton(
                                onClick = { camLauncher.launch(Manifest.permission.CAMERA) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("intruder_grant_camera_button")
                            ) {
                                Text(
                                    text = if (isNepali) "क्यामेरा अनुमति दिनुहोस्" else "Allow Camera",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                if (alerts.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CrimsonSoft.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VerifiedUser,
                                contentDescription = null,
                                tint = StatusValid,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = if (isNepali) "कुनै घुसपैठ प्रयास फेला परेन"
                                else "No intruder attempts recorded",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = if (isNepali) "३+ पटक गलत पिन हालिएमा अगाडिको क्यामेराबाट फोटो र टाइप गरिएको गलत पिन यहाँ देखिन्छ।"
                                else "If someone enters 3+ wrong PINs, their front-camera photo and the wrong PIN they typed will appear here for 12 hours.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .testTag("intruder_alerts_list"),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(alerts, key = { it.id }) { record ->
                            IntruderAlertRowCard(
                                record = record,
                                nowMillis = nowMillis,
                                isNepali = isNepali,
                                onPhotoClick = { path -> previewPhotoPath = path },
                                onDelete = { onDeleteAlert(record.id) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (alerts.isNotEmpty()) {
                Button(
                    onClick = onClearAll,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusExpired),
                    modifier = Modifier.testTag("clear_intruder_alerts_button")
                ) {
                    Text(if (isNepali) "सबै डिलिट गर्नुहोस्" else "Clear All")
                }
            } else {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                ) {
                    Text(if (isNepali) "बन्द गर्नुहोस्" else "Close")
                }
            }
        },
        dismissButton = {
            if (alerts.isNotEmpty()) {
                TextButton(onClick = onDismiss) {
                    Text(if (isNepali) "बन्द गर्नुहोस्" else "Close")
                }
            }
        }
    )

    previewPhotoPath?.let { path ->
        val file = File(path)
        if (file.exists()) {
            AlertDialog(
                onDismissRequest = { previewPhotoPath = null },
                containerColor = PureWhite,
                title = {
                    Text(
                        text = if (isNepali) "क्यामेरा फोटो" else "Captured Selfie",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    AsyncImage(
                        model = file,
                        contentDescription = if (isNepali) "घुसपैठ सेल्फी" else "Intruder Selfie",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 200.dp, max = 380.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { previewPhotoPath = null },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                    ) {
                        Text(if (isNepali) "बन्द गर्नुहोस्" else "Close")
                    }
                }
            )
        } else {
            previewPhotoPath = null
        }
    }
}

@Composable
private fun IntruderAlertRowCard(
    record: IntruderAlertRecord,
    nowMillis: Long,
    isNepali: Boolean,
    onPhotoClick: (String) -> Unit,
    onDelete: () -> Unit
) {
    val photoFile = record.photoPath?.let(::File)?.takeIf { it.exists() }
    val timeStr = remember(record.capturedAtMillis) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(record.capturedAtMillis))
    }
    val remainingLabel = IntruderAlertManager.formatRemainingTime(
        expiresAtMillis = record.expiresAtMillis,
        nowMillis = nowMillis,
        isNepali = isNepali
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StatusExpiredBg.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, StatusExpired.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("intruder_alert_item_${record.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (photoFile != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black,
                    modifier = Modifier
                        .size(66.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onPhotoClick(photoFile.absolutePath) }
                ) {
                    AsyncImage(
                        model = photoFile,
                        contentDescription = if (isNepali) "घुसपैठ फोटो" else "Intruder photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CrimsonSoft.copy(alpha = 0.7f),
                    modifier = Modifier.size(66.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.NoPhotography,
                            contentDescription = null,
                            tint = CrimsonPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = StatusExpired
                    ) {
                        Text(
                            text = if (isNepali) "गलत पिन: ${record.attemptedPin}"
                            else "Wrong PIN: ${record.attemptedPin}",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = if (isNepali) "प्रयास #${record.attemptNumber} • $timeStr"
                    else "Attempt #${record.attemptNumber} • $timeStr",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = StatusExpiring,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = remainingLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusExpiring,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_intruder_alert_${record.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = if (isNepali) "डिलिट गर्नुहोस्" else "Delete alert",
                    tint = StatusExpired,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
