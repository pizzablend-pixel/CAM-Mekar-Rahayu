package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DriveFolderVerificationState
import com.example.data.model.OverlaySettings
import com.example.service.DriveTeamConfigCodec
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AlertCoralBorder
import com.example.ui.theme.DesignTokens
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftSlate

/**
 * Displays the active Google Drive upload destination mode:
 * - Penyimpanan Pusat (Tim): 1 shared folder / Shared Drive used by all team accounts
 * - Drive Pribadi: Auto-created FieldCam_Uploads in the signed-in user's own My Drive
 */
@Composable
fun CentralStorageDestinationBlock(
    settings: OverlaySettings,
    verificationState: DriveFolderVerificationState,
    onVerifyAccess: () -> Unit,
    onOpenDriveLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isCentral = settings.isCentralStorageEnabled
    val folderName = verificationState.folderName.ifBlank { settings.driveRootFolderName }
    val folderLink = verificationState.folderLink ?: settings.centralFolderLink
    val hasError = !verificationState.errorMessage.isNullOrBlank()

    val accentColor = when {
        !isCentral -> SoftSlate
        hasError -> AlertCoral
        else -> EmeraldHighlight
    }

    val borderColor = when {
        !isCentral -> ObsidianOutline
        hasError -> AlertCoralBorder
        else -> EmeraldBorder
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(DesignTokens.Radius.md))
            .background(ObsidianVoid)
            .border(
                width = DesignTokens.Border.hairline,
                color = borderColor,
                shape = RoundedCornerShape(DesignTokens.Radius.md)
            )
            .padding(DesignTokens.Spacing.md)
            .testTag("central_storage_destination_card"),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
            ) {
                Icon(
                    imageVector = if (isCentral) Icons.Default.FolderShared else Icons.Default.Person,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(DesignTokens.Size.iconMd)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isCentral) "Penyimpanan Pusat (Tim)" else "Drive Pribadi",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            !isCentral -> "Folder otomatis: FieldCam_Uploads"
                            folderName.isNotBlank() -> if (verificationState.isSharedDrive) {
                                "Drive Bersama: $folderName"
                            } else {
                                "Folder: $folderName"
                            }
                            else -> "ID: ${settings.driveRootFolderId}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isCentral) {
                when {
                    verificationState.isChecking -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = EmeraldHighlight
                        )
                    }
                    hasError -> {
                        CleanStatusPill(
                            text = "Perlu Akses",
                            accentColor = AlertCoral
                        )
                    }
                    verificationState.isVerified -> {
                        CleanStatusPill(
                            text = "Siap Upload",
                            accentColor = EmeraldHighlight
                        )
                    }
                    else -> {
                        CleanStatusPill(
                            text = "Aktif",
                            accentColor = EmeraldHighlight
                        )
                    }
                }
            }
        }

        if (isCentral && hasError) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
            ) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = AlertCoral,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(15.dp)
                )
                Text(
                    text = verificationState.errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = AlertCoral
                )
            }
        } else if (isCentral && verificationState.isVerified) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = EmeraldHighlight,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Akses Editor terverifikasi — semua upload akun ini masuk ke penyimpanan pusat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldHighlight
                )
            }
        }

        if (isCentral && settings.isDriveConnected) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
            ) {
                CleanOutlinedPillButton(
                    text = if (verificationState.isChecking) "Mengecek..." else "Cek Akses",
                    onClick = onVerifyAccess,
                    enabled = !verificationState.isChecking,
                    accentColor = PureWhite,
                    leadingIcon = Icons.Default.Refresh,
                    compact = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("verify_central_folder_button")
                )
                if (!folderLink.isNullOrBlank()) {
                    CleanPrimaryPillButton(
                        text = "Buka Folder",
                        onClick = { onOpenDriveLink(folderLink) },
                        trailingIcon = Icons.Default.OpenInNew,
                        compact = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_central_folder_button")
                    )
                }
            }
        }
    }
}

/**
 * Multi-account team configuration tools inside the Konfigurasi Akun & Tim card.
 */
