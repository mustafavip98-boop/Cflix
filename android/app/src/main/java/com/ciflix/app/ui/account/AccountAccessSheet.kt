package com.ciflix.app.ui.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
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

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF09090D),
        contentColor = CifliXTextPrimary,
        scrimColor = Color.Black.copy(alpha = 0.76f),
        dragHandle = {
            Surface(
                modifier = Modifier.padding(top = 10.dp, bottom = 8.dp).size(width = 42.dp, height = 5.dp),
                color = Color(0xFF8A8A94),
                shape = CircleShape
            ) {}
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 720.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF17130C), Color(0xFF09090D), Color(0xFF07070A))
                    )
                )
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Surface(
                color = CifliXAmber.copy(alpha = 0.12f),
                shape = CircleShape,
                border = BorderStroke(1.5.dp, CifliXAmber.copy(alpha = 0.55f)),
                modifier = Modifier.size(88.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountCircle,
                    contentDescription = null,
                    tint = CifliXAmber,
                    modifier = Modifier.padding(19.dp)
                )
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = "C I F L I X",
                color = CifliXAmber,
                fontWeight = FontWeight.Black,
                letterSpacing = 4.sp,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(22.dp))
            Text(
                text = when {
                    state.email != null -> "حسابك في CifliX"
                    isRegister -> "إنشاء حساب جديد"
                    else -> "تسجيل الدخول"
                },
                color = CifliXTextPrimary,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (state.email != null) "تم ربط حسابك بالتطبيق"
                else "سجّل دخولك حتى تحتفظ بمكتبتك ومشاهداتك",
                color = CifliXTextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(28.dp))

            if (state.email != null) {
                Surface(
                    color = CifliXSurfaceElevated,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, CifliXCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            state.displayName?.takeIf { it.isNotBlank() } ?: "عضو CifliX",
                            color = CifliXTextPrimary,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(state.email.orEmpty(), color = CifliXTextSecondary)
                    }
                }
                Spacer(Modifier.height(18.dp))
                OutlinedButton(
                    onClick = viewModel::signOut,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    enabled = !state.isBusy,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CifliXCardBorder)
                ) {
                    Text("تسجيل الخروج", color = CifliXTextPrimary, fontWeight = FontWeight.Bold)
                }
            } else {
                if (isRegister) {
                    AccountField(
                        value = name,
                        onValueChange = { name = it },
                        label = "الاسم",
                        leading = { Icon(Icons.Rounded.AccountCircle, contentDescription = null) }
                    )
                    Spacer(Modifier.height(14.dp))
                }
                AccountField(
                    value = email,
                    onValueChange = { email = it },
                    label = "البريد الإلكتروني",
                    keyboardType = KeyboardType.Email,
                    leading = { Icon(Icons.Rounded.Email, contentDescription = null) }
                )
                Spacer(Modifier.height(14.dp))
                AccountField(
                    value = password,
                    onValueChange = { password = it },
                    label = "كلمة المرور",
                    secret = true,
                    keyboardType = KeyboardType.Password,
                    leading = { Icon(Icons.Rounded.Lock, contentDescription = null) }
                )
                if (isRegister) {
                    Spacer(Modifier.height(14.dp))
                    AccountField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = "تأكيد كلمة المرور",
                        secret = true,
                        keyboardType = KeyboardType.Password,
                        leading = { Icon(Icons.Rounded.Lock, contentDescription = null) }
                    )
                }

                Spacer(Modifier.height(22.dp))
                Button(
                    onClick = {
                        if (isRegister) viewModel.register(name, email, password, confirmPassword)
                        else viewModel.signIn(email, password)
                    },
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CifliXAmber,
                        contentColor = Color(0xFF090909),
                        disabledContainerColor = CifliXAmber.copy(alpha = 0.55f)
                    )
                ) {
                    if (state.isBusy) {
                        CircularProgressIndicator(
                            color = Color.Black,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            if (isRegister) "إنشاء الحساب" else "تسجيل الدخول",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp
                        )
                    }
                }

                if (!isRegister) {
                    TextButton(
                        onClick = { viewModel.resetPassword(email) },
                        enabled = !state.isBusy,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Text("نسيت كلمة المرور؟", color = CifliXAmber, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = { isRegister = !isRegister },
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (isRegister) "عندك حساب؟ سجّل دخولك" else "ما عندك حساب؟ أنشئ حساب جديد",
                        color = CifliXTextSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            state.message?.let { message ->
                Spacer(Modifier.height(12.dp))
                Surface(
                    color = (if (state.isError) Color(0xFFFF6B75) else CifliXAmber).copy(alpha = 0.10f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        (if (state.isError) Color(0xFFFF6B75) else CifliXAmber).copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = message,
                        color = if (state.isError) Color(0xFFFF9299) else CifliXAmber,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(13.dp)
                    )
                }
            }
            Spacer(Modifier.height(26.dp))
        }
    }
}

@Composable
private fun AccountField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    secret: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    leading: @Composable () -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        leadingIcon = leading,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = CifliXAmber,
            focusedLabelColor = CifliXAmber,
            unfocusedBorderColor = CifliXCardBorder,
            focusedTextColor = CifliXTextPrimary,
            unfocusedTextColor = CifliXTextPrimary,
            focusedLeadingIconColor = CifliXAmber,
            unfocusedLeadingIconColor = CifliXTextSecondary,
            cursorColor = CifliXAmber
        )
    )
}
