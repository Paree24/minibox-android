package com.pastel.minibox.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pastel.minibox.engine.AudioStats
import com.pastel.minibox.engine.Native
import com.pastel.minibox.state.App
import com.pastel.minibox.state.Seq
import kotlinx.coroutines.delay

@Composable
fun SheetTitle(title: String, sub: String = "") {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(title, color = C.text, fontSize = 18.sp, fontWeight = FontWeight.Black)
        if (sub.isNotEmpty()) {
            Spacer(Modifier.width(10.dp))
            Text(sub, color = C.quiet, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
    Spacer(Modifier.height(16.dp))
}

/** The tempo as a number to type: tap it and the number pad opens on an empty field (the old tempo faint behind it),
    so typing starts fresh; Done or leaving the field sets it (30-300, to a tenth). Left empty, or not a number, the
    tempo stays as it was. */
@Composable
private fun BpmField(bpm: Double) {
    val shown = "%.1f".format(bpm).removeSuffix(".0")
    var editing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    val manager = androidx.compose.ui.platform.LocalFocusManager.current
    fun commit() {
        if (!editing) return
        text.replace(',', '.').toDoubleOrNull()?.let { App.cmd("set", "key" to "bpm", "value" to it.coerceIn(30.0, 300.0)) }
        editing = false
    }
    val style = androidx.compose.ui.text.TextStyle(color = C.text, fontSize = 44.sp, fontWeight = FontWeight.Black,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    androidx.compose.foundation.text.BasicTextField(
        if (editing) text else shown, { if (editing) text = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(5) }, singleLine = true,
        textStyle = style,
        cursorBrush = androidx.compose.ui.graphics.SolidColor(C.text),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { commit(); manager.clearFocus() }),
        modifier = Modifier.width(170.dp).onFocusChanged { f ->
            if (f.isFocused && !editing) { editing = true; text = "" } else if (!f.isFocused) commit()
        },
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.Center) {
                if (editing && text.isEmpty()) Text(shown, style = style.copy(color = C.faint))
                inner()
            }
        },
    )
}

/** Tempo (mockup 12): −/+, TAP, time signature, swing, click, count-in. */
@Composable
fun TempoSheet() {
    val p by App.project
    var taps by remember { mutableStateOf(listOf<Long>()) }
    Column {
        SheetTitle("Tempo")
        Row(verticalAlignment = Alignment.CenterVertically) {
            SquareButton("−") { App.cmd("set", "key" to "bpm", "value" to p.bpm - 1) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                BpmField(p.bpm)
                SectionLabel("BPM")
            }
            SquareButton("+") { App.cmd("set", "key" to "bpm", "value" to p.bpm + 1) }
        }
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(18.dp)).background(C.pattern.copy(alpha = 0.18f))
                .border(1.5.dp, C.pattern, RoundedCornerShape(18.dp))
                .clickable {
                    val now = System.currentTimeMillis()
                    taps = (taps.filter { now - it < 2500 } + now).takeLast(5)
                    if (taps.size >= 2) {
                        val avg = (taps.last() - taps.first()).toDouble() / (taps.size - 1)
                        App.cmd("set", "key" to "bpm", "value" to 60000.0 / avg)
                    }
                },
            contentAlignment = Alignment.Center,
        ) { Text("TAP", color = C.pattern, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp) }
        Spacer(Modifier.height(20.dp))
        SectionLabel("Time signature  ${p.beats}/${p.unit}")
        Spacer(Modifier.height(8.dp))
        for (row in 0 until 2) {   // beats 1–16
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (c in 1..8) {
                    val b = row * 8 + c
                    val on = b == p.beats
                    Box(Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(10.dp)).background(if (on) C.text else C.control)
                        .clickable { App.cmd("setTimeSig", "beats" to b, "unit" to p.unit) }, contentAlignment = Alignment.Center) {
                        Text("$b", color = if (on) C.bg else C.quiet, fontSize = 13.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        Spacer(Modifier.height(4.dp))
        ChoicePads(listOf("/4", "/8", "/16"), listOf(4, 8, 16).indexOf(p.unit), C.text,
            { App.cmd("setTimeSig", "beats" to p.beats, "unit" to listOf(4, 8, 16)[it]) }, height = 38.dp)
        Spacer(Modifier.height(14.dp))
        BarSlider((p.swing - 0.5f) / 0.25f, C.text, "Swing", "${(p.swing * 100).toInt()}%",
            { App.cmd("set", "key" to "swing", "value" to 0.5f + it * 0.25f) })
        Spacer(Modifier.height(8.dp))
        // what swings: the off-beat 1/16s, or the off-beat 1/8s (1/8 hats only swing on 1/8)
        ChoicePads(listOf("Swing 1/16", "Swing 1/8"), p.swingGrid.coerceIn(0, 1), C.text,
            { App.cmd("set", "key" to "swingGrid", "value" to it) }, height = 38.dp)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToggleCard("Click", p.metronome, Modifier.weight(1f)) { App.cmd("set", "key" to "metronome", "value" to it) }
            ToggleCard("Count-in", p.countIn, Modifier.weight(1f)) { App.cmd("set", "key" to "countIn", "value" to it) }
        }
    }
}

