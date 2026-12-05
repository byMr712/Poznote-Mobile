package com.poznote.mobile.ui

import com.poznote.mobile.i18n.I18n

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import com.poznote.mobile.ui.components.AppPrimaryButton as Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.poznote.mobile.ui.components.AppSecondaryButton as OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.poznote.mobile.ui.components.AppTextButton as TextButton
import com.poznote.mobile.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.R
import com.poznote.mobile.data.SavedAccount
import com.poznote.mobile.ui.components.AppTwoFactorBlock
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import com.poznote.mobile.ui.theme.PoznoteSurface
import com.poznote.mobile.ui.theme.selectedSurface
import com.poznote.mobile.util.shouldSubmitTotp

@Composable
fun LoginScreen(
    busy: Boolean,
    error: String?,
    initialServer: String = "",
    initialUsername: String = "",
    otpRequired: Boolean = false,
    onLogin: (server: String, username: String, secret: String, otp: String?) -> Unit,
    onLocalMode: () -> Unit = {},
    onCancelOtp: () -> Unit = {},
    accounts: List<SavedAccount> = emptyList(),
    currentKey: String? = null,
    switching: Boolean = false,
    onSwitchAccount: ((SavedAccount) -> Unit)? = null,
    onCancel: (() -> Unit)? = null,
) {
    val palette = LocalPoznotePalette.current
    val adding = onCancel != null
    var server by rememberSaveable { mutableStateOf(initialServer) }
    var username by rememberSaveable { mutableStateOf(initialUsername) }
    var secret by rememberSaveable { mutableStateOf("") }
    var otp by rememberSaveable { mutableStateOf("") }
    var showSecret by rememberSaveable { mutableStateOf(false) }
    var serverForm by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = !busy && (serverForm || otpRequired || onCancel != null)) {
        when {
            otpRequired -> {
                otp = ""
                onCancelOtp()
            }
            serverForm -> serverForm = false
            else -> onCancel?.invoke()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        palette.surfaceAlt,
                        palette.background,
                        palette.surfaceAlt,
                    ),
                ),
            )
            .appSafeDrawingPadding()
            .imePadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.drawable.poznote_logo),
                contentDescription = "PozNote Mobile",
                modifier = Modifier.fillMaxWidth(),
                contentScale = ContentScale.Fit,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Неофициальный Android-клиент",
                color = palette.textMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(26.dp))

            if (onCancel != null && !serverForm && !otpRequired) {
                Row(Modifier.fillMaxWidth()) {
                    TextButton(
                        onClick = onCancel,
                    ) {
                        Text("← Назад", color = palette.accent, fontSize = 13.sp)
                    }
                }
            }

            if (!serverForm && !otpRequired) {
                PoznoteSurface(
                    color = palette.surfaceAlt,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(22.dp)) {
                        Text(if (adding) "Добавить аккаунт" else "Начните работу", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (adding) {
                                "Выберите, куда сохранять заметки: на сервере или на этом телефоне."
                            } else {
                                "Подключитесь к своему серверу Poznote или работайте полностью на этом устройстве."
                            },
                            color = palette.textMuted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.height(22.dp))
                        Button(
                            onClick = { serverForm = true },
                            enabled = !busy,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp),
                        ) {
                            Icon(Icons.Outlined.Cloud, contentDescription = null)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                if (adding) "Серверный аккаунт" else "Подключить сервер",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = onLocalMode,
                            enabled = !busy,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp),
                        ) {
                            Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, tint = palette.accent)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                if (adding) "Локальный аккаунт" else "Работать локально",
                                color = palette.accent,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "Локальный режим хранит заметки, папки и вложения только на телефоне. " +
                                "К серверу можно подключиться позже.",
                            color = palette.textSubtle,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                        )
                    }
                }

            if (accounts.isNotEmpty() && onSwitchAccount != null) {
                Spacer(Modifier.height(16.dp))
                PoznoteSurface(
                    color = palette.surfaceAlt,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Text("Сохранённые аккаунты", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        accounts.forEach { account ->
                            val isCurrent = account.key == currentKey
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectedSurface(isCurrent, palette.selection)
                                    .clickable(enabled = !busy && !switching) { onSwitchAccount(account) }
                                    .padding(horizontal = 8.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Outlined.Person,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(19.dp),
                                )
                                Spacer(Modifier.width(9.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        account.username,
                                        color = if (isCurrent) palette.accent else palette.text,
                                        fontSize = 14.sp,
                                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                    Text(
                                        account.server.removePrefix("https://").removePrefix("http://").trimEnd('/'),
                                        color = palette.textMuted,
                                        fontSize = 11.sp,
                                    )
                                }
                                if (isCurrent) {
                                    Icon(Icons.Outlined.Check, contentDescription = null, tint = palette.accent)
                                } else if (switching) {
                                    CircularProgressIndicator(
                                        color = palette.accent,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            } else {

            PoznoteSurface(
                color = palette.surfaceAlt,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp)) {
                    if (!otpRequired && !busy) {
                        TextButton(
                            onClick = { serverForm = false },
                        ) {
                            Text("← Назад", color = palette.accent, fontSize = 13.sp)
                        }
                        Spacer(Modifier.height(2.dp))
                    }
                    Text("Подключение к серверу", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Адрес Poznote, имя пользователя и API-ключ из Settings → App passwords.",
                        color = palette.textMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(16.dp))

                    OutlinedTextField(
                        value = server,
                        onValueChange = { server = it },
                        label = { Text("Адрес сервера") },
                        placeholder = { Text("http://192.168.0.101:8040") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Next,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Имя пользователя") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = secret,
                        onValueChange = { secret = it },
                        label = { Text("API-ключ") },
                        placeholder = { Text("pzn_…") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { showSecret = !showSecret }) {
                                Icon(
                                    if (showSecret) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showSecret) I18n.translate("Скрыть") else I18n.translate("Показать"),
                                )
                            }
                        },
                        visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                val canConnect = !busy && server.isNotBlank() &&
                                    username.isNotBlank() && secret.isNotBlank() &&
                                    (!otpRequired || otp.isNotBlank())
                                if (canConnect) {
                                    onLogin(
                                        server,
                                        username,
                                        secret,
                                        otp.takeIf { otpRequired && it.isNotBlank() },
                                    )
                                }
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (otpRequired) {
                        Spacer(Modifier.height(10.dp))
                        AppTwoFactorBlock(
                            value = otp,
                            digitsOnly = true,
                            maxLength = 6,
                            onValueChange = { next ->
                                val submit = shouldSubmitTotp(otp, next)
                                otp = next
                                val canSubmit = !busy && server.isNotBlank() &&
                                    username.isNotBlank() && secret.isNotBlank()
                                if (submit && canSubmit) {
                                    onLogin(server, username, secret, next)
                                }
                            },
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "После входа приложение автоматически создаст app password, чтобы не спрашивать код при каждом запросе.",
                            color = palette.textSubtle,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Можно использовать и обычный пароль аккаунта, но сервис рекомендует отдельный app password.",
                        color = palette.textSubtle,
                        style = MaterialTheme.typography.labelSmall,
                    )

                    if (error != null) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = error,
                            color = palette.danger,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = {
                            onLogin(
                                server,
                                username,
                                secret,
                                otp.takeIf { otpRequired && it.isNotBlank() },
                            )
                        },
                        enabled = !busy && server.isNotBlank() && username.isNotBlank() && secret.isNotBlank() &&
                            (!otpRequired || otp.isNotBlank()),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = palette.onAccent,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Подключаюсь…")
                        } else {
                            Text("Подключиться", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            }

            Spacer(Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "Ключ хранится на устройстве в зашифрованном виде.\nPoznote - Timothé Poznanski, неофициальный клиент - Mr712.",
                    color = palette.textSubtle,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp,
                )
            }
        }
    }
}
