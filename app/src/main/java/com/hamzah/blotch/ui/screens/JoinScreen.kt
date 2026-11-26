package com.hamzah.blotch.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamzah.blotch.ui.BlotchIcons
import com.hamzah.blotch.R
import com.hamzah.blotch.RoomUiState
import com.hamzah.blotch.net.JoinQr
import com.hamzah.blotch.net.RoomAddress
import com.hamzah.blotch.ui.BackPill
import com.hamzah.blotch.ui.BlotBackground
import com.hamzah.blotch.ui.CoralDark
import com.hamzah.blotch.ui.Ink
import com.hamzah.blotch.ui.InkSoft
import com.hamzah.blotch.ui.InkCard
import com.hamzah.blotch.ui.PrimaryButton
import com.hamzah.blotch.ui.SecondaryButton

@Composable
fun JoinScreen(
    state: RoomUiState,
    onBack: () -> Unit,
    onJoinCode: (String) -> Unit,
    onJoinAddress: (RoomAddress) -> Unit,
    onQr: (String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var showManual by remember { mutableStateOf(false) }
    var ip by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("8765") }
    var showScanner by remember { mutableStateOf(false) }
    BackHandler { onBack() }

    if (showScanner) {
        ScannerScreen(
            onClose = { showScanner = false },
            onScanned = { contents ->
                showScanner = false
                onQr(contents)
            }
        )
        return
    }

    BlotBackground {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 18.dp)
            ) {
                BackPill(text = stringResource(R.string.back), onClick = onBack)
                Spacer(Modifier.height(30.dp))
                Text(
                    stringResource(R.string.join_title),
                    style = MaterialTheme.typography.displayMedium,
                    color = Ink
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.join_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = InkSoft
                )
                Spacer(Modifier.height(26.dp))

                InkCard(Modifier.fillMaxWidth()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                BlotchIcons.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = CoralDark
                            )
                            Spacer(Modifier.size(7.dp))
                            Text(
                                stringResource(R.string.room_code),
                                style = MaterialTheme.typography.titleMedium,
                                color = Ink
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = code,
                            onValueChange = { raw ->
                                code = raw.filter { it.isLetterOrDigit() }
                                    .uppercase()
                                    .take(JoinQr.ROOM_CODE_LENGTH)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            placeholder = {
                                Text(
                                    stringResource(R.string.code_hint),
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center
                                )
                            },
                            textStyle = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = 6.sp,
                                textAlign = TextAlign.Center,
                                color = Ink
                            ),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                keyboardType = KeyboardType.Ascii,
                                imeAction = ImeAction.Go
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = { onJoinCode(code) }
                            )
                        )
                        Spacer(Modifier.height(16.dp))
                        PrimaryButton(
                            text = stringResource(R.string.join),
                            modifier = Modifier.fillMaxWidth(),
                            enabled = code.length == JoinQr.ROOM_CODE_LENGTH && !state.busy,
                            icon = BlotchIcons.Login,
                            onClick = { onJoinCode(code) }
                        )
                        Spacer(Modifier.height(10.dp))
                        SecondaryButton(
                            text = stringResource(R.string.scan_qr),
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !state.busy,
                            icon = BlotchIcons.Qr,
                            onClick = { showScanner = true }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    TextButton(onClick = { showManual = !showManual }) {
                        Icon(
                            BlotchIcons.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                            tint = InkSoft
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            stringResource(
                                if (showManual) R.string.hide_address else R.string.manual_address
                            ),
                            color = InkSoft,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (showManual) {
                    InkCard(Modifier.fillMaxWidth()) {
                        Column {
                            Text(
                                stringResource(R.string.manual_address),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                stringResource(R.string.manual_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSoft
                            )
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(
                                value = ip,
                                onValueChange = { ip = it.trim() },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = { Text(stringResource(R.string.ip_address)) },
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = port,
                                onValueChange = { port = it.filter(Char::isDigit).take(5) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = { Text(stringResource(R.string.port)) },
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                            Spacer(Modifier.height(12.dp))
                            PrimaryButton(
                                text = stringResource(R.string.join_address),
                                modifier = Modifier.fillMaxWidth(),
                                enabled = ip.isNotBlank() &&
                                    code.length == JoinQr.ROOM_CODE_LENGTH &&
                                    port.toIntOrNull() in 1..65535,
                                onClick = {
                                    val parsedPort = port.toIntOrNull()
                                    if (parsedPort != null) {
                                        onJoinAddress(RoomAddress(ip, parsedPort, code))
                                    }
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))
                Text(
                    stringResource(R.string.same_wifi_note),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    color = InkSoft,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
