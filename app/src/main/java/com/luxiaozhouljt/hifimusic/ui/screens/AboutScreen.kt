package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.luxiaozhouljt.hifimusic.BuildConfig
import com.luxiaozhouljt.hifimusic.R
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors

@Composable
fun AboutScreen(
    onBack: () -> Unit
) {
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
            Text("关于星弦", style = MaterialTheme.typography.titleLarge, color = VinylColors.MistText)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item(key = "about_brand") {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentDescription = "星弦",
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(VinylColors.SlateCard)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("星弦", style = MaterialTheme.typography.headlineMedium, color = VinylColors.MistText)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "版本 ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VinylColors.MutedSlateText
                    )
                }
            }

            item(key = "about_meta") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VinylColors.SlateCard,
                    border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        AboutInfoRow("应用协议", "MIT License")
                        HorizontalDivider(color = VinylColors.SubtleDivider, modifier = Modifier.padding(horizontal = 16.dp))
                        AboutInfoRow("支持协议", "本地 MediaStore · OpenSubsonic · WebDAV")
                        HorizontalDivider(color = VinylColors.SubtleDivider, modifier = Modifier.padding(horizontal = 16.dp))
                        AboutInfoRow("开源仓库", "luxiaozhouljt/HiFi-Music-Android")
                    }
                }
            }

            item(key = "about_licenses") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "开源组件",
                        style = MaterialTheme.typography.labelMedium,
                        color = VinylColors.DimText,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = VinylColors.SlateCard,
                        border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            AboutInfoRow("AndroidX Media3", "Apache-2.0")
                            HorizontalDivider(color = VinylColors.SubtleDivider, modifier = Modifier.padding(horizontal = 16.dp))
                            AboutInfoRow("Jetpack Compose & Material 3", "Apache-2.0")
                            HorizontalDivider(color = VinylColors.SubtleDivider, modifier = Modifier.padding(horizontal = 16.dp))
                            AboutInfoRow("Coil 3", "Apache-2.0")
                            HorizontalDivider(color = VinylColors.SubtleDivider, modifier = Modifier.padding(horizontal = 16.dp))
                            AboutInfoRow("OkHttp & Kotlinx", "Apache-2.0")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = VinylColors.MistText,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = VinylColors.MutedSlateText
        )
    }
}
