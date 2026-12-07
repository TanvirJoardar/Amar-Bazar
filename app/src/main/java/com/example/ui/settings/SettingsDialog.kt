package com.example.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.backup.BackupManager
import com.example.data.repository.BazarRepository
import com.example.ui.components.AppTextField
import com.example.ui.theme.BazarTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun resolveFileName(context: Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else null
        }
    } catch (_: Exception) {
        null
    }
}

@Composable
fun SettingsDialog(
    repository: BazarRepository,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var showImportConfirm by remember { mutableStateOf(false) }
    var importJsonText by remember { mutableStateOf("") }
    var showImportInput by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isErrorStatus by remember { mutableStateOf(false) }
    var pendingBackupJson by remember { mutableStateOf<String?>(null) }

    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val json = pendingBackupJson
        pendingBackupJson = null
        if (uri == null || json == null) return@rememberLauncherForActivityResult

        coroutineScope.launch {
            val savedName = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: return@withContext null
                    resolveFileName(context, uri) ?: "backup.json"
                } catch (_: Exception) {
                    null
                }
            }
            if (savedName != null) {
                isErrorStatus = false
                statusMessage = "ডিভাইসে ফাইল সেভ হয়েছে: $savedName"
            } else {
                isErrorStatus = true
                statusMessage = "ফাইল সেভ করা যায়নি। আবার চেষ্টা করুন।"
            }
        }
    }

    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val fileContent = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    }
                } catch (_: Exception) {
                    null
                }
            }
            if (fileContent != null && BackupManager.isValidBackupJson(fileContent)) {
                importJsonText = fileContent
                isErrorStatus = false
                showImportConfirm = true
            } else {
                isErrorStatus = true
                statusMessage = "সঠিক ব্যাকআপ ফাইল নির্বাচন করুন।"
            }
        }
    }

    fun shareBackup(json: String) {
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, json)
            type = "text/plain"
        }
        val shareIntent = Intent.createChooser(sendIntent, "আমার বাজার ব্যাকআপ শেয়ার")
        context.startActivity(shareIntent)
    }

    if (showImportConfirm) {
        AlertDialog(
            onDismissRequest = { showImportConfirm = false },
            title = {
                Text(
                    text = "সতর্কতা",
                    color = BazarTheme.colors.rd,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Text(
                    text = "ব্যাকআপ রিস্টোর করবেন? বর্তমান ডেটা মুছে যাবে।",
                    color = BazarTheme.colors.tx,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        coroutineScope.launch {
                            val success = BackupManager.importFromJson(importJsonText, repository)
                            isErrorStatus = !success
                            statusMessage = if (success) "সফলভাবে রিস্টোর হয়েছে!" else "রিস্টোর ব্যর্থ হয়েছে!"
                            showImportConfirm = false
                            showImportInput = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BazarTheme.colors.rd)
                ) {
                    Text("রিস্টোর করুন", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportConfirm = false }) {
                    Text("বাতিল", color = BazarTheme.colors.tx)
                }
            },
            containerColor = BazarTheme.colors.card
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "⚙️ ডেটা ব্যাকআপ ও রিস্টোর",
                color = BazarTheme.colors.tx,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "আপনার সমস্ত বাজারের তালিকা, কেনাকাটা ও হিসাব ডিভাইসে ফাইল হিসেবে সেভ বা রিস্টোর করতে পারেন।",
                    color = BazarTheme.colors.mu,
                    fontSize = 13.sp
                )

                if (statusMessage != null) {
                    Text(
                        text = statusMessage!!,
                        color = if (isErrorStatus) BazarTheme.colors.rd else BazarTheme.colors.pr,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Save Backup to Device as a File
                Button(
                    onClick = {
                        coroutineScope.launch {
                            val json = BackupManager.exportToJson(repository)
                            pendingBackupJson = json
                            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                            saveFileLauncher.launch("amar-bazar-backup-$today.json")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("save_backup_file_btn"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BazarTheme.colors.pr)
                ) {
                    Text("💾 ডিভাইসে ফাইল সেভ করুন", color = Color.White, fontWeight = FontWeight.Bold)
                }

                // Share Backup as Text
                OutlinedButton(
                    onClick = {
                        coroutineScope.launch {
                            val json = BackupManager.exportToJson(repository)
                            shareBackup(json)
                            isErrorStatus = false
                            statusMessage = "শেয়ার মেনু খোলা হয়েছে!"
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("export_backup_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("📤 টেক্সট হিসেবে শেয়ার করুন", color = BazarTheme.colors.tx, fontWeight = FontWeight.Medium)
                }

                HorizontalDivider(color = BazarTheme.colors.bd, thickness = 1.dp)

                // Restore from Device File
                OutlinedButton(
                    onClick = {
                        openFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("restore_backup_file_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("📂 ফাইল থেকে রিস্টোর করুন", color = BazarTheme.colors.pr, fontWeight = FontWeight.Bold)
                }

                // Restore from Pasted JSON Toggle
                OutlinedButton(
                    onClick = { showImportInput = !showImportInput },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("import_toggle_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        if (showImportInput) "ইনপুট বন্ধ করুন" else "📋 টেক্সট পেস্ট করে রিস্টোর",
                        color = BazarTheme.colors.tx,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (showImportInput) {
                    AppTextField(
                        value = importJsonText,
                        onValueChange = { importJsonText = it },
                        label = "JSON ব্যাকআপ পেস্ট করুন",
                        placeholder = "{ ... }",
                        singleLine = false,
                        height = 100.dp
                    )

                    Button(
                        onClick = {
                            if (importJsonText.isNotBlank()) {
                                showImportConfirm = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("confirm_import_btn"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BazarTheme.colors.ac)
                    ) {
                        Text("রিস্টোর প্রক্রিয়া শুরু করুন", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("বন্ধ করুন", color = BazarTheme.colors.pr, fontWeight = FontWeight.Bold)
            }
        },
        containerColor = BazarTheme.colors.card
    )
}
