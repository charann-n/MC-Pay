package com.mcpay.ui.noir.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mcpay.BuildConfig
import com.mcpay.R
import com.mcpay.ui.noir.DashedDivider
import com.mcpay.ui.noir.NoirBg
import com.mcpay.ui.noir.NoirBorder
import com.mcpay.ui.noir.NoirCard
import com.mcpay.ui.noir.NoirHeader
import com.mcpay.ui.noir.NoirLavender
import com.mcpay.ui.noir.NoirMuted
import com.mcpay.ui.noir.NoirShape
import com.mcpay.ui.noir.NoirText
import com.mcpay.ui.noir.NoirTypography
import com.mcpay.ui.noir.SectionLabel
import com.mcpay.ui.settings.SettingsLogic

@Composable
fun NoirAboutScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val appName = stringResource(R.string.app_name)
    val versionDisplay = remember(context) {
        val pkgVersion = try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        } catch (_: Exception) {
            null
        }
        SettingsLogic.formatVersionLabel(pkgVersion ?: BuildConfig.VERSION_NAME)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NoirBg)
            .navigationBarsPadding()
    ) {
        NoirHeader(
            title = stringResource(R.string.about_and_licences_title),
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(NoirShape)
                    .background(NoirCard)
                    .border(1.dp, NoirBorder, NoirShape)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = appName,
                        style = NoirTypography.bodyName.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = NoirText
                    )
                    Text(
                        text = versionDisplay,
                        style = NoirTypography.label.copy(
                            fontSize = 11.sp,
                            letterSpacing = 1.4.sp,
                            color = NoirLavender
                        )
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.about_disclaimer),
                        style = NoirTypography.bodySecondary.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp
                        ),
                        color = NoirMuted
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            SectionLabel(text = "OPEN-SOURCE LICENCES")
            Spacer(Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(NoirShape)
                    .background(NoirCard)
                    .border(1.dp, NoirBorder, NoirShape)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.about_credits_fonts),
                        style = NoirTypography.bodySecondary.copy(
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        ),
                        color = NoirText
                    )
                    DashedDivider()
                    Text(
                        text = stringResource(R.string.about_credits_icons),
                        style = NoirTypography.bodySecondary.copy(
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        ),
                        color = NoirText
                    )
                    DashedDivider()
                    Text(
                        text = stringResource(R.string.about_credits_libraries),
                        style = NoirTypography.bodySecondary.copy(
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        ),
                        color = NoirText
                    )
                    DashedDivider()
                    Text(
                        text = stringResource(R.string.about_full_licences_repo),
                        style = NoirTypography.bodySecondary.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        ),
                        color = NoirMuted
                    )
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}
