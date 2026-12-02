package com.fws.playmind.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fws.playmind.R
import com.fws.playmind.catalog.GameInfo
import com.fws.playmind.core.HiLoGame
import com.fws.playmind.core.HiLoPhase
import com.fws.playmind.core.HiLoShowdown
import com.fws.playmind.match.Mode
import com.fws.playmind.match.SessionViewModel
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.random.Random

// ─────────────────────────── màu thẻ ───────────────────────────

/** Màu kim loại của chữ số theo chất (vàng > bạc > đồng > đen), vẽ bằng dải chuyển màu như số mạ trên bộ bài thật. */
private val Metals = listOf(
    listOf(Color(0xFF7A5A0E), Color(0xFFF6DA7A), Color(0xFFB8860B), Color(0xFFFFF0B0), Color(0xFF8A6512)),   // vàng
    listOf(Color(0xFF5B6470), Color(0xFFF1F3F6), Color(0xFF8D96A3), Color(0xFFFFFFFF), Color(0xFF4A5260)),   // bạc
    listOf(Color(0xFF6E3412), Color(0xFFF0B488), Color(0xFF9E4F24), Color(0xFFF6CDAE), Color(0xFF6B2C0C)),   // đồng
    listOf(Color(0xFF0D0D10), Color(0xFF6E6E76), Color(0xFF16161A), Color(0xFF8A8A92), Color(0xFF050507)),   // đen
)

/** Mọi dấu (kể cả √) cùng màu đỏ trên nền trắng, như bộ bài thật. Màu đậm cho ô dấu nhỏ ở ghế đối thủ. */
private val OpRed = Color(0xFFC81E2B)
private val OpBrush = Brush.verticalGradient(listOf(Color(0xFFE5393F), Color(0xFFA5121D)))
private val CardWhite = Color(0xFFFBFAF7)
private val CardFacet = Color(0xFFEAE6DF)
private val CardFrame = Color(0xFFD8CBB2)
private val FeltTop = Color(0xFF6B4423)
private val FeltBottom = Color(0xFF4A2D16)

/** Mặt bàn gỗ (như bàn trong ảnh bộ bài): nền nâu sáng, vân gỗ lượn nhẹ. */
private val WoodLight = Color(0xFFC48E4E)
private val WoodMid = Color(0xFFA9733A)
private val WoodGrain = Color(0xFF6E4520)
private fun Modifier.woodGrain(seed: Int, light: Color = WoodLight, mid: Color = WoodMid): Modifier = drawWithCache {
    val rnd = Random(seed)
    val lines = ArrayList<Triple<androidx.compose.ui.graphics.Path, Float, Float>>()
    var y = -10f
    while (y < size.height + 10f) {
        val path = androidx.compose.ui.graphics.Path()
        val amp = 2f + rnd.nextFloat() * 7f; val per = 90f + rnd.nextFloat() * 160f; val ph = rnd.nextFloat() * 6.28f
        var x = 0f
        path.moveTo(0f, y + amp * kotlin.math.sin(ph))
        while (x <= size.width + 12f) { x += 12f; path.lineTo(x, y + amp * kotlin.math.sin(x / per + ph)) }
        lines.add(Triple(path, .07f + rnd.nextFloat() * .13f, 1f + rnd.nextFloat() * 2.4f))
        y += 5f + rnd.nextFloat() * 13f
    }
    val base = Brush.linearGradient(listOf(light, mid, light.copy(alpha = 1f), mid), Offset.Zero, Offset(size.width, size.height))
    onDrawBehind {
        drawRect(base)
        for ((path, a, w) in lines) drawPath(path, WoodGrain.copy(alpha = a), style = Stroke(w))
    }
}

private fun opSymbol(op: Int) = when (op) { HiLoGame.OP_ADD -> "+"; HiLoGame.OP_SUB -> "−"; HiLoGame.OP_DIV -> "÷"; else -> "×" }

/** Số gọn: tối đa 3 chữ số thập phân, bỏ số 0 thừa. */
internal fun fmtVal(x: Double): String {
    if (x.isNaN()) return "—"
    val s = "%.3f".format(java.util.Locale.US, x).trimEnd('0').trimEnd('.')
    return if (s == "-0") "0" else s
}

/** Chuỗi biểu thức của mã [code] với thẻ số [cards] và phép [ops]. */
internal fun exprText(code: Int, cards: IntArray, ops: IntArray): String {
    if (code !in 0 until HiLoGame.CODES || cards.size != 4 || ops.size != 3) return "—"
    val mask = code % 16; val q = HiLoGame.PERM3[(code / 16) % 6]; val p = HiLoGame.PERM4[code / 96]
    val sb = StringBuilder()
    for (i in 0 until 4) {
        if (i > 0) sb.append(' ').append(opSymbol(ops[q[i - 1]])).append(' ')
        if (mask and (1 shl i) != 0) sb.append('√')
        sb.append(HiLoGame.value(cards[p[i]]))
    }
    return sb.toString()
}

