package com.mcpay.ui.noir.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.mcpay.domain.IvrDialStringBuilder
import com.mcpay.domain.PayFunnelReducers
import com.mcpay.ui.noir.NoirBg
import com.mcpay.ui.noir.NoirHeader
import com.mcpay.ui.noir.NoirKeypad
import com.mcpay.ui.noir.NoirLavender
import com.mcpay.ui.noir.NoirMuted
import com.mcpay.ui.noir.NoirStatusPending
import com.mcpay.ui.noir.NoirText
import com.mcpay.ui.noir.NoirTypography
import com.mcpay.ui.noir.PlunkButton
import com.mcpay.util.ContactUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Noir To Number screen (UI_REDESIGN_SPEC.md §5.3, design/03_to_number.jpg).
 */
@Composable
fun NoirToNumberScreen(
    onBack: () -> Unit,
    onContinue: (phone: String, contactName: String?) -> Unit,
) {
    val context = LocalContext.current
    var numberText by rememberSaveable { mutableStateOf("") }
    var resolvedContactName by remember { mutableStateOf<String?>(null) }

    // Resolve contact name off main thread if READ_CONTACTS is granted
    LaunchedEffect(numberText) {
        if (numberText.length == 10 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        ) {
            withContext(Dispatchers.IO) {
                val name = ContactUtils.resolveContactName(context, numberText)
                if (name != numberText && name != ContactUtils.formatPhoneNumber(numberText)) {
                    resolvedContactName = name
                } else {
                    resolvedContactName = null
                }
            }
        } else {
            resolvedContactName = null
        }
    }

    val validation = remember(numberText) {
        if (numberText.length == 10) {
            IvrDialStringBuilder.cleanAndValidateNumber(numberText)
        } else null
    }
    val isValid = validation?.isSuccess == true
    val errorMessage = validation?.exceptionOrNull()?.message

    val displayData = remember(numberText) {
        PayFunnelReducers.formatNumberDisplay(numberText)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NoirBg)
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            NoirHeader(
                title = "Pay to number",
                onBack = onBack
            )

            Spacer(Modifier.height(36.dp))

            // ── Display: Serif 5+5 with dim placeholder ──
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = NoirText)) {
                        append(displayData.typedFormatted)
                    }
                    if (displayData.placeholderFormatted.isNotEmpty()) {
                        withStyle(SpanStyle(color = NoirMuted.copy(alpha = 0.28f))) {
                            append(displayData.placeholderFormatted)
                        }
                    }
                },
                style = NoirTypography.screenTitle.copy(
                    fontSize = 42.sp,
                    textAlign = TextAlign.Center,
                    letterSpacing = 1.sp
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Contact Name (if recognized from contacts)
            if (resolvedContactName != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "👤 $resolvedContactName",
                    style = NoirTypography.bodyName.copy(
                        color = NoirLavender,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(10.dp))

            // Label: "ENTER A 10-DIGIT MOBILE NUMBER" or validation reason in amber
            if (errorMessage != null) {
                Text(
                    text = errorMessage.uppercase(),
                    style = NoirTypography.label.copy(
                        color = NoirStatusPending,
                        textAlign = TextAlign.Center,
                        letterSpacing = 1.2.sp
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Text(
                    text = "ENTER A 10-DIGIT MOBILE NUMBER",
                    style = NoirTypography.label.copy(
                        color = NoirMuted,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.weight(1f))

            // Keypad without decimal
            NoirKeypad(
                onDigit = { digit ->
                    numberText = PayFunnelReducers.onNumberDigit(numberText, digit)
                },
                onBackspace = {
                    numberText = PayFunnelReducers.onNumberBackspace(numberText)
                },
                showDecimal = false
            )

            Spacer(Modifier.height(16.dp))

            // Lavender CONTINUE Plunk Button
            PlunkButton(
                text = "CONTINUE",
                enabled = isValid,
                onClick = {
                    if (isValid) {
                        onContinue(validation!!.getOrThrow(), resolvedContactName)
                    }
                }
            )

            Spacer(Modifier.height(12.dp))
        }
    }
}
