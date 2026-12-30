package com.lumilac.ui.components.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.lumilac.ui.components.common.LumilacCard
import com.lumilac.ui.theme.GlowingGreenSuccess
import com.lumilac.util.AppLanguage
import com.lumilac.util.LocalizedStrings

@Composable
internal fun SettingsIconTile(
    icon: ImageVector,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .background(tint.copy(alpha = 0.12f), RoundedCornerShape(11.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun SettingsPrivacyBanner(lang: AppLanguage) {
    LumilacCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f),
        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f),
        elevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingsIconTile(
                icon = Icons.Default.Shield,
                tint = MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = LocalizedStrings.get("zero_cloud_transmissions", lang),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = LocalizedStrings.get("zero_cloud_desc", lang),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun SettingsDeviceKeyPairingCard(
    lang: AppLanguage,
    isDevicePaired: Boolean,
    pairedBranchName: String,
    deviceCode: String,
    pendingSyncCount: Int,
    isPairingDevice: Boolean,
    onGenerateAndPairWithAdmin: (
        adminIdentifier: String,
        adminPassword: String,
        deviceCode: String,
        deviceName: String,
        branchId: Long,
        onClearSecrets: () -> Unit
    ) -> Unit,
    onSyncNow: () -> Unit,
    onUnpair: () -> Unit
) {
    var deviceCodeInput by remember(deviceCode) { mutableStateOf(deviceCode) }
    var deviceNameInput by remember { mutableStateOf("Main Entrance Tablet") }
    var branchIdInput by remember { mutableStateOf("1") }
    var adminIdentifierInput by remember { mutableStateOf("") }
    var adminPasswordInput by remember { mutableStateOf("") }
    var showAdminPassword by remember { mutableStateOf(false) }

    val accent = if (isDevicePaired) GlowingGreenSuccess else MaterialTheme.colorScheme.secondary
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline
    )

    LumilacCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        borderColor = if (isDevicePaired) GlowingGreenSuccess.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsIconTile(
                    icon = if (isDevicePaired) Icons.Default.CheckCircle else Icons.Default.Key,
                    tint = accent
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isDevicePaired) "Kiosk Device Paired ($deviceCode)" else "Kiosk Device API Key Pairing",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isDevicePaired) {
                            "Branch: $pairedBranchName • Offline Queue: $pendingSyncCount"
                        } else {
                            if (lang == AppLanguage.ARABIC) {
                                "أدخل بيانات المدير لمرة واحدة لتوليد مفتاح الجهاز وحفظه تلقائياً"
                            } else {
                                "Verify once with an Admin account to auto-generate and pair this tablet's device key"
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (isDevicePaired) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onSyncNow,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("device_sync_now_btn")
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sync Now", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onUnpair,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("device_unpair_btn")
                    ) {
                        Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unpair", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                OutlinedTextField(
                    value = deviceCodeInput,
                    onValueChange = { deviceCodeInput = it },
                    singleLine = true,
                    label = { Text(if (lang == AppLanguage.ARABIC) "رمز الجهاز" else "Device Code (e.g. KIOSK-ENTRANCE-01)") },
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("device_code_pairing_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = deviceNameInput,
                        onValueChange = { deviceNameInput = it },
                        singleLine = true,
                        label = { Text(if (lang == AppLanguage.ARABIC) "اسم الجهاز" else "Device Name") },
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.7f)
                            .testTag("device_name_pairing_input")
                    )
                    OutlinedTextField(
                        value = branchIdInput,
                        onValueChange = { branchIdInput = it.filter { ch -> ch.isDigit() } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text(if (lang == AppLanguage.ARABIC) "الفرع" else "Branch") },
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(0.8f)
                            .testTag("device_branch_id_input")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = adminIdentifierInput,
                    onValueChange = { adminIdentifierInput = it },
                    singleLine = true,
                    label = {
                        Text(if (lang == AppLanguage.ARABIC) "اسم مستخدم / هاتف / بريد المدير" else "Admin Username / Phone / Email")
                    },
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_pair_identifier_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = adminPasswordInput,
                    onValueChange = { adminPasswordInput = it },
                    singleLine = true,
                    label = { Text(if (lang == AppLanguage.ARABIC) "كلمة مرور المدير" else "Admin Password") },
                    visualTransformation = if (showAdminPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showAdminPassword = !showAdminPassword }) {
                            Icon(
                                imageVector = if (showAdminPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showAdminPassword) "Hide password" else "Show password",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_pair_password_input")
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (lang == AppLanguage.ARABIC) {
                        "يتم التحقق لمرة واحدة فقط لإنشاء مفتاح الجهاز وحفظه في السيرفر والجهاز. لا يتم حفظ كلمة مرور المدير."
                    } else {
                        "Verified once to let the server generate & save a unique device key. Your admin password is never saved on this tablet."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        val branch = branchIdInput.toLongOrNull()?.coerceAtLeast(1L) ?: 1L
                        onGenerateAndPairWithAdmin(
                            adminIdentifierInput,
                            adminPasswordInput,
                            deviceCodeInput,
                            deviceNameInput,
                            branch
                        ) {
                            adminIdentifierInput = ""
                            adminPasswordInput = ""
                        }
                    },
                    enabled = !isPairingDevice,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("generate_and_pair_admin_btn")
                ) {
                    if (isPairingDevice) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = if (isPairingDevice) {
                            if (lang == AppLanguage.ARABIC) "جاري التوليد والربط..." else "Generating & Pairing..."
                        } else {
                            if (lang == AppLanguage.ARABIC) "توليد المفتاح وربط الجهاز" else "Generate & Pair Key"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsServerUrlCard(
    lang: AppLanguage,
    urlInput: String,
    deviceIdInput: String,
    onUrlChange: (String) -> Unit,
    onDeviceIdChange: (String) -> Unit,
    onSaveServerConfig: () -> Unit,
    onFetchRemoteConfig: () -> Unit
) {
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline
    )

    LumilacCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsIconTile(icon = Icons.Default.Dns)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = LocalizedStrings.get("backend_url_setting_title", lang),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = LocalizedStrings.get("backend_url_setting_desc", lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = urlInput,
                onValueChange = onUrlChange,
                singleLine = true,
                label = { Text("API URL") },
                textStyle = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("backend_url_input"),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = deviceIdInput,
                onValueChange = onDeviceIdChange,
                singleLine = true,
                label = { Text("Kiosk Device ID") },
                textStyle = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onSaveServerConfig,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("save_backend_url_btn")
                ) {
                    Text(
                        text = LocalizedStrings.get("save_backend_url", lang),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onFetchRemoteConfig,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("fetch_remote_config_btn")
                ) {
                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = LocalizedStrings.get("fetch_remote_config", lang),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
