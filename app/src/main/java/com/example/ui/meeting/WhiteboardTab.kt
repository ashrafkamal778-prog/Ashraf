package com.example.ui.meeting

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixOff
import androidx.compose.material.icons.rounded.ChangeHistory
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.BoardNote
import com.example.data.WhiteboardStroke
import com.example.ui.theme.StickyNoteColors
import com.example.ui.theme.WhiteboardColors
import com.example.util.SmartDrawingBeautifier
import com.example.util.SupportedLanguages
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun WhiteboardTab(
    strokes: List<WhiteboardStroke>,
    notes: List<BoardNote>,
    translatedNotes: Map<String, String>,
    clearVersion: Long,
    currentUserId: String,
    myLanguage: String,
    autoTranslateEnabled: Boolean,
    isListeningForNote: Boolean,
    partialSpeechText: String,
    isAr: Boolean,
    onToggleAutoTranslate: () -> Unit,
    onCommitStroke: (colorHex: Int, strokeWidth: Float, eraser: Boolean, pointsFlat: List<Double>) -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    onAddNote: (text: String, colorHex: Int, posX: Double, posY: Double) -> Unit,
    onDeleteNote: (String) -> Unit,
    onRequestNoteTranslation: (BoardNote) -> Unit,
    onStartVoiceNote: () -> Unit,
    onStopVoiceNote: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedColor by remember { mutableIntStateOf(WhiteboardColors.first()) }
    var strokeWidth by remember { mutableFloatStateOf(5f) }
    var eraserMode by remember { mutableStateOf(false) }
    var smartBeautifyEnabled by remember { mutableStateOf(true) }
    var showAddNoteDialog by remember { mutableStateOf(false) }

    val activePoints = remember { mutableStateListOf<Offset>() }
    val visibleStrokes = remember(strokes, clearVersion) {
        strokes.filter { it.clearVersion == clearVersion }
    }
    val visibleNotes = remember(notes, clearVersion) {
        notes.filter { it.clearVersion == clearVersion }
    }

    LaunchedEffect(visibleNotes, myLanguage, autoTranslateEnabled) {
        if (autoTranslateEnabled) {
            visibleNotes.forEach { note ->
                if (!SupportedLanguages.isSameBaseLanguage(note.sourceLanguage, myLanguage)) {
                    onRequestNoteTranslation(note)
                }
            }
        }
    }

    fun stampShape(points: List<Offset>) {
        eraserMode = false
        onCommitStroke(
            selectedColor,
            strokeWidth.coerceAtLeast(4f),
            false,
            SmartDrawingBeautifier.toFlatDoubles(points)
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        val isLandscape = maxWidth >= 600.dp

        val canvasBlock: @Composable (Modifier) -> Unit = { mod ->
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                shadowElevation = 4.dp,
                modifier = mod.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val maxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("whiteboard_canvas")
                            .pointerInput(selectedColor, strokeWidth, eraserMode, smartBeautifyEnabled, clearVersion) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        activePoints.clear()
                                        activePoints.add(
                                            Offset(
                                                (offset.x / size.width).coerceIn(0f, 1f),
                                                (offset.y / size.height).coerceIn(0f, 1f)
                                            )
                                        )
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        if (activePoints.size < 450) {
                                            activePoints.add(
                                                Offset(
                                                    (change.position.x / size.width).coerceIn(0f, 1f),
                                                    (change.position.y / size.height).coerceIn(0f, 1f)
                                                )
                                            )
                                        }
                                    },
                                    onDragEnd = {
                                        if (activePoints.size >= 2) {
                                            val finalPts = if (!eraserMode && smartBeautifyEnabled) {
                                                SmartDrawingBeautifier.beautifyStroke(activePoints.toList())
                                            } else {
                                                activePoints.toList()
                                            }
                                            onCommitStroke(
                                                selectedColor,
                                                if (eraserMode) (strokeWidth * 3f).coerceAtMost(36f) else strokeWidth,
                                                eraserMode,
                                                SmartDrawingBeautifier.toFlatDoubles(finalPts)
                                            )
                                        }
                                        activePoints.clear()
                                    },
                                    onDragCancel = { activePoints.clear() }
                                )
                            }
                    ) {
                        // Subtle studio dot-grid background
                        val step = 42.dp.toPx()
                        var gx = step
                        while (gx < size.width) {
                            var gy = step
                            while (gy < size.height) {
                                drawCircle(Color(0xFFE2E8F0), radius = 1.6.dp.toPx(), center = Offset(gx, gy))
                                gy += step
                            }
                            gx += step
                        }

                        // Synced strokes rendered with smooth Bezier curves!
                        visibleStrokes.forEach { stroke ->
                            val pts = stroke.pointsFlat
                            if (pts.size >= 4) {
                                val offsets = mutableListOf<Offset>()
                                var i = 0
                                while (i + 1 < pts.size) {
                                    offsets.add(Offset(pts[i].toFloat(), pts[i + 1].toFloat()))
                                    i += 2
                                }
                                val path = SmartDrawingBeautifier.buildSmoothPath(offsets, size.width, size.height)
                                drawPath(
                                    path = path,
                                    color = if (stroke.eraser) Color.White else Color(stroke.colorHex),
                                    style = Stroke(
                                        width = stroke.strokeWidth.toFloat() * 1.65f,
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }
                        }

                        // Live active stroke smoothed in real time while drawing
                        if (activePoints.size >= 2) {
                            val path = SmartDrawingBeautifier.buildSmoothPath(activePoints, size.width, size.height)
                            drawPath(
                                path = path,
                                color = if (eraserMode) Color.White else Color(selectedColor),
                                style = Stroke(
                                    width = (if (eraserMode) (strokeWidth * 3f).coerceAtMost(36f) else strokeWidth) * 1.65f,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }

                    // Floating auto-translated sticky notes
                    visibleNotes.forEach { note ->
                        val showTranslated = autoTranslateEnabled &&
                            !SupportedLanguages.isSameBaseLanguage(note.sourceLanguage, myLanguage) &&
                            !translatedNotes[note.id].isNullOrBlank()
                        val displayText = if (showTranslated) translatedNotes[note.id].orEmpty() else note.originalText
                        val sourceLang = SupportedLanguages.byCode(note.sourceLanguage)

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(note.colorHex),
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        x = (note.posX * maxW).roundToInt().coerceIn(8, (maxW - 180f).roundToInt().coerceAtLeast(8)),
                                        y = (note.posY * maxH).roundToInt().coerceIn(8, (maxH - 120f).roundToInt().coerceAtLeast(8))
                                    )
                                }
                                .widthIn(min = 120.dp, max = 210.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${sourceLang.flag} ${note.authorName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF334155),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (note.authorId == currentUserId) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Delete note",
                                            tint = Color(0xFF475569),
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable { onDeleteNote(note.id) }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = displayText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF0F172A),
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (showTranslated) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "${if (isAr) "مترجم من" else "From"} ${sourceLang.englishName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF0D9488)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isLandscape) {
            // Landscape: spacious canvas on the main side + sleek vertical tool panel
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                canvasBlock(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .width(126.dp)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Voice + Note
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = { if (isListeningForNote) onStopVoiceNote() else onStartVoiceNote() },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (isListeningForNote) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.secondaryContainer
                                    )
                            ) {
                                Icon(
                                    imageVector = if (isListeningForNote) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = "Voice note",
                                    tint = if (isListeningForNote) Color.White else MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            IconButton(
                                onClick = { showAddNoteDialog = true },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddComment,
                                    contentDescription = "Add text note",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        // Magic beautify toggle
                        FilterChip(
                            selected = smartBeautifyEnabled,
                            onClick = { smartBeautifyEnabled = !smartBeautifyEnabled },
                            label = { Text(if (isAr) "تحسين" else "Smart", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(14.dp)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        // Translate toggle
                        FilterChip(
                            selected = autoTranslateEnabled,
                            onClick = onToggleAutoTranslate,
                            label = { Text(if (isAr) "ترجمة" else "Trans", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Rounded.Translate, null, Modifier.size(14.dp)) },
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Colors grid
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            WhiteboardColors.chunked(3).forEach { rowColors ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    rowColors.forEach { hex ->
                                        ColorDot(hex, !eraserMode && selectedColor == hex) {
                                            eraserMode = false
                                            selectedColor = hex
                                        }
                                    }
                                }
                            }
                        }

                        // Shape stamps
                        Text(
                            text = if (isAr) "أشكال جاهزة" else "Shapes",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ShapeStampsRow(
                            onStamp = ::stampShape,
                            wrapVertical = true
                        )

                        // Undo / Eraser / Clear
                        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                            IconButton(onClick = { eraserMode = !eraserMode }) {
                                Icon(
                                    if (eraserMode) Icons.Rounded.Draw else Icons.Rounded.AutoFixOff,
                                    contentDescription = "Eraser",
                                    tint = if (eraserMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = onUndo) {
                                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                            }
                        }
                        IconButton(onClick = onClear) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        } else {
            // Portrait layout
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Top quick bar: Smart Beautify + Auto-Translate + Voice + Text Note
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = smartBeautifyEnabled,
                        onClick = { smartBeautifyEnabled = !smartBeautifyEnabled },
                        label = {
                            Text(
                                text = if (isAr) "تحسين ذكي" else "Smart Draw",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        modifier = Modifier.testTag("whiteboard_smart_toggle")
                    )
                    FilterChip(
                        selected = autoTranslateEnabled,
                        onClick = onToggleAutoTranslate,
                        label = {
                            Text(
                                text = if (isAr) "ترجمة" else "Translate",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        modifier = Modifier.testTag("whiteboard_translate_toggle")
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = { if (isListeningForNote) onStopVoiceNote() else onStartVoiceNote() },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (isListeningForNote) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.secondaryContainer
                            )
                            .testTag("whiteboard_voice_note_button")
                    ) {
                        Icon(
                            imageVector = if (isListeningForNote) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = if (isAr) "التحدث للكتابة على السبورة" else "Speak to write on board",
                            tint = if (isListeningForNote) Color.White else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    IconButton(
                        onClick = { showAddNoteDialog = true },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .testTag("whiteboard_add_note_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddComment,
                            contentDescription = if (isAr) "إضافة نص" else "Add note",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                if (isListeningForNote || partialSpeechText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (partialSpeechText.isBlank()) {
                                if (isAr) "جارٍ الاستماع... تحدث الآن ليُكتب كلامك على السبورة"
                                else "Listening... speak to place a note on the whiteboard"
                            } else partialSpeechText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                canvasBlock(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

                // Pro Drawing Toolbar (Shapes + Colors + Brush + Undo/Clear)
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Pro Shape Stamps strip
                        ShapeStampsRow(
                            onStamp = ::stampShape,
                            wrapVertical = false
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                WhiteboardColors.forEach { hex ->
                                    ColorDot(hex, !eraserMode && selectedColor == hex) {
                                        eraserMode = false
                                        selectedColor = hex
                                    }
                                }
                            }
                            Row {
                                IconButton(
                                    onClick = { eraserMode = !eraserMode },
                                    modifier = Modifier.testTag("whiteboard_eraser_button")
                                ) {
                                    Icon(
                                        imageVector = if (eraserMode) Icons.Rounded.Draw else Icons.Rounded.AutoFixOff,
                                        contentDescription = if (isAr) "ممحاة" else "Eraser",
                                        tint = if (eraserMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = onUndo,
                                    modifier = Modifier.testTag("whiteboard_undo_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = if (isAr) "تراجع" else "Undo")
                                }
                                IconButton(
                                    onClick = onClear,
                                    modifier = Modifier.testTag("whiteboard_clear_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = if (isAr) "مسح السبورة" else "Clear board",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isAr) "سُمك" else "Size",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(8.dp))
                            Slider(
                                value = strokeWidth,
                                onValueChange = { strokeWidth = it },
                                valueRange = 2f..14f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddNoteDialog) {
        var noteText by remember { mutableStateOf("") }
        var selectedNoteColor by remember { mutableIntStateOf(StickyNoteColors.first()) }
        AlertDialog(
            onDismissRequest = { showAddNoteDialog = false },
            title = {
                Text(
                    text = if (isAr) "إضافة ملاحظة مترجمة للسبورة" else "Add Auto-Translated Note",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { if (it.length <= 500) noteText = it },
                        label = { Text(if (isAr) "اكتب رسالتك بلغتك" else "Write in your language") },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StickyNoteColors.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (selectedNoteColor == hex) 2.5.dp else 1.dp,
                                        color = if (selectedNoteColor == hex) MaterialTheme.colorScheme.primary else Color.LightGray,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedNoteColor = hex }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (noteText.isNotBlank()) {
                            onAddNote(
                                noteText.trim(),
                                selectedNoteColor,
                                Random.nextDouble(0.10, 0.50),
                                Random.nextDouble(0.10, 0.55)
                            )
                            showAddNoteDialog = false
                        }
                    },
                    enabled = noteText.isNotBlank()
                ) {
                    Text(if (isAr) "إضافة" else "Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddNoteDialog = false }) {
                    Text(if (isAr) "إلغاء" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun ColorDot(hex: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(if (selected) 28.dp else 23.dp)
            .clip(CircleShape)
            .background(Color(hex))
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.LightGray,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
    )
}

@Composable
private fun ShapeStampsRow(
    onStamp: (List<Offset>) -> Unit,
    wrapVertical: Boolean
) {
    val cx = Random.nextFloat() * 0.36f + 0.32f
    val cy = Random.nextFloat() * 0.36f + 0.32f
    val stamps = listOf(
        Icons.Rounded.Circle to { SmartDrawingBeautifier.ellipsePoints(Offset(cx, cy), 0.13f, 0.13f) },
        Icons.Rounded.CropSquare to {
            SmartDrawingBeautifier.roundedRectPoints(cx - 0.14f, cy - 0.11f, cx + 0.14f, cy + 0.11f, 0.02f)
        },
        Icons.Rounded.ChangeHistory to { SmartDrawingBeautifier.triangleStamp(Offset(cx, cy)) },
        Icons.Rounded.Star to { SmartDrawingBeautifier.starStamp(Offset(cx, cy)) },
        Icons.Rounded.Favorite to { SmartDrawingBeautifier.heartStamp(Offset(cx, cy)) },
        Icons.AutoMirrored.Rounded.ArrowForward to { SmartDrawingBeautifier.arrowStamp(Offset(cx, cy)) },
        Icons.Rounded.Check to { SmartDrawingBeautifier.checkStamp(Offset(cx, cy)) },
    )

    if (wrapVertical) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            stamps.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    pair.forEach { (icon, builder) ->
                        IconButton(onClick = { onStamp(builder()) }) {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            stamps.forEach { (icon, builder) ->
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.clickable { onStamp(builder()) }
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(18.dp)
                    )
                }
            }
        }
    }
}
