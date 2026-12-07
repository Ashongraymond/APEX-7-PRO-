package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.engine.WhatsAppDispatcher
import com.example.ui.ApexUiState
import com.example.ui.components.GlassCard
import com.example.ui.theme.ApexGold
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ActivationScreen(
    state: ApexUiState,
    onActivate: (String) -> Unit
) {
    val context = LocalContext.current
    var keyInput by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_terminal_hero_1796677740646),
                    contentDescription = "APEX-7 PRO Institutional Terminal Hero",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.92f))
                            )
                        )
                        .padding(16.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = ApexGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("SCREEN 0 • LICENSE LOCKED", style = MaterialTheme.typography.labelMedium, color = ApexGold)
                        }
                        Text("APEX-7 PRO", style = MaterialTheme.typography.displaySmall, color = TextPrimary)
                        Text("9-Agent Institutional MT5 Forex & Gold System", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }

            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Key, contentDescription = null, tint = ApexGold)
                    Spacer(Modifier.width(8.dp))
                    Text("Activate License Key", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Enter your 12-character XXXX-XXXX-XXXX activation key. Device fingerprint is SHA-256 bound with 48h offline grace.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(14.dp))

                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it.uppercase().take(14) },
                    label = { Text("Enter Activation Key") },
                    placeholder = { Text("XXXX-XXXX-XXXX", fontFamily = JetBrainsMonoFamily) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("activation_key_input")
                )

                if (!state.licenseError.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = CrimsonRed.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CrimsonRed),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.licenseError,
                            modifier = Modifier.padding(12.dp),
                            color = CrimsonRed,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { onActivate(keyInput) },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = ObsidianBg),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("activate_button")
                ) {
                    Text("Activate", fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(WhatsAppDispatcher.BUY_KEY_LINK))
                        runCatching { context.startActivity(intent) }
                    },
                    border = BorderStroke(1.dp, ApexGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("buy_key_whatsapp_button")
                ) {
                    Text("Buy Key - WhatsApp (${WhatsAppDispatcher.OWNER_WHATSAPP_DISPLAY})", color = ApexGold)
                }
            }

            GlassCard {
                Text("Device Binding & Anti-Share Policy", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Device ID: ${state.deviceId.take(18)}...\n" +
                        "• Keys are validated via SHA-256 hash lookup.\n" +
                        "• 4th-device attempt alerts owner WhatsApp & auto-revokes after 3 failures.\n" +
                        "• 6h automatic recheck • 48h offline grace.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
fun BrokerLoginScreen(
    state: ApexUiState,
    onConnectBroker: (
        login: String,
        password: String,
        server: String,
        backendUrl: String,
        whatsAppNumber: String,
        requestLiveMode: Boolean,
        riskConsentPhrase: String
    ) -> Unit,
    onContinueToDashboard: () -> Unit
) {
    var mt5Login by remember { mutableStateOf("") }
    var mt5Password by remember { mutableStateOf("") }
    var mt5Server by remember { mutableStateOf("Exness-MT5Trial") }
    var backendUrl by remember { mutableStateOf(state.backendUrl) }
    var whatsApp by remember { mutableStateOf(state.userWhatsApp) }
    var requestLive by remember { mutableStateOf(state.tradingMode == "LIVE") }
    var showRiskModal by remember { mutableStateOf(false) }
    var consentPhrase by remember { mutableStateOf("") }
    var consentSigned by remember { mutableStateOf(false) }

    val primaryAcct = state.accounts.firstOrNull()
    val allowLive = state.activeLicense?.allowLive == true

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GlassCard(borderColor = ApexGold.copy(alpha = 0.6f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = ApexGold)
                    Spacer(Modifier.width(8.dp))
                    Text("Connect Exness MT5 Broker", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Connect your Exness MetaTrader 5 account via VPS backend or run PAPER strategy terminal.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = mt5Login,
                    onValueChange = { mt5Login = it },
                    label = { Text("Exness MT5 Login") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("mt5_login_input")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = mt5Password,
                    onValueChange = { mt5Password = it },
                    label = { Text("MT5 Password (Fernet/AES Encrypted)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("mt5_password_input")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = mt5Server,
                    onValueChange = { mt5Server = it },
                    label = { Text("Server (e.g. Exness-MT5Real / Exness-MT5Trial)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("mt5_server_input")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = backendUrl,
                    onValueChange = { backendUrl = it },
                    label = { Text("Windows VPS FastAPI URL (optional for Paper)") },
                    placeholder = { Text("https://your-vps.example.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("vps_url_input")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = whatsApp,
                    onValueChange = { whatsApp = it },
                    label = { Text("WhatsApp Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("whatsapp_input")
                )

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (requestLive) "LIVE TRADING MODE" else "PAPER MODE (Default ON)",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (requestLive) CrimsonRed else NeonGreen
                        )
                        Text(
                            text = if (!allowLive) "TRIAL-7D is PAPER ONLY"
                            else if (requestLive) "Requires risk disclosure + VPS MT5"
                            else "Simulates spread + commission + 0.5-1.5 pip slippage",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = requestLive,
                        enabled = allowLive,
                        onCheckedChange = { checked ->
                            if (checked) {
                                showRiskModal = true
                            } else {
                                requestLive = false
                                consentSigned = false
                            }
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = CrimsonRed, uncheckedThumbColor = NeonGreen),
                        modifier = Modifier.testTag("paper_live_switch")
                    )
                }

                if (!state.brokerError.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = CrimsonRed.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CrimsonRed),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(state.brokerError, modifier = Modifier.padding(10.dp), color = CrimsonRed)
                    }
                }

                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        onConnectBroker(
                            mt5Login,
                            mt5Password,
                            mt5Server,
                            backendUrl,
                            whatsApp,
                            requestLive && consentSigned,
                            consentPhrase
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ApexGold, contentColor = ObsidianBg),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("connect_exness_button")
                ) {
                    Text("Connect to Exness", fontWeight = FontWeight.Bold)
                }
            }

            if (primaryAcct != null) {
                GlassCard {
                    Text("Account Telemetry", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MetricMini("Balance", "$${"%.2f".format(primaryAcct.balance)}", NeonGreen)
                        MetricMini("Equity", "$${"%.2f".format(primaryAcct.equity)}", TextPrimary)
                        MetricMini("Leverage", "1:${primaryAcct.leverage}", ApexGold)
                        MetricMini("Ping", "${primaryAcct.pingMs}ms", TextSecondary)
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onContinueToDashboard,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = ObsidianBg),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("enter_terminal_button")
                    ) {
                        Text("Open Trading Dashboard", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showRiskModal) {
        val scrollState = rememberScrollState()
        val scrolledToBottom by remember {
            derivedStateOf { scrollState.value >= scrollState.maxValue - 8 }
        }
        AlertDialog(
            onDismissRequest = { showRiskModal = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = CrimsonRed)
                    Spacer(Modifier.width(8.dp))
                    Text("LIVE Risk Disclosure", color = TextPrimary)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .height(230.dp)
                        .verticalScroll(scrollState)
                ) {
                    Text(
                        "CFD trading carries a high risk of losing your capital. Past performance does not guarantee future results.\n\n" +
                            "By activating LIVE execution on Exness MetaTrader 5, you acknowledge that leveraged Forex and XAU/USD trading " +
                            "exposes your account balance to market volatility, slippage, overnight swaps, and spread widening during macroeconomic events.\n\n" +
                            "APEX-7 PRO enforces strict 1% risk per trade, 3% daily drawdown lock, 6% weekly drawdown lock, and mandatory Stop Loss on every order.\n\n" +
                            "Scroll to the bottom and type exact phrase: I UNDERSTAND THE RISK",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = consentPhrase,
                        onValueChange = { consentPhrase = it.uppercase() },
                        enabled = scrolledToBottom,
                        label = { Text("Type: I UNDERSTAND THE RISK") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("risk_consent_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = scrolledToBottom && consentPhrase.trim() == "I UNDERSTAND THE RISK",
                    onClick = {
                        requestLive = true
                        consentSigned = true
                        showRiskModal = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed)
                ) {
                    Text("Enable LIVE")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRiskModal = false
                    requestLive = false
                }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun MetricMini(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = color)
    }
}
