package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ProjectEntity
import com.example.data.model.ProjectUploadCandidate
import com.example.data.model.UploadConfirmationRequest
import com.example.service.IndonesianDateFormatter
import com.example.service.ProjectCompletionStatus
import com.example.service.ProjectFolderNameFormatter
import com.example.ui.theme.DesignTokens
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalEmeraldContainer
import com.example.ui.theme.SoftSlate

/**
 * Pure Black OLED Minimalist dialog for editing an unsent project's name and optional metadata.
 */
@Composable
fun EditProjectDialog(
    project: ProjectEntity,
    onDismiss: () -> Unit,
    onSave: (name: String, location: String, spk: String, notes: String) -> Unit
) {
    var nameText by remember(project.id) { mutableStateOf(project.name) }
    var spkText by remember(project.id) { mutableStateOf(project.spkNumber) }
    var locationText by remember(project.id) { mutableStateOf(project.location) }
    var notesText by remember(project.id) { mutableStateOf(project.notes) }

    val detectedStatus = remember(nameText) {
        ProjectFolderNameFormatter.detectStatusFromName(nameText)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianVoid,
        titleContentColor = PureWhite,
        textContentColor = PureWhite,
        shape = RoundedCornerShape(DesignTokens.Radius.lg),
        modifier = Modifier.border(
            width = DesignTokens.Border.hairline,
            color = ObsidianOutline,
            shape = RoundedCornerShape(DesignTokens.Radius.lg)
        ),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = EmeraldHighlight,
                        modifier = Modifier.size(DesignTokens.Size.iconMd)
                    )
                    Text(
                        text = stringResource(R.string.edit_project_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = PureWhite
                    )
                }
                CompactInfoTrigger(
                    title = stringResource(R.string.edit_project_title),
                    description = "Anda dapat mengubah nama proyek selama proyek belum dikirim ke Google Drive. Gunakan tombol cepat untuk menandai proyek sebagai _Belum Selesai atau _Selesai."
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.md)
            ) {
                CleanTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = "Nama Proyek *",
                    placeholder = "Contoh: Instalasi Panel Gardu 04",
                    modifier = Modifier.testTag("edit_project_name_input")
                )

                // Quick tag chips for marking unfinished/finished right in the project name
                Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
                    Text(
                        text = "Tandai Cepat pada Nama Proyek:",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftSlate
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
                    ) {
                        QuickStatusTagChip(
                            label = "_Belum Selesai",
                            selected = detectedStatus == ProjectCompletionStatus.BELUM_SELESAI,
                            isEmerald = false,
                            onClick = {
                                nameText = ProjectFolderNameFormatter.applyOrToggleManualTag(
                                    currentInput = nameText,
                                    status = ProjectCompletionStatus.BELUM_SELESAI
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("edit_project_tag_unfinished")
                        )
                        QuickStatusTagChip(
                            label = "_Selesai",
                            selected = detectedStatus == ProjectCompletionStatus.SELESAI,
                            isEmerald = true,
                            onClick = {
                                nameText = ProjectFolderNameFormatter.applyOrToggleManualTag(
                                    currentInput = nameText,
                                    status = ProjectCompletionStatus.SELESAI
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("edit_project_tag_finished")
                        )
                    }
                }

                CleanTextField(
                    value = spkText,
                    onValueChange = { spkText = it },
                    label = "Nomor SPK / WO",
                    placeholder = "SPK-2026-042",
                    modifier = Modifier.testTag("edit_project_spk_input")
                )
                CleanTextField(
                    value = locationText,
                    onValueChange = { locationText = it },
                    label = "Lokasi",
                    placeholder = "Kec. Coblong, Bandung",
                    modifier = Modifier.testTag("edit_project_location_input")
                )
                CleanTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = "Catatan (Opsional)",
                    modifier = Modifier.testTag("edit_project_notes_input")
                )
            }
        },
        confirmButton = {
            CleanPrimaryPillButton(
                text = "Simpan",
                onClick = {
                    if (nameText.isNotBlank()) {
                        onSave(nameText.trim(), locationText.trim(), spkText.trim(), notesText.trim())
                        onDismiss()
                    }
                },
                enabled = nameText.isNotBlank(),
                compact = true,
                modifier = Modifier.testTag("edit_project_save_button")
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("edit_project_cancel_button")
            ) {
                Text("Batal", color = SoftSlate)
            }
        }
    )
}

@Composable
private fun QuickStatusTagChip(
    label: String,
    selected: Boolean,
    isEmerald: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        selected && isEmerald -> SignalEmeraldContainer
        selected -> ObsidianSurfaceElevated
        else -> ObsidianVoid
    }
    val borderColor = when {
        selected && isEmerald -> EmeraldBorder
        selected -> ObsidianSurfaceElevated
        else -> ObsidianOutline
    }
    val textColor = when {
        selected && isEmerald -> EmeraldHighlight
        selected -> PureWhite
        else -> SoftSlate
    }

    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(DesignTokens.Radius.pill))
            .background(bgColor)
            .border(
                width = DesignTokens.Border.hairline,
                color = borderColor,
                shape = RoundedCornerShape(DesignTokens.Radius.pill)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = DesignTokens.Spacing.md, vertical = DesignTokens.Spacing.xs),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Pure Black OLED Minimalist pre-upload confirmation dialog prompting the user to select
 * whether the project is "Selesai" or "Belum Selesai" before uploading to Google Drive.
 */
