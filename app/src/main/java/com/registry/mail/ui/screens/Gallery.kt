package com.registry.mail.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.navigation.NavHostController
import com.registry.mail.nav.LocalRepo
import com.registry.mail.ui.components.ZoomableImage
import com.registry.mail.ui.theme.TextMuted
import java.io.File

@Composable
fun GalleryScreen(nav: NavHostController, notificationId: Long, startIndex: Int) {
    val repo = LocalRepo.current
    val context = LocalContext.current
    val attachments by remember(notificationId) { repo.attachments.forNotification(notificationId) }
        .collectAsState(initial = emptyList())

    if (attachments.isEmpty()) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("لا توجد مرفقات", color = Color.White, style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { nav.popBackStack() }) { Text("رجوع", color = Color.White) }
            }
        }
        return
    }

    val pager = rememberPagerState(
        initialPage = startIndex.coerceIn(0, attachments.size - 1),
        pageCount = { attachments.size }
    )

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(
            Modifier.fillMaxWidth().padding(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { nav.popBackStack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
            }
            Spacer(Modifier.weight(1f))
            Text(
                "${pager.currentPage + 1} / ${attachments.size}",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = {
                val a = attachments.getOrNull(pager.currentPage) ?: return@IconButton
                try {
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        File(a.path)
                    )
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = a.mime
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "مشاركة المرفق"))
                } catch (t: Throwable) {
                }
            }) {
                Icon(Icons.Default.Share, contentDescription = "مشاركة", tint = Color.White)
            }
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            ZoomableImage(attachments[page].path)
        }
        val current = attachments.getOrNull(pager.currentPage)
        if (current != null && current.caption.isNotBlank()) {
            Text(
                current.caption,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            )
        } else {
            Text(
                "اسحب للتنقل بين الصور · استخدم إصبعين للتكبير",
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            )
        }
    }
}