/** Record (mockup 13): Live (Extend / Overdub, quantize, count-in) or Step (the pads write at a cursor that moves on
    by the step length; Play shows it with Back and Rest). */
@Composable
fun RecordSheet() {
    val p by App.project
    val fast by App.fast
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SheetTitle("Record") }
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(if (fast.recording) C.record else C.control)
                    .clickable { App.cmd("setRecord", "on" to !fast.recording) },
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(16.dp).clip(CircleShape).background(if (fast.recording) C.bg else C.record)) }
        }
        Spacer(Modifier.height(12.dp))
        ChoicePads(listOf("Live", "Step"), p.recordMode.coerceIn(0, 1), C.text, { App.cmd("set", "key" to "recordMode", "value" to it) })
        Spacer(Modifier.height(18.dp))
        if (p.recordMode == 1) {
            SectionLabel("Each entry lasts")
            Spacer(Modifier.height(8.dp))
            ChoicePads(listOf("1 step", "2", "4", "8"), p.stepLength, C.text, { App.cmd("set", "key" to "stepLength", "value" to it) })
            Spacer(Modifier.height(10.dp))
            Text("Arm, then play the pads (chords too): each press writes at the cursor and moves it on. Back and Rest are " +
                "above the pads while it records.", color = C.quiet, fontSize = 12.sp)
            return@Column
        }
        run {
            SectionLabel("Takes")
            Spacer(Modifier.height(8.dp))
            ChoicePads(listOf("Overdub", "Extend"), if (p.overdub) 0 else 1, C.text, { App.cmd("set", "key" to "overdub", "value" to (it == 0)) })
            Spacer(Modifier.height(18.dp))
            SectionLabel("Quantize")
            Spacer(Modifier.height(8.dp))
            val q = listOf(0f, 0.5f, 0.75f, 1f)
            ChoicePads(listOf("Off", "50", "75", "100"), q.indexOfFirst { kotlin.math.abs(it - p.recordQuantize) < 0.01f }, C.text,
                { App.cmd("set", "key" to "recordQuantize", "value" to q[it]) })
            Spacer(Modifier.height(18.dp))
        }
        ToggleCard("Count-in", p.countIn, Modifier.fillMaxWidth()) { App.cmd("set", "key" to "countIn", "value" to it) }
    }
}

private val DEVICES = listOf(
    Triple("mono", "Bassline", "Mono"), Triple("poly", "VA", "Poly · 6 voices"), Triple("acid", "Acid", "Bass line"),
    Triple("fm", "FM", "6 operators"), Triple("wavetable", "Wavetable", "Bass · 2 wavetables"), Triple("sampler", "Sampler", "Chromatic"),
    Triple("drums", "Drums", "Drum synth"), Triple("drumsampler", "Drum Sampler", "8 pads · slicer"), Triple("", "Empty", ""),
)

