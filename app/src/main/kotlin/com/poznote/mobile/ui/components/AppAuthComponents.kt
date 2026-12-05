package com.poznote.mobile.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import com.poznote.mobile.util.sanitizeTotpInput
import kotlinx.coroutines.delay

/** Shared two-factor prompt used by login, app passwords and other sensitive actions. */
@Composable
fun AppTwoFactorBlock(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    digitsOnly: Boolean = false,
    maxLength: Int? = null,
) {
    val palette = LocalPoznotePalette.current
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // The field only appears after the server confirmed that the credentials
    // are valid and asked for a code. Clear the focus the password field still
    // holds, then focus the code field at once so the user can type the six
    // digits without tapping it first.
    LaunchedEffect(Unit) {
        delay(250)
        focusManager.clearFocus(force = true)
        runCatching { focusRequester.requestFocus() }
        keyboardController?.show()
    }

    Column(modifier) {
        Text(
            if (digitsOnly) {
                "Аккаунт защищён двухфакторной аутентификацией. " +
                    "Введите 6-значный код из приложения-аутентификатора."
            } else {
                "Аккаунт защищён двухфакторной аутентификацией. " +
                    "Введите текущий код из приложения-аутентификатора или резервный код."
            },
            color = palette.success,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = { raw ->
                var next = raw
                if (digitsOnly) {
                    next = sanitizeTotpInput(next, maxLength ?: 6)
                } else if (maxLength != null) {
                    next = next.take(maxLength)
                }
                onValueChange(next)
            },
            label = { Text("Код 2FA") },
            placeholder = { Text("123456") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (digitsOnly) KeyboardType.Number else KeyboardType.Text,
                imeAction = ImeAction.Done,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
        )
    }
}
