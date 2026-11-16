package com.emberr.presentation.voice

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.emberr.domain.util.voice.VoiceRecognitionError
import com.emberr.presentation.shared.components.EmberrButtonPrimary
import com.emberr.presentation.shared.components.EmberrButtonSecondary
import com.emberr.presentation.shared.components.MinimalDatePickerDialog
import com.emberr.presentation.shared.components.MinimalTimePickerDialog
import com.emberr.presentation.shared.components.ReminderPresetMenu
import com.emberr.presentation.shared.components.TimePresetMenu
import com.emberr.presentation.shared.components.drawEmberrCat
import com.emberr.presentation.shared.components.emberrCatColors
import com.emberr.presentation.shared.components.shrinkToFitOneLine
import com.emberr.presentation.shared.components.traceEmberrCatCloak
import com.emberr.ui.theme.LocalAppIsDark
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_add
import emberr.shared.generated.resources.clock_circle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.math.PI
import kotlin.math.sin
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import org.jetbrains.compose.resources.painterResource
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import com.emberr.ui.theme.PaperTextureBox
import emberr.shared.generated.resources.voice_add
import emberr.shared.generated.resources.voice_add_tasks_with_voice
import emberr.shared.generated.resources.voice_add_time
import emberr.shared.generated.resources.voice_discard
import emberr.shared.generated.resources.voice_empty_tasks_are_skipped
import emberr.shared.generated.resources.voice_install_speech_app
import emberr.shared.generated.resources.voice_listening
import emberr.shared.generated.resources.voice_tap_a_task_to_fix_it
import emberr.shared.generated.resources.voice_tap_the_orb
import emberr.shared.generated.resources.voice_today
import emberr.shared.generated.resources.voice_tomorrow
import org.jetbrains.compose.resources.stringResource
import emberr.shared.generated.resources.message_voice_could_not_start
import emberr.shared.generated.resources.message_voice_microphone_permission
import emberr.shared.generated.resources.message_voice_network
import emberr.shared.generated.resources.message_voice_not_supported_on_desktop
import emberr.shared.generated.resources.message_voice_service_busy
import emberr.shared.generated.resources.message_voice_service_disconnected
import emberr.shared.generated.resources.message_voice_something_went_wrong
import emberr.shared.generated.resources.message_voice_unavailable
import emberr.shared.generated.resources.message_voice_unclear_audio

private val VoiceTaskDialogShape = RoundedCornerShape(24.dp)
private const val EMBERR_CAT_SIZE_FRACTION = 0.5f
private const val SOUND_WAVE_COUNT = 3
private const val SOUND_WAVE_SECONDS = 1.4f
private const val EAR_TWITCH_INTERVAL_SECONDS = 2.4f
private const val EAR_TWITCH_SECONDS = 0.5f
private const val SOUND_WAVE_START_RADIUS = 40f
private const val SOUND_WAVE_END_RADIUS = 22f
private const val SOUND_WAVE_STROKE_WIDTH = 2f
private val SoundWaveCenter = Offset(24f, 26f)
private val KEYBOARD_CLOSE_WAIT = 500.milliseconds

