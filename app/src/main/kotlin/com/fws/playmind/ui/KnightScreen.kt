package com.fws.playmind.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fws.playmind.PlayMindApp
import com.fws.playmind.R
import com.fws.playmind.catalog.Catalog
import com.fws.playmind.catalog.GameInfo
import com.fws.playmind.core.KnightTourGame
import com.fws.playmind.match.Notice
import com.fws.playmind.match.Phase
import com.fws.playmind.match.SessionViewModel
import com.fws.playmind.ui.chess3d.Knight3DBoard
import com.fws.playmind.ui.chess3d.Knight3DState

private val KtWhite = Color(0xFFF7F5F0)      // ô chưa đi
private val KtLine = Color(0xFFCFC8BA)       // đường kẻ ô
private val KtRed = Color(0xFFD12E2E)        // ô mã đã đi qua
private val KtRedDeep = Color(0xFF9E1C1C)    // ô mã đang đứng
private val KtTarget = Color(0xFF2F7FD8)     // chấm ô đi tới được
private val KtHint = Color(0xFF1E8C4E)       // ô gợi ý

private fun ktClock(sec: Int) = if (sec >= 3600) "%d:%02d:%02d".format(sec / 3600, sec / 60 % 60, sec % 60) else "%d:%02d".format(sec / 60, sec % 60)

/**
 * Màn hình Mã đi tuần (mỗi ngày một đề): bàn 8x8 ô trắng, ô mã đã đi chuyển đỏ kèm số thứ tự, chấm xanh ở các ô
 * đi tới được. Đi lại / làm lại không giới hạn; Mẹo (gói tháng / năm); Gợi ý nước đi (gói năm, 3 lần mỗi ngày).
 * Bàn 3D (ô kính, gói tháng / năm) đổi qua lại với 2D bằng nút trên thanh tiêu đề.
 */
