package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.outlined.LowPriority
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PriorityLevel
import com.example.ui.theme.PriorityHighColor
import com.example.ui.theme.PriorityLowColor
import com.example.ui.theme.PriorityNormalColor
import com.example.ui.theme.PriorityUrgentColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun priorityAccentColor(priority: PriorityLevel): Color = when (priority) {
    PriorityLevel.URGENT -> PriorityUrgentColor
    PriorityLevel.HIGH -> PriorityHighColor
    PriorityLevel.NORMAL -> PriorityNormalColor
    PriorityLevel.LOW -> PriorityLowColor
}

@Composable
fun PriorityBadge(
    priority: PriorityLevel,
    modifier: Modifier = Modifier,
) {
    val accent = priorityAccentColor(priority)
    val icon = when (priority) {
        PriorityLevel.URGENT -> Icons.Filled.NotificationsActive
        PriorityLevel.HIGH -> Icons.Filled.PriorityHigh
        PriorityLevel.NORMAL -> Icons.Filled.Flag
        PriorityLevel.LOW -> Icons.Outlined.LowPriority
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = priority.label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

fun formatRelativeOrClockTime(timestampMillis: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestampMillis
    return when {
        diff < 0 -> {
            val futureMins = ((-diff) / 60_000L).coerceAtLeast(1)
            when {
                futureMins < 60 -> "in ${futureMins}m"
                futureMins < 24 * 60 -> {
                    val hrs = futureMins / 60
                    val rem = futureMins % 60
                    if (rem == 0L) "in ${hrs}h" else "in ${hrs}h ${rem}m"
                }
                else -> SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(timestampMillis))
            }
        }
        diff < 60_000L -> "Just now"
        diff < 3_600_000L -> "${diff / 60_000L}m ago"
        diff < 86_400_000L -> "${diff / 3_600_000L}h ago"
        else -> SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(timestampMillis))
    }
}

fun formatClockTime(timestampMillis: Long): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestampMillis))

fun launchDialer(context: Context, phoneNumber: String) {
    val sanitized = phoneNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
    if (sanitized.isBlank()) {
        Toast.makeText(context, "No valid phone number to dial.", Toast.LENGTH_SHORT).show()
        return
    }
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$sanitized"))
    runCatching { context.startActivity(intent) }
        .onFailure {
            Toast.makeText(context, "No phone dialer app available.", Toast.LENGTH_SHORT).show()
        }
}

fun launchSmsComposer(context: Context, phoneNumber: String, body: String) {
    val sanitized = phoneNumber.filter { it.isDigit() || it == '+' }
    val uri = if (sanitized.isNotBlank()) Uri.parse("smsto:$sanitized") else Uri.parse("smsto:")
    val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
        putExtra("sms_body", body)
    }
    runCatching { context.startActivity(intent) }
        .onFailure {
            copyToClipboard(context, "Callback message", body)
            Toast.makeText(context, "Messaging app unavailable; copied message instead.", Toast.LENGTH_SHORT).show()
        }
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
}
