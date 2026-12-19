package com.mcpay.ui.noir.screens

import android.animation.ValueAnimator
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mcpay.McPayApplication
import com.mcpay.R
import com.mcpay.ui.noir.DashedDivider
import com.mcpay.ui.noir.InstrumentSerif
import com.mcpay.ui.noir.NoirBg
import com.mcpay.ui.noir.NoirBorder
import com.mcpay.ui.noir.NoirCard
import com.mcpay.ui.noir.NoirCorner
import com.mcpay.ui.noir.NoirMuted
import com.mcpay.ui.noir.NoirShape
import com.mcpay.ui.noir.NoirStatusCancelled
import com.mcpay.ui.noir.NoirStatusPending
import com.mcpay.ui.noir.NoirStatusSent
import com.mcpay.ui.noir.NoirText
import com.mcpay.ui.noir.NoirTypography
import com.mcpay.ui.noir.Plunk
import com.mcpay.ui.noir.PlunkButton
import com.mcpay.ui.noir.SectionLabel
import com.mcpay.ui.noir.Sora
import com.mcpay.ui.noir.noirTopBarInsets
import com.mcpay.ui.result.ResultController
import com.mcpay.ui.result.ResultMarkType
import com.mcpay.ui.result.ResultPresentationState
import com.mcpay.ui.result.ResultUiState

private val NoirSentEdge = Color(0xFF2E8B5A)
private val NoirUnknownEdge = Color(0xFF8F6330)
private val NoirCancelledEdge = Color(0xFF474C48)

/**
 * Noir Result Screen (UI_REDESIGN_SPEC.md §5.11, Step U9.3).
 * Uses only com.mcpay.ui.noir tokens and components.
 */
@Composable
fun NoirResultScreen(
    transactionId: Long,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as? McPayApplication
    val scope = rememberCoroutineScope()

    val controller = remember(transactionId, app) {
        ResultController(
            context = context,
            transactionId = transactionId,
            transactionRepository = app?.transactionRepository,
            scope = scope,
        )
    }

    val uiState by controller.uiState.collectAsStateWithLifecycle()

    val animationsDisabled = remember(context) {
        val animatorScale = try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        } catch (_: Exception) {
            1f
        }
        val animatorsEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ValueAnimator.areAnimatorsEnabled()
        } else {
            true
        }
        animatorScale <= 0f || !animatorsEnabled
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NoirBg)
            .noirTopBarInsets()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                when (val current = uiState) {
                    ResultUiState.Loading -> {
                        SectionLabel(text = "LOADING RESULT...", color = NoirMuted)
                    }
                    is ResultUiState.Ready -> {
                        NoirResultContent(
                            state = current.state,
                            animationsDisabled = animationsDisabled,
                        )
                    }
                }
            }

            PlunkButton(
                text = "DONE",
                onClick = onDone,
                height = 52.dp,
                modifier = Modifier.padding(top = 8.dp, bottom = 14.dp)
            )
        }
    }
}

