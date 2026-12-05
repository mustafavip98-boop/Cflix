package com.ciflix.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.AccountCircle
import com.ciflix.app.ui.account.AccountAccessSheet
import com.ciflix.app.ui.account.AccountAccessViewModel
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ciflix.app.domain.model.BandwidthMode
import com.ciflix.app.ui.components.CifliXBrandLogo
import com.ciflix.app.ui.theme.CifliXAmber
import com.ciflix.app.ui.theme.CifliXAmberSoft
import com.ciflix.app.ui.theme.CifliXBlack
import com.ciflix.app.ui.theme.CifliXCardBorder
import com.ciflix.app.ui.theme.CifliXSurfaceElevated
import com.ciflix.app.ui.theme.CifliXTextPrimary
import com.ciflix.app.ui.theme.CifliXTextSecondary
import com.ciflix.app.update.UpdateUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    bottomPadding: Dp = 0.dp,
    installedVersionName: String = "1.0.0",
    installedVersionCode: Int = 1,
    updateState: UpdateUiState = UpdateUiState.Idle,
    onCheckForUpdates: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val accountViewModel: AccountAccessViewModel = hiltViewModel()
    val accountState by accountViewModel.uiState.collectAsStateWithLifecycle()
    var showAccountSheet by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CifliXBlack),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 14.dp,
            bottom = 24.dp + bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "settings_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "الإعدادات",
                        style = MaterialTheme.typography.headlineMedium,
                        color = CifliXTextPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "تفضيلات الجودة والترجمة والتشغيل التلقائي",
                        style = MaterialTheme.typography.labelSmall,
                        color = CifliXTextSecondary
                    )
                }
                CifliXBrandLogo(textSize = 20.sp, xHeight = 24.dp)
            }
        }

        item(key = "settings_account") {
            Surface(
                color = CifliXSurfaceElevated,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.42f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(color = CifliXAmber.copy(alpha = 0.14f), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = CifliXAmber, modifier = Modifier.padding(12.dp).size(28.dp))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(if (accountState.email.isNullOrBlank()) "حساب CifliX" else "حسابي", color = CifliXTextPrimary, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                        Text(accountState.email ?: "سجّل الدخول لمزامنة حسابك وبياناتك", color = CifliXTextSecondary, style = MaterialTheme.typography.labelSmall)
                    }
                    Button(onClick = { showAccountSheet = true }, colors = ButtonDefaults.buttonColors(containerColor = CifliXAmber, contentColor = Color.Black), shape = RoundedCornerShape(12.dp)) {
                        Text(if (accountState.email.isNullOrBlank()) "دخول" else "إدارة", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item(key = "settings_bandwidth") {
            Surface(
                color = CifliXSurfaceElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CifliXCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "جودة التشغيل الافتراضية",
                        color = CifliXTextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BandwidthMode.entries.forEach { mode ->
                            val label = when (mode) {
                                BandwidthMode.AUTO -> "تلقائي"
                                BandwidthMode.LOW_360P -> "360p"
                                BandwidthMode.MEDIUM_480P -> "480p"
                                BandwidthMode.HIGH_720P -> "720p"
                            }
                            val selected = prefs.bandwidthMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.setBandwidthMode(mode) },
                                label = {
                                    Text(
                                        text = label,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CifliXAmber,
                                    selectedLabelColor = Color.Black,
                                    containerColor = CifliXBlack,
                                    labelColor = CifliXTextPrimary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = CifliXCardBorder,
                                    selectedBorderColor = CifliXAmber
                                )
                            )
                        }
                    }
                }
            }
        }

        item(key = "settings_subtitles") {
            Surface(
                color = CifliXSurfaceElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CifliXCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "لغة الترجمة المفضلة",
                        color = CifliXTextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("ar" to "العربية", "en" to "English").forEach { (code, name) ->
                            val selected = prefs.preferredSubtitleLang == code
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.setSubtitleLang(code) },
                                label = {
                                    Text(
                                        text = name,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CifliXAmber,
                                    selectedLabelColor = Color.Black,
                                    containerColor = CifliXBlack,
                                    labelColor = CifliXTextPrimary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = CifliXCardBorder,
                                    selectedBorderColor = CifliXAmber
                                )
                            )
                        }
                    }
                }
            }
        }

        item(key = "settings_autoplay") {
            Surface(
                color = CifliXSurfaceElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CifliXCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تشغيل الحلقة التالية تلقائياً",
                            color = CifliXTextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "الانتقال التلقائي عند انتهاء الحلقة",
                            color = CifliXTextSecondary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Switch(
                        checked = prefs.autoPlayNextEpisode,
                        onCheckedChange = viewModel::setAutoPlayNext,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = CifliXAmber
                        )
                    )
                }
            }
        }

        item(key = "settings_advanced_playback") {
            SettingsPreferenceCard("تجربة المشاهدة", "تجاوز المقدمة والملخص") {
                SettingsToggleRow("تخطي المقدمة تلقائياً", prefs.skipIntroAutomatically, viewModel::setSkipIntro)
                SettingsToggleRow("تخطي الملخص تلقائياً", prefs.skipRecapAutomatically, viewModel::setSkipRecap)
            }
        }
        item(key = "settings_subtitle_appearance") {
            SettingsPreferenceCard("تخصيص الترجمة", "تحكم بحجم الخط واللون والخلفية والموضع") {
                Text("حجم الخط: " + prefs.subtitleFontSizeSp + "sp", color = CifliXTextPrimary)
                Slider(value = prefs.subtitleFontSizeSp.toFloat(), onValueChange = { viewModel.setSubtitleFontSize(it.toInt()) }, valueRange = 14f..34f)
                SettingsChoiceRow(listOf("white" to "أبيض", "yellow" to "أصفر", "cyan" to "سماوي"), prefs.subtitleTextColor, viewModel::setSubtitleTextColor)
                Text("شفافية الخلفية", color = CifliXTextSecondary)
                Slider(value = prefs.subtitleBackgroundAlpha, onValueChange = viewModel::setSubtitleBackgroundAlpha, valueRange = 0f..0.85f)
                Text("مكان الترجمة", color = CifliXTextSecondary)
                Slider(value = prefs.subtitleBottomPadding, onValueChange = viewModel::setSubtitleBottomPadding, valueRange = 0.02f..0.42f)
                SettingsChoiceRow(listOf("default" to "افتراضي", "serif" to "كلاسيكي", "sans" to "حديث"), prefs.subtitleFontFamily, viewModel::setSubtitleFontFamily)
            }
        }
        item(key = "settings_look") {
            SettingsPreferenceCard("المظهر والتخصيص", "لون الهوية وحجم البوسترات") {
                SettingsChoiceRow(listOf("gold" to "ذهبي", "blue" to "أزرق", "purple" to "بنفسجي"), prefs.themeAccent, viewModel::setThemeAccent)
                SettingsChoiceRow(listOf("small" to "صغير", "medium" to "متوسط", "large" to "كبير"), prefs.posterSize, viewModel::setPosterSize)
            }
        }
        item(key = "settings_download_storage") {
            SettingsPreferenceCard("التحميل والتخزين", "الجودة الافتراضية وتنظيف الملفات المؤقتة") {
                SettingsChoiceRow(listOf("360p" to "360p", "480p" to "480p", "720p" to "720p", "1080p" to "1080p"), prefs.downloadQuality, viewModel::setDownloadQuality)
                Button(onClick = {
                    val bytes = runCatching {
                        val size = context.cacheDir.listFiles()?.sumOf { it.length() } ?: 0L
                        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                        context.externalCacheDir?.listFiles()?.forEach { it.deleteRecursively() }
                        size
                    }.getOrDefault(0L)
                    Toast.makeText(context, "تم تنظيف الملفات المؤقتة: " + bytes / (1024 * 1024) + " MB", Toast.LENGTH_LONG).show()
                }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = CifliXAmber, contentColor = Color.Black)) { Text("تنظيف الملفات المؤقتة") }
            }
        }
        item(key = "settings_notifications_sync") {
            SettingsPreferenceCard("الإشعارات والمزامنة", "إعدادات حسابك وأجهزتك") {
                SettingsToggleRow("إشعارات الحلقات الجديدة", prefs.episodeNotifications, viewModel::setEpisodeNotifications)
                SettingsToggleRow("مزامنة مكتبتي بين الأجهزة", prefs.librarySyncEnabled, viewModel::setLibrarySyncEnabled)
            }
        }

        item(key = "settings_updates") {
            val statusSubtitle = when (updateState) {
                UpdateUiState.Checking -> "جاري التحقق من وجود تحديثات..."
                is UpdateUiState.Available -> "يتوفر تحديث جديد v${updateState.manifest.versionName}"
                is UpdateUiState.Downloading -> "جاري تنزيل التحديث (${updateState.progressPercent}%)..."
                is UpdateUiState.Verifying -> "جاري التحقق الأمني من حزمة التحديث..."
                is UpdateUiState.ReadyToInstall -> "التحديث v${updateState.manifest.versionName} جاهز للتثبيت"
                is UpdateUiState.InstallerLaunched -> "تم فتح مثبت النظام للتحديث v${updateState.manifest.versionName}"
                is UpdateUiState.UpToDate -> "تطبيقك محدث على أحدث إصدار (v$installedVersionName)"
                UpdateUiState.NotConfigured -> "خادم التحديث غير مربوط بعد (رابط update.json فارغ)"
                UpdateUiState.Idle, is UpdateUiState.Error ->
                    "الإصدار المثبت حالياً: v$installedVersionName ($installedVersionCode)"
            }

            Surface(
                color = CifliXSurfaceElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.38f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تحديثات CifliX",
                                color = CifliXTextPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = statusSubtitle,
                                color = CifliXTextSecondary,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Surface(
                            color = CifliXAmberSoft,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.8.dp, CifliXAmber.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "v$installedVersionName",
                                color = CifliXAmber,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Button(
                        onClick = onCheckForUpdates,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CifliXAmber,
                            contentColor = Color.Black
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when (updateState) {
                                is UpdateUiState.ReadyToInstall -> "تثبيت التحديث"
                                is UpdateUiState.Downloading, is UpdateUiState.Verifying -> "عرض حالة التحديث"
                                else -> "التحقق من وجود تحديث"
                            },
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }

    if (showAccountSheet) {
        AccountAccessSheet(onDismiss = { showAccountSheet = false })
    }
}

@Composable
private fun SettingsPreferenceCard(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(color = CifliXSurfaceElevated, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, CifliXCardBorder), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = CifliXTextPrimary, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, color = CifliXTextSecondary, style = MaterialTheme.typography.labelSmall)
            content()
        }
    }
}
@Composable
private fun SettingsToggleRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = CifliXTextPrimary, modifier = Modifier.weight(1f).padding(end = 10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = CifliXAmber))
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsChoiceRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (value, label) ->
            val active = selected == value
            FilterChip(selected = active, onClick = { onSelect(value) }, label = { Text(label, maxLines = 1) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CifliXAmber, selectedLabelColor = Color.Black, containerColor = CifliXBlack, labelColor = CifliXTextPrimary),
                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = active, borderColor = CifliXCardBorder, selectedBorderColor = CifliXAmber))
        }
    }
}