// ─────────────────────────── thẻ bài ───────────────────────────

/** Một thẻ bài trắng như bộ bài thật: số mạ kim loại (vàng / bạc / đồng / đen) chữ có chân, phép toán đỏ, hoặc mặt sau đen. */
@Composable
private fun HlCard(
    card: Int, w: Dp, modifier: Modifier = Modifier, faceDown: Boolean = false, op: Int = -1, sqrt: Boolean = false,
    selected: Boolean = false, dim: Boolean = false, onClick: (() -> Unit)? = null,
) {
    val h = w * 1.4f
    val shape = RoundedCornerShape(w * .1f)
    val isNum = !faceDown && op < 0 && !sqrt
    var m = modifier.size(w, h).alpha(if (dim) .32f else 1f).lift(shape, 3.dp).clip(shape)
    if (!faceDown) m = m.drawBehind {
        val cw = size.width; val ch = size.height
        drawRect(CardWhite)
        // mặt cắt chéo nhẹ (hai tam giác trái / phải sẫm hơn chút), như ánh sáng trên giấy bóng
        val left = androidx.compose.ui.graphics.Path().apply { moveTo(0f, 0f); lineTo(cw / 2, ch / 2); lineTo(0f, ch); close() }
        val right = androidx.compose.ui.graphics.Path().apply { moveTo(cw, 0f); lineTo(cw / 2, ch / 2); lineTo(cw, ch); close() }
        drawPath(left, CardFacet.copy(alpha = .55f)); drawPath(right, CardFacet.copy(alpha = .9f))
        val ins = cw * .07f
        drawRoundRect(CardFrame.copy(alpha = .8f), Offset(ins, ins), Size(cw - 2 * ins, ch - 2 * ins), CornerRadius(cw * .05f), style = Stroke(cw * .012f))
    }
    m = m.border(if (selected) 2.5.dp else 1.dp, if (selected) pm.goldBright else Color(0x33000000), shape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Box(m, contentAlignment = Alignment.Center) {
        val fs = (w.value * .62f).sp
        val engraved = androidx.compose.ui.graphics.Shadow(Color(0x55000000), Offset(0f, w.value * .03f), w.value * .04f)
        when {
            faceDown -> CardBackFace(Modifier.fillMaxSize())
            sqrt -> Text("√", style = TextStyle(brush = OpBrush, fontSize = fs * 1.2f, fontWeight = FontWeight.Bold, shadow = engraved))
            op >= 0 -> Text(opSymbol(op), style = TextStyle(brush = OpBrush, fontSize = fs * 1.35f, fontWeight = FontWeight.Bold, shadow = engraved))
            else -> Text(
                HiLoGame.value(card).toString(),
                style = TextStyle(
                    brush = Brush.linearGradient(Metals[HiLoGame.suit(card)]),
                    fontSize = if (HiLoGame.value(card) == 10) fs * .9f else fs * 1.05f,
                    fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Serif, shadow = engraved,
                ),
            )
        }
    }
}

/** Mặt sau bài úp: nền đen, hoa văn xoáy trắng mảnh, viền trắng và vòng tròn trắng ở giữa (như mặt sau bộ bài trong ảnh). */
@Composable
private fun CardBackFace(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        drawRect(Color.White)
        val m1 = w * .06f
        val inner = Size(w - 2 * m1, h - 2 * m1)
        drawRoundRect(Color(0xFF0C0C0E), Offset(m1, m1), inner, CornerRadius(w * .05f))
        val c = Offset(w / 2, h / 2)
        clipRect(m1, m1, w - m1, h - m1) {
            val r = h * .62f
            for (k in 0 until 30) rotate(k * 12f, c) {
                drawOval(Color.White.copy(alpha = .22f), Offset(c.x - w * .09f, c.y - r / 2), Size(w * .18f, r), style = Stroke(w * .01f))
            }
            for (k in 0 until 24) rotate(k * 15f + 7f, c) {
                drawOval(Color.White.copy(alpha = .13f), Offset(c.x - w * .2f, c.y - r * .36f), Size(w * .4f, r * .72f), style = Stroke(w * .008f))
            }
        }
        drawRoundRect(Color.White.copy(alpha = .35f), Offset(m1 + w * .04f, m1 + w * .04f), Size(inner.width - w * .08f, inner.height - w * .08f), CornerRadius(w * .04f), style = Stroke(w * .008f))
        val rr = w * .14f
        drawCircle(Color(0xFF0C0C0E), rr * 1.15f, c)
        drawCircle(Color.White, rr, c, style = Stroke(w * .04f))
        drawCircle(Color.White.copy(alpha = .5f), rr * .55f, c, style = Stroke(w * .012f))
    }
}

