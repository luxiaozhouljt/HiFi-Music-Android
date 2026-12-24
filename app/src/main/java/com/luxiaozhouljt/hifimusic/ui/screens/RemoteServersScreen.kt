package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luxiaozhouljt.hifimusic.core.model.CellularBitratePolicy
import com.luxiaozhouljt.hifimusic.core.model.RemoteServerConfig
import com.luxiaozhouljt.hifimusic.core.model.RemoteServerType
import com.luxiaozhouljt.hifimusic.data.ServerConnectionTestResult
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState
import java.util.UUID

@Composable
fun RemoteServersScreen(
    uiState: MusicUiState,
    onBack: () -> Unit,
    onSaveServer: (RemoteServerConfig, Boolean) -> Unit,
    onDeleteServer: (String) -> Unit,
    onSyncServer: (String) -> Unit,
    onTestServer: (RemoteServerConfig, (ServerConnectionTestResult) -> Unit) -> Unit
) {
    var editingServer by remember { mutableStateOf<RemoteServerConfig?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VinylColors.ObsidianBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = VinylColors.MistText)
            }
            Text("远程曲库", style = MaterialTheme.typography.titleLarge, color = VinylColors.MistText, modifier = Modifier.weight(1f))
            IconButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Rounded.Add, contentDescription = "添加服务器", tint = VinylColors.AmberGold)
            }
        }

        if (uiState.remoteServers.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Dns, contentDescription = null, tint = VinylColors.DimText, modifier = Modifier.size(40.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("尚未添加远程服务器", style = MaterialTheme.typography.titleMedium, color = VinylColors.MutedSlateText)
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { showAddDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = VinylColors.AcidLime, contentColor = VinylColors.OnAcidLime),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text("添加服务器", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(items = uiState.remoteServers, key = { it.id }) { srv ->
                    val status = uiState.serverStatuses[srv.id]
                    val isSyncing = srv.id in uiState.syncingServerIds
                    val trackCount = uiState.remoteTracks.count { it.remoteServerId == srv.id }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = VinylColors.SlateCard,
                        border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                status == null -> VinylColors.DimText
                                                status.ok -> VinylColors.OnlineGreen
                                                else -> VinylColors.ErrorCrimson
                                            }
                                        )
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = srv.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = VinylColors.MistText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (srv.type == RemoteServerType.NAVIDROME_SUBSONIC) "Navidrome" else "WebDAV",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VinylColors.AmberGold
                                )
                            }

                            Text(
                                text = srv.baseUrl + if (srv.type == RemoteServerType.WEBDAV) srv.rootPath else "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = VinylColors.MutedSlateText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Text(
                                text = buildString {
                                    append("$trackCount 首")
                                    if (status != null) append(" · ${status.summary}")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (status?.ok == false) VinylColors.ErrorCrimson else VinylColors.DimText
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { onSyncServer(srv.id) },
                                    enabled = !isSyncing,
                                    colors = ButtonDefaults.buttonColors(containerColor = VinylColors.AcidLime, contentColor = VinylColors.OnAcidLime),
                                    shape = RoundedCornerShape(999.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = VinylColors.OnAcidLime)
                                    } else {
                                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(15.dp))
                                    }
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(if (isSyncing) "同步中" else "同步", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }

                                TextButton(onClick = { onTestServer(srv) {} }) {
                                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null, tint = VinylColors.MutedSlateText, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("测速", color = VinylColors.MutedSlateText)
                                }

                                Spacer(modifier = Modifier.weight(1f))

                                IconButton(onClick = { editingServer = srv }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "编辑", tint = VinylColors.MutedSlateText, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteServer(srv.id) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除", tint = VinylColors.DimText, modifier = Modifier.size(19.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddEditServerDialog(
            initial = null,
            onDismiss = { showAddDialog = false },
            onTest = onTestServer,
            onSave = { cfg ->
                onSaveServer(cfg, true)
                showAddDialog = false
            }
        )
    }

    editingServer?.let { srv ->
        AddEditServerDialog(
            initial = srv,
            onDismiss = { editingServer = null },
            onTest = onTestServer,
            onSave = { cfg ->
                onSaveServer(cfg, true)
                editingServer = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEditServerDialog(
    initial: RemoteServerConfig?,
    onDismiss: () -> Unit,
    onTest: (RemoteServerConfig, (ServerConnectionTestResult) -> Unit) -> Unit,
    onSave: (RemoteServerConfig) -> Unit
) {
    val stableId = remember(initial) { initial?.id ?: "srv_${UUID.randomUUID().toString().take(8)}" }
    var serverType by remember(initial) { mutableStateOf(initial?.type ?: RemoteServerType.NAVIDROME_SUBSONIC) }
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var baseUrl by remember(initial) { mutableStateOf(initial?.baseUrl ?: "") }
    var username by remember(initial) { mutableStateOf(initial?.username ?: "") }
    var password by remember(initial) { mutableStateOf(initial?.password ?: "") }
    var rootPath by remember(initial) { mutableStateOf(initial?.rootPath ?: "/") }
    var wifiRaw by remember(initial) { mutableStateOf(initial?.wifiRawLossless ?: true) }
    var cellularPolicy by remember(initial) { mutableStateOf(initial?.cellularPolicy ?: CellularBitratePolicy.BALANCED_192) }
    var showPassword by remember { mutableStateOf(false) }

    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<ServerConnectionTestResult?>(null) }

    fun buildConfig(): RemoteServerConfig = RemoteServerConfig(
        id = stableId,
        name = name.trim().ifEmpty { if (serverType == RemoteServerType.NAVIDROME_SUBSONIC) "Navidrome" else "WebDAV" },
        type = serverType,
        baseUrl = baseUrl.trim(),
        username = username.trim(),
        password = password,
        rootPath = rootPath.trim().ifEmpty { "/" },
        wifiRawLossless = wifiRaw,
        cellularPolicy = cellularPolicy,
        enabled = true
    )

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = VinylColors.AmberGold,
        unfocusedBorderColor = VinylColors.HairlineBorder,
        focusedTextColor = VinylColors.MistText,
        unfocusedTextColor = VinylColors.MistText
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VinylColors.ElevatedCard,
        title = { Text(if (initial == null) "添加服务器" else "编辑服务器", color = VinylColors.MistText) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = serverType == RemoteServerType.NAVIDROME_SUBSONIC,
                        onClick = { serverType = RemoteServerType.NAVIDROME_SUBSONIC },
                        label = { Text("Navidrome") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VinylColors.AmberContainer,
                            selectedLabelColor = VinylColors.ChampagneGold
                        ),
                        border = null
                    )
                    FilterChip(
                        selected = serverType == RemoteServerType.WEBDAV,
                        onClick = { serverType = RemoteServerType.WEBDAV },
                        label = { Text("WebDAV") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VinylColors.AmberContainer,
                            selectedLabelColor = VinylColors.ChampagneGold
                        ),
                        border = null
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("名称") },
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    singleLine = true,
                    label = { Text("服务器地址") },
                    placeholder = { Text("https://music.example.com", color = VinylColors.DimText) },
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    singleLine = true,
                    label = { Text("账号") },
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    singleLine = true,
                    label = { Text("密码") },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = VinylColors.MutedSlateText
                            )
                        }
                    },
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                if (serverType == RemoteServerType.WEBDAV) {
                    OutlinedTextField(
                        value = rootPath,
                        onValueChange = { rootPath = it },
                        singleLine = true,
                        label = { Text("音乐目录") },
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Wi-Fi 原码无损", color = VinylColors.MistText, modifier = Modifier.weight(1f))
                        Switch(
                            checked = wifiRaw,
                            onCheckedChange = { wifiRaw = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = VinylColors.OnAcidLime, checkedTrackColor = VinylColors.AcidLime)
                        )
                    }
                    Text("移动网络码率", style = MaterialTheme.typography.labelMedium, color = VinylColors.MutedSlateText)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CellularBitratePolicy.entries.forEach { policy ->
                            FilterChip(
                                selected = cellularPolicy == policy,
                                onClick = { cellularPolicy = policy },
                                label = { Text(policy.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VinylColors.AmberContainer,
                                    selectedLabelColor = VinylColors.ChampagneGold
                                ),
                                border = null
                            )
                        }
                    }
                }

                TextButton(
                    onClick = {
                        testing = true
                        testResult = null
                        onTest(buildConfig()) { res ->
                            testing = false
                            testResult = res
                        }
                    },
                    enabled = baseUrl.isNotBlank() && !testing
                ) {
                    if (testing) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = VinylColors.AmberGold)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("测试中…", color = VinylColors.ChampagneGold)
                    } else {
                        Text("测试连接", color = VinylColors.AmberGold)
                    }
                }

                testResult?.let { res ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (res.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = if (res.ok) VinylColors.OnlineGreen else VinylColors.ErrorCrimson,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = res.summary,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (res.ok) VinylColors.OnlineGreen else VinylColors.ErrorCrimson
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(buildConfig()) },
                enabled = baseUrl.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = VinylColors.AcidLime, contentColor = VinylColors.OnAcidLime)
            ) {
                Text("保存", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = VinylColors.MutedSlateText)
            }
        }
    )
}