@Composable
fun VoiceTaskDialog(
    state: VoiceTaskSessionState,
    onOrbClick: () -> Unit,
    onTaskEditStart: () -> Unit,
    onTaskTextChange: (index: Int, newText: String) -> Unit,
    onTaskReminderChange: (index: Int, reminder: Long?) -> Unit,
    onAdd: () -> Unit,
    onDiscard: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val dialogBackgroundColor = if (LocalAppIsDark.current) MaterialTheme.colorScheme.surface
    else MaterialTheme.colorScheme.background
    var editingTaskIndex by remember { mutableStateOf<Int?>(null) }
    val orbSize by animateDpAsState(
        targetValue = if (editingTaskIndex != null) 72.dp else 160.dp,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
    )
    val timeZone = remember { TimeZone.currentSystemDefault() }
    val today = remember { Clock.System.todayIn(timeZone) }
    val statusText = when {
        state.isListening -> stringResource(Res.string.voice_listening)
        state.error != null -> state.error.message()
        else -> stringResource(Res.string.voice_tap_the_orb)
    }
    val taskListScrollState = rememberScrollState()
    LaunchedEffect(taskListScrollState, state.isListening) {
        if (!state.isListening) return@LaunchedEffect
        snapshotFlow { taskListScrollState.maxValue }
            .filter { bottom -> bottom != Int.MAX_VALUE }
            .collect { bottom ->
                if (!taskListScrollState.isScrollInProgress) taskListScrollState.animateScrollTo(bottom)
            }
    }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 24.dp)
                .pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } }
        ) {
            PaperTextureBox(
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth(0.88f)
                    .clip(VoiceTaskDialogShape)
                    .background(dialogBackgroundColor)
                    .animateContentSize(tween(durationMillis = 300, easing = FastOutSlowInEasing))
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(24.dp)) {
                    ListeningEmberrGhost(
                        isListening = state.isListening,
                        eyeColor = dialogBackgroundColor,
                        onClick = {
                            focusManager.clearFocus()
                            onOrbClick()
                        },
                        modifier = Modifier.size(orbSize)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(Res.string.voice_add_tasks_with_voice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                    if (state.error == VoiceRecognitionError.UNAVAILABLE) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(Res.string.voice_install_speech_app),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            textAlign = TextAlign.Center
                        )
                    }

                    if (state.tasks.isNotEmpty() || state.partialText.isNotBlank()) {
                        Spacer(Modifier.height(20.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth()
                                .heightIn(max = 280.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
                                .verticalScroll(taskListScrollState)
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            state.tasks.forEachIndexed { index, task ->
                                EditableVoiceTaskRow(
                                    text = task.taskText,
                                    reminder = task.timestamp,
                                    today = today,
                                    timeZone = timeZone,
                                    isKeyboardOpen = editingTaskIndex != null,
                                    onReminderPickerOpen = {
                                        focusManager.clearFocus()
                                        onTaskEditStart()
                                    },
                                    onReminderChange = { reminder -> onTaskReminderChange(index, reminder) },
                                    onEditStart = {
                                        editingTaskIndex = index
                                        onTaskEditStart()
                                    },
                                    onEditEnd = { if (editingTaskIndex == index) editingTaskIndex = null },
                                    onTextChange = { newText -> onTaskTextChange(index, newText) }
                                )
                            }
                            if (state.partialText.isNotBlank()) {
                                BeingHeardRow(text = state.partialText)
                            }
                        }
                        if (state.tasks.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stringResource(Res.string.voice_tap_a_task_to_fix_it),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                            )
                        }
                    }

                    Spacer(Modifier.height(24.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        EmberrButtonSecondary(
                            text = stringResource(Res.string.voice_discard),
                            onClick = onDiscard,
                            modifier = Modifier.weight(1f)
                        )
                        EmberrButtonPrimary(
                            text = stringResource(Res.string.voice_add),
                            onClick = onAdd,
                            enabled = state.tasks.any { it.taskText.isNotBlank() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditableVoiceTaskRow(
    text: String,
    reminder: Long?,
    today: LocalDate,
    timeZone: TimeZone,
    isKeyboardOpen: Boolean,
    onReminderPickerOpen: () -> Unit,
    onReminderChange: (Long?) -> Unit,
    onEditStart: () -> Unit,
    onEditEnd: () -> Unit,
    onTextChange: (String) -> Unit
) {
    val focusManager = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }
    var draftText by remember { mutableStateOf(text) }
    LaunchedEffect(text, isFocused) {
        if (!isFocused) draftText = text
    }
    val textColor = MaterialTheme.colorScheme.onSurface
    var isDateMenuOpen by remember { mutableStateOf(false) }
    var isTimeMenuOpen by remember { mutableStateOf(false) }
    var isCustomDatePickerOpen by remember { mutableStateOf(false) }
    var isCustomTimePickerOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val openPickerOnceKeyboardCloses: (() -> Unit) -> Unit = { openPicker ->
        val shouldWaitForKeyboard = isKeyboardOpen
        onReminderPickerOpen()
        scope.launch {
            if (shouldWaitForKeyboard) delay(KEYBOARD_CLOSE_WAIT)
            openPicker()
        }
    }

    VoiceTaskRowFrame(
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ReminderChip(
                    icon = painterResource(Res.drawable.calendar_add),
                    label = voiceTaskDayLabel(
                        reminder,
                        today,
                        timeZone,
                        todayLabel = stringResource(Res.string.voice_today),
                        tomorrowLabel = stringResource(Res.string.voice_tomorrow)
                    ),
                    onClick = { openPickerOnceKeyboardCloses { isDateMenuOpen = true } }
                )
                ReminderChip(
                    icon = painterResource(Res.drawable.clock_circle),
                    label = voiceTaskTimeLabel(
                        reminder,
                        timeZone,
                        LocalUsesTwentyFourHourClock.current,
                        addTimeLabel = stringResource(Res.string.voice_add_time)
                    ),
                    onClick = { openPickerOnceKeyboardCloses { isTimeMenuOpen = true } }
                )
            }
        }
    ) {
        BasicTextField(
            value = draftText,
            onValueChange = { newText ->
                val singleLineText = newText.replace('\n', ' ')
                draftText = singleLineText
                onTextChange(singleLineText)
            },
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = textColor),
            cursorBrush = SolidColor(textColor),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focusState ->
                    if (focusState.isFocused == isFocused) return@onFocusChanged
                    isFocused = focusState.isFocused
                    if (focusState.isFocused) onEditStart() else onEditEnd()
                },
            decorationBox = { innerTextField ->
                Box {
                    if (draftText.isEmpty()) {
                        Text(
                            text = stringResource(Res.string.voice_empty_tasks_are_skipped),
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor.copy(alpha = 0.35f)
                        )
                    }
                    innerTextField()
                }
            }
        )
    }

    ReminderPresetMenu(
        expanded = isDateMenuOpen,
        onDismiss = { isDateMenuOpen = false },
        onPresetSelected = onReminderChange,
        onCustomSelected = { isCustomDatePickerOpen = true },
        customDateInitialTimestamp = reminder,
        onCustomDateChosen = { pickedDate -> onReminderChange(reminderMovedToDate(reminder, pickedDate, timeZone)) },
        onRemove = if (reminder != null) {
            { onReminderChange(null) }
        } else null
    )
    TimePresetMenu(
        expanded = isTimeMenuOpen,
        onDismiss = { isTimeMenuOpen = false },
        onPresetSelected = onReminderChange,
        onCustomSelected = { isCustomTimePickerOpen = true },
        customTimeInitialTimestamp = reminder,
        onCustomTimeChosen = { hour, minute -> onReminderChange(reminderMovedToTime(reminder, hour, minute, today, timeZone)) }
    )
    if (isCustomDatePickerOpen) {
        MinimalDatePickerDialog(
            initialTimestamp = reminder,
            onDismiss = { isCustomDatePickerOpen = false },
            onConfirm = { pickedDate ->
                onReminderChange(reminderMovedToDate(reminder, pickedDate, timeZone))
                isCustomDatePickerOpen = false
            }
        )
    }
    if (isCustomTimePickerOpen) {
        MinimalTimePickerDialog(
            initialTimestamp = reminder,
            onDismiss = { isCustomTimePickerOpen = false },
            onConfirm = { hour, minute ->
                onReminderChange(reminderMovedToTime(reminder, hour, minute, today, timeZone))
                isCustomTimePickerOpen = false
            }
        )
    }
}

@Composable
private fun ReminderChip(icon: Painter, label: String, onClick: () -> Unit) {
    val chipColor = MaterialTheme.colorScheme.onSurface
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(top = 4.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(chipColor.copy(alpha = 0.06f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Icon(
            painter = icon,
            contentDescription = null,
            tint = chipColor.copy(alpha = 0.6f),
            modifier = Modifier.size(12.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = chipColor.copy(alpha = 0.6f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = shrinkToFitOneLine(MaterialTheme.typography.bodySmall)
        )
    }
}

@Composable
private fun BeingHeardRow(text: String) {
    VoiceTaskRowFrame(
        footer = {
            Text(
                text = "…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
        }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            fontStyle = FontStyle.Italic,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun VoiceTaskRowFrame(footer: @Composable () -> Unit, content: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 3.dp)
                .size(16.dp)
                .border(1.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            content()
            footer()
        }
    }
}

@Composable
private fun ListeningEmberrGhost(
    isListening: Boolean,
    eyeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val energy by animateFloatAsState(
        targetValue = if (isListening) 1f else 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
    )
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var previousFrameNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { frameNanos ->
                phase += (frameNanos - previousFrameNanos) / 1_000_000_000f * (1f + 0.5f * energy)
                previousFrameNanos = frameNanos
            }
        }
    }
    val catColors = emberrCatColors(background = eyeColor, foreground = MaterialTheme.colorScheme.onSurface)
    val cloakPath = remember { Path() }

    Canvas(
        modifier = modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (!isListening) onClick() }
            )
    ) {
        val catSize = size.minDimension * EMBERR_CAT_SIZE_FRACTION
        val catCenter = Offset(center.x, center.y + sin(phase * 1.8f) * size.minDimension * 0.03f)
        val catTopLeft = Offset(catCenter.x - catSize / 2f, catCenter.y - catSize / 2f)
        val leanDegrees = sin(phase * 1.3f) * 2f - 5f * energy
        val isTwitching = phase % EAR_TWITCH_INTERVAL_SECONDS < EAR_TWITCH_SECONDS
        val twitchDegrees = if (isTwitching) sin(phase * 9f) * 4f * energy else 0f

        rotate(degrees = leanDegrees, pivot = catCenter) {
            cloakPath.traceEmberrCatCloak(phase)
            drawEmberrCat(
                cloakPath = cloakPath,
                phase = phase,
                topLeft = catTopLeft,
                catSize = catSize,
                colors = catColors,
                leftEarDegrees = -12f * (1f - energy) + twitchDegrees,
                rightEarDegrees = 12f * (1f - energy),
                eyeScale = 1f + 0.1f * energy,
                drawExtras = { drawSoundWaves(phase, energy, catColors.outline) }
            )
        }
    }
}

private fun DrawScope.drawSoundWaves(phase: Float, energy: Float, color: Color) {
    if (energy <= 0f) return
    repeat(SOUND_WAVE_COUNT) { wave ->
        val progress = (phase / SOUND_WAVE_SECONDS + wave.toFloat() / SOUND_WAVE_COUNT) % 1f
        val radius = SOUND_WAVE_START_RADIUS - (SOUND_WAVE_START_RADIUS - SOUND_WAVE_END_RADIUS) * progress
        drawArc(
            color = color,
            startAngle = 150f,
            sweepAngle = 60f,
            useCenter = false,
            topLeft = Offset(SoundWaveCenter.x - radius, SoundWaveCenter.y - radius),
            size = Size(radius * 2f, radius * 2f),
            alpha = sin(progress * PI.toFloat()) * 0.55f * energy,
            style = Stroke(width = SOUND_WAVE_STROKE_WIDTH, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun VoiceRecognitionError.message(): String = stringResource(
    when (this) {
        VoiceRecognitionError.UNCLEAR_AUDIO -> Res.string.message_voice_unclear_audio
        VoiceRecognitionError.MICROPHONE_PERMISSION_NEEDED -> Res.string.message_voice_microphone_permission
        VoiceRecognitionError.NETWORK -> Res.string.message_voice_network
        VoiceRecognitionError.SERVICE_BUSY -> Res.string.message_voice_service_busy
        VoiceRecognitionError.SERVICE_DISCONNECTED -> Res.string.message_voice_service_disconnected
        VoiceRecognitionError.UNAVAILABLE -> Res.string.message_voice_unavailable
        VoiceRecognitionError.NOT_SUPPORTED_ON_DESKTOP -> Res.string.message_voice_not_supported_on_desktop
        VoiceRecognitionError.COULD_NOT_START -> Res.string.message_voice_could_not_start
        VoiceRecognitionError.NO_SPEECH_HEARD,
        VoiceRecognitionError.UNKNOWN -> Res.string.message_voice_something_went_wrong
    }
)
