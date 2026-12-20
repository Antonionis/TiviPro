package com.tivipro.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.tivipro.data.gdrive.GoogleDeviceCodeResponse
import com.tivipro.ui.components.FocusableCard
import com.tivipro.ui.components.QrCodeGenerator
import com.tivipro.ui.theme.OrangeGlow
import com.tivipro.ui.theme.TextMuted

@Composable
fun DriveDeviceSyncDialog(
    deviceCodeInfo: GoogleDeviceCodeResponse?,
    statusMessage: String?,
    isLoggedIn: Boolean,
    onDismiss: () -> Unit
) {
    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn) {
            onDismiss()
        }
    }

    val context = LocalContext.current
    val rawVerificationUrl = deviceCodeInfo?.verificationUrl ?: "https://www.google.com/device"
    val userCode = deviceCodeInfo?.userCode ?: ""
    val activateUrl = if (userCode.isNotBlank()) {
        if (rawVerificationUrl.contains("?")) "$rawVerificationUrl&user_code=$userCode" else "$rawVerificationUrl?user_code=$userCode"
    } else {
        rawVerificationUrl
    }
    val qrCodeApiUrl = rememberQrUrl(activateUrl)

    fun openActivationUrl() {
        try {
            val intent = android.content.Intent(
                android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse(activateUrl)
            )
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .width(440.dp)
                    .clip(RoundedCornerShape(20.dp)),
                color = Color(0xFF0A122C),
                border = BorderStroke(1.5.dp, Color(0xFF4285F4))
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "VINCULAR CON GOOGLE DRIVE",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = Color.White)
                        }
                    }

                    AsyncImage(
                        model = qrCodeApiUrl,
                        contentDescription = "QR Google Activate",
                        modifier = Modifier
                            .size(130.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White)
                            .padding(4.dp)
                    )

                    val userCode = deviceCodeInfo?.userCode ?: ""
                    if (userCode.isNotBlank()) {
                        Surface(
                            color = Color(0xFF102A43),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.5.dp, Color(0xFF4285F4)),
                            modifier = Modifier.padding(vertical = 2.dp)
                        ) {
                            Text(
                                text = "CÓDIGO: $userCode",
                                color = Color(0xFF64B5F6),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }

                        // Touchscreen / Focusable Clickable Link Button right below code
                        FocusableCard(
                            onClick = { openActivationUrl() },
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1565C0)),
                            modifier = Modifier.padding(vertical = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = "Abrir enlace",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "🔗 Pulsar aquí para abrir enlace en navegador",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        CircularProgressIndicator(color = Color(0xFF4285F4), modifier = Modifier.size(24.dp))
                    }

                    Text(
                        text = "1. Escanea el código QR o pulsa el enlace azul para autorizar.",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "2. Pulsa Continuar en el navegador para autorizar TiviPro en Google Drive.",
                        color = TextMuted,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )

                    if (!statusMessage.isNullOrBlank()) {
                        Text(
                            text = statusMessage,
                            color = OrangeGlow,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberQrUrl(url: String): String {
    return androidx.compose.runtime.remember(url) {
        QrCodeGenerator.getQrCodeUrl(url)
    }
}
