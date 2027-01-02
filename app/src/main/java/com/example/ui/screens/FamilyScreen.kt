package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.DocumentEntity
import com.example.data.local.FamilyMemberEntity
import com.example.data.repository.VaultRepository
import com.example.ui.components.BirthdayPill
import com.example.ui.components.DualDateField
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusExpired
import com.example.util.LocalAppStrings
import com.example.util.NepaliCalendar
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun FamilyScreen(
    members: List<FamilyMemberEntity>,
    documents: List<DocumentEntity>,
    repository: VaultRepository,
    useBsForBirthdays: Boolean,
    onSaveMember: (FamilyMemberEntity) -> Unit,
    onDeleteMember: (FamilyMemberEntity) -> Unit,
    onOpenMemberDocuments: (Long) -> Unit,
    contentPadding: PaddingValues
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    var editingMember by remember { mutableStateOf<FamilyMemberEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var memberToDelete by remember { mutableStateOf<FamilyMemberEntity?>(null) }
    val docCountsByMember = remember(documents) {
        documents.groupingBy { it.memberId }.eachCount()
    }

    Box(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = s.familyMembersTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (members.isEmpty()) {
                item {
                    val emptyPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_empty_vault) else null
                    GlassCard(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        contentPadding = PaddingValues(28.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AsyncImage(
                                model = R.drawable.img_empty_vault,
                                contentDescription = s.emptyFamilyTitle,
                                placeholder = emptyPreview,
                                error = emptyPreview,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(160.dp).clip(RoundedCornerShape(24.dp))
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = s.emptyFamilyTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = s.emptyFamilyDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(18.dp))
                            Button(
                                onClick = { editingMember = null; showEditor = true },
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(s.addMember)
                            }
                        }
                    }
                }
            } else {
                items(members, key = { it.id }) { member ->
                    val docCount = docCountsByMember[member.id] ?: 0
                    val age = remember(member.dobAdIso) { NepaliCalendar.calculateAge(member.dobAdIso) }
                    val birthdayInfo = remember(member.dobAdIso, member.dobBsIso, useBsForBirthdays, member.dobInputMode) {
                        NepaliCalendar.nextBirthdayInfo(
                            dobAdIso = member.dobAdIso,
                            dobBsIso = member.dobBsIso,
                            useBs = useBsForBirthdays || member.dobInputMode == "BS"
                        )
                    }
                    val profileFile = remember(member.profilePhotoPath) {
                        member.profilePhotoPath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
                    }
                    GlassCard(
                        onClick = { onOpenMemberDocuments(member.id) },
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(CircleShape)
                                    .background(CrimsonSoft)
                                    .border(2.dp, CrimsonPrimary.copy(alpha = 0.25f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (profileFile != null) {
                                    val avatarReq = remember(profileFile.path) {
                                        ImageRequest.Builder(context)
                                            .data(profileFile)
                                            .size(192)
                                            .crossfade(false)
                                            .build()
                                    }
                                    AsyncImage(
                                        model = avatarReq,
                                        contentDescription = member.fullName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        Icons.Outlined.Person,
                                        contentDescription = member.fullName,
                                        tint = CrimsonPrimary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = member.fullName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOfNotNull(
                                        member.relationship,
                                        age?.let { "$it ${s.yearsOld}" },
                                        String.format(s.docsCount, docCount)
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!member.dobAdIso.isNullOrBlank() || !member.dobBsIso.isNullOrBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Outlined.Cake, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = NepaliCalendar.formatDualDate(member.dobAdIso, member.dobBsIso, s.isNepali),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrimsonPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        if (member.phone.isNotBlank() || member.address.isNotBlank() || birthdayInfo != null) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (member.phone.isNotBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(member.phone, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    if (member.address.isNotBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Outlined.Home, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                member.address,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    birthdayInfo?.let { (_, days) ->
                                        if (days <= 30) {
                                            BirthdayPill(
                                                label = if (days == 0L) s.birthdayToday
                                                else String.format(s.birthdayInDays, days)
                                            )
                                        }
                                    }
                                    IconButton(onClick = { editingMember = member; showEditor = true }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = s.editMember, tint = CrimsonPrimary)
                                    }
                                    IconButton(onClick = { memberToDelete = member }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = s.deleteMember, tint = StatusExpired)
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                IconButton(onClick = { editingMember = member; showEditor = true }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = s.editMember, tint = CrimsonPrimary)
                                }
                                IconButton(onClick = { memberToDelete = member }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = s.deleteMember, tint = StatusExpired)
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { editingMember = null; showEditor = true },
            containerColor = CrimsonPrimary,
            contentColor = PureWhite,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_member_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = s.addMember)
        }
    }

    if (showEditor) {
        MemberEditorDialog(
            initial = editingMember,
            repository = repository,
            onDismiss = { showEditor = false },
            onSave = {
                onSaveMember(it)
                showEditor = false
            }
        )
    }

    memberToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { memberToDelete = null },
            containerColor = PureWhite,
            title = { Text(s.deleteConfirmTitle, fontWeight = FontWeight.Bold) },
            text = { Text("${target.fullName}\n${s.deleteConfirmDesc}") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMember(target)
                        memberToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusExpired)
                ) { Text(s.delete) }
            },
            dismissButton = {
                TextButton(onClick = { memberToDelete = null }) { Text(s.cancel) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MemberEditorDialog(
    initial: FamilyMemberEntity?,
    repository: VaultRepository,
    onDismiss: () -> Unit,
    onSave: (FamilyMemberEntity) -> Unit
) {
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    var fullName by remember { mutableStateOf(initial?.fullName.orEmpty()) }
    var relationship by remember { mutableStateOf(initial?.relationship ?: s.relationships.first()) }
    var gender by remember { mutableStateOf(initial?.gender ?: s.genders.first()) }
    var dobAdIso by remember { mutableStateOf(initial?.dobAdIso) }
    var dobBsIso by remember { mutableStateOf(initial?.dobBsIso) }
    var dobMode by remember { mutableStateOf(initial?.dobInputMode ?: "BS") }
    var address by remember { mutableStateOf(initial?.address.orEmpty()) }
    var phone by remember { mutableStateOf(initial?.phone.orEmpty()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    var photoPath by remember { mutableStateOf(initial?.profilePhotoPath) }
    var nameError by remember { mutableStateOf(false) }

    var relExpanded by remember { mutableStateOf(false) }
    var genderExpanded by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val saved = runCatching {
                    repository.importUriToVault(uri, repository.vaultDocsDir, "jpg", "member")
                }.getOrNull()
                if (saved != null) photoPath = saved
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text(if (initial == null) s.addMember else s.editMember, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(CrimsonSoft)
                            .clickable {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val photoFile = photoPath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() && it.isFile }
                        if (photoFile != null) {
                            AsyncImage(
                                model = photoFile,
                                contentDescription = s.pickPhoto,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(Icons.Outlined.PhotoCamera, contentDescription = s.pickPhoto, tint = CrimsonPrimary)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(s.pickPhoto)
                    }
                }

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; nameError = false },
                    label = { Text("${s.fullName} *") },
                    isError = nameError,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_name_input"),
                    shape = RoundedCornerShape(14.dp)
                )

                ExposedDropdownMenuBox(expanded = relExpanded, onExpandedChange = { relExpanded = !relExpanded }) {
                    OutlinedTextField(
                        value = relationship,
                        onValueChange = { relationship = it },
                        label = { Text(s.relationship) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = relExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryEditable).fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    ExposedDropdownMenu(expanded = relExpanded, onDismissRequest = { relExpanded = false }) {
                        s.relationships.forEach { rel ->
                            DropdownMenuItem(text = { Text(rel) }, onClick = { relationship = rel; relExpanded = false })
                        }
                    }
                }

                DualDateField(
                    label = s.dateOfBirth,
                    adIso = dobAdIso,
                    bsIso = dobBsIso,
                    initialMode = dobMode,
                    onDateChanged = { ad, bs, mode ->
                        dobAdIso = ad
                        dobBsIso = bs
                        dobMode = mode
                    }
                )

                ExposedDropdownMenuBox(expanded = genderExpanded, onExpandedChange = { genderExpanded = !genderExpanded }) {
                    OutlinedTextField(
                        value = gender,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(s.gender) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = genderExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    ExposedDropdownMenu(expanded = genderExpanded, onDismissRequest = { genderExpanded = false }) {
                        s.genders.forEach { g ->
                            DropdownMenuItem(text = { Text(g) }, onClick = { gender = g; genderExpanded = false })
                        }
                    }
                }

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(s.phoneNumber) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(s.address) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(s.personalNotes) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (fullName.isBlank()) {
                        nameError = true
                    } else {
                        onSave(
                            (initial ?: FamilyMemberEntity(fullName = "", relationship = relationship)).copy(
                                fullName = fullName.trim(),
                                profilePhotoPath = photoPath,
                                relationship = relationship.trim(),
                                dobAdIso = dobAdIso,
                                dobBsIso = dobBsIso,
                                dobInputMode = dobMode,
                                gender = gender,
                                address = address.trim(),
                                phone = phone.trim(),
                                notes = notes.trim()
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                modifier = Modifier.testTag("save_member_button")
            ) { Text(s.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}
