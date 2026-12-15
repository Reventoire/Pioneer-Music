package com.music.bitchord.pioneer.context

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.playback.EqualizerPreset
import com.music.bitchord.pioneer.dsp.AutoEqProfiles
import com.music.bitchord.pioneer.dsp.AutoEqTargetProfile
import com.music.bitchord.pioneer.shell.PinnedCardItem
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.screens.GROUP_INSET
import com.music.bitchord.ui.screens.ROW_INSET
import com.music.bitchord.ui.screens.RowDivider
import com.music.bitchord.ui.screens.SegmentedControl
import com.music.bitchord.ui.screens.SettingsGroup
import com.music.bitchord.ui.screens.SettingsPageTitle
import com.music.bitchord.ui.screens.SettingsRow
import com.music.bitchord.ui.screens.StippleDitherButton
import com.music.bitchord.ui.screens.StippleDitherSlider
import com.music.bitchord.ui.theme.LocalDuotoneTheme
import com.music.bitchord.ui.theme.LocalIsAmoled
import com.music.bitchord.ui.theme.adaptiveShape
import com.music.bitchord.ui.theme.drawDitherFill
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Full-screen sheet for viewing connected audio endpoints and managing [ContextProfile]s
 * (device binding, pinned playlist/mix, crossfade, EQ preset, auto-resume, and manual pre-warm).
 */
@Composable
fun ContextProfilesScreen(
    contentPadding: PaddingValues,
    availableTargets: List<PinnedCardItem> = emptyList(),
    onPlayProfile: (ContextProfile) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val endpoints by AudioContextMonitor.connectedEndpoints.collectAsStateWithLifecycle()
    val activeEndpoint by AudioContextMonitor.activeEndpoint.collectAsStateWithLifecycle()
    val activeProfile by AudioContextMonitor.activeProfile.collectAsStateWithLifecycle()
    val profiles by ContextProfileStore.profiles.collectAsStateWithLifecycle()
    val isPrewarming by AudioContextMonitor.isPrewarming.collectAsStateWithLifecycle()
    val prewarmedIds by AudioContextMonitor.prewarmedProfileIds.collectAsStateWithLifecycle()

    val haptics = rememberHaptics()
    val layoutDirection = LocalLayoutDirection.current
    val scrollState = rememberScrollState()

    var editingDraft by remember { mutableStateOf<ProfileEditorDraft?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(
                start = contentPadding.calculateStartPadding(layoutDirection),
                top = contentPadding.calculateTopPadding(),
                end = contentPadding.calculateEndPadding(layoutDirection),
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
    ) {
        SettingsPageTitle("Context Profiles")

        SettingsGroup(
            header = "CONNECTED AUDIO ENDPOINTS",
            topSpacing = 8.dp,
            footer = "Tap any connected endpoint to create or update a matching Context Profile.",
        ) {
            if (endpoints.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ROW_INSET, vertical = 18.dp),
                ) {
                    Text(
                        text = "No external Bluetooth, USB DAC, or wired audio devices detected.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                endpoints.forEachIndexed { index, endpoint ->
                    if (index > 0) RowDivider()
                    val isActive = activeEndpoint?.id == endpoint.id
                    val matchedProfile = ContextProfileMatcher.match(endpoint, profiles)
                    EndpointRow(
                        endpoint = endpoint,
                        isActive = isActive,
                        matchedProfile = matchedProfile,
                        onClick = {
                            haptics.play(Haptic.Tap)
                            editingDraft = matchedProfile?.toDraft() ?: ProfileEditorDraft.fromEndpoint(endpoint)
                        },
                    )
                }
            }
        }

        SettingsGroup(
            header = "SAVED PROFILES",
            topSpacing = 22.dp,
        ) {
            if (profiles.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ROW_INSET, vertical = 18.dp),
                ) {
                    Text(
                        text = "No context profiles yet. Create one to auto-load playlists, EQ, and crossfade when your headphones or DAC connect.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                profiles.forEachIndexed { index, profile ->
                    if (index > 0) RowDivider()
                    val isActive = activeProfile?.id == profile.id
                    val isPrewarmed = profile.id in prewarmedIds
                    ProfileCardRow(
                        profile = profile,
                        isActive = isActive,
                        isPrewarmed = isPrewarmed,
                        isPrewarming = isActive && isPrewarming,
                        onToggleEnabled = { enabled ->
                            haptics.play(if (enabled) Haptic.ToggleOn else Haptic.ToggleOff)
                            ContextProfileStore.upsert(profile.copy(enabled = enabled))
                        },
                        onPrewarmNow = {
                            haptics.play(Haptic.Tap)
                            AudioContextMonitor.prewarmNow(profile)
                        },
                        onPlay = {
                            haptics.play(Haptic.Tap)
                            onPlayProfile(profile)
                        },
                        onEdit = {
                            haptics.play(Haptic.Tap)
                            editingDraft = profile.toDraft()
                        },
                        onDelete = {
                            haptics.play(Haptic.Tap)
                            ContextProfileStore.delete(profile.id)
                        },
                    )
                }
            }

            RowDivider()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PAGE_GUTTER, vertical = 14.dp),
            ) {
                StippleDitherButton(
                    onClick = {
                        haptics.play(Haptic.Tap)
                        val firstEndpoint = activeEndpoint ?: endpoints.firstOrNull()
                        editingDraft = if (firstEndpoint != null) {
                            ProfileEditorDraft.fromEndpoint(firstEndpoint)
                        } else {
                            ProfileEditorDraft()
                        }
                    },
                    primary = true,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "New Profile",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }

    editingDraft?.let { draft ->
        ContextProfileEditorDialog(
            initialDraft = draft,
            connectedEndpoints = endpoints,
            availableTargets = availableTargets,
            onDismiss = { editingDraft = null },
            onSave = { saved ->
                haptics.play(Haptic.Tap)
                ContextProfileStore.upsert(saved)
                editingDraft = null
            },
        )
    }
}