@Composable
fun KnightScreen(app: PlayMindApp, vm: SessionViewModel, info: GameInfo, onExit: () -> Unit) {
    DisposableEffect(Unit) { app.audio.calm = true; onDispose { app.audio.calm = false } }
    val g = vm.knight
    val tick = vm.knightTick
    val over = vm.phase == Phase.OVER
    var tips by remember { mutableStateOf(false) }
    // thoát giữa chừng không mất gì: đường đi được lưu, vào lại đi tiếp trong ngày
    BackHandler { onExit() }

    Column(Modifier.fillMaxSize()) {
        var board3d by remember { mutableStateOf(app.prefs.board3d(Catalog.KNIGHT_ID)) }
        val planOk = app.wallet.currentPlan() != com.fws.playmind.data.Plan.NONE
        TopBar(stringResource(info.name), onExit) {
            // đổi bàn 2D / 3D ngay khi đang giải (3D cần gói tháng / năm)
            PmIconButton(if (planOk) Ic.Cube else Ic.Lock, stringResource(R.string.board_3d), {
                if (!planOk) vm.notice = Notice.BOARD3D_LOCKED
                else { board3d = !board3d; app.prefs.setBoard3d(Catalog.KNIGHT_ID, board3d) }
            }, tint = if (board3d && planOk) pm.gold else pm.inkSoft)
        }
        if (g == null) { Spacer(Modifier.weight(1f)); return@Column }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            KtChip { Icon(Ic.Hourglass, null, Modifier.size(16.dp), tint = pm.gold); Text(ktClock(vm.knightSeconds), style = MaterialTheme.typography.titleSmall, color = pm.ink) }
            KtChip { Icon(Ic.Target, null, Modifier.size(16.dp), tint = pm.gold); Text("${g.steps}/${KnightTourGame.CELLS}", style = MaterialTheme.typography.titleSmall, color = pm.ink) }
        }
        val use3d = board3d && planOk
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            val side = if (maxWidth < maxHeight - 150.dp) maxWidth else (maxHeight - 150.dp).coerceAtLeast(200.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val targets = remember(tick) { if (g.solved) IntArray(0) else g.moves().toIntArray() }
                val onTap: (Int) -> Unit = { sq -> if (sq in targets) vm.knightEdit { it.play(sq) } }
                val board2d: @Composable () -> Unit = { KnightBoard(g, targets, vm.knightHintSq, tick, side, onTap) }
                if (use3d) {
                    val st = remember(tick, vm.knightHintSq) { Knight3DState(g.order.copyOf(), g.knight, targets, vm.knightHintSq, g.steps) }
                    Box(Modifier.size(side)) { Knight3DBoard(st, onTap, Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)), fallback = board2d) }
                } else board2d()
                Text(
                    stringResource(if (g.stuck) R.string.kn_stuck else R.string.kn_how),
                    style = MaterialTheme.typography.bodySmall, color = if (g.stuck) KtRed else pm.inkSoft, textAlign = TextAlign.Center,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolButton(Ic.Undo, stringResource(R.string.kn_undo), { vm.knightEdit { it.undo() } }, Modifier.weight(1f), enabled = !over && g.steps > 1)
                    ToolButton(Ic.Refresh, stringResource(R.string.kn_reset), { vm.knightEdit { it.steps > 1 && run { it.reset(); true } } }, Modifier.weight(1f), enabled = !over && g.steps > 1)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val tipsOk = vm.knightTipsAllowed()
                    ToolButton(if (tipsOk) Ic.Book else Ic.Lock, stringResource(R.string.kn_tips), { if (tipsOk) tips = true else vm.notice = Notice.KN_TIPS_LOCKED }, Modifier.weight(1f))
                    val allowance = vm.knightHintAllowance()
                    ToolButton(
                        if (allowance > 0) Ic.Bulb else Ic.Lock,
                        if (allowance > 0) stringResource(R.string.kn_hint_n, vm.knightHintsLeft()) else stringResource(R.string.kn_hint),
                        { vm.knightHint() }, Modifier.weight(1f), enabled = !over && !vm.knightHintBusy,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }

    if (tips) SimpleDialog(stringResource(R.string.kn_tips), stringResource(R.string.kn_tips_text), stringResource(R.string.ok), { tips = false })

    if (over && g != null) {
        val reward = vm.reward
        PmDialog(
            title = stringResource(R.string.kn_won),
            text = stringResource(R.string.kn_won_text, ktClock(vm.knightSeconds), g.hintsUsed),
            confirm = stringResource(R.string.back_to_lobby), onConfirm = onExit,
            tone = DialogTone.GEM, icon = Ic.Trophy,
            body = {
                if (reward != null && reward.diamonds > 0) {
                    Row(
                        Modifier.clip(RoundedCornerShape(50)).background(pm.surfaceHigh).border(1.dp, pm.goldBright.copy(alpha = .7f), RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GemMark(20.dp)
                        Text(pluralStringResource(R.plurals.reward_diamonds, reward.diamonds, reward.diamonds), style = MaterialTheme.typography.titleMedium, color = pm.ink)
                    }
                    if (reward.bonus > 0) Text(pluralStringResource(R.plurals.streak_bonus, reward.bonus, reward.bonus), style = MaterialTheme.typography.labelMedium, color = pm.gold)
                }
            },
        )
    }
}

@Composable
private fun KtChip(content: @Composable () -> Unit) {
    val chip = RoundedCornerShape(50)
    Row(
        Modifier.lift(chip, 6.dp).clip(chip).background(cardBrush()).border(1.dp, hairline(), chip).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}

/** Bàn 2D: khung gỗ tối, 64 ô trắng; ô đã đi đỏ kèm số thứ tự, ô mã đứng đỏ đậm có quân mã đen, chấm xanh ở ô đi tới được. */
@Composable
private fun KnightBoard(g: KnightTourGame, targets: IntArray, hint: Int, tick: Int, side: Dp, onTap: (Int) -> Unit) {
    val tm = rememberTextMeasurer()
    val n = KnightTourGame.N
    Canvas(
        Modifier.size(side).clip(RoundedCornerShape(16.dp)).pointerInput(tick) {
            detectTapGestures { off ->
                val m = size.width * .035f; val c = (size.width - 2 * m) / n
                val col = ((off.x - m) / c).toInt(); val row = ((off.y - m) / c).toInt()
                if (off.x >= m && off.y >= m && col in 0 until n && row in 0 until n) onTap(row * n + col)
            }
        },
    ) {
        @Suppress("UNUSED_VARIABLE") val dep = tick
        val w = size.width
        val m = w * .035f; val c = (w - 2 * m) / n
        drawRect(Brush.linearGradient(listOf(Color(0xFF2B2B33), Color(0xFF15151B)), Offset.Zero, Offset(w, w)))
        drawRoundRect(Brush.linearGradient(listOf(Lux.goldHi, Color(0xFF8C6A2E), Lux.goldHi), Offset.Zero, Offset(w, w)), Offset(m * .5f, m * .5f), Size(w - m, w - m), CornerRadius(w * .02f), style = Stroke(w * .004f))
        val knight = g.knight
        for (i in 0 until n * n) {
            val tl = Offset(m + (i % n) * c, m + (i / n) * c)
            val o = g.order[i]
            drawRect(if (i == knight) KtRedDeep else if (o > 0) KtRed else KtWhite, tl, Size(c, c))
            drawRect(KtLine, tl, Size(c, c), style = Stroke(c * .02f))
            if (o > 0 && i != knight) {
                val layout = tm.measure(o.toString(), TextStyle(fontSize = (c * .34f).toSp(), fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = .92f), fontFamily = BodyFont))
                drawText(layout, topLeft = Offset(tl.x + (c - layout.size.width) / 2f, tl.y + (c - layout.size.height) / 2f))
            }
        }
        for (t in targets) {
            val ctr = Offset(m + (t % n + .5f) * c, m + (t / n + .5f) * c)
            drawCircle(KtTarget.copy(alpha = .85f), c * .14f, ctr)
        }
        if (hint >= 0) {
            val tl = Offset(m + (hint % n) * c, m + (hint / n) * c)
            drawRect(KtHint.copy(alpha = .25f), tl, Size(c, c))
            drawRect(KtHint, tl + Offset(c * .05f, c * .05f), Size(c * .9f, c * .9f), style = Stroke(c * .09f))
        }
        if (knight >= 0) drawChessPiece(2, false, Offset(m + (knight % n) * c, m + (knight / n) * c), c)
    }
}