@Composable
fun TeamDriveConfigTools(
    clientIdInput: String,
    rootFolderIdInput: String,
    onBuildTeamCode: (clientId: String, rootFolderId: String) -> Result<String>,
    onApplyTeamCode: (String) -> Unit,
    onLaunchShareIntent: (Intent) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }
    var showPasteDialog by remember { mutableStateOf(false) }
    var manualCodeInput by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(DesignTokens.Radius.md))
            .background(ObsidianVoid)
            .border(
                width = DesignTokens.Border.hairline,
                color = ObsidianOutline,
                shape = RoundedCornerShape(DesignTokens.Radius.md)
            )
            .padding(DesignTokens.Spacing.md),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
            ) {
                Icon(
                    imageVector = Icons.Default.Groups,
                    contentDescription = null,
                    tint = EmeraldHighlight,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Distribusi Tim (Multi-Akun)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = PureWhite
                )
            }
            CompactInfoTrigger(
                title = "1 Penyimpanan untuk Banyak Akun",
                description = "Cara menghubungkan 20+ akun Google ke 1 penyimpanan Drive pusat:\n\n" +
                    "1. Admin membuat 1 folder di Google Drive pusat (atau Drive Bersama) lalu membagikan folder tersebut ke semua email tim dengan akses Editor.\n\n" +
                    "2. Admin menempel Link Folder Pusat & Client ID di sini, lalu tekan \"Bagikan\" atau \"Salin Config\" dan kirim ke grup tim (WhatsApp).\n\n" +
                    "3. Di setiap HP anggota, tekan \"Tempel Config\" lalu tekan \"Login Google\" memakai akun Google masing-masing. Semua hasil foto otomatis tersimpan rapi di 1 folder pusat yang sama.\n\n" +
                    "Kode Config Tim aman dibagikan karena hanya berisi Client ID dan ID Folder (tanpa password atau token login)."
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
        ) {
            CleanOutlinedPillButton(
                text = "Salin",
                onClick = {
                    val result = onBuildTeamCode(clientIdInput, rootFolderIdInput)
                    result.onSuccess { code ->
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("FieldCam Config Tim", code))
                        feedbackIsError = false
                        feedbackMessage = "Kode Config Tim disalin. Kirim ke tim agar otomatis mengarah ke folder pusat ini."
                    }.onFailure { err ->
                        feedbackIsError = true
                        feedbackMessage = err.message ?: "Gagal membuat kode konfigurasi tim."
                    }
                },
                accentColor = PureWhite,
                leadingIcon = Icons.Default.ContentCopy,
                compact = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("copy_team_config_button")
            )

            CleanPrimaryPillButton(
                text = "Bagikan",
                onClick = {
                    val result = onBuildTeamCode(clientIdInput, rootFolderIdInput)
                    result.onSuccess { code ->
                        val shareText = "Konfigurasi Penyimpanan Pusat FieldCam Pro.\n" +
                            "Salin pesan ini, buka Pengaturan Google Drive di FieldCam Pro, lalu tekan \"Tempel\" dan Login Google:\n\n$code"
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        onLaunchShareIntent(Intent.createChooser(sendIntent, "Bagikan Konfigurasi Tim"))
                        feedbackIsError = false
                        feedbackMessage = null
                    }.onFailure { err ->
                        feedbackIsError = true
                        feedbackMessage = err.message ?: "Gagal membagikan konfigurasi tim."
                    }
                },
                leadingIcon = Icons.Default.Share,
                compact = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("share_team_config_button")
            )

            CleanOutlinedPillButton(
                text = "Tempel",
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val clipText = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                    if (clipText.contains(DriveTeamConfigCodec.PREFIX)) {
                        onApplyTeamCode(clipText)
                        feedbackIsError = false
                        feedbackMessage = "Konfigurasi tim dari clipboard diterapkan."
                    } else {
                        manualCodeInput = clipText
                        showPasteDialog = true
                    }
                },
                accentColor = PureWhite,
                leadingIcon = Icons.Default.ContentPaste,
                compact = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("paste_team_config_button")
            )
        }

        if (!feedbackMessage.isNullOrBlank()) {
            Text(
                text = feedbackMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = if (feedbackIsError) AlertCoral else EmeraldHighlight
            )
        }
    }

    if (showPasteDialog) {
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            containerColor = ObsidianVoid,
            titleContentColor = PureWhite,
            textContentColor = SoftSlate,
            shape = RoundedCornerShape(DesignTokens.Radius.lg),
            modifier = Modifier.border(
                width = DesignTokens.Border.hairline,
                color = ObsidianOutline,
                shape = RoundedCornerShape(DesignTokens.Radius.lg)
            ),
            title = {
                Text(
                    text = "Tempel Konfigurasi Tim",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)) {
                    Text(
                        text = "Tempel kode \"${DriveTeamConfigCodec.PREFIX}...\" yang dibagikan oleh admin tim.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftSlate
                    )
                    CleanTextField(
                        value = manualCodeInput,
                        onValueChange = { manualCodeInput = it },
                        label = "Kode Config Tim",
                        placeholder = "${DriveTeamConfigCodec.PREFIX}...",
                        singleLine = false,
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.testTag("team_config_dialog_input")
                    )
                }
            },
            confirmButton = {
                CleanPrimaryPillButton(
                    text = "Terapkan",
                    onClick = {
                        onApplyTeamCode(manualCodeInput)
                        showPasteDialog = false
                        feedbackIsError = false
                        feedbackMessage = null
                    },
                    enabled = manualCodeInput.isNotBlank(),
                    compact = true,
                    modifier = Modifier.testTag("apply_team_config_dialog_button")
                )
            },
            dismissButton = {
                TextButton(onClick = { showPasteDialog = false }) {
                    Text("Batal", color = SoftSlate)
                }
            }
        )
    }
}
