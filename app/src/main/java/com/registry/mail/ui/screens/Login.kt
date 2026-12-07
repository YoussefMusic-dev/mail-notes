package com.registry.mail.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.registry.mail.data.Prefs
import com.registry.mail.security.Biometrics
import com.registry.mail.security.Pin
import com.registry.mail.ui.components.AppLogo
import com.registry.mail.ui.theme.Gold
import com.registry.mail.ui.theme.Navy
import com.registry.mail.ui.theme.NavyMid

@Composable
fun LoginScreen(
    activity: FragmentActivity,
    prefs: Prefs,
    appName: String,
    logoPath: String,
    onUnlocked: () -> Unit
) {
    val pinSet = prefs.current.pinSet
    val creating = !pinSet
    var first by remember { mutableStateOf<String?>(null) }
    var entered by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    fun submit(pin: String) {
        if (creating) {
            val f = first
            if (f == null) {
                first = pin
                entered = ""
                error = ""
            } else if (f == pin) {
                val salt = Pin.newSalt()
                prefs.savePin(Pin.hash(pin, salt), salt)
                onUnlocked()
            } else {
                error = "الرمزان غير متطابقين، حاول مرة أخرى"
                first = null
                entered = ""
            }
        } else {
            if (Pin.verify(pin, prefs.pinHash(), prefs.pinSalt())) {
                onUnlocked()
            } else {
                error = "رمز الدخول غير صحيح"
                entered = ""
            }
        }
    }

    fun addDigit(d: String) {
        if (entered.length >= 4) return
        error = ""
        val next = entered + d
        entered = next
        if (next.length == 4) submit(next)
    }

    val title = when {
        creating && first == null -> "إنشاء رمز الدخول"
        creating -> "تأكيد رمز الدخول"
        else -> "رمز الدخول"
    }
    val subtitle = when {
        creating && first == null -> "اختر رمزًا من ٤ أرقام لحماية السجل"
        creating -> "أعد إدخال الرمز للتأكيد"
        else -> "أدخل رمز الدخول للمتابعة"
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Navy, NavyMid))),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppLogo(88.dp, logoPath)
            Spacer(Modifier.height(16.dp))
            Text(appName, style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Spacer(Modifier.height(26.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = Gold)
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFC9D3E0),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(4) { i ->
                    Box(
                        Modifier
                            .size(16.dp)
                            .background(
                                if (i < entered.length) Gold else Color.White.copy(alpha = 0.25f),
                                CircleShape
                            )
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                error,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFFFB4A9),
                modifier = Modifier.height(20.dp)
            )
            Spacer(Modifier.height(6.dp))
            PinPad(onDigit = { addDigit(it) }, onBack = { entered = entered.dropLast(1) })
            Spacer(Modifier.height(10.dp))
            if (!creating && prefs.current.biometric && Biometrics.available(activity)) {
                TextButton(onClick = { Biometrics.prompt(activity, { onUnlocked() }, { }) }) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = Gold)
                    Spacer(Modifier.size(8.dp))
                    Text("الدخول بالبصمة", color = Gold)
                }
            } else {
                Spacer(Modifier.height(48.dp))
            }
        }
    }

    LaunchedEffect(creating, prefs.current.biometric) {
        if (!creating && prefs.current.biometric && Biometrics.available(activity)) {
            Biometrics.prompt(activity, { onUnlocked() }, { })
        }
    }
}

@Composable
private fun PinPad(onDigit: (String) -> Unit, onBack: () -> Unit) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("", "0", "back")
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { key ->
                    when (key) {
                        "" -> Spacer(Modifier.size(70.dp))
                        "back" -> Box(
                            Modifier
                                .size(70.dp)
                                .background(Color.White.copy(alpha = 0.10f), CircleShape)
                                .clickable { onBack() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Clear, contentDescription = "حذف", tint = Color.White)
                        }
                        else -> Box(
                            Modifier
                                .size(70.dp)
                                .background(Color.White.copy(alpha = 0.14f), CircleShape)
                                .clickable { onDigit(key) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(key, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
