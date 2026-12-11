package com.example.meal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meal.data.model.AiConfigurationEntity
import com.example.meal.data.model.AiConnectionStatus
import com.example.ui.components.AppCard
import com.example.ui.theme.BazarTheme
import com.example.ui.theme.HindSiliguri

@Composable
fun AiConfigScreen(
    aiUiState: AiConfigUiState,
    aiConfig: AiConfigurationEntity?,
    onApiKeyChange: (String) -> Unit,
    onModelSelect: (String) -> Unit,
    onFetchModels: () -> Unit,
    onTestConnection: () -> Unit,
    onSaveConfig: () -> Unit
) {
    var showApiKey by remember { mutableStateOf(false) }
    var modelMenuExpanded by remember { mutableStateOf(false) }

    val status = aiConfig?.lastConnectionStatus ?: AiConnectionStatus.UNVERIFIED
    val statusColor = when (status) {
        AiConnectionStatus.VERIFIED -> BazarTheme.colors.pr
        AiConnectionStatus.FAILED -> BazarTheme.colors.rd
        else -> BazarTheme.colors.ac
    }
    val statusBg = when (status) {
        AiConnectionStatus.VERIFIED -> BazarTheme.colors.pr2
        AiConnectionStatus.FAILED -> BazarTheme.colors.deleteBg
        else -> BazarTheme.colors.ac.copy(alpha = 0.14f)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Status Banner Card
        item {
            AppCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_connection_status_card"),
                backgroundColor = statusBg,
                borderColor = statusColor.copy(alpha = 0.4f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (status == AiConnectionStatus.VERIFIED) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                        contentDescription = "সংযোগের অবস্থা",
                        tint = statusColor,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (status) {
                                AiConnectionStatus.VERIFIED -> "সংযোগ যাচাইকৃত (VERIFIED)"
                                AiConnectionStatus.FAILED -> "সংযোগ ব্যর্থ (FAILED)"
                                else -> "যাচাই করা হয়নি (UNVERIFIED)"
                            },
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        val displayMsg = aiUiState.statusMessage.ifBlank {
                            aiConfig?.lastStatusMessage.orEmpty().ifBlank {
                                "মিল প্ল্যান তৈরির আগে API Key ও মডেল দিয়ে Test Connection করুন।"
                            }
                        }
                        Text(
                            text = displayMsg,
                            color = BazarTheme.colors.tx,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }

        // API Key + Model Selection Card
        item {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = "Google AI Studio (Gemini API)",
                        color = BazarTheme.colors.tx,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )

                    // Masked / Toggleable API Key Input
                    Column {
                        Text(
                            text = "Google AI Studio API Key",
                            color = BazarTheme.colors.mu,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BazarTheme.colors.bg)
                                .border(1.dp, BazarTheme.colors.bd, RoundedCornerShape(12.dp))
                                .padding(start = 14.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (aiUiState.apiKeyInput.isEmpty()) {
                                    Text(
                                        text = "AIza... (আপনার Google AI Studio API Key)",
                                        color = BazarTheme.colors.mu,
                                        fontSize = 14.sp
                                    )
                                }
                                BasicTextField(
                                    value = aiUiState.apiKeyInput,
                                    onValueChange = onApiKeyChange,
                                    singleLine = true,
                                    visualTransformation = if (showApiKey) {
                                        VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    textStyle = TextStyle(
                                        color = BazarTheme.colors.tx,
                                        fontSize = 14.sp,
                                        fontFamily = HindSiliguri,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    cursorBrush = SolidColor(BazarTheme.colors.pr),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_api_key_input")
                                )
                            }
                            IconButton(
                                onClick = { showApiKey = !showApiKey },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("ai_key_visibility_toggle")
                            ) {
                                Icon(
                                    imageVector = if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showApiKey) "কী লুকান" else "কী দেখুন",
                                    tint = BazarTheme.colors.mu
                                )
                            }
                        }
                    }

                    // Model Selector + Refresh Models Button
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Gemini মডেল নির্বাচন",
                                color = BazarTheme.colors.mu,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            OutlinedButton(
                                onClick = onFetchModels,
                                enabled = !aiUiState.isLoadingModels && aiUiState.apiKeyInput.isNotBlank(),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("refresh_models_btn")
                            ) {
                                if (aiUiState.isLoadingModels) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "মডেল লোড করুন",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("মডেল তালিকা লোড", fontSize = 12.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        val selectedOption = aiUiState.availableModels.find { it.id == aiUiState.selectedModel }
                        val displayModelText = selectedOption?.displayName ?: aiUiState.selectedModel

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BazarTheme.colors.bg)
                                .border(1.dp, BazarTheme.colors.bd, RoundedCornerShape(12.dp))
                                .clickable { modelMenuExpanded = true }
                                .padding(horizontal = 14.dp)
                                .testTag("ai_model_dropdown"),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = displayModelText,
                                    color = BazarTheme.colors.tx,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = "মডেল বাছাই করুন",
                                    tint = BazarTheme.colors.mu
                                )
                            }

                            DropdownMenu(
                                expanded = modelMenuExpanded,
                                onDismissRequest = { modelMenuExpanded = false },
                                modifier = Modifier.background(BazarTheme.colors.card)
                            ) {
                                aiUiState.availableModels.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = option.displayName,
                                                color = if (option.id == aiUiState.selectedModel) BazarTheme.colors.pr else BazarTheme.colors.tx,
                                                fontWeight = if (option.id == aiUiState.selectedModel) FontWeight.Bold else FontWeight.Normal,
                                                fontSize = 13.sp
                                            )
                                        },
                                        onClick = {
                                            onModelSelect(option.id)
                                            modelMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Test Connection + Save Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onTestConnection,
                            enabled = !aiUiState.isTestingConnection,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BazarTheme.colors.pr,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("test_connection_btn")
                        ) {
                            if (aiUiState.isTestingConnection) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                            }
                            Text(
                                text = "Test Connection",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }

                        OutlinedButton(
                            onClick = onSaveConfig,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_ai_config_btn")
                        ) {
                            Text(
                                text = "সেভ করুন",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }

        // Security & Usage Notice Card
        item {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "নিরাপত্তা তথ্য",
                        tint = BazarTheme.colors.pr
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "API Key নিরাপত্তা তথ্য",
                            color = BazarTheme.colors.tx,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "• আপনার API Key-টি ডিভাইসের Android Keystore AES-GCM এনক্রিপশনের মাধ্যমে সংরক্ষিত হয় এবং কোথাও লগ করা হয় না।\n" +
                                "• Key বা মডেল পরিবর্তন করলে মিল প্ল্যান তৈরির আগে পুনরায় Test Connection যাচাই করা বাধ্যতামূলক।\n" +
                                "• ক্লায়েন্ট অ্যাপ থেকে সরাসরি API কল করা হয়; বড় পরিসরের প্রোডাকশন অ্যাপের জন্য ব্যাকএন্ড প্রক্সি ব্যবহার করা উত্তম।",
                            color = BazarTheme.colors.mu,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }
    }
}
