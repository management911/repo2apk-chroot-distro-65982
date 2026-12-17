package com.repo2apk.port.chrootdistro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class Distro(
    val id: String,
    val name: String,
    val arch: String,
    val sizeMb: Int,
    val installed: Boolean = false,
    val isCustom: Boolean = false
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                ChrootDistroApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChrootDistroApp() {
    val distros = remember {
        mutableStateListOf(
            Distro("ubuntu", "Ubuntu 24.04", "arm64", 420, installed = true),
            Distro("debian", "Debian Bookworm", "arm64", 310, installed = true),
            Distro("arch", "Arch Linux", "arm64", 540, installed = false),
            Distro("kali", "Kali Linux", "arm64", 680, installed = false),
            Distro("alpine", "Alpine Linux", "arm64 / armv7", 45, installed = false),
            Distro("fedora", "Fedora 40", "arm64", 490, installed = false),
            Distro("void", "Void Linux", "arm64", 180, installed = false)
        )
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var filterMode by remember { mutableStateOf("All") }
    var fixSuid by remember { mutableStateOf(true) }
    var androidBind by remember { mutableStateOf(false) }
    var ramBind by remember { mutableStateOf(true) }
    var showAddDialog by remember { mutableStateOf(false) }
    val logs = remember {
        mutableStateListOf(
            "[chroot-distro v2.1.0] Root & BusyBox NDK v1.36.1 detected.",
            "[info] Base path: /data/local/chroot-distro/"
        )
    }

    fun appendLog(msg: String) {
        logs.add(0, msg)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("chroot-distro", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Add Custom Distro")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.List, contentDescription = null) },
                    label = { Text("Distros") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("Config") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Terminal, contentDescription = null) },
                    label = { Text("Console") }
                )
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (selectedTab) {
                0 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("All", "Installed", "Available").forEach { mode ->
                            FilterChip(
                                selected = filterMode == mode,
                                onClick = { filterMode = mode },
                                label = { Text(mode) }
                            )
                        }
                    }
                    val filtered = distros.filter {
                        when (filterMode) {
                            "Installed" -> it.installed
                            "Available" -> !it.installed
                            else -> true
                        }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { distro ->
                            DistroCard(
                                distro = distro,
                                onInstallToggle = {
                                    val idx = distros.indexOfFirst { it.id == distro.id }
                                    if (idx >= 0) {
                                        val next = !distro.installed
                                        distros[idx] = distro.copy(installed = next)
                                        appendLog(if (next) "$ chroot-distro install ${distro.id} -> Done" else "$ chroot-distro remove ${distro.id} -> Removed")
                                    }
                                },
                                onLogin = {
                                    appendLog("$ chroot-distro login ${distro.id} -> Mounted /dev /sys /proc")
                                    selectedTab = 2
                                },
                                onBackup = {
                                    appendLog("$ chroot-distro backup ${distro.id} -> Saved to .backup/${distro.id}.tar.gz")
                                }
                            )
                        }
                    }
                }
                1 -> {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Environment Configuration", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        ConfigSwitchRow("fix_suid (Enable sudo in /data)", fixSuid) {
                            fixSuid = it
                            appendLog("$ chroot-distro fix-suid ${if (it) "enable" else "disable"}")
                        }
                        ConfigSwitchRow("android_bind (Mount Android root dirs)", androidBind) {
                            androidBind = it
                            appendLog("$ chroot-distro android-bind ${if (it) "enable" else "disable"}")
                        }
                        ConfigSwitchRow("ram_bind (RAM disk performance)", ramBind) {
                            ramBind = it
                            appendLog("$ chroot-distro ram-bind ${if (it) "enable" else "disable"}")
                        }
                        HorizontalDivider()
                        Text("System Paths", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("/data/local/chroot-distro/.rootfs\n/data/local/chroot-distro/.backup\n/data/local/chroot-distro/.config", fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                2 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().background(Color(0xFF0E1116)).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(logs) { line ->
                            Text(line, color = Color(0xFF7EE787), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var customName by remember { mutableStateOf("") }
        var customUrl by remember { mutableStateOf("https://example.com/rootfs.tar.xz") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Custom Distribution") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = customName, onValueChange = { customName = it }, label = { Text("Distro ID (lowercase)") }, singleLine = true)
                    OutlinedTextField(value = customUrl, onValueChange = { customUrl = it }, label = { Text("Rootfs URL") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val id = customName.trim().lowercase()
                    if (id.isNotEmpty()) {
                        distros.add(Distro(id, id.replaceFirstChar { it.uppercase() }, "arm64", 250, installed = false, isCustom = true))
                        appendLog("$ chroot-distro add $id && download $id $customUrl")
                        showAddDialog = false
                    }
                }) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun DistroCard(distro: Distro, onInstallToggle: () -> Unit, onLogin: () -> Unit, onBackup: () -> Unit) {
    Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(distro.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${distro.id} • ${distro.arch} • ~${distro.sizeMb} MB", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AssistChip(onClick = {}, label = { Text(if (distro.installed) "Installed" else "Available") })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (distro.installed) {
                    Button(onClick = onLogin) { Text("Login") }
                    OutlinedButton(onClick = onBackup) { Text("Backup") }
                    TextButton(onClick = onInstallToggle) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                } else {
                    Button(onClick = onInstallToggle) { Text("Install") }
                }
            }
        }
    }
}

@Composable
fun ConfigSwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}