@Composable
private fun NoirResultContent(
    state: ResultPresentationState,
    animationsDisabled: Boolean,
) {
    val markScale = remember(state.markType, animationsDisabled) {
        Animatable(if (animationsDisabled) 1f else 0.4f)
    }
    val checkStrokeProgress = remember(state.markType, animationsDisabled) {
        Animatable(if (animationsDisabled) 1f else 0f)
    }

    LaunchedEffect(state.markType, animationsDisabled) {
        if (animationsDisabled) {
            markScale.snapTo(1f)
            checkStrokeProgress.snapTo(1f)
        } else {
            markScale.snapTo(0.4f)
            checkStrokeProgress.snapTo(0f)
            markScale.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing)
            )
            if (state.markType == ResultMarkType.SENT) {
                checkStrokeProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        NoirResultMark(
            markType = state.markType,
            scale = markScale.value,
            checkProgress = checkStrokeProgress.value,
        )

        Spacer(Modifier.height(28.dp))

        // Announce title and amount as a single accessibility unit
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = state.statusAnnouncement
            }
        ) {
            Text(
                text = state.titleText,
                style = NoirTypography.screenTitle.copy(fontSize = 40.sp),
                color = NoirText,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(10.dp))

            if (state.isAmountUnknown) {
                Text(
                    text = state.amountText,
                    style = NoirTypography.bodyName.copy(
                        fontFamily = Sora,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = NoirMuted,
                    textAlign = TextAlign.Center
                )
            } else {
                Text(
                    text = state.amountText,
                    style = NoirTypography.bigAmount.copy(fontSize = 56.sp),
                    color = NoirText,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        DashedDivider(modifier = Modifier.fillMaxWidth())

        Spacer(Modifier.height(22.dp))

        Text(
            text = state.payeeLine,
            style = NoirTypography.bodyName.copy(
                fontFamily = Sora,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp
            ),
            color = NoirText,
            textAlign = TextAlign.Center
        )

        if (!state.payeeSecondary.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = state.payeeSecondary,
                style = NoirTypography.bodySecondary.copy(fontSize = 13.sp),
                color = NoirMuted,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = state.timeLine,
            style = NoirTypography.label.copy(color = NoirMuted),
            textAlign = TextAlign.Center
        )

        if (!state.noteText.isNullOrBlank()) {
            Spacer(Modifier.height(22.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(NoirShape)
                    .background(NoirCard)
                    .border(1.dp, NoirBorder, NoirShape)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    text = state.noteText,
                    style = NoirTypography.bodySecondary.copy(
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    ),
                    color = NoirMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun NoirResultMark(
    markType: ResultMarkType,
    scale: Float,
    checkProgress: Float,
) {
    val (faceColor, edgeColor) = when (markType) {
        ResultMarkType.SENT -> NoirStatusSent to NoirSentEdge
        ResultMarkType.UNKNOWN -> NoirStatusPending to NoirUnknownEdge
        ResultMarkType.CANCELLED -> NoirStatusCancelled to NoirCancelledEdge
    }

    Box(
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    ) {
        Plunk(
            faceColor = faceColor,
            edgeColor = edgeColor,
            cornerRadius = NoirCorner,
            shadowOffset = 5.dp,
            onClick = null
        ) {
            Box(
                modifier = Modifier.size(96.dp),
                contentAlignment = Alignment.Center
            ) {
                when (markType) {
                    ResultMarkType.SENT -> {
                        if (checkProgress >= 1f) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_lucide_check),
                                contentDescription = null,
                                tint = NoirBg,
                                modifier = Modifier.size(46.dp)
                            )
                        } else {
                            AnimatedLucideCheck(
                                progress = checkProgress,
                                color = NoirBg,
                                modifier = Modifier.size(46.dp)
                            )
                        }
                    }
                    ResultMarkType.UNKNOWN -> {
                        Text(
                            text = "?",
                            style = NoirTypography.bigAmount.copy(
                                fontFamily = InstrumentSerif,
                                fontSize = 54.sp,
                                color = NoirBg
                            ),
                            textAlign = TextAlign.Center
                        )
                    }
                    ResultMarkType.CANCELLED -> {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_lucide_x),
                            contentDescription = null,
                            tint = NoirBg,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedLucideCheck(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val pathMeasure = remember { PathMeasure() }
    val segmentPath = remember { Path() }

    Canvas(modifier = modifier) {
        if (progress <= 0f) return@Canvas

        val sx = size.width / 24f
        val sy = size.height / 24f

        // Matches ic_lucide_check.xml coordinates drawn left-to-right: M4,12 -> L9,17 -> L20,6
        val fullPath = Path().apply {
            moveTo(4f * sx, 12f * sy)
            lineTo(9f * sx, 17f * sy)
            lineTo(20f * sx, 6f * sy)
        }

        pathMeasure.setPath(fullPath, false)
        segmentPath.reset()
        pathMeasure.getSegment(0f, pathMeasure.length * progress.coerceIn(0f, 1f), segmentPath, true)

        drawPath(
            path = segmentPath,
            color = color,
            style = Stroke(
                width = 2f * sx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}
