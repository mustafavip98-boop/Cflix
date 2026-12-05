package com.ciflix.app.ui.account

import androidx.lifecycle.ViewModel
import com.ciflix.app.data.remote.FirebaseAccountService
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AccountAccessUiState(
    val email: String? = null,
    val displayName: String? = null,
    val isBusy: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false
)

@HiltViewModel
class AccountAccessViewModel @Inject constructor(
    private val accountService: FirebaseAccountService
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        AccountAccessUiState(
            email = accountService.currentUser?.email,
            displayName = accountService.currentUser?.displayName
        )
    )
    val uiState: StateFlow<AccountAccessUiState> = _uiState.asStateFlow()

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            showError("أدخل البريد الإلكتروني وكلمة المرور.")
            return
        }
        _uiState.value = _uiState.value.copy(isBusy = true, message = null, isError = false)
        accountService.signInWithEmail(email, password).addOnCompleteListener { task ->
            val user = task.result?.user
            if (task.isSuccessful && user != null && !user.isEmailVerified) {
                accountService.signOut()
                _uiState.value = AccountAccessUiState(
                    message = "بريدك غير مفعّل بعد. افتح رسالة CifliX واضغط رابط التفعيل ثم سجّل الدخول.",
                    isError = true
                )
            } else if (task.isSuccessful && user != null) {
                _uiState.value = AccountAccessUiState(
                    email = user.email,
                    displayName = user.displayName,
                    message = "تم تسجيل الدخول بنجاح."
                )
            } else {
                AccountAccessUiState(message = task.exception?.localizedMessage ?: "تعذر تسجيل الدخول.", isError = true)
            }
        }
    }

    fun register(name: String, email: String, password: String, confirmPassword: String) {
        if (name.isBlank() || email.isBlank() || password.isBlank()) {
            showError("أكمل جميع الحقول.")
            return
        }
        if (password.length < 6) {
            showError("كلمة المرور يجب أن تكون 6 أحرف على الأقل.")
            return
        }
        if (password != confirmPassword) {
            showError("كلمتا المرور غير متطابقتين.")
            return
        }
        _uiState.value = _uiState.value.copy(isBusy = true, message = null, isError = false)
        accountService.registerWithEmail(name, email, password).addOnCompleteListener { task ->
            if (task.isSuccessful) {
                runCatching { accountService.sendEmailVerification() }
                    .onSuccess {
                        _uiState.value = AccountAccessUiState(
                            email = accountService.currentUser?.email,
                            displayName = name.trim(),
                            message = "تم إنشاء الحساب. افتح بريدك واضغط رابط التفعيل قبل تسجيل الدخول."
                        )
                    }
                    .onFailure { error ->
                        _uiState.value = AccountAccessUiState(
                            email = accountService.currentUser?.email,
                            displayName = name.trim(),
                            message = error.localizedMessage ?: "تعذر إرسال رابط التفعيل. أعد المحاولة.",
                            isError = true
                        )
                    }
            } else {
                _uiState.value = AccountAccessUiState(
                    message = task.exception?.localizedMessage ?: "تعذر إنشاء الحساب.",
                    isError = true
                )
            }
        }
    }

    fun resetPassword(email: String) {
        if (email.isBlank()) {
            showError("أدخل بريدك الإلكتروني أولاً.")
            return
        }
        _uiState.value = _uiState.value.copy(isBusy = true, message = null, isError = false)
        accountService.sendPasswordReset(email).addOnCompleteListener { task ->
            _uiState.value = AccountAccessUiState(
                email = accountService.currentUser?.email,
                displayName = accountService.currentUser?.displayName,
                message = if (task.isSuccessful) "تم إرسال رابط استعادة كلمة المرور إلى بريدك." else
                    (task.exception?.localizedMessage ?: "تعذر إرسال رابط الاستعادة."),
                isError = !task.isSuccessful
            )
        }
    }

    fun signOut() {
        accountService.signOut()
        _uiState.value = AccountAccessUiState(message = "تم تسجيل الخروج.")
    }

    private fun showError(message: String) {
        _uiState.value = _uiState.value.copy(message = message, isError = true)
    }
}
