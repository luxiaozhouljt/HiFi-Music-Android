package com.luxiaozhouljt.hifimusic.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.luxiaozhouljt.hifimusic.R

@Composable
internal fun HeadphoneStar(modifier: Modifier = Modifier) {
    // The adaptive icon includes a clear margin for launcher masks.
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.requiredSize(minOf(maxWidth, maxHeight) * 1.54f)
        )
    }
}