/** Marker chọn cửa: High = ô thoi đen số 20, Low = tròn trắng số 1, Swing = cả hai. */
@Composable
private fun SideMarker(side: Int, size: Dp, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (side != HiLoGame.SIDE_LOW) Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Box(Modifier.size(size * .72f).rotate(45f).clip(RoundedCornerShape(size * .12f)).background(Color(0xFF15131C)).border(1.dp, Color.White.copy(alpha = .5f), RoundedCornerShape(size * .12f)))
            Text("20", color = Color.White, fontSize = (size.value * .34f).sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
        }
        if (side != HiLoGame.SIDE_HIGH) Box(Modifier.size(size * .86f).clip(CircleShape).background(Color.White).border(1.dp, Color(0x33000000), CircleShape), contentAlignment = Alignment.Center) {
            Text("1", color = Color(0xFF15131C), fontSize = (size.value * .4f).sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
        }
    }
}

/** Chip casino: đĩa màu, 6 vạch trắng quanh mép, vòng trong nét đứt và mặt giữa. */
@Composable
private fun ChipDot(size: Dp, color: Color = Color(0xFFC62838)) {
    Canvas(Modifier.size(size)) {
        val r = this.size.minDimension / 2; val c = Offset(r, r)
        drawCircle(Color.Black.copy(alpha = .25f), r, c + Offset(0f, r * .08f))
        drawCircle(color, r * .96f, c)
        for (i in 0 until 6) rotate(i * 60f, c) {
            drawRect(Color.White, Offset(c.x - r * .13f, c.y - r * .96f), Size(r * .26f, r * .3f))
        }
        drawCircle(Color.White.copy(alpha = .9f), r * .62f, c, style = Stroke(r * .07f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(r * .22f, r * .14f))))
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = .75f), color), c, r * .5f), r * .5f, c)
        drawCircle(Color.White.copy(alpha = .25f), r * .96f, c, style = Stroke(r * .05f))
    }
}

// ─────────────────────────── bàn chơi (kiểu bàn poker) ───────────────────────────

private val Rail = Color(0xFF4A2D16)
private val RailHi = Color(0xFF8A5E3A)

/**
 * Bàn bài (làm lại 30/11 theo góp ý "bàn quá xấu, chữ to chữ nhỏ"): một mặt nỉ xanh có dải thông tin ở trên (pot, ván x/5,
 * vòng cược, đồng hồ) và lưới ghế đối thủ đều nhau (1 cột khi ≤ 3 đối thủ, 2 cột khi nhiều hơn; cuộn được nếu không đủ chỗ).
 * Mọi chữ trên ghế dùng chung 3 cỡ ([SeatName], [SeatValue], [SeatSmall]) để không lẫn lộn chữ to chữ nhỏ.
 * Bài của mình nằm ở khung lớn bên dưới.
 * Mọi composable con đều nhận và đọc [SessionViewModel.tick] để vẽ lại sau mỗi nước (đối tượng game không đổi tham chiếu).
 */
@Composable
fun HiLoBoardView(vm: SessionViewModel, info: GameInfo) {
    val tick = vm.tick
    val g = vm.game as? HiLoGame ?: return
    val me = if (vm.mode == Mode.LOCAL) g.turn else vm.mySide
    val act = vm.canAct
    val over = g.phase == HiLoPhase.OVER

    // chia bài: lượt của mình thì tự chia sau một nhịp ngắn
    LaunchedEffect(g.plies, act, g.phase) {
        if (act && g.phase == HiLoPhase.DEAL) { delay(900); if (vm.canAct && g.phase == HiLoPhase.DEAL) vm.playMove(HiLoGame.DEAL + Random.nextInt(1_000_000)) }
    }
    var seenHand by remember { mutableIntStateOf(0) }
    val sd = g.lastShowdown

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Table(vm, info, g, me, tick, Modifier.weight(1f).fillMaxWidth())
        MyHand(vm, info, g, me, tick)
        if (!over) ActionPanel(vm, info, g, me, act, tick)
    }
    if (sd != null && sd.hand != seenHand && sd.hand > 0) ShowdownDialog(vm, info, g, sd) { seenHand = sd.hand }
}

private val SeatName = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
private val SeatValue = androidx.compose.ui.text.TextStyle(color = Color(0xFFFFE08A), fontSize = 13.sp, fontWeight = FontWeight.Bold)
private val SeatSmall = androidx.compose.ui.text.TextStyle(color = Color.White.copy(alpha = .85f), fontSize = 11.sp, fontWeight = FontWeight.Medium)