@Composable
fun ProjectUploadStatusDialog(
    request: UploadConfirmationRequest,
    onDismiss: () -> Unit,
    onConfirm: (Map<Long, ProjectCompletionStatus>) -> Unit
) {
    val candidates = request.candidates
    if (candidates.isEmpty()) return

    val todayFolder = remember { IndonesianDateFormatter.formatUploadDateFolder() }
    val selectedStatuses = remember(request) {
        mutableStateMapOf<Long, ProjectCompletionStatus>().apply {
            candidates.forEach { candidate ->
                candidate.defaultStatus?.let { put(candidate.projectId, it) }
            }
        }
    }

    val allSelected = candidates.all { selectedStatuses[it.projectId] != null }
    val isSingleProject = candidates.size == 1

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianVoid,
        titleContentColor = PureWhite,
        textContentColor = PureWhite,
        shape = RoundedCornerShape(DesignTokens.Radius.lg),
        modifier = Modifier.border(
            width = DesignTokens.Border.hairline,
            color = ObsidianOutline,
            shape = RoundedCornerShape(DesignTokens.Radius.lg)
        ),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
            ) {
                Icon(
                    imageVector = Icons.Default.CloudUpload,
                    contentDescription = null,
                    tint = EmeraldHighlight,
                    modifier = Modifier.size(DesignTokens.Size.iconMd)
                )
                Text(
                    text = stringResource(R.string.upload_status_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.md)
            ) {
                Text(
                    text = "Pilih status proyek sebelum mengirim ke Google Drive. Di belakang nama folder proyek akan otomatis ditambahkan _Selesai atau _Belum Selesai.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftSlate
                )

                if (isSingleProject) {
                    val candidate = candidates.first()
                    val chosen = selectedStatuses[candidate.projectId]
                    SingleProjectStatusPicker(
                        candidate = candidate,
                        selectedStatus = chosen,
                        todayFolder = todayFolder,
                        onSelectStatus = { status ->
                            selectedStatuses[candidate.projectId] = status
                        }
                    )
                } else {
                    // Quick apply-all buttons for multi-project uploads
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
                    ) {
                        QuickStatusTagChip(
                            label = "Semua Selesai",
                            selected = candidates.all { selectedStatuses[it.projectId] == ProjectCompletionStatus.SELESAI },
                            isEmerald = true,
                            onClick = {
                                candidates.forEach {
                                    selectedStatuses[it.projectId] = ProjectCompletionStatus.SELESAI
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("upload_status_all_selesai")
                        )
                        QuickStatusTagChip(
                            label = "Semua Belum",
                            selected = candidates.all { selectedStatuses[it.projectId] == ProjectCompletionStatus.BELUM_SELESAI },
                            isEmerald = false,
                            onClick = {
                                candidates.forEach {
                                    selectedStatuses[it.projectId] = ProjectCompletionStatus.BELUM_SELESAI
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("upload_status_all_belum_selesai")
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)) {
                        candidates.forEach { candidate ->
                            MultiProjectCandidateRow(
                                candidate = candidate,
                                selectedStatus = selectedStatuses[candidate.projectId],
                                onSelectStatus = { status ->
                                    selectedStatuses[candidate.projectId] = status
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            CleanPrimaryPillButton(
                text = if (isSingleProject) {
                    stringResource(R.string.upload_status_confirm_cta)
                } else {
                    stringResource(R.string.upload_status_confirm_all_cta)
                },
                onClick = {
                    val resolved = candidates.associate { candidate ->
                        candidate.projectId to (selectedStatuses[candidate.projectId] ?: ProjectCompletionStatus.SELESAI)
                    }
                    onConfirm(resolved)
                },
                enabled = allSelected,
                leadingIcon = Icons.Default.CloudUpload,
                compact = true,
                modifier = Modifier.testTag("upload_status_confirm_button")
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("upload_status_cancel_button")
            ) {
                Text("Batal", color = SoftSlate)
            }
        }
    )
}

@Composable
private fun SingleProjectStatusPicker(
    candidate: ProjectUploadCandidate,
    selectedStatus: ProjectCompletionStatus?,
    todayFolder: String,
    onSelectStatus: (ProjectCompletionStatus) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)) {
        ProjectStatusOptionCard(
            status = ProjectCompletionStatus.SELESAI,
            previewFolderName = ProjectFolderNameFormatter.formatFolderName(
                candidate.projectName,
                ProjectCompletionStatus.SELESAI
            ),
            selected = selectedStatus == ProjectCompletionStatus.SELESAI,
            onClick = { onSelectStatus(ProjectCompletionStatus.SELESAI) },
            modifier = Modifier.testTag("upload_status_option_selesai")
        )

        ProjectStatusOptionCard(
            status = ProjectCompletionStatus.BELUM_SELESAI,
            previewFolderName = ProjectFolderNameFormatter.formatFolderName(
                candidate.projectName,
                ProjectCompletionStatus.BELUM_SELESAI
            ),
            selected = selectedStatus == ProjectCompletionStatus.BELUM_SELESAI,
            onClick = { onSelectStatus(ProjectCompletionStatus.BELUM_SELESAI) },
            modifier = Modifier.testTag("upload_status_option_belum_selesai")
        )

        val previewName = selectedStatus?.let {
            ProjectFolderNameFormatter.formatFolderName(candidate.projectName, it)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(DesignTokens.Radius.md))
                .background(ObsidianVoid)
                .border(
                    width = DesignTokens.Border.hairline,
                    color = if (previewName != null) EmeraldBorder else ObsidianOutline,
                    shape = RoundedCornerShape(DesignTokens.Radius.md)
                )
                .padding(DesignTokens.Spacing.md)
                .testTag("upload_status_folder_preview"),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
            ) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = if (previewName != null) EmeraldHighlight else SoftSlate,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Nama Folder Google Drive (${candidate.pendingPhotoCount} foto)",
                    style = MaterialTheme.typography.labelSmall,
                    color = SoftSlate
                )
            }
            Text(
                text = if (previewName != null) {
                    "$todayFolder / $previewName"
                } else {
                    "Pilih Selesai atau Belum Selesai di atas"
                },
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = if (previewName != null) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 11.sp
                ),
                color = if (previewName != null) EmeraldHighlight else SoftSlate
            )
        }
    }
}