@Composable
private fun EndpointRow(
    endpoint: AudioEndpoint,
    isActive: Boolean,
    matchedProfile: ContextProfile?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = ROW_INSET, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(adaptiveShape(10.dp))
                .background(
                    if (isActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = endpoint.type.icon(),
                contentDescription = null,
                tint = if (isActive) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = endpoint.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isActive) {
                    StatusPill(
                        label = "Active",
                        highlighted = true,
                    )
                }
            }
            val meta = buildList {
                add(endpoint.type.label())
                endpoint.macAddress?.takeIf { it.isNotBlank() }?.let(::add)
                matchedProfile?.let { add("Profile: ${it.name}") }
            }.joinToString(" • ")
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (matchedProfile != null) "Edit" else "Bind",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ProfileCardRow(
    profile: ContextProfile,
    isActive: Boolean,
    isPrewarmed: Boolean,
    isPrewarming: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onPrewarmNow: () -> Unit,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(horizontal = ROW_INSET, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(adaptiveShape(11.dp))
                    .background(
                        if (isActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = profile.endpointType.icon(),
                    contentDescription = null,
                    tint = if (isActive) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isPrewarming) {
                        StatusPill(label = "Warming…", highlighted = true)
                    } else if (isPrewarmed) {
                        StatusPill(label = "Pre-warmed", highlighted = isActive)
                    }
                }
                val deviceLabel = buildList {
                    add(profile.endpointType.label())
                    profile.deviceName.takeIf { it.isNotBlank() }?.let(::add)
                    profile.macAddress?.takeIf { it.isNotBlank() }?.let(::add)
                }.joinToString(" • ")
                Text(
                    text = deviceLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            IosSwitch(
                checked = profile.enabled,
                onCheckedChange = onToggleEnabled,
            )
        }

        val summaryParts = buildList {
            if (profile.targetTitle.isNotBlank()) add(profile.targetTitle)
            profile.crossfadeSeconds?.let { add("Crossfade ${it}s") }
            profile.eqPresetName?.takeIf { it.isNotBlank() }?.let { add("EQ: ${eqDisplayName(it)}") }
            profile.autoEqProfileId?.takeIf { it.isNotBlank() }?.let { id ->
                add("AutoEQ: ${AutoEqProfiles.displayNameForId(id) ?: id}")
            }
            if (profile.autoResume) add("Auto-resume")
        }
        if (summaryParts.isNotEmpty()) {
            Text(
                text = summaryParts.joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StippleDitherButton(
                onClick = onPrewarmNow,
                primary = false,
                shape = adaptiveShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Pre-warm now",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (!profile.targetBrowseId.isNullOrBlank()) {
                StippleDitherButton(
                    onClick = onPlay,
                    primary = true,
                    shape = adaptiveShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Play",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit profile",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete profile",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ContextProfileEditorDialog(
    initialDraft: ProfileEditorDraft,
    connectedEndpoints: List<AudioEndpoint>,
    availableTargets: List<PinnedCardItem>,
    onDismiss: () -> Unit,
    onSave: (ContextProfile) -> Unit,
) {
    var name by remember { mutableStateOf(initialDraft.name) }
    var endpointType by remember { mutableStateOf(initialDraft.endpointType) }
    var deviceName by remember { mutableStateOf(initialDraft.deviceName) }
    var macAddress by remember { mutableStateOf(initialDraft.macAddress) }
    var targetBrowseId by remember { mutableStateOf(initialDraft.targetBrowseId) }
    var targetTitle by remember { mutableStateOf(initialDraft.targetTitle) }
    var targetSubtitle by remember { mutableStateOf(initialDraft.targetSubtitle) }
    var targetThumbnailUrl by remember { mutableStateOf(initialDraft.targetThumbnailUrl) }
    var overrideCrossfade by remember { mutableStateOf(initialDraft.crossfadeSeconds != null) }
    var crossfadeSeconds by remember { mutableFloatStateOf((initialDraft.crossfadeSeconds ?: 4).toFloat()) }
    var eqPresetName by remember { mutableStateOf(initialDraft.eqPresetName) }
    var autoEqProfileId by remember { mutableStateOf(initialDraft.autoEqProfileId) }
    val customAutoEqProfiles by AutoEqProfiles.customProfiles.collectAsStateWithLifecycle()
    var autoResume by remember { mutableStateOf(initialDraft.autoResume) }

    val eqPresets = remember {
        EqualizerPreset.entries.filter { it != EqualizerPreset.CUSTOM }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = adaptiveShape(22.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (initialDraft.isNew) "New Context Profile" else "Edit Context Profile",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Profile name") },
                    placeholder = { Text("e.g. Commute XM5, Desk DAC") },
                    singleLine = true,
                    shape = adaptiveShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = "Endpoint Type",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SegmentedControl(
                    options = EndpointType.entries.map { it.label() },
                    selectedIndex = EndpointType.entries.indexOf(endpointType),
                    onSelect = { endpointType = EndpointType.entries[it] },
                )

                if (connectedEndpoints.isNotEmpty()) {
                    Text(
                        text = "Quick-fill from connected device",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        connectedEndpoints.forEach { ep ->
                            val selected = deviceName.equals(ep.name, ignoreCase = true) &&
                                endpointType == ep.type
                            SelectableChip(
                                label = ep.name,
                                selected = selected,
                                onClick = {
                                    endpointType = ep.type
                                    deviceName = ep.name
                                    macAddress = ep.macAddress.orEmpty()
                                    if (name.isBlank()) name = ep.name
                                },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = deviceName,
                    onValueChange = { deviceName = it },
                    label = { Text("Device name (optional)") },
                    placeholder = { Text("Matches product name") },
                    singleLine = true,
                    shape = adaptiveShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = macAddress,
                    onValueChange = { macAddress = it },
                    label = { Text("MAC address (optional)") },
                    placeholder = { Text("AA:BB:CC:DD:EE:FF") },
                    singleLine = true,
                    shape = adaptiveShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = "Target Playlist / Mix",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (availableTargets.isEmpty()) {
                    Text(
                        text = "Pin a playlist or load Home mixes to select a target.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SelectableChip(
                            label = "None",
                            selected = targetBrowseId == null,
                            onClick = {
                                targetBrowseId = null
                                targetTitle = ""
                                targetSubtitle = ""
                                targetThumbnailUrl = null
                            },
                        )
                        availableTargets.forEach { item ->
                            val selected = targetBrowseId == item.browseId
                            TargetPickerChip(
                                item = item,
                                selected = selected,
                                onClick = {
                                    targetBrowseId = item.browseId
                                    targetTitle = item.title
                                    targetSubtitle = item.subtitle
                                    targetThumbnailUrl = item.thumbnailUrl
                                },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Crossfade override",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = if (overrideCrossfade) "${crossfadeSeconds.roundToInt()}s" else "Use app default",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IosSwitch(
                        checked = overrideCrossfade,
                        onCheckedChange = { overrideCrossfade = it },
                    )
                }
                if (overrideCrossfade) {
                    StippleDitherSlider(
                        value = crossfadeSeconds,
                        onValueChange = { crossfadeSeconds = it },
                        valueRange = 0f..12f,
                        steps = 11,
                    )
                }

                Text(
                    text = "EQ Preset",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SelectableChip(
                        label = "Default",
                        selected = eqPresetName == null,
                        onClick = { eqPresetName = null },
                    )
                    eqPresets.forEach { preset ->
                        SelectableChip(
                            label = eqDisplayName(preset.name),
                            selected = eqPresetName.equals(preset.name, ignoreCase = true),
                            onClick = { eqPresetName = preset.name },
                        )
                    }
                }

                Text(
                    text = "AutoEQ Target",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SelectableChip(
                        label = "None",
                        selected = autoEqProfileId == null,
                        onClick = { autoEqProfileId = null },
                    )
                    AutoEqTargetProfile.entries.forEach { profile ->
                        SelectableChip(
                            label = profile.displayName,
                            selected = autoEqProfileId == profile.id,
                            onClick = { autoEqProfileId = profile.id },
                        )
                    }
                    customAutoEqProfiles.forEach { custom ->
                        SelectableChip(
                            label = custom.name,
                            selected = autoEqProfileId == custom.id,
                            onClick = { autoEqProfileId = custom.id },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-resume on connect",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Highlight and prepare target mix automatically",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IosSwitch(
                        checked = autoResume,
                        onCheckedChange = { autoResume = it },
                    )
                }
            }
        },
        confirmButton = {
            StippleDitherButton(
                onClick = {
                    val resolvedName = name.trim().ifBlank {
                        deviceName.trim().ifBlank { endpointType.label() }
                    }
                    onSave(
                        ContextProfile(
                            id = initialDraft.id,
                            name = resolvedName,
                            endpointType = endpointType,
                            macAddress = macAddress.trim().ifBlank { null },
                            deviceName = deviceName.trim(),
                            targetBrowseId = targetBrowseId,
                            targetTitle = targetTitle,
                            targetSubtitle = targetSubtitle,
                            targetThumbnailUrl = targetThumbnailUrl,
                            crossfadeSeconds = if (overrideCrossfade) crossfadeSeconds.roundToInt().coerceIn(0, 12) else null,
                            eqPresetName = eqPresetName,
                            autoResume = autoResume,
                            enabled = initialDraft.enabled,
                            autoEqProfileId = autoEqProfileId,
                        ),
                    )
                },
                primary = true,
                shape = adaptiveShape(12.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
            ) {
                Text(
                    text = "Save",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            StippleDitherButton(
                onClick = onDismiss,
                primary = false,
                shape = adaptiveShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
    )
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = adaptiveShape(10.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
        )
    }
}

@Composable
private fun TargetPickerChip(
    item: PinnedCardItem,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = adaptiveShape(10.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (!item.thumbnailUrl.isNullOrBlank()) {
            AsyncImage(
                model = item.thumbnailUrl.artworkAt(CARD_ART_PX),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(22.dp)
                    .clip(adaptiveShape(5.dp))
                    .thumbnailBorder(adaptiveShape(5.dp)),
            )
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StatusPill(
    label: String,
    highlighted: Boolean,
) {
    val shape = adaptiveShape(999.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(
                if (highlighted) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
            )
            .border(
                width = 0.5.dp,
                color = if (highlighted) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                },
                shape = shape,
            )
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlighted) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
        )
    }
}

private data class ProfileEditorDraft(
    val id: String = UUID.randomUUID().toString(),
    val isNew: Boolean = true,
    val name: String = "",
    val endpointType: EndpointType = EndpointType.BLUETOOTH,
    val deviceName: String = "",
    val macAddress: String = "",
    val targetBrowseId: String? = null,
    val targetTitle: String = "",
    val targetSubtitle: String = "",
    val targetThumbnailUrl: String? = null,
    val crossfadeSeconds: Int? = null,
    val eqPresetName: String? = null,
    val autoResume: Boolean = true,
    val enabled: Boolean = true,
    val autoEqProfileId: String? = null,
) {
    companion object {
        fun fromEndpoint(endpoint: AudioEndpoint) = ProfileEditorDraft(
            isNew = true,
            name = endpoint.name,
            endpointType = endpoint.type,
            deviceName = endpoint.name,
            macAddress = endpoint.macAddress.orEmpty(),
        )
    }
}

private fun ContextProfile.toDraft() = ProfileEditorDraft(
    id = id,
    isNew = false,
    name = name,
    endpointType = endpointType,
    deviceName = deviceName,
    macAddress = macAddress.orEmpty(),
    targetBrowseId = targetBrowseId,
    targetTitle = targetTitle,
    targetSubtitle = targetSubtitle,
    targetThumbnailUrl = targetThumbnailUrl,
    crossfadeSeconds = crossfadeSeconds,
    eqPresetName = eqPresetName,
    autoResume = autoResume,
    enabled = enabled,
    autoEqProfileId = autoEqProfileId,
)

internal fun EndpointType.icon(): ImageVector = when (this) {
    EndpointType.BLUETOOTH -> Icons.Rounded.BluetoothAudio
    EndpointType.USB_DAC -> Icons.Rounded.Usb
    EndpointType.WIRED -> Icons.Rounded.Headphones
}

internal fun EndpointType.label(): String = when (this) {
    EndpointType.BLUETOOTH -> "Bluetooth"
    EndpointType.USB_DAC -> "USB DAC"
    EndpointType.WIRED -> "Wired"
}

private fun eqDisplayName(raw: String): String =
    raw.lowercase()
        .split('_')
        .joinToString(" ") { part ->
            part.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
