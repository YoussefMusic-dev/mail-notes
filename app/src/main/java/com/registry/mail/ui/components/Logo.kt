package com.registry.mail.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.registry.mail.R
import java.io.File

@Composable
fun AppLogo(size: Dp = 72.dp, logoPath: String = "") {
    val shape = RoundedCornerShape(size / 4)
    Box(
        Modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        if (logoPath.isNotBlank() && File(logoPath).exists()) {
            AsyncImage(
                model = File(logoPath),
                contentDescription = "شعار التطبيق",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size)
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_logo_default),
                contentDescription = "شعار التطبيق",
                tint = androidx.compose.ui.graphics.Color.Unspecified,
                modifier = Modifier.size(size)
            )
        }
    }
}