@Composable
private fun ProjectStatusOptionCard(
    status: ProjectCompletionStatus,
    previewFolderName: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (selected) EmeraldBorder else ObsidianOutline
    val accentColor = if (selected) EmeraldHighlight else SoftSlate

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(DesignTokens.Radius.md))
            .background(ObsidianVoid)
            .border(
                width = DesignTokens.Border.hairline,
                color = borderColor,
                shape = RoundedCornerShape(DesignTokens.Radius.md)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = DesignTokens.Spacing.md, vertical = DesignTokens.Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.md)
    ) {
        Icon(
            imageVector = if (status == ProjectCompletionStatus.SELESAI) {
                Icons.Default.CheckCircle
            } else {
                Icons.Default.Schedule
            },
            contentDescription = status.label,
            tint = accentColor,
            modifier = Modifier.size(20.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
            ) {
                Text(
                    text = status.label,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (selected) EmeraldHighlight else PureWhite
                )
                CleanStatusPill(
                    text = status.suffix,
                    accentColor = if (selected) EmeraldHighlight else SoftSlate
                )
            }
            Text(
                text = previewFolderName,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp
                ),
                color = if (selected) PureWhite else SoftSlate,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .border(
                    width = 1.5.dp,
                    color = if (selected) EmeraldHighlight else ObsidianOutline,
                    shape = CircleShape
                )
                .padding(3.dp)
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(EmeraldHighlight)
                )
            }
        }
    }
}

@Composable
private fun MultiProjectCandidateRow(
    candidate: ProjectUploadCandidate,
    selectedStatus: ProjectCompletionStatus?,
    onSelectStatus: (ProjectCompletionStatus) -> Unit
) {
    val previewName = selectedStatus?.let {
        ProjectFolderNameFormatter.formatFolderName(candidate.projectName, it)
    } ?: candidate.projectName

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(DesignTokens.Radius.md))
            .background(ObsidianVoid)
            .border(
                width = DesignTokens.Border.hairline,
                color = if (selectedStatus != null) EmeraldBorder else ObsidianOutline,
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
            Text(
                text = previewName,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = PureWhite,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(DesignTokens.Spacing.xs))
            CleanStatusPill(
                text = "${candidate.pendingPhotoCount} foto",
                accentColor = EmeraldHighlight
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
        ) {
            QuickStatusTagChip(
                label = stringResource(R.string.upload_status_selesai),
                selected = selectedStatus == ProjectCompletionStatus.SELESAI,
                isEmerald = true,
                onClick = { onSelectStatus(ProjectCompletionStatus.SELESAI) },
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("upload_status_project_${candidate.projectId}_selesai")
            )
            QuickStatusTagChip(
                label = stringResource(R.string.upload_status_belum_selesai),
                selected = selectedStatus == ProjectCompletionStatus.BELUM_SELESAI,
                isEmerald = false,
                onClick = { onSelectStatus(ProjectCompletionStatus.BELUM_SELESAI) },
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("upload_status_project_${candidate.projectId}_belum_selesai")
            )
        }
    }
}
