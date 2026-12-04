package com.fws.playmind.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fws.playmind.PlayMindApp
import com.fws.playmind.R
import com.fws.playmind.core.ChessGame
import com.fws.playmind.core.Outcome
import com.fws.playmind.data.Plan
import com.fws.playmind.match.Notice
import com.fws.playmind.match.SessionViewModel
import com.fws.playmind.ui.chess3d.Chess3DBoard
import com.fws.playmind.ui.chess3d.Chess3DState
import kotlin.math.abs

/** Bàn 3D chỉ dùng được khi có gói tháng / năm và người dùng đã bật. */
fun chess3dOn(app: PlayMindApp) = app.prefs.chess3d && app.wallet.currentPlan() != Plan.NONE

/** Bàn cờ vua 3D trong ván: cùng luật chạm như bàn 2D (chạm quân rồi chạm ô đích), kéo để xoay bàn. */
@Composable
fun Chess3DGameView(vm: SessionViewModel, modifier: Modifier = Modifier) {
    val g = vm.game as? ChessGame ?: return
    val tick = vm.tick
    val flip = vm.mySide == 1
    var sel by remember { mutableIntStateOf(-1) }
    var promo by remember { mutableStateOf<List<Int>?>(null) }
    LaunchedEffect(tick) { sel = -1; promo = null }
    val legal = remember(tick) { g.legalMoves() }
    val targets = if (sel >= 0) legal.filter { ChessGame.fromSq(it) == sel }.map { ChessGame.toSq(it) } else emptyList()
    val state = remember(tick, sel, flip) {
        val pawnSel = sel >= 0 && abs(g.board[sel]) == ChessGame.P
        val caps = targets.filter { t -> g.board[t] != 0 || (pawnSel && (t and 7) != (sel and 7)) }
        val last = g.lastMove
        Chess3DState(
            board = g.board.copyOf(), flip = flip, selected = sel,
            targets = targets.filter { it !in caps }.toIntArray(), captures = caps.toIntArray(),
            lastFrom = if (last >= 0) ChessGame.fromSq(last) else -1, lastTo = if (last >= 0) ChessGame.toSq(last) else -1,
            checkSq = if (g.result == Outcome.ONGOING && g.inCheck()) g.kingSquare(g.side) else -1,
            moveSeq = tick,
        )
    }
    Chess3DBoard(state, onTap = { sq ->
        if (!vm.myTurn) return@Chess3DBoard
        if (sel >= 0 && sq in targets) {
            val ms = legal.filter { ChessGame.fromSq(it) == sel && ChessGame.toSq(it) == sq }
            if (ms.size > 1) promo = ms else vm.playMove(ms[0])
            sel = -1
        } else {
            val p = g.board[sq]
            sel = if (p != 0 && (p > 0) == (vm.actingSide == 0) && legal.any { ChessGame.fromSq(it) == sq }) sq else -1
        }
    }, modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)))
    promo?.let { list ->
        AlertDialog(
            onDismissRequest = { promo = null },
            shape = RoundedCornerShape(28.dp), tonalElevation = 0.dp,
            containerColor = pm.surface,
            confirmButton = {},
            text = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    for (pr in intArrayOf(ChessGame.Q, ChessGame.R, ChessGame.B, ChessGame.N)) {
                        val mv = list.firstOrNull { ChessGame.promoOf(it) == pr } ?: continue
                        PieceChoice(pr, vm.actingSide == 0) { promo = null; vm.playMove(mv) }
                    }
                }
            },
        )
    }
}

/** Thẻ "Bàn cờ 3D" ở sảnh cờ vua: xem trước bàn 3D tự quay (ai cũng xem được) và công tắc bật (cần gói). */
@Composable
fun Board3DCard(app: PlayMindApp, vm: SessionViewModel) {
    val locked = app.wallet.currentPlan() == Plan.NONE
    var on by remember { mutableStateOf(app.prefs.chess3d) }
    val preview = remember { Chess3DState(ChessGame().board.copyOf(), false) }
    val shape = RoundedCornerShape(24.dp)
    fun toggle() { if (locked) vm.notice = Notice.BOARD3D_LOCKED else { on = !on; app.prefs.chess3d = on } }
    Column(
        Modifier.fillMaxWidth().lift(shape, 10.dp).clip(shape).background(cardBrush()).border(1.dp, hairline(), shape),
    ) {
        Box(Modifier.fillMaxWidth().height(210.dp)) {
            Chess3DBoard(preview, onTap = null, modifier = Modifier.fillMaxSize(), autoRotate = true)
        }
        Row(
            Modifier.fillMaxWidth().clickable { toggle() }.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(if (locked) Ic.Lock else Ic.Cube, null, Modifier.size(20.dp), tint = pm.gold)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.board_3d), style = MaterialTheme.typography.titleSmall, color = pm.ink)
                Text(stringResource(if (locked) R.string.board_3d_plan else R.string.board_3d_desc), style = MaterialTheme.typography.bodySmall, color = pm.inkSoft)
            }
            Switch(
                on && !locked, { toggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = pm.surface, checkedTrackColor = pm.gold, checkedBorderColor = pm.gold,
                    uncheckedThumbColor = pm.inkSoft, uncheckedTrackColor = pm.surfaceHigh, uncheckedBorderColor = pm.outline,
                ),
            )
        }
    }
}
