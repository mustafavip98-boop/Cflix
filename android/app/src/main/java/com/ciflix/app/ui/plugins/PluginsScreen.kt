package com.ciflix.app.ui.plugins

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.ciflix.app.cloudstream.CsCompatibilityStatus
import com.ciflix.app.cloudstream.CsInstallState
import com.ciflix.app.cloudstream.CsPluginRecord
import com.ciflix.app.domain.model.PluginConnectionStatus
import com.ciflix.app.ui.theme.CifliXAmber
import com.ciflix.app.ui.theme.CifliXAmberSoft
import com.ciflix.app.ui.theme.CifliXBlack
import com.ciflix.app.ui.theme.CifliXError
import com.ciflix.app.ui.theme.CifliXOrange
import com.ciflix.app.ui.theme.CifliXSuccess
import com.ciflix.app.ui.theme.CifliXSurface
import com.ciflix.app.ui.theme.CifliXSurfaceVariant
import com.ciflix.app.ui.theme.CifliXTextPrimary
import com.ciflix.app.ui.theme.CifliXTextSecondary

@Composable
fun PluginsScreen(
    bottomPadding: Dp = 0.dp,
    viewModel: PluginsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("CloudStream (CS3)", "Nuvio وJSON")
    val enabledCount = state.csPlugins.count {
        it.installState == CsInstallState.INSTALLED && it.enabled
    } + state.nuvioJsonPlugins.count { it.enabled }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CifliXBlack)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = CifliXAmberSoft,
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.42f)),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Extension, contentDescription = null, tint = CifliXAmber, modifier = Modifier.size(22.dp))
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = "الإضافات والمصادر",
                    style = MaterialTheme.typography.headlineMedium,
                    color = CifliXTextPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (enabledCount > 0) {
                        "$enabledCount مصادر نشطة • CloudStream و Nuvio"
                    } else {
                        "إدارة مستودعات CloudStream ومصادر Nuvio و JSON"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = CifliXTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                }
            }

            Spacer(Modifier.width(10.dp))

            Surface(
                onClick = viewModel::refreshAllSources,
                enabled = !state.isBusy,
                color = CifliXAmberSoft,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "تحديث المصادر",
                        tint = CifliXAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "تحديث المصادر",
                        color = CifliXAmber,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = CifliXSurface,
            contentColor = CifliXAmber,
            indicator = { tabPositions ->
                SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    height = 2.5.dp,
                    color = CifliXAmber
                )
            }
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    selectedContentColor = CifliXAmber,
                    unselectedContentColor = CifliXTextSecondary,
                    text = {
                        Text(
                            text = title,
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                )
            }
        }

        if (state.isBusy) {
            LinearProgressIndicator(
                color = CifliXAmber,
                modifier = Modifier.fillMaxWidth()
            )
        }

        state.errorMessage?.let { err ->
            Surface(
                color = CifliXError.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = err,
                    color = CifliXError,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        state.statusMessage?.let { msg ->
            Surface(
                color = CifliXSuccess.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = msg,
                    color = CifliXSuccess,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (selectedTab == 0) {
            CloudStreamSection(state = state, bottomPadding = bottomPadding, viewModel = viewModel)
        } else {
            NuvioJsonSection(state = state, bottomPadding = bottomPadding, viewModel = viewModel)
        }
    }

    state.pendingConsentPlugin?.let { plugin ->
        AlertDialog(
            onDismissRequest = viewModel::dismissConsentDialog,
            containerColor = CifliXSurface,
            title = {
                Text("تنبيه أمان — تثبيت إضافة خارجية", color = CifliXOrange, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "تحتوي حزمة ${plugin.name} (CS3) على كود تنفيذي من طرف ثالث سيتم فحص بنيته وتوقيعه والتحقق من أن ملف DEX للقراءة فقط، لكنه يعمل ضمن صلاحيات التطبيق نفسها. ثبّت الإضافات من مستودعات تثق بها فقط.",
                    color = CifliXTextPrimary
                )
            },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmThirdPartyConsentAndInstall,
                    colors = ButtonDefaults.buttonColors(containerColor = CifliXAmber)
                ) {
                    Text("أوافق وأُكمل التثبيت", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissConsentDialog) {
                    Text("إلغاء", color = CifliXTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun CloudStreamSection(
    state: PluginsUiState,
    bottomPadding: Dp,
    viewModel: PluginsViewModel
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp + bottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                color = CifliXSurfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("إضافة مستودع CloudStream", color = CifliXAmber, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = state.csRepoUrlInput,
                        onValueChange = viewModel::onCsRepoUrlChange,
                        placeholder = { Text("https://.../repo.json") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { viewModel.addCsRepository() },
                        enabled = !state.isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = CifliXAmber),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("قراءة المستودع وجلب الإضافات", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (state.csRepositories.isNotEmpty()) {
            item {
                Text("المستودعات المضافة", color = CifliXTextPrimary, style = MaterialTheme.typography.titleMedium)
            }
            items(state.csRepositories, key = { it.id }) { repo ->
                Surface(
                    color = CifliXSurface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(repo.name, color = CifliXTextPrimary, fontWeight = FontWeight.Bold)
                            if (repo.description.isNotBlank()) {
                                Text(repo.description, color = CifliXTextSecondary, style = MaterialTheme.typography.labelMedium, maxLines = 2)
                            }
                        }
                        Row {
                            TextButton(onClick = { viewModel.addCsRepository(repo.repoUrl) }) {
                                Text("تحديث", color = CifliXAmber)
                            }
                            TextButton(onClick = { viewModel.deleteCsRepository(repo.id) }) {
                                Text("حذف", color = CifliXError)
                            }
                        }
                    }
                }
            }
        }

        if (state.csPlugins.isNotEmpty()) {
            item {
                Text(
                    "إضافات CloudStream (${state.csPlugins.size})",
                    color = CifliXTextPrimary,
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(state.csPlugins, key = { it.pluginKey }) { plugin ->
                CsPluginCard(
                    plugin = plugin,
                    busy = state.isBusy,
                    onInstallOrUpdate = { viewModel.requestInstallOrUpdateCsPlugin(plugin) },
                    onToggleEnabled = { viewModel.toggleCsPluginEnabled(plugin.pluginKey, it) },
                    onDelete = { viewModel.deleteCsPlugin(plugin.pluginKey) }
                )
            }
        }
    }
}

@Composable
private fun CsPluginCard(
    plugin: CsPluginRecord,
    busy: Boolean,
    onInstallOrUpdate: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = CifliXSurfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = plugin.iconUrl,
                    contentDescription = plugin.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CifliXSurface)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(plugin.name, color = CifliXTextPrimary, fontWeight = FontWeight.Bold)
                    Text(
                        text = "v${plugin.version} • ${plugin.language.uppercase()} • ${plugin.tvTypes.joinToString("، ")}",
                        color = CifliXTextSecondary,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (plugin.installState == CsInstallState.INSTALLED) {
                    Switch(
                        checked = plugin.enabled,
                        onCheckedChange = onToggleEnabled,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = CifliXAmber)
                    )
                }
            }

            if (plugin.description.isNotBlank()) {
                Text(plugin.description, color = CifliXTextSecondary, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
            }

            val (statusLabel, statusColor) = when (plugin.installState) {
                CsInstallState.INSTALLED -> if (plugin.enabled) {
                    "تم تحميل الإضافة • تم تفعيل الإضافة" to CifliXSuccess
                } else {
                    "تم تحميل الإضافة (معطّلة)" to CifliXAmber
                }
                CsInstallState.DOWNLOADING -> "جاري تنزيل CS3 والتحقق..." to CifliXAmber
                CsInstallState.VERIFYING -> "جاري فحص Manifest وDEX..." to CifliXAmber
                CsInstallState.INCOMPATIBLE -> "فشل التوافق: إصدار API غير مدعوم (apiVersion=${plugin.apiVersion})" to CifliXError
                CsInstallState.FAILED -> "فشل التشغيل" to CifliXError
                CsInstallState.NOT_INSTALLED -> when (plugin.compatibilityStatus) {
                    CsCompatibilityStatus.COMPATIBLE -> "تم اكتشاف الإضافة • تم التحقق من التوافق (جاهزة للتثبيت)" to CifliXAmber
                    else -> "تم اكتشاف الإضافة • غير متوافقة" to CifliXError
                }
            }
            Text(statusLabel, color = statusColor, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)

            plugin.pluginClassName?.let { cls ->
                Text(
                    text = "الصنف: $cls • API v${plugin.apiVersion}",
                    color = CifliXTextSecondary,
                    style = MaterialTheme.typography.labelMedium
                )
            }

            plugin.archiveSha256?.let { sha ->
                Text(
                    text = "SHA-256: ${sha.take(16)}...",
                    color = CifliXTextSecondary,
                    style = MaterialTheme.typography.labelMedium
                )
            }

            if (plugin.flaggedApis.isNotEmpty()) {
                Text(
                    text = "تنبيه فحص DEX: ${plugin.flaggedApis.joinToString("، ")}",
                    color = CifliXOrange,
                    style = MaterialTheme.typography.labelMedium
                )
            }

            plugin.lastError?.let { err ->
                Text(
                    text = "سبب الفشل: $err",
                    color = CifliXError,
                    style = MaterialTheme.typography.labelMedium
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    plugin.installState != CsInstallState.INSTALLED -> {
                        Button(
                            onClick = onInstallOrUpdate,
                            enabled = !busy && plugin.compatibilityStatus != CsCompatibilityStatus.INCOMPATIBLE_API_VERSION,
                            colors = ButtonDefaults.buttonColors(containerColor = CifliXAmber)
                        ) {
                            Text("تثبيت", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                    plugin.hasUpdate -> {
                        Button(
                            onClick = onInstallOrUpdate,
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = CifliXOrange)
                        ) {
                            Text("تحديث إلى v${plugin.version}", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (plugin.installState == CsInstallState.INSTALLED || plugin.installState == CsInstallState.FAILED) {
                    OutlinedButton(onClick = onDelete) {
                        Text("حذف", color = CifliXError)
                    }
                }
            }
        }
    }
}

@Composable
private fun NuvioJsonSection(
    state: PluginsUiState,
    bottomPadding: Dp,
    viewModel: PluginsViewModel
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp + bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = CifliXSurfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("إضافة Nuvio Manifest أو JSON Source", color = CifliXAmber, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = state.nuvioUrlInput,
                        onValueChange = viewModel::onNuvioUrlChange,
                        placeholder = { Text("https://.../manifest.json") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = viewModel::addNuvioOrJsonSource,
                        enabled = !state.isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = CifliXAmber),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("إضافة مصدر", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        items(state.nuvioJsonPlugins, key = { it.id }) { src ->
            Surface(
                color = CifliXSurfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(src.name, color = CifliXTextPrimary, fontWeight = FontWeight.Bold)
                        val statusText = when (src.connectionStatus) {
                            PluginConnectionStatus.CONNECTED -> "متصل • بث وكتالوج"
                            PluginConnectionStatus.METADATA_ONLY -> "بيانات وصفية فقط (لا يعرض روابط تشغيل)"
                            PluginConnectionStatus.PARTIAL -> "اتصال جزئي"
                            PluginConnectionStatus.REPO_INDEX -> "فهرس إضافات"
                            PluginConnectionStatus.ERROR -> "خطأ في المصدر"
                        }
                        Text("${src.protocol.name} • $statusText", color = CifliXTextSecondary, style = MaterialTheme.typography.labelMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(
                            checked = src.enabled,
                            onCheckedChange = { viewModel.toggleNuvioPlugin(src.id, it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = CifliXAmber)
                        )
                        TextButton(onClick = { viewModel.deleteNuvioPlugin(src.id) }) {
                            Text("حذف", color = CifliXError)
                        }
                    }
                }
            }
        }
    }
}
