package com.ciflix.app.ui.account

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ciflix.app.ui.theme.CifliXAmber
import com.ciflix.app.ui.theme.CifliXCardBorder
import com.ciflix.app.ui.theme.CifliXSurface
import com.ciflix.app.ui.theme.CifliXSurfaceElevated
import com.ciflix.app.ui.theme.CifliXTextPrimary
import com.ciflix.app.ui.theme.CifliXTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountAccessSheet(
    onDismiss: () -> Unit,
    viewModel: AccountAccessViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var isRegister by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = CifliXSurface,
        contentColor = CifliXTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(CifliXAmber.copy(alpha = 0.07f), Color.Transparent, CifliXSurface)))
                .padding(horizontal = 22.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(color = CifliXAmber.copy(alpha = 0.13f), shape = CircleShape, border = androidx.compose.foundation.BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.45f)), modifier = Modifier.size(72.dp)) {
                Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = CifliXAmber, modifier = Modifier.padding(16.dp))
            }
            Text("CIFLIX", color = CifliXAmber, fontWeight = FontWeight.Black, letterSpacing = 4.sp, fontSize = 12.sp)
            Text(
                text = if (state.email != null) "حسابك في CifliX" else if (isRegister) "إنشاء حساب جديد" else "تسجيل الدخول",
                color = CifliXTextPrimary,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = if (state.email != null) "تم ربط حسابك بالتطبيق" else "سجّل دخولك حتى تحتفظ بمكتبتك ومشاهداتك",
                color = CifliXTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )

            AnimatedVisibility(visible = true, enter = fadeIn(tween(420)) + slideInVertically(tween(420)) { it / 8 }) {
            if (state.email != null) {
                Surface(
                    color = CifliXSurfaceElevated,
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CifliXCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(state.displayName?.takeIf { it.isNotBlank() } ?: "عضو CifliX", color = CifliXTextPrimary, fontWeight = FontWeight.Bold)
                        Text(state.email.orEmpty(), color = CifliXTextSecondary)
                    }
                }
                OutlinedButton(onClick = viewModel::signOut, modifier = Modifier.fillMaxWidth(), enabled = !state.isBusy) {
                    Text("تسجيل الخروج")
                }
            } else {
                if (isRegister) {
                    AccountField(name, { name = it }, "الاسم", leading = { Icon(Icons.Rounded.AccountCircle, null) })
                }
                AccountField(email, { email = it }, "البريد الإلكتروني", leading = { Icon(Icons.Rounded.Email, null) })
                AccountField(password, { password = it }, "كلمة المرور", secret = true, leading = { Icon(Icons.Rounded.Lock, null) })
                if (isRegister) {
                    AccountField(confirmPassword, { confirmPassword = it }, "تأكيد كلمة المرور", secret = true, leading = { Icon(Icons.Rounded.Lock, null) })
                }

                Button(
                    onClick = {
                        if (isRegister) viewModel.register(name, email, password, confirmPassword)
                        else viewModel.signIn(email, password)
                    },
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CifliXAmber, contentColor = Color.Black)
                ) {
                    if (state.isBusy) CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Text(if (isRegister) "إنشاء الحساب" else "دخول", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                }
                if (!isRegister) {
                    TextButton(onClick = { viewModel.resetPassword(email) }, enabled = !state.isBusy) {
                        Text("نسيت كلمة المرور؟", color = CifliXAmber)
                    }
                }
                TextButton(onClick = { isRegister = !isRegister }, enabled = !state.isBusy) {
                    Text(if (isRegister) "عندك حساب؟ سجّل دخولك" else "ما عندك حساب؟ أنشئ حساب جديد", color = CifliXTextSecondary)
                }
            }

            }
            state.message?.let { message ->
                Text(
                    message,
                    color = if (state.isError) Color(0xFFFF7777) else CifliXAmber,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun AccountField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    secret: Boolean = false,
    leading: @Composable () -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        leadingIcon = leading,
        singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        shape = RoundedCornerShape(13.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = CifliXAmber,
            focusedLabelColor = CifliXAmber,
            unfocusedBorderColor = CifliXCardBorder,
            focusedTextColor = CifliXTextPrimary,
            unfocusedTextColor = CifliXTextPrimary,
            cursorColor = CifliXAmber
        )
    )
}