@Composable
private fun Table(vm: SessionViewModel, info: GameInfo, g: HiLoGame, me: Int, tick: Int, modifier: Modifier) {
    @Suppress("UNUSED_EXPRESSION") tick
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.lift(shape, 6.dp).clip(shape)
            .woodGrain(7)
            .border(3.dp, Brush.verticalGradient(listOf(RailHi, Rail)), shape)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CenterBar(vm, g)
        val others = (1 until g.players).map { (me + it) % g.players }
        val cols = if (others.size <= 3) 1 else 2
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (row in others.chunked(cols)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (p in row) Seat(vm, info, g, p, tick, cols == 1, Modifier.weight(1f))
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Dải giữa bàn: pot, ván bài x/5 và ante, vòng cược, đồng hồ lượt. */
@Composable
private fun CenterBar(vm: SessionViewModel, g: HiLoGame) {
    val sh = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(sh).background(Color.Black.copy(alpha = .28f)).border(1.dp, Color.White.copy(alpha = .14f), sh).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ChipDot(20.dp)
        Text("${g.pot}", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Column(Modifier.weight(1f)) {
            val hand = g.hand.coerceIn(1, HiLoGame.MAX_HANDS)
            Text(stringResource(R.string.hl_hand, hand, HiLoGame.MAX_HANDS, HiLoGame.ante(hand)), style = SeatSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (g.phase == HiLoPhase.BET) Text(stringResource(R.string.hl_bet_round, g.betRound), style = SeatValue, maxLines = 1)
        }
        if (g.phase != HiLoPhase.OVER && vm.moveSeconds > 0) TurnClock(vm.turnSecondsLeft)
    }
}

@Composable
private fun statusText(g: HiLoGame, p: Int): String? = when {
    g.out[p] -> stringResource(R.string.hl_out)
    g.inHand[p] && g.folded[p] -> stringResource(R.string.hl_folded)
    g.inHand[p] && g.chips[p] == 0 && g.phase != HiLoPhase.DEAL -> stringResource(R.string.hl_allin)
    else -> null
}

/** Các dấu của một người: ô vuông nhỏ màu riêng từng dấu, ký hiệu trắng đậm. */
@Composable
private fun OpsRow(g: HiLoGame, p: Int, size: Dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        val items = g.ops[p].map { opSymbol(it) } + List(g.sqrtN[p]) { "√" }
        for (sym in items) Box(
            Modifier.size(size).clip(RoundedCornerShape(4.dp)).background(CardWhite).border(1.dp, CardFrame, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center,
        ) { Text(sym, color = OpRed, fontSize = (size.value * .7f).sp, fontWeight = FontWeight.Bold, maxLines = 1) }
    }
}

/** Huy hiệu người chơi: tròn màu ghế, chữ cái đầu tên; người chia bài có dấu D. */
@Composable
private fun Avatar(name: String, p: Int, dealer: Boolean, size: androidx.compose.ui.unit.Dp) {
    Box(Modifier.size(size)) {
        Box(
            Modifier.size(size).clip(CircleShape).background(Brush.radialGradient(listOf(playerColor(p).copy(alpha = .85f), playerColor(p))))
                .border(2.dp, Color.White.copy(alpha = .85f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text(name.take(1).uppercase(), color = Color.White, fontSize = (size.value * .45f).sp, fontWeight = FontWeight.Bold) }
        if (dealer) Box(
            Modifier.align(Alignment.BottomEnd).size(size * .45f).clip(CircleShape).background(Color.White).border(1.dp, Color(0x55000000), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text("D", color = Color(0xFF15131C), fontSize = (size.value * .25f).sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun Seat(vm: SessionViewModel, info: GameInfo, g: HiLoGame, p: Int, tick: Int, wide: Boolean, modifier: Modifier) {
    @Suppress("UNUSED_EXPRESSION") tick
    val turn = g.turn == p && g.phase != HiLoPhase.OVER
    val shape = RoundedCornerShape(14.dp)
    val faded = g.out[p] || (g.inHand[p] && g.folded[p])
    val name = seatName(vm, info, p)
    val cw = if (wide) 28.dp else 22.dp
    Column(
        modifier.alpha(if (faded) .5f else 1f).clip(shape).background(Color(0xD91C120A))
            .border(if (turn) 2.dp else 1.dp, if (turn) Color(0xFFFFD54F) else Color.White.copy(alpha = .16f), shape)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Avatar(name, p, g.dealer == p, 24.dp)
            Text(name, Modifier.weight(1f), style = SeatName, maxLines = 1, overflow = TextOverflow.Ellipsis)
            ChipDot(12.dp)
            Text("${g.chips[p]}", style = SeatValue, maxLines = 1)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (g.inHand[p] && g.nums[p].isNotEmpty()) {
                HlCard(0, cw, faceDown = true)
                for (c in g.openCards[p]) if (HiLoGame.isNumber(c)) HlCard(c, cw)
            }
            Spacer(Modifier.weight(1f))
            val bet = if (g.phase == HiLoPhase.BET) g.roundBet[p] else 0
            if (bet > 0) Row(
                Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = .4f)).padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) { ChipDot(11.dp); Text("$bet", style = SeatValue, maxLines = 1) }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (g.inHand[p] && g.nums[p].isNotEmpty()) OpsRow(g, p, if (wide) 20.dp else 16.dp)
            Text(statusText(g, p) ?: "", Modifier.weight(1f), style = SeatSmall.copy(color = Color(0xFFFFB4A8)), textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Bài của mình, thẻ to: tên + chip, thẻ úp (viền tím, thấy mặt số), thẻ ngửa, phép toán. Ẩn khi đang ghép biểu thức. */
@Composable
private fun MyHand(vm: SessionViewModel, info: GameInfo, g: HiLoGame, me: Int, tick: Int) {
    @Suppress("UNUSED_EXPRESSION") tick
    val shape = RoundedCornerShape(18.dp)
    val turn = g.turn == me && g.phase != HiLoPhase.OVER
    val name = seatName(vm, info, me)
    Column(
        Modifier.fillMaxWidth().clip(shape).woodGrain(11, Color(0xFF8E5C2C), Color(0xFF6B4423)).background(Color.Black.copy(alpha = .25f))
            .border(if (turn) 2.dp else 1.dp, if (turn) Color(0xFFFFD54F) else Color.White.copy(alpha = .16f), shape).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Avatar(name, me, g.dealer == me, 30.dp)
            Text(name, Modifier.weight(1f), style = SeatName.copy(fontSize = 15.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (g.phase == HiLoPhase.BET && g.roundBet[me] > 0) Text(stringResource(R.string.hl_in_pot, g.roundBet[me]), style = SeatSmall.copy(color = Color(0xFFCDB8FF), fontSize = 13.sp), maxLines = 1)
            statusText(g, me)?.let { Text(it, style = SeatSmall.copy(color = Color(0xFFFFB4A8), fontSize = 13.sp), maxLines = 1) }
            ChipDot(18.dp)
            Text("${g.chips[me]}", style = SeatValue.copy(fontSize = 16.sp), maxLines = 1)
        }
        if (g.inHand[me] && g.nums[me].isNotEmpty() && g.phase != HiLoPhase.BUILD) Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                HlCard(g.nums[me][0], 40.dp, Modifier.border(2.dp, Color(0xFFFFD54F), RoundedCornerShape(4.dp)))
                Text(stringResource(R.string.hl_hidden), style = SeatSmall.copy(color = Color(0xFFFFD54F)), maxLines = 1)
            }
            for (c in g.openCards[me]) if (HiLoGame.isNumber(c)) HlCard(c, 40.dp)
            Spacer(Modifier.width(6.dp))
            for (o in g.ops[me]) HlCard(0, 36.dp, op = o)
            repeat(g.sqrtN[me]) { HlCard(0, 36.dp, sqrt = true) }
        }
    }
}

// ─────────────────────────── thao tác theo pha ───────────────────────────

@Composable
private fun ActionPanel(vm: SessionViewModel, info: GameInfo, g: HiLoGame, me: Int, act: Boolean, tick: Int) {
    // mọi bảng thao tác nằm trên nền tối để chữ sáng luôn dễ đọc (nền màn hình sáng)
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Brush.verticalGradient(listOf(Color(0xFF2A2347), Color(0xFF17132B))))
            .border(1.dp, Color.White.copy(alpha = .14f), shape).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { ActionContent(vm, info, g, me, act, tick) }
}

@Composable
private fun ActionContent(vm: SessionViewModel, info: GameInfo, g: HiLoGame, me: Int, act: Boolean, tick: Int) {
    @Suppress("UNUSED_EXPRESSION") tick
    if (!act) {
        val who = seatName(vm, info, g.turn)
        Text(
            if (vm.botThinking) stringResource(R.string.thinking) else stringResource(R.string.hl_waiting, who),
            Modifier.fillMaxWidth().padding(vertical = 6.dp), color = Color.White.copy(alpha = .75f), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
        )
        return
    }
    when (g.phase) {
        HiLoPhase.DEAL -> GoldButton(stringResource(R.string.hl_deal), { vm.playMove(HiLoGame.DEAL + Random.nextInt(1_000_000)) }, Modifier.fillMaxWidth())
        HiLoPhase.DISCARD -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Prompt(stringResource(R.string.hl_discard_title))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                for (o in g.ops[me].filter { HiLoGame.discardable(it) }.distinct()) HlCard(0, 40.dp, op = o, onClick = { vm.playMove(HiLoGame.DISCARD + o) })
                Spacer(Modifier.weight(1f))
            }
        }
        HiLoPhase.BET -> BetPanel(vm, g, me, tick)
        HiLoPhase.DECLARE -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Prompt(stringResource(R.string.hl_declare_title))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // High: thẻ đen viền vàng; Low: thẻ trắng chữ đen; Swing: thẻ tím. Chữ to, tương phản rõ.
                for ((s, label) in listOf(HiLoGame.SIDE_HIGH to R.string.hl_high, HiLoGame.SIDE_LOW to R.string.hl_low, HiLoGame.SIDE_SWING to R.string.hl_swing)) {
                    val sh = RoundedCornerShape(16.dp)
                    val (bg, fg, edge) = when (s) {
                        HiLoGame.SIDE_HIGH -> Triple(Brush.verticalGradient(listOf(Color(0xFF2B2833), Color(0xFF0F0E14))), Color.White, Color(0xFFFFD54F))
                        HiLoGame.SIDE_LOW -> Triple(Brush.verticalGradient(listOf(Color.White, Color(0xFFEDE9F5))), Color(0xFF15131C), Color.White)
                        else -> Triple(Brush.verticalGradient(listOf(Color(0xFF8B6CFF), Color(0xFF5B3FA8))), Color.White, Color(0xFFCDB8FF))
                    }
                    Column(
                        Modifier.weight(1f).height(108.dp).lift(sh, 6.dp).clip(sh).background(bg).border(2.dp, edge, sh)
                            .clickable { vm.playMove(HiLoGame.DECLARE + s) }.padding(horizontal = 6.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        SideMarker(s, 44.dp)
                        Text(stringResource(label), color = fg, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
                    }
                }
            }
        }
        HiLoPhase.BUILD -> Builder(vm, g, me, tick)
        HiLoPhase.OVER -> {}
    }
}

@Composable
private fun Prompt(text: String) {
    Text(text, Modifier.fillMaxWidth(), color = Color(0xFFFFE08A), fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
}

@Composable
private fun BetPanel(vm: SessionViewModel, g: HiLoGame, me: Int, tick: Int) {
    @Suppress("UNUSED_EXPRESSION") tick
    val call = g.toCall(me)
    val room = g.raiseRoom(me)   // giới hạn bởi người ít chip nhất còn trong ván
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlineButton(stringResource(R.string.hl_fold), { vm.playMove(HiLoGame.FOLD) }, Modifier.weight(1f))
            GoldButton(
                if (call == 0) stringResource(R.string.hl_check) else stringResource(R.string.hl_call, minOf(call, g.chips[me])),
                { vm.playMove(HiLoGame.CALL) }, Modifier.weight(1.3f),
            )
        }
        if (g.canRaise(me)) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            val opts = listOf(1, 2, 5, 10).filter { it < room } + room
            for (r in opts.distinct()) {
                val sh = RoundedCornerShape(50)
                Text(
                    if (r == room && room == g.chips[me] - call) stringResource(R.string.hl_allin) else stringResource(R.string.hl_raise, r),
                    Modifier.weight(1f).clip(sh).background(Color(0xFF6A3FD0)).border(1.dp, Color.White.copy(alpha = .35f), sh)
                        .clickable { vm.playMove(HiLoGame.RAISE + r) }.padding(vertical = 8.dp),
                    color = Color.White, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 1,
                )
            }
        }
    }
}

/** Ghép biểu thức: chạm thẻ theo thứ tự số - phép - số - phép - số - phép - số; chạm √ rồi chạm số để đặt căn. */
@Composable
private fun Builder(vm: SessionViewModel, g: HiLoGame, me: Int, tick: Int) {
    @Suppress("UNUSED_EXPRESSION") tick
    val cards = g.cardsOf(me); val ops = g.opsOf(me); val k = g.sqrtN[me]
    val swing = g.side[me] == HiLoGame.SIDE_SWING
    var tab by remember(g.hand) { mutableIntStateOf(if (g.side[me] == HiLoGame.SIDE_LOW) 1 else 0) }
    // mỗi biểu thức: thứ tự số, thứ tự phép, căn theo vị trí
    val numOrder = remember(g.hand) { List(2) { mutableStateListOf<Int>() } }
    val opOrder = remember(g.hand) { List(2) { mutableStateListOf<Int>() } }
    val sq = remember(g.hand) { List(2) { mutableStateListOf<Boolean>() } }
    var sqrtArmed by remember(g.hand) { mutableStateOf(false) }

    fun codeOf(i: Int): Int {
        if (numOrder[i].size != 4 || opOrder[i].size != 3) return -1
        val pm = HiLoGame.PERM4.indexOfFirst { it.contentEquals(numOrder[i].toIntArray()) }
        val op = HiLoGame.PERM3.indexOfFirst { it.contentEquals(opOrder[i].toIntArray()) }
        var mask = 0; for (j in 0 until 4) if (sq[i].getOrElse(j) { false }) mask = mask or (1 shl j)
        return HiLoGame.code(pm, op, mask)
    }
    fun valueOf(i: Int): Double { val c = codeOf(i); return if (c < 0) Double.NaN else HiLoGame.valueOf(c, cards, ops, k) }
    val cur = tab
    val usedSqrt = sq[cur].count { it }
    val expectNum = numOrder[cur].size == opOrder[cur].size

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (swing) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((i, label) in listOf(0 to R.string.hl_build_high, 1 to R.string.hl_build_low)) {
                val sh = RoundedCornerShape(50); val on = tab == i
                Row(
                    Modifier.weight(1f).clip(sh).background(if (on) Color.White.copy(alpha = .22f) else Color.Transparent).border(1.dp, Color.White.copy(alpha = .3f), sh)
                        .clickable { tab = i; sqrtArmed = false }.padding(vertical = 5.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    SideMarker(if (i == 0) HiLoGame.SIDE_HIGH else HiLoGame.SIDE_LOW, 20.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(label), color = Color.White, style = MaterialTheme.typography.labelMedium)
                    if (codeOf(i) >= 0 && !valueOf(i).isNaN()) Text("  ✓", color = Color(0xFF8CF0B0), style = MaterialTheme.typography.labelMedium)
                }
            }
        } else Prompt(stringResource(if (g.side[me] == HiLoGame.SIDE_LOW) R.string.hl_build_low else R.string.hl_build_high))

        // dòng biểu thức đang ghép
        val sh = RoundedCornerShape(12.dp)
        Row(
            Modifier.fillMaxWidth().height(52.dp).clip(sh).background(Color.Black.copy(alpha = .25f)).padding(horizontal = 6.dp).horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            for (j in 0 until 7) {
                if (j % 2 == 0) {
                    val n = j / 2
                    if (n < numOrder[cur].size) {
                        if (sq[cur].getOrElse(n) { false }) HlCard(0, 22.dp, sqrt = true)
                        HlCard(cards[numOrder[cur][n]], 26.dp)
                    } else Slot()
                } else {
                    val o = j / 2
                    if (o < opOrder[cur].size) HlCard(0, 26.dp, op = ops[opOrder[cur][o]]) else Slot()
                }
            }
            val v = valueOf(cur)
            if (!v.isNaN()) {
                val target = if (cur == 0) HiLoGame.HIGH else HiLoGame.LOW
                Column(Modifier.padding(start = 6.dp)) {
                    Text("= ${fmtVal(v)}", color = Color(0xFFFFE08A), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.hl_off, fmtVal(abs(v - target))), color = Color(0xFFFFB4A8), fontSize = 10.sp)
                }
            } else if (codeOf(cur) >= 0) Text(stringResource(R.string.hl_invalid), Modifier.padding(start = 6.dp), color = Color(0xFFFFB4A8), style = MaterialTheme.typography.labelSmall)
        }

        // thẻ để chạm
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            for (i in 0 until 4) {
                val used = i in numOrder[cur]
                HlCard(cards[i], 32.dp, dim = used || !expectNum, onClick = if (used || !expectNum) null else ({
                    numOrder[cur].add(i); sq[cur].add(sqrtArmed && usedSqrt < k); sqrtArmed = false
                }))
            }
            Spacer(Modifier.width(4.dp))
            for (i in 0 until 3) {
                val used = i in opOrder[cur]
                HlCard(0, 32.dp, op = ops[i], dim = used || expectNum || numOrder[cur].size >= 4, onClick = if (used || expectNum || numOrder[cur].size >= 4) null else ({ opOrder[cur].add(i); Unit }))
            }
            if (k > 0) {
                Spacer(Modifier.width(4.dp))
                val left = k - usedSqrt
                Box {
                    HlCard(0, 32.dp, sqrt = true, selected = sqrtArmed, dim = left <= 0 || !expectNum, onClick = if (left <= 0 || !expectNum) null else ({ sqrtArmed = !sqrtArmed }))
                    Text("$left", Modifier.align(Alignment.TopEnd).size(14.dp).clip(CircleShape).background(pm.goldBright), color = Color.White, fontSize = 9.sp, textAlign = TextAlign.Center)
                }
            }
        }
        if (k > 0) Text(stringResource(R.string.hl_sqrt_hint, k), color = Color.White.copy(alpha = .6f), style = MaterialTheme.typography.labelSmall)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlineButton(stringResource(R.string.hl_undo), {
                if (opOrder[cur].size >= numOrder[cur].size && opOrder[cur].isNotEmpty() && opOrder[cur].size == numOrder[cur].size) opOrder[cur].removeAt(opOrder[cur].lastIndex)
                else if (numOrder[cur].isNotEmpty()) { numOrder[cur].removeAt(numOrder[cur].lastIndex); sq[cur].removeAt(sq[cur].lastIndex) }
                sqrtArmed = false
            }, Modifier.weight(1f))
            // bắt buộc dùng hết √ (mỗi √ một số): valueOf trả NaN nếu chưa dùng đủ
            val ready = if (swing) (0..1).all { codeOf(it) >= 0 && !valueOf(it).isNaN() && sq[it].count { s -> s } == k }
                else codeOf(cur) >= 0 && !valueOf(cur).isNaN() && usedSqrt == k
            GoldButton(stringResource(R.string.hl_submit), {
                val mv = if (swing) codeOf(0) * HiLoGame.CODES + codeOf(1) else codeOf(cur)
                vm.playMove(mv)
            }, Modifier.weight(1.4f), enabled = ready)
        }
    }
}

@Composable
private fun Slot() {
    Box(Modifier.size(26.dp, 36.dp).clip(RoundedCornerShape(4.dp)).border(1.dp, Color.White.copy(alpha = .3f), RoundedCornerShape(4.dp)))
}

// ─────────────────────────── kết quả ván bài ───────────────────────────

@Composable
private fun ShowdownDialog(vm: SessionViewModel, info: GameInfo, g: HiLoGame, sd: HiLoShowdown, onClose: () -> Unit) {
    val lines = buildList {
        for (p in 0 until g.players) {
            if (sd.payout[p] == 0 && (sd.folded[p] || g.out[p] && sd.sides[p] < 0)) continue
            add(p)
        }
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            Modifier.fillMaxWidth().clip(shape).background(Brush.verticalGradient(listOf(FeltTop, FeltBottom))).border(1.dp, Color.White.copy(alpha = .2f), shape).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.hl_result_title, sd.hand), color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (sd.uncontested) Text(stringResource(R.string.hl_uncontested), color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.bodyMedium)
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (p in lines) {
                    val won = sd.payout[p]
                    val sh = RoundedCornerShape(14.dp)
                    Column(
                        Modifier.fillMaxWidth().clip(sh).background(if (won > 0) Color(0x3328C76F) else Color.White.copy(alpha = .06f)).padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(playerColor(p)))
                            Text(seatName(vm, info, p), Modifier.weight(1f), color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (sd.sides[p] >= 0 && !sd.uncontested) SideMarker(sd.sides[p], 22.dp)
                            if (won > 0) Text(stringResource(R.string.hl_won, won), color = Color(0xFF8CF0B0), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        when {
                            sd.uncontested -> {}
                            sd.folded[p] -> Text(stringResource(R.string.hl_folded), color = Color.White.copy(alpha = .6f), style = MaterialTheme.typography.labelSmall)
                            sd.failed[p] || sd.exprs[p] < 0 -> Text(stringResource(R.string.hl_failed), color = Color(0xFFFFB4A8), style = MaterialTheme.typography.labelSmall)
                            else -> {
                                val c = sd.nums[p]; val o = sd.ops[p]
                                val hi = if (sd.sides[p] == HiLoGame.SIDE_SWING) sd.exprs[p] / HiLoGame.CODES else sd.exprs[p]
                                val lo = if (sd.sides[p] == HiLoGame.SIDE_SWING) sd.exprs[p] % HiLoGame.CODES else sd.exprs[p]
                                if (sd.sides[p] != HiLoGame.SIDE_LOW) ExprLine(exprText(hi, c, o), sd.high[p], HiLoGame.HIGH, p == sd.highWinner)
                                if (sd.sides[p] != HiLoGame.SIDE_HIGH) ExprLine(exprText(lo, c, o), sd.low[p], HiLoGame.LOW, p == sd.lowWinner)
                            }
                        }
                    }
                }
            }
            GoldButton(stringResource(R.string.hl_continue), onClose, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ExprLine(text: String, v: Double, target: Double, best: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), color = Color.White, fontFamily = FontFamily.Serif, style = MaterialTheme.typography.bodyMedium)
        Text("= ${fmtVal(v)}", color = if (best) Color(0xFFFFE08A) else Color(0xFFCDB8FF), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
        if (!v.isNaN()) Text(" (${fmtVal(abs(v - target))})", color = Color(0xFFFFB4A8), style = MaterialTheme.typography.labelSmall)
    }
}

// ─────────────────────────── hình đại diện game ───────────────────────────

/** Ảnh game: thẻ "20" ô thoi đen và thẻ "1" tròn trắng trên hai lá bài. */
fun DrawScope.drawHiLoArt(ox: Float, oy: Float, s: Float) {
    fun card(x: Float, y: Float, rot: Float) {
        val w = s * .34f; val h = s * .48f
        val c = Offset(ox + x, oy + y)
        rotate(rot, c) {
            drawRoundRect(Color.Black.copy(alpha = .18f), Offset(c.x - w / 2 + s * .02f, c.y - h / 2 + s * .03f), Size(w, h), CornerRadius(s * .05f))
            drawRoundRect(Color.White, Offset(c.x - w / 2, c.y - h / 2), Size(w, h), CornerRadius(s * .05f))
            drawRoundRect(Color(0x22000000), Offset(c.x - w / 2, c.y - h / 2), Size(w, h), CornerRadius(s * .05f), style = Stroke(s * .012f))
        }
    }
    card(s * .34f, s * .5f, -12f); card(s * .66f, s * .5f, 12f)
    // ô thoi đen (20)
    val d = Offset(ox + s * .34f, oy + s * .5f); val r = s * .12f
    val path = androidx.compose.ui.graphics.Path().apply { moveTo(d.x, d.y - r); lineTo(d.x + r, d.y); lineTo(d.x, d.y + r); lineTo(d.x - r, d.y); close() }
    drawPath(path, Color(0xFF15131C))
    // tròn trắng viền (1)
    drawCircle(Color(0xFFF1EEF6), s * .105f, Offset(ox + s * .66f, oy + s * .5f))
    drawCircle(Color(0xFF15131C), s * .105f, Offset(ox + s * .66f, oy + s * .5f), style = Stroke(s * .02f))
    drawCircle(Color(0xFF6A3FD0), s * .03f, Offset(ox + s * .66f, oy + s * .5f))
    drawCircle(Color.White, s * .03f, d)
}
