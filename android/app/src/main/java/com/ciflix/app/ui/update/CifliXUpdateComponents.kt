package com.ciflix.app.ui.update

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ciflix.app.ui.theme.CifliXAmber
import com.ciflix.app.ui.theme.CifliXAmberSoft
import com.ciflix.app.ui.theme.CifliXBlack
import com.ciflix.app.ui.theme.CifliXCardBorder
import com.ciflix.app.ui.theme.CifliXError
import com.ciflix.app.ui.theme.CifliXOrange
import com.ciflix.app.ui.theme.CifliXSuccess
import com.ciflix.app.ui.theme.CifliXSurface
import com.ciflix.app.ui.theme.CifliXSurfaceElevated
import com.ciflix.app.ui.theme.CifliXSurfaceVariant
import com.ciflix.app.ui.theme.CifliXTextPrimary
import com.ciflix.app.ui.theme.CifliXTextSecondary
import com.ciflix.app.update.UpdateLogic
import com.ciflix.app.update.UpdateUiState

@Composable
fun CifliXUpdateEmblem(
    icon: ImageVector = Icons.Rounded.SystemUpdate,
    accentColor: Color = CifliXAmber,
    animatedPulse: Boolean = false,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "updateEmblemPulse")
    val pulseScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = if (animatedPulse) 1.07f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val animatedTint by animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(durationMillis = 250),
        label = "emblemTint"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .graphicsLayer {
                    scaleX = pulseScale
                    scaleY = pulseScale
                }
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            animatedTint.copy(alpha = 0.24f),
                            CifliXSurfaceElevated,
                            CifliXBlack
                        )
                    )
                )
                .border(
                    width = 1.6.dp,
                    brush = Brush.linearGradient(
                        listOf(animatedTint, CifliXOrange.copy(alpha = 0.6f), animatedTint)
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "تحديث CifliX",
                tint = animatedTint,
                modifier = Modifier.size(32.dp)
            )
        }

        Surface(
            color = CifliXAmberSoft,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(0.8.dp, CifliXAmber.copy(alpha = 0.45f))
        ) {
            Text(
                text = "CifliX Update",
                color = CifliXAmber,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
fun HomeUpdateBanner(
    state: UpdateUiState,
    dismissedVersionCode: Int?,
    onUpdateNowClick: () -> Unit,
    onDismissClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val bannerManifest = when (state) {
        is UpdateUiState.Available -> state.manifest
        is UpdateUiState.Downloading -> state.manifest
        is UpdateUiState.Verifying -> state.manifest
        is UpdateUiState.ReadyToInstall -> state.manifest
        else -> null
    } ?: return

    if (!bannerManifest.mandatory && dismissedVersionCode == bannerManifest.versionCode) {
        return
    }

    Surface(
        color = CifliXSurfaceElevated,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            1.2.dp,
            Brush.horizontalGradient(
                listOf(
                    CifliXAmber.copy(alpha = 0.72f),
                    CifliXOrange.copy(alpha = 0.45f),
                    CifliXCardBorder
                )
            )
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            CifliXAmberSoft.copy(alpha = 0.35f),
                            CifliXSurfaceElevated
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(CifliXAmberSoft)
                        .border(1.dp, CifliXAmber.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = CifliXAmber,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "يتوفر تحديث جديد • v${bannerManifest.versionName}",
                            color = CifliXTextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            color = if (bannerManifest.mandatory) CifliXOrange.copy(alpha = 0.2f) else CifliXAmberSoft,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(
                                0.8.dp,
                                if (bannerManifest.mandatory) CifliXOrange else CifliXAmber.copy(alpha = 0.5f)
                            )
                        ) {
                            Text(
                                text = if (bannerManifest.mandatory) "إلزامي" else "جديد",
                                color = if (bannerManifest.mandatory) CifliXOrange else CifliXAmber,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (bannerManifest.releaseNotes.isNotBlank()) {
                        Text(
                            text = bannerManifest.releaseNotes,
                            color = CifliXTextSecondary,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (state is UpdateUiState.Downloading) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { (state.progressPercent / 100f).coerceIn(0f, 1f) },
                        color = CifliXAmber,
                        trackColor = CifliXSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                    )
                    Text(
                        text = "جاري التنزيل: ${state.progressPercent}%",
                        color = CifliXAmber,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onUpdateNowClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CifliXAmber,
                        contentColor = Color.Black
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = when (state) {
                            is UpdateUiState.ReadyToInstall -> Icons.Rounded.InstallMobile
                            else -> Icons.Rounded.Download
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when (state) {
                            is UpdateUiState.ReadyToInstall -> "تثبيت التحديث"
                            is UpdateUiState.Verifying -> "جاري التحقق..."
                            is UpdateUiState.Downloading -> "عرض التقدم"
                            else -> "تحديث الآن"
                        },
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                if (!bannerManifest.mandatory && state is UpdateUiState.Available) {
                    OutlinedButton(
                        onClick = { onDismissClick(bannerManifest.versionCode) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CifliXCardBorder),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "لاحقاً",
                            color = CifliXTextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CifliXUpdateDialog(
    state: UpdateUiState,
    installedVersionName: String,
    installedVersionCode: Int,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallClick: () -> Unit,
    onRefreshPermission: () -> Unit,
    onRetryCheck: () -> Unit,
    onDismiss: () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val isMandatory = when (state) {
        is UpdateUiState.Available -> state.manifest.mandatory
        is UpdateUiState.Downloading -> state.manifest.mandatory
        is UpdateUiState.Verifying -> state.manifest.mandatory
        is UpdateUiState.ReadyToInstall -> state.manifest.mandatory
        is UpdateUiState.InstallerLaunched -> state.manifest.mandatory
        is UpdateUiState.Error -> state.manifest?.mandatory == true
        else -> false
    }

    Dialog(
        onDismissRequest = { if (!isMandatory) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !isMandatory,
            dismissOnClickOutside = !isMandatory,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            color = CifliXSurface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(
                1.3.dp,
                Brush.verticalGradient(
                    listOf(
                        CifliXAmber.copy(alpha = 0.72f),
                        CifliXCardBorder
                    )
                )
            ),
            shadowElevation = 24.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                CifliXSurfaceElevated,
                                CifliXBlack
                            )
                        )
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (state) {
                    UpdateUiState.Idle, UpdateUiState.Checking -> {
                        CifliXUpdateEmblem(
                            icon = Icons.Rounded.SystemUpdate,
                            animatedPulse = true
                        )
                        Text(
                            text = "جاري فحص التحديثات",
                            style = MaterialTheme.typography.titleLarge,
                            color = CifliXTextPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                        CircularProgressIndicator(
                            color = CifliXAmber,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "يتم التحقق من أحدث إصدار رسمي لتطبيق CifliX...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CifliXTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        TextButton(onClick = onDismiss) {
                            Text("إخفاء", color = CifliXTextSecondary)
                        }
                    }

                    UpdateUiState.NotConfigured -> {
                        CifliXUpdateEmblem(
                            icon = Icons.Rounded.SystemUpdate,
                            accentColor = CifliXOrange
                        )
                        Text(
                            text = "رابط خادم التحديثات غير مضبوط",
                            style = MaterialTheme.typography.titleLarge,
                            color = CifliXTextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "لم يتم الاتصال بخادم التحديثات أو تنزيل أي حزمة لأن رابط update.json فارغ حالياً في الإعداد المركزي.\nالإصدار المثبت حالياً: v$installedVersionName ($installedVersionCode).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CifliXTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CifliXAmber,
                                contentColor = Color.Black
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("حسناً", fontWeight = FontWeight.Bold)
                        }
                    }

                    is UpdateUiState.UpToDate -> {
                        CifliXUpdateEmblem(
                            icon = Icons.Rounded.CheckCircle,
                            accentColor = CifliXSuccess
                        )
                        Text(
                            text = "تطبيقك محدث بالكامل",
                            style = MaterialTheme.typography.titleLarge,
                            color = CifliXTextPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "تستخدم حالياً أحدث إصدار متاح من CifliX (v${state.currentVersionName}).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CifliXTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CifliXAmber,
                                contentColor = Color.Black
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("إغلاق", fontWeight = FontWeight.Bold)
                        }
                    }

                    is UpdateUiState.Available -> {
                        CifliXUpdateEmblem(
                            icon = Icons.Rounded.SystemUpdate,
                            animatedPulse = true
                        )
                        Text(
                            text = "يتوفر تحديث جديد",
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp),
                            color = CifliXTextPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                        VersionComparisonRow(
                            currentVersion = state.currentVersionName,
                            newVersion = state.manifest.versionName,
                            mandatory = state.manifest.mandatory
                        )

                        if (state.manifest.releaseNotes.isNotBlank()) {
                            ReleaseNotesBox(notes = state.manifest.releaseNotes)
                        }

                        Button(
                            onClick = onStartDownload,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CifliXAmber,
                                contentColor = Color.Black
                            ),
                            contentPadding = PaddingValues(vertical = 13.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "تنزيل التحديث",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        if (!state.manifest.mandatory) {
                            TextButton(onClick = onDismiss) {
                                Text(
                                    text = "لاحقاً",
                                    color = CifliXTextSecondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            Text(
                                text = "هذا التحديث إلزامي للاستمرار بأمان وأفضل أداء.",
                                color = CifliXOrange,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    is UpdateUiState.Downloading -> {
                        CifliXUpdateEmblem(
                            icon = Icons.Rounded.Download,
                            animatedPulse = true
                        )
                        Text(
                            text = "جاري تنزيل التحديث v${state.manifest.versionName}",
                            style = MaterialTheme.typography.titleLarge,
                            color = CifliXTextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CifliXSurfaceElevated)
                                .border(1.dp, CifliXCardBorder, RoundedCornerShape(14.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (state.totalBytes > 0L) "${state.progressPercent}%" else "جاري التنزيل...",
                                    color = CifliXAmber,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                val sizeSummary = if (state.totalBytes > 0L) {
                                    "${UpdateLogic.formatByteSize(state.bytesDownloaded)} / ${UpdateLogic.formatByteSize(state.totalBytes)}"
                                } else {
                                    UpdateLogic.formatByteSize(state.bytesDownloaded)
                                }
                                Text(
                                    text = sizeSummary,
                                    color = CifliXTextSecondary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            if (state.totalBytes > 0L) {
                                LinearProgressIndicator(
                                    progress = { (state.progressPercent / 100f).coerceIn(0f, 1f) },
                                    color = CifliXAmber,
                                    trackColor = CifliXSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = CifliXAmber,
                                    trackColor = CifliXSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(CircleShape)
                                )
                            }
                        }

                        if (!state.manifest.mandatory) {
                            OutlinedButton(
                                onClick = onCancelDownload,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CifliXCardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("إلغاء التنزيل", color = CifliXTextSecondary)
                            }
                        }
                    }

                    is UpdateUiState.Verifying -> {
                        CifliXUpdateEmblem(
                            icon = Icons.Rounded.Security,
                            animatedPulse = true
                        )
                        Text(
                            text = "جاري التحقق الأمني من الملف",
                            style = MaterialTheme.typography.titleLarge,
                            color = CifliXTextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                        LinearProgressIndicator(
                            color = CifliXAmber,
                            trackColor = CifliXSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                        Text(
                            text = "يتم فحص بصمة SHA-256 وتوافق التوقيع الرقمي قبل التثبيت...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CifliXTextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    is UpdateUiState.ReadyToInstall -> {
                        CifliXUpdateEmblem(
                            icon = Icons.Rounded.VerifiedUser,
                            accentColor = CifliXSuccess
                        )
                        Text(
                            text = "اكتمل تنزيل التحديث",
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 21.sp),
                            color = CifliXTextPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Surface(
                            color = CifliXSuccess.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CifliXSuccess.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "تم التحقق من سلامة الحزمة (SHA-256) وتوافق التوقيع بنجاح",
                                    color = CifliXSuccess,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "الإصدار v${state.manifest.versionName} • الحجم ${UpdateLogic.formatByteSize(state.apkSizeBytes)}",
                                    color = CifliXTextSecondary,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }

                        Text(
                            text = if (state.permissionGranted) {
                                "سيتم الحفاظ على المفضلة وسجل المشاهدة وإعداداتك تلقائياً عند التثبيت."
                            } else {
                                "يتطلب نظام Android منح صلاحية التثبيت من هذا المصدر أولاً لفتح المثبت الرسمي."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = CifliXTextSecondary,
                            textAlign = TextAlign.Center
                        )

                        Button(
                            onClick = onInstallClick,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CifliXAmber,
                                contentColor = Color.Black
                            ),
                            contentPadding = PaddingValues(vertical = 13.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.InstallMobile,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (state.permissionGranted) {
                                    "تثبيت التحديث"
                                } else {
                                    "منح صلاحية التثبيت والمتابعة"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        if (!state.manifest.mandatory) {
                            TextButton(onClick = onDismiss) {
                                Text("لاحقاً", color = CifliXTextSecondary)
                            }
                        }
                    }

                    is UpdateUiState.InstallerLaunched -> {
                        CifliXUpdateEmblem(icon = Icons.Rounded.InstallMobile)
                        Text(
                            text = "تم فتح مثبت Android",
                            style = MaterialTheme.typography.titleLarge,
                            color = CifliXTextPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "أكمل تأكيد التثبيت من نافذة نظام Android الرسمية. لن تفقد أي بيانات أو مفضلة أو إضافات بعد التحديث.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CifliXTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onInstallClick,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CifliXAmber,
                                contentColor = Color.Black
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("إعادة فتح المثبت", fontWeight = FontWeight.ExtraBold)
                        }
                        if (!state.manifest.mandatory) {
                            TextButton(onClick = onDismiss) {
                                Text("إغلاق", color = CifliXTextSecondary)
                            }
                        }
                    }

                    is UpdateUiState.Error -> {
                        CifliXUpdateEmblem(
                            icon = Icons.Rounded.ErrorOutline,
                            accentColor = CifliXError
                        )
                        Text(
                            text = "تعذر إتمام التحديث",
                            style = MaterialTheme.typography.titleLarge,
                            color = CifliXError,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CifliXTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        if (state.canRetry) {
                            Button(
                                onClick = {
                                    if (state.manifest != null) onStartDownload() else onRetryCheck()
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CifliXAmber,
                                    contentColor = Color.Black
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("إعادة المحاولة", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        if (state.manifest?.mandatory != true) {
                            TextButton(onClick = onDismiss) {
                                Text("إغلاق", color = CifliXTextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VersionComparisonRow(
    currentVersion: String,
    newVersion: String,
    mandatory: Boolean
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = CifliXSurfaceElevated,
            shape = RoundedCornerShape(9.dp),
            border = BorderStroke(1.dp, CifliXCardBorder)
        ) {
            Text(
                text = "الحالي: v$currentVersion",
                color = CifliXTextSecondary,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
        Text("←", color = CifliXAmber, fontWeight = FontWeight.Bold)
        Surface(
            color = CifliXAmberSoft,
            shape = RoundedCornerShape(9.dp),
            border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.6f))
        ) {
            Text(
                text = "الجديد: v$newVersion",
                color = CifliXAmber,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
        if (mandatory) {
            Surface(
                color = CifliXOrange.copy(alpha = 0.16f),
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, CifliXOrange.copy(alpha = 0.6f))
            ) {
                Text(
                    text = "إلزامي",
                    color = CifliXOrange,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun ReleaseNotesBox(notes: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CifliXSurfaceElevated)
            .border(1.dp, CifliXCardBorder, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "ملاحظات الإصدار",
            color = CifliXAmber,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = notes,
            color = CifliXTextPrimary,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