/** Device picker (mockup 11): the track's device in the pattern being edited. */
@Composable
fun DevicePickerSheet(track: Int, done: () -> Unit) {
    val rack by App.rack
    val fast by App.fast
    val color = C.track(track)
    Column {
        SheetTitle("Track ${track + 1}", "Pattern ${"ABCDEFGH"[fast.focusPattern]}")
        for (row in 0 until (DEVICES.size + 1) / 2) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (c in 0 until 2) {
                    if (row * 2 + c >= DEVICES.size) { Spacer(Modifier.weight(1f)); continue }
                    val (id, name, sub) = DEVICES[row * 2 + c]
                    val on = rack[track].type == id
                    val shape = RoundedCornerShape(14.dp)
                    Box(
                        Modifier.weight(1f).height(84.dp).clip(shape)
                            .then(if (id.isEmpty()) Modifier.border(1.5.dp, C.faint, shape) else Modifier.background(C.control))
                            .then(if (on) Modifier.border(2.dp, color, shape) else Modifier)
                            .clickable {
                                App.cmd("setDevice", "track" to track, "type" to id)
                                if (id.isNotEmpty()) App.selectTrack(track)
                                done()
                            }
                            .padding(14.dp),
                        contentAlignment = if (id.isEmpty()) Alignment.Center else Alignment.CenterStart,
                    ) {
                        Column {
                            Text(name, color = if (id.isEmpty()) C.faint else C.text, fontSize = 15.sp, fontWeight = FontWeight.Black)
                            if (sub.isNotEmpty()) Text(sub, color = C.faint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** The project's key: root and scale (63 scales, as the desktop's Play drawer), a page at a time. */
@Composable
fun ScaleSheet() {
    val p by App.project
    Column {
        SheetTitle("Scale", "${keyName(p.scaleRoot)} ${p.scaleName}")
        SectionLabel("Root")
        Spacer(Modifier.height(6.dp))
        for (row in 0 until 2) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (c in 0 until 6) {
                    val pc = row * 6 + c
                    val on = pc == p.scaleRoot
                    Box(
                        Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(10.dp)).background(if (on) C.text else C.control)
                            .clickable { App.cmd("set", "key" to "scaleRoot", "value" to pc) },
                        contentAlignment = Alignment.Center,
                    ) { Text(keyName(pc), color = if (on) C.bg else C.quiet, fontSize = 13.sp, fontWeight = FontWeight.Black) }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        Spacer(Modifier.height(10.dp))
        SectionLabel("Scale")
        Spacer(Modifier.height(6.dp))
        Paged(App.scaleNames, columns = 2, rows = 6, startAt = p.scaleIndex) { i, name ->
            val on = i == p.scaleIndex
            Box(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(10.dp)).background(if (on) C.text else C.control)
                .clickable { App.cmd("set", "key" to "scaleIndex", "value" to i) }.padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart) {
                Text(name, color = if (on) C.bg else C.text, fontSize = 13.sp, fontWeight = if (on) FontWeight.Black else FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

/** Long-press on a pattern pad: edit it, copy the playing one into it, clear it. */
@Composable
fun PatternMenuSheet(pattern: Int, done: () -> Unit) {
    val fast by App.fast
    val letter = "ABCDEFGH"[pattern]
    Column {
        SheetTitle("Pattern $letter")
        MenuRow("Edit $letter") { App.cmd("focusPattern", "pattern" to pattern); done() }
        if (pattern != fast.activePattern)
            MenuRow("Copy ${"ABCDEFGH"[fast.activePattern]} here") { App.cmd("copyPattern", "from" to fast.activePattern, "to" to pattern); done() }
        MenuRow("Clear") { App.cmd("clearPattern", "pattern" to pattern); done() }
    }
}

@Composable
fun MenuRow(text: String, onClick: () -> Unit) {
    Text(text, color = C.text, fontSize = 15.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp)).background(C.control)
            .clickable(onClick = onClick).padding(16.dp))
}

@Composable
private fun SquareButton(text: String, onClick: () -> Unit) {
    Box(Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)).background(C.control).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) { Text(text, color = C.text, fontSize = 28.sp, fontWeight = FontWeight.Black) }
}

@Composable
fun ToggleCard(name: String, on: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    Row(modifier.height(56.dp).clip(RoundedCornerShape(14.dp)).background(C.control).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(name, color = if (on) C.text else C.quiet, fontSize = 14.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
        Toggle(on) { onChange(it) }
    }
}

/** The arpeggiator (Play → Arp): rate (15, straight / dotted / triplet), mode, octaves, gate, swing, latch. */
@Composable
fun ArpSheet() {
    val rack by App.rack
    val track = App.focusTrack.intValue
    val pl = rack[track].play
    val color = C.track(track)
    fun set(key: String, v: Any) = App.cmd("setPlay", "track" to track, "key" to key, "value" to v)
    Column {
        SheetTitle("Arp", "${ARP_RATES[pl.arpRate.coerceIn(0, 14)]} · ${ARP_MODES[pl.arpMode]}")
        val seq by Seq.data
        androidx.compose.runtime.LaunchedEffect(track) { Seq.refresh() }   // opened from Play too: this track's sequence
        if (!seq.drum && !rack[track].empty) {
            // the track's written notes (steps or piano roll) play through the arp while it plays: the notes stay
            // as written, and every setting below is heard at once
            ToggleCard("Arp the sequence", seq.arp, Modifier.fillMaxWidth()) { Seq.edit("setArp", "on" to it) }
            Spacer(Modifier.height(12.dp))
        }
        SectionLabel("Rate")
        Spacer(Modifier.height(6.dp))
        for (row in 0 until 5) {   // 1/4 … 1/64, each straight, dotted, triplet
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (c in 0 until 3) {
                    val i = row * 3 + c
                    val on = i == pl.arpRate
                    Box(Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(10.dp)).background(if (on) color else C.control)
                        .clickable { set("arpRate", i) }, contentAlignment = Alignment.Center) {
                        Text(ARP_RATES[i], color = if (on) C.bg else C.text, fontSize = 13.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        Spacer(Modifier.height(6.dp))
        SectionLabel("Mode")
        Spacer(Modifier.height(6.dp))
        Segmented(ARP_MODES, pl.arpMode, color, { set("arpMode", it) }, Modifier.fillMaxWidth(), height = 38.dp)
        Spacer(Modifier.height(12.dp))
        SectionLabel("Octaves")
        Spacer(Modifier.height(6.dp))
        ChoicePads(listOf("1", "2", "3", "4"), pl.arpOct, color, { set("arpOct", it) }, height = 38.dp)
        Spacer(Modifier.height(12.dp))
        BarSlider((pl.arpGate - 10f) / 90f, color, "Gate", "${pl.arpGate.toInt()}%", { set("arpGate", 10f + it * 90f) })
        Spacer(Modifier.height(8.dp))
        BarSlider(pl.arpSwing / 60f, color, "Swing", "${pl.arpSwing.toInt()}%", { set("arpSwing", it * 60f) })
        Spacer(Modifier.height(8.dp))
        ToggleCard("Latch", pl.arpLatch, Modifier.fillMaxWidth()) { set("arpLatch", it) }
    }
}
