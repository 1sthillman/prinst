package com.mxw01.printpro.chatbot

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommandEditorDialog(
    command: ChatCommand,
    onSave: (ChatCommand) -> Unit,
    onDismiss: () -> Unit
) {
    var editedCommand by remember { mutableStateOf(command) }
    var showAdvanced by remember { mutableStateOf(false) }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Komut Düzenle") },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Temel ayarlar
                item {
                    Text("Temel Ayarlar", style = MaterialTheme.typography.titleMedium)
                }
                
                item {
                    OutlinedTextField(
                        value = editedCommand.trigger,
                        onValueChange = { editedCommand = editedCommand.copy(trigger = it) },
                        label = { Text("Tetikleyici") },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Örn: !merhaba veya merhaba,selam") }
                    )
                }
                
                item {
                    // Tetikleyici Tipi
                    var expanded by remember { mutableStateOf(false) }
                    
                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = !expanded }
                    ) {
                        OutlinedTextField(
                            value = editedCommand.triggerType.displayName(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Tetikleyici Tipi") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        
                        ExposedDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            TriggerType.values().forEach { type ->
                                DropdownMenuItem(
                                    text = { Text(type.displayName()) },
                                    onClick = {
                                        editedCommand = editedCommand.copy(triggerType = type)
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                
                item {
                    OutlinedTextField(
                        value = editedCommand.response,
                        onValueChange = { editedCommand = editedCommand.copy(response = it) },
                        label = { Text("Yanıt") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        placeholder = { Text("Merhaba {user}! Hoş geldin!") }
                    )
                }
                
                item {
                    Text(
                        "Değişkenler: {user}, {message}, {time}, {messageCount}, {random1-100}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                
                // Koşullar
                item {
                    Divider(modifier = Modifier.padding(vertical = 8.dp))
                    Text("Koşullar", style = MaterialTheme.typography.titleMedium)
                }
                
                item {
                    var expanded by remember { mutableStateOf(false) }
                    
                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = !expanded }
                    ) {
                        OutlinedTextField(
                            value = editedCommand.condition.displayName(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Koşul") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        
                        ExposedDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            CommandCondition.values().forEach { condition ->
                                DropdownMenuItem(
                                    text = { Text(condition.displayName()) },
                                    onClick = {
                                        editedCommand = editedCommand.copy(condition = condition)
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                
                if (editedCommand.condition == CommandCondition.CUSTOM) {
                    item {
                        OutlinedTextField(
                            value = editedCommand.customCondition,
                            onValueChange = { 
                                editedCommand = editedCommand.copy(customCondition = it) 
                            },
                            label = { Text("Özel Koşul") },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("messageCount > 5 && isMember") }
                        )
                    }
                }
                
                // Gelişmiş ayarlar
                item {
                    TextButton(onClick = { showAdvanced = !showAdvanced }) {
                        Text(if (showAdvanced) "▼ Gelişmiş Ayarlar" else "▶ Gelişmiş Ayarlar")
                    }
                }
                
                if (showAdvanced) {
                    item {
                        Text("Cooldown (ms)", style = MaterialTheme.typography.bodyMedium)
                        Slider(
                            value = editedCommand.cooldown.toFloat(),
                            onValueChange = { 
                                editedCommand = editedCommand.copy(cooldown = it.toLong()) 
                            },
                            valueRange = 0f..60000f,
                            steps = 59
                        )
                        Text("${editedCommand.cooldown}ms", 
                            style = MaterialTheme.typography.bodySmall)
                    }
                    
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Min Gecikme (ms)")
                                OutlinedTextField(
                                    value = editedCommand.minDelay.toString(),
                                    onValueChange = { 
                                        it.toLongOrNull()?.let { delay ->
                                            editedCommand = editedCommand.copy(minDelay = delay)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            
                            Spacer(modifier = Modifier.width(8.dp))
                            
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Max Gecikme (ms)")
                                OutlinedTextField(
                                    value = editedCommand.maxDelay.toString(),
                                    onValueChange = { 
                                        it.toLongOrNull()?.let { delay ->
                                            editedCommand = editedCommand.copy(maxDelay = delay)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Öncelik")
                            OutlinedTextField(
                                value = editedCommand.priority.toString(),
                                onValueChange = { 
                                    it.toIntOrNull()?.let { priority ->
                                        editedCommand = editedCommand.copy(priority = priority)
                                    }
                                },
                                modifier = Modifier.width(100.dp)
                            )
                        }
                    }
                    
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = editedCommand.singleTrigger,
                                onCheckedChange = { 
                                    editedCommand = editedCommand.copy(singleTrigger = it) 
                                }
                            )
                            Text("Tek Tetikleme (diğer komutları atla)")
                        }
                    }
                }
                
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        Switch(
                            checked = editedCommand.enabled,
                            onCheckedChange = { 
                                editedCommand = editedCommand.copy(enabled = it) 
                            }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Komut Aktif")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(editedCommand) }) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        }
    )
}

// Extension fonksiyonlar
fun TriggerType.displayName(): String = when (this) {
    TriggerType.EXACT_MATCH -> "Tam Eşleşme (!komut)"
    TriggerType.CONTAINS -> "İçerir (merhaba)"
    TriggerType.STARTS_WITH -> "İle Başlar (!)"
    TriggerType.REGEX -> "Regex Pattern"
    TriggerType.KEYWORD_LIST -> "Anahtar Kelime Listesi"
}

fun CommandCondition.displayName(): String = when (this) {
    CommandCondition.NONE -> "Koşul Yok"
    CommandCondition.MODERATOR_ONLY -> "Sadece Moderatörler"
    CommandCondition.MEMBER_ONLY -> "Sadece Üyeler"
    CommandCondition.VERIFIED_ONLY -> "Sadece Onaylı Hesaplar"
    CommandCondition.NEW_VIEWER -> "Yeni İzleyiciler"
    CommandCondition.REGULAR_VIEWER -> "Düzenli İzleyiciler"
    CommandCondition.FIRST_TIME_CHATTER -> "İlk Kez Yazanlar"
    CommandCondition.CUSTOM -> "Özel Koşul"
}

// Komut şablonları
@Composable
fun CommandTemplatesDialog(
    onSelectTemplate: (ChatCommand) -> Unit,
    onDismiss: () -> Unit
) {
    val templates = remember {
        listOf(
            ChatCommand(
                id = "",
                trigger = "!komutlar",
                response = "Kullanılabilir komutlar: !merhaba, !info, !discord, !social",
                triggerType = TriggerType.EXACT_MATCH,
                condition = CommandCondition.NONE,
                enabled = true
            ),
            ChatCommand(
                id = "",
                trigger = "!discord",
                response = "Discord sunucumuza katıl: discord.gg/example",
                triggerType = TriggerType.EXACT_MATCH,
                condition = CommandCondition.NONE,
                enabled = true,
                cooldown = 30000L
            ),
            ChatCommand(
                id = "",
                trigger = "teşekkür,sağol,thanks",
                response = "Rica ederim {user}! ❤️",
                triggerType = TriggerType.KEYWORD_LIST,
                condition = CommandCondition.NONE,
                enabled = true
            ),
            ChatCommand(
                id = "",
                trigger = "!hoşgeldin",
                response = "Hoş geldin {user}! İlk kez mi geldin? 👋",
                triggerType = TriggerType.EXACT_MATCH,
                condition = CommandCondition.FIRST_TIME_CHATTER,
                enabled = true
            ),
            ChatCommand(
                id = "",
                trigger = "!sadmod",
                response = "Bu komut sadece moderatörler içindir!",
                triggerType = TriggerType.EXACT_MATCH,
                condition = CommandCondition.MODERATOR_ONLY,
                enabled = true
            ),
            ChatCommand(
                id = "",
                trigger = "spam",
                response = "{user}, lütfen spam yapmayın!",
                triggerType = TriggerType.CONTAINS,
                condition = CommandCondition.NONE,
                enabled = true,
                minDelay = 0L,
                maxDelay = 500L
            )
        )
    }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Komut Şablonları") },
        text = {
            LazyColumn {
                items(templates) { template ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        onClick = { onSelectTemplate(template) }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(template.trigger, style = MaterialTheme.typography.titleSmall)
                            Text(template.response, style = MaterialTheme.typography.bodySmall)
                            Text(
                                template.condition.displayName(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Kapat")
            }
        }
    )
}

// Ayarlar ekranı
@Composable
fun SettingsScreen(
    settings: BotSettings,
    onSettingsChanged: (BotSettings) -> Unit
) {
    var editedSettings by remember { mutableStateOf(settings) }
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Bot Ayarları", style = MaterialTheme.typography.titleLarge)
        
        Card {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Global Cooldown (ms)")
                Slider(
                    value = editedSettings.globalCooldown.toFloat(),
                    onValueChange = { 
                        editedSettings = editedSettings.copy(globalCooldown = it.toLong())
                        onSettingsChanged(editedSettings)
                    },
                    valueRange = 0f..10000f
                )
                Text("${editedSettings.globalCooldown}ms")
            }
        }
        
        Card {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Kullanıcı Başına Cooldown (ms)")
                Slider(
                    value = editedSettings.perUserCooldown.toFloat(),
                    onValueChange = { 
                        editedSettings = editedSettings.copy(perUserCooldown = it.toLong())
                        onSettingsChanged(editedSettings)
                    },
                    valueRange = 0f..60000f
                )
                Text("${editedSettings.perUserCooldown}ms")
            }
        }
        
        Card {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Dakikada Max Mesaj")
                Slider(
                    value = editedSettings.maxMessagesPerMinute.toFloat(),
                    onValueChange = { 
                        editedSettings = editedSettings.copy(
                            maxMessagesPerMinute = it.toInt()
                        )
                        onSettingsChanged(editedSettings)
                    },
                    valueRange = 1f..100f
                )
                Text("${editedSettings.maxMessagesPerMinute} mesaj/dakika")
            }
        }
        
        SwitchSetting(
            title = "Spam Koruması",
            checked = editedSettings.enableSpamProtection,
            onCheckedChange = {
                editedSettings = editedSettings.copy(enableSpamProtection = it)
                onSettingsChanged(editedSettings)
            }
        )
        
        SwitchSetting(
            title = "Moderatör Bypass",
            description = "Moderatörler cooldown'dan muaf olur",
            checked = editedSettings.enableModeratorBypass,
            onCheckedChange = {
                editedSettings = editedSettings.copy(enableModeratorBypass = it)
                onSettingsChanged(editedSettings)
            }
        )
        
        SwitchSetting(
            title = "Üye Önceliği",
            description = "Üyeler daha hızlı yanıt alır",
            checked = editedSettings.enableMemberPriority,
            onCheckedChange = {
                editedSettings = editedSettings.copy(enableMemberPriority = it)
                onSettingsChanged(editedSettings)
            }
        )
    }
}

@Composable
fun SwitchSetting(
    title: String,
    description: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                description?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
