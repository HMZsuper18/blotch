package com.hamzah.blotch.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamzah.blotch.ui.BlotchIcons
import com.hamzah.blotch.R
import com.hamzah.blotch.RoomUiState
import com.hamzah.blotch.ui.AvatarColors
import com.hamzah.blotch.ui.BlotBackground
import com.hamzah.blotch.ui.BlobAvatar
import com.hamzah.blotch.ui.CoralDark
import com.hamzah.blotch.ui.Ink
import com.hamzah.blotch.ui.InkSoft
import com.hamzah.blotch.ui.InkCard
import com.hamzah.blotch.ui.BlotchLogo
import com.hamzah.blotch.ui.Paper
import com.hamzah.blotch.ui.PrimaryButton
import com.hamzah.blotch.ui.SecondaryButton
import com.hamzah.blotch.ui.Teal
import com.hamzah.blotch.ui.TealDark

@Composable
fun HomeScreen(
    state: RoomUiState,
    onNameChange: (String) -> Unit,
    onAvatar: (Int) -> Unit,
    onCreate: () -> Unit,
    onJoin: () -> Unit
) {
    var showRules by remember { mutableStateOf(false) }
    val avatarColor = AvatarColors[state.avatarIndex.coerceIn(AvatarColors.indices)]
    BlotBackground {
        Box(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(12.dp))
                BlotchLogo(avatarIndex = state.avatarIndex, size = 158.dp)
                Text(
                    stringResource(R.string.app_name),
                    style = androidx.compose.material3.MaterialTheme.typography.displayLarge,
                    color = Ink
                )
                Box(
                    Modifier
                        .size(54.dp, 6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(avatarColor)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(R.string.tagline),
                    style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
                    color = InkSoft,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))

                InkCard(Modifier.fillMaxWidth()) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                BlotchIcons.Person,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = CoralDark
                            )
                            Spacer(Modifier.size(7.dp))
                            Text(
                                stringResource(R.string.your_name),
                                style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                                color = Ink
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = state.profileName,
                            onValueChange = { onNameChange(it.take(16)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            placeholder = { Text(stringResource(R.string.name_hint)) },
                            textStyle = LocalTextStyle.current.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = Ink
                            )
                        )
                        Spacer(Modifier.height(18.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                BlotchIcons.Groups,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp),
                                tint = TealDark
                            )
                            Spacer(Modifier.size(7.dp))
                            Text(
                                stringResource(R.string.choose_blob),
                                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                                color = Ink
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            AvatarColors.indices.chunked(4).forEach { chunk ->
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    chunk.forEach { index ->
                                        Box(
                                            Modifier
                                                .clip(CircleShape)
                                                .clickable { onAvatar(index) }
                                                .padding(2.dp)
                                        ) {
                                            BlobAvatar(
                                                index = index,
                                                size = 54.dp,
                                                selected = state.avatarIndex == index
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
                PrimaryButton(
                    text = stringResource(R.string.create_room),
                    modifier = Modifier.fillMaxWidth(),
                    icon = BlotchIcons.Add,
                    onClick = onCreate
                )
                Spacer(Modifier.height(10.dp))
                SecondaryButton(
                    text = stringResource(R.string.join_room),
                    modifier = Modifier.fillMaxWidth(),
                    icon = BlotchIcons.Login,
                    onClick = onJoin
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { showRules = true }) {
                    Icon(
                        BlotchIcons.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = CoralDark
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        stringResource(R.string.how_to_play),
                        color = CoralDark,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(Teal))
                    Spacer(Modifier.size(6.dp))
                    Text(
                        stringResource(R.string.local_only_note),
                        fontSize = 12.sp,
                        color = InkSoft.copy(alpha = 0.86f),
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showRules) {
        AlertDialog(
            onDismissRequest = { showRules = false },
            title = { Text(stringResource(R.string.how_to_play_title), fontWeight = FontWeight.Black) },
            text = { Text(stringResource(R.string.how_to_play_body)) },
            confirmButton = {
                TextButton(onClick = { showRules = false }) {
                    Text(stringResource(R.string.got_it), fontWeight = FontWeight.Bold)
                }
            },
            containerColor = Paper,
            shape = RoundedCornerShape(28.dp)
        )
    }
}
