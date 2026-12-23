package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("电脑远程曲库", style = MaterialTheme.typography.headlineMedium, color = VinylColors.MistText)
                Text(
                    text = "Navidrome / OpenSubsonic · WebDAV",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VinylColors.MutedSlateText
                )
            }
            Button(
                onClick = { showAddDialog = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VinylColors.AmberGold,
                    contentColor = VinylColors.ObsidianBg
                ),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("添加服务器", fontWeight = FontWeight.Bold)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Network Quality Strip
            item(key = "remote_network_strip") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = VinylColors.SlateCard,
                    border = BorderStroke(0.75.dp, VinylColors.HairlineBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (uiState.isOnWifi) Icons.Rounded.Wifi else Icons.Rounded.SignalCellularAlt,
                            contentDescription = null,
                            tint = if (uiState.isOnWifi) VinylColors.OnlineGreen else VinylColors.AmberGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (uiState.isOnWifi) "当前处于 Wi-Fi / 非计费网络" else "当前处于移动数据网络",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = VinylColors.MistText
                            )
                            Text(
                                text = if (uiState.isOnWifi) {
                                    "Navidrome 自动采用原码无损直出（FLAC/WAV）"
                                } else {
                                    "Navidrome 将按各服务器配置的省流码率策略播放"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = VinylColors.MutedSlateText
                            )
                        }
                    }
                }
            }

            if (uiState.remoteServers.isEmpty()) {
                item(key = "remote_empty_card") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = VinylColors.GlassCard,
                        border = BorderStroke(0.9.dp, VinylColors.AmberGold.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Dns,
                                contentDescription = null,
                                tint = VinylColors.AmberGold,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "出门在外随时听电脑本地无损库",
                                style = MaterialTheme.typography.titleLarge,
                                color = VinylColors.MistText
                            )
                            Text(
                                text = "推荐方案：电脑端运行免费开源的 Navidrome（端口 4533）或 Alist WebDAV（端口 5244），手机与电脑同时登录 Tailscale 异地组网，填入电脑的 100.x.y.z 内网地址即可无公网 IP 流畅播放与离线缓存。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = VinylColors.MutedSlateText
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(
                                onClick = { showAddDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VinylColors.AmberGold,
                                    contentColor = VinylColors.ObsidianBg
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("立即添加电脑服务器", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                items(items = uiState.remoteServers, key = { it.id }) { srv ->
                    val status = uiState.serverStatuses[srv.id]
                    val isSyncing = srv.id in uiState.syncingServerIds
                    val trackCount = uiState.remoteTracks.count { it.remoteServerId == srv.id }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = VinylColors.GlassCard,
                        border = BorderStroke(0.85.dp, VinylColors.GlassBorderBrush)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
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
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = VinylColors.AmberContainer
                                ) {
                                    Text(
                                        text = if (srv.type == RemoteServerType.NAVIDROME_SUBSONIC) "Navidrome" else "WebDAV",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VinylColors.ChampagneGold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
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
                                    append("已同步 $trackCount 首曲目")
                                    if (srv.type == RemoteServerType.NAVIDROME_SUBSONIC) {
                                        append(" · 流量策略：${srv.cellularPolicy.label}")
                                    }
                                    if (status != null) {
                                        append(" · ${status.summary}")
                                    }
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
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VinylColors.AmberGold,
                                        contentColor = VinylColors.ObsidianBg
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(15.dp),
                                            strokeWidth = 2.dp,
                                            color = VinylColors.ObsidianBg
                                        )
                                    } else {
                                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(if (isSyncing) "同步中…" else "同步曲库", fontWeight = FontWeight.SemiBold)
                                }

                                OutlinedButton(
                                    onClick = { onTestServer(srv) {} },
                                    border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null, tint = VinylColors.ChampagneGold, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("测速", color = VinylColors.MistText, style = MaterialTheme.typography.labelMedium)
                                }

                                Spacer(modifier = Modifier.weight(1f))

                                IconButton(onClick = { editingServer = srv }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "编辑", tint = VinylColors.MutedSlateText)
                                }
                                IconButton(onClick = { onDeleteServer(srv.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除", tint = VinylColors.ErrorCrimson)
                                }
                            }
                        }
                    }
                }
            }

            // Practical Connection Guide Card
            item(key = "remote_tips_card") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VinylColors.SlateCard,
                    border = BorderStroke(0.75.dp, VinylColors.HairlineBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text("外网访问电脑音乐库速查", style = MaterialTheme.typography.titleMedium, color = VinylColors.ChampagneGold)
                        Text("• 电脑服务端：推荐 Navidrome（自动读封面、无损直出、同步歌词与按流量转码）；或 Alist / OpenList / NAS WebDAV。", style = MaterialTheme.typography.labelMedium, color = VinylColors.MutedSlateText)
                        Text("• 手机外网直连：无公网 IP 推荐两端安装 Tailscale 填 100.x.y.z；有公网 IPv6 / VPS 可用 DDNS 或 FRP 填 HTTPS 域名。", style = MaterialTheme.typography.labelMedium, color = VinylColors.MutedSlateText)
                        Text("• 离线省流：进入任意专辑页点击「离线缓存整张专辑」，地铁或飞行模式同样流畅无损播放。", style = MaterialTheme.typography.labelMedium, color = VinylColors.MutedSlateText)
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
    var name by remember(initial) { mutableStateOf(initial?.name ?: "家里电脑曲库") }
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
        title = { Text(if (initial == null) "添加电脑音乐服务器" else "编辑服务器配置", color = VinylColors.MistText) },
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
                        label = { Text("Navidrome / Subsonic") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VinylColors.AmberContainer,
                            selectedLabelColor = VinylColors.ChampagneGold
                        )
                    )
                    FilterChip(
                        selected = serverType == RemoteServerType.WEBDAV,
                        onClick = { serverType = RemoteServerType.WEBDAV },
                        label = { Text("WebDAV") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VinylColors.AmberContainer,
                            selectedLabelColor = VinylColors.ChampagneGold
                        )
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("显示名称") },
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    singleLine = true,
                    label = { Text("服务器地址 (URL)") },
                    placeholder = {
                        Text(
                            if (serverType == RemoteServerType.NAVIDROME_SUBSONIC) {
                                "http://100.x.y.z:4533"
                            } else {
                                "http://100.x.y.z:5244/dav"
                            },
                            color = VinylColors.DimText
                        )
                    },
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    singleLine = true,
                    label = { Text("用户名") },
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
                                contentDescription = "显示或隐藏密码",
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
                        label = { Text("音乐根目录路径") },
                        placeholder = { Text("/Music", color = VinylColors.DimText) },
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Wi-Fi 原码无损直出", color = VinylColors.MistText, modifier = Modifier.weight(1f))
                        Switch(
                            checked = wifiRaw,
                            onCheckedChange = { wifiRaw = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VinylColors.ObsidianBg,
                                checkedTrackColor = VinylColors.AmberGold
                            )
                        )
                    }
                    Text("移动流量转码策略", style = MaterialTheme.typography.labelMedium, color = VinylColors.MutedSlateText)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CellularBitratePolicy.entries.forEach { policy ->
                            FilterChip(
                                selected = cellularPolicy == policy,
                                onClick = { cellularPolicy = policy },
                                label = { Text(policy.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VinylColors.AmberContainer,
                                    selectedLabelColor = VinylColors.ChampagneGold
                                )
                            )
                        }
                    }
                }

                // Inline connectivity check
                OutlinedButton(
                    onClick = {
                        testing = true
                        testResult = null
                        onTest(buildConfig()) { res ->
                            testing = false
                            testResult = res
                        }
                    },
                    enabled = baseUrl.isNotBlank() && !testing,
                    border = BorderStroke(0.85.dp, VinylColors.AmberGold.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (testing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = VinylColors.AmberGold)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("正在测试连接…", color = VinylColors.ChampagneGold)
                    } else {
                        Icon(Icons.Rounded.NetworkCheck, contentDescription = null, tint = VinylColors.AmberGold, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("测试服务器连通性", color = VinylColors.ChampagneGold)
                    }
                }

                testResult?.let { res ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (res.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = if (res.ok) VinylColors.OnlineGreen else VinylColors.ErrorCrimson,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = res.detail,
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
                colors = ButtonDefaults.buttonColors(
                    containerColor = VinylColors.AmberGold,
                    contentColor = VinylColors.ObsidianBg
                )
            ) {
                Text("保存并同步", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = VinylColors.MutedSlateText)
            }
        }
    )
}
