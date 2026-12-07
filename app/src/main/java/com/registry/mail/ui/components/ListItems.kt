package com.registry.mail.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.registry.mail.data.NotificationListItem
import com.registry.mail.data.Person
import com.registry.mail.ui.theme.LineColor
import com.registry.mail.ui.theme.Navy
import com.registry.mail.ui.theme.TextDark
import com.registry.mail.ui.theme.TextMuted
import com.registry.mail.util.Dates
import com.registry.mail.util.Labels

@Composable
fun NotificationRow(item: NotificationListItem, showNumber: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .border(1.dp, LineColor, RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier
                .size(42.dp)
                .background(Labels.statusColor(item.status).copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                item.title.take(1),
                style = MaterialTheme.typography.titleMedium,
                color = Labels.statusColor(item.status)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleSmall,
                color = TextDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                listOfNotNull(
                    item.personName.takeIf { it.isNotBlank() },
                    item.department.takeIf { it.isNotBlank() },
                    Dates.fmtDateShort(item.dateMillis)
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip(Labels.status(item.status), Labels.statusColor(item.status))
                if (showNumber && item.number.isNotBlank()) {
                    Text(item.number, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
                Spacer(Modifier.weight(1f))
                if (item.attachCount > 0) {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = null,
                        tint = Navy.copy(alpha = 0.6f),
                        modifier = Modifier.size(14.dp)
                    )
                    Text("${item.attachCount}", style = MaterialTheme.typography.labelSmall, color = Navy)
                }
            }
        }
    }
}

@Composable
fun RecentRow(n: com.registry.mail.data.Notification, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .border(1.dp, LineColor, RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(42.dp)
                .background(Labels.statusColor(n.status).copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                n.title.take(1),
                style = MaterialTheme.typography.titleMedium,
                color = Labels.statusColor(n.status)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                n.title,
                style = MaterialTheme.typography.titleSmall,
                color = TextDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                listOfNotNull(
                    n.personName.takeIf { it.isNotBlank() },
                    Dates.fmtDateShort(n.dateMillis)
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                maxLines = 1
            )
        }
        Chip(Labels.status(n.status), Labels.statusColor(n.status))
    }
}

@Composable
fun PersonRow(person: Person, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .border(1.dp, LineColor, RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(Labels.initials(person.fullName), Labels.catColor(person.category))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                person.fullName,
                style = MaterialTheme.typography.titleSmall,
                color = TextDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                listOf(person.rankTitle, person.department).filter { it.isNotBlank() }.joinToString(" · ")
                    .ifBlank { Labels.cat(person.category) },
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                maxLines = 1
            )
        }
        Spacer(Modifier.width(8.dp))
        Chip(Labels.cat(person.category), Labels.catColor(person.category))
        if (person.archived) {
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Default.Person, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
        }
    }
}
