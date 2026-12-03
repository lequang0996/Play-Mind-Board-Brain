package com.fws.playmind.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fws.playmind.PlayMindApp
import com.fws.playmind.R
import com.fws.playmind.catalog.Catalog
import com.fws.playmind.catalog.GameInfo
import com.fws.playmind.catalog.GameKind

private val WinColor = Color(0xFF2E9E5B)
private val LossColor = Color(0xFFE5483D)
private val DrawColor = Color(0xFF8C93A3)

/** Game có 7 cấp (đấu máy, Lục giác trí nhớ, Xếp hình 7 mảnh): hiện cấp cao nhất đã mở. */
private fun hasLevels(g: GameInfo) = g.kind == GameKind.DUEL || g.id == Catalog.HEXAGON_ID || g.id == Catalog.TANGRAM_ID

/**
 * Thống kê (gói tháng / năm): tổng số ván, thắng / thua / hòa, tỉ lệ thắng, tổng thời gian chơi, chuỗi điểm danh,
 * rồi từng game (thắng / thua / hòa, thời gian chơi, chuỗi thắng, cấp đã mở); chạm để mở bảng theo từng cấp (thắng / thua / hòa / thời gian). Dữ liệu lấy từ ví (WalletState.stats).
 */
@Composable
fun StatsScreen(app: PlayMindApp, onBack: () -> Unit, onOpenGame: (GameInfo) -> Unit) {
    val wallet by app.wallet.state.collectAsState()
    val rows = Catalog.games.mapNotNull { g -> wallet.stats[g.id]?.takeIf { it.sum() > 0 }?.let { g to it } }
        .sortedByDescending { it.second.sum() }
    val w = rows.sumOf { it.second.getOrElse(0) { 0 } }
    val l = rows.sumOf { it.second.getOrElse(1) { 0 } }
    val d = rows.sumOf { it.second.getOrElse(2) { 0 } }
    val total = w + l + d
    val allMs = wallet.detail.values.sumOf { it.getOrElse(3) { 0L } }
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.stats), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // ── Tổng quan ──
            SurfaceCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.stats_played), style = MaterialTheme.typography.labelMedium, color = pm.inkSoft)
                            Text("$total", style = MaterialTheme.typography.headlineLarge, color = pm.ink)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(stringResource(R.string.stats_winrate), style = MaterialTheme.typography.labelMedium, color = pm.inkSoft)
                            Text(if (total > 0) "${w * 100 / total}%" else "–", style = MaterialTheme.typography.headlineLarge, color = pm.gold)
                        }
                    }
                    WldBar(w, l, d)
                    Row(Modifier.fillMaxWidth()) {
                        StatCell(stringResource(R.string.stats_wins), w, WinColor, Modifier.weight(1f))
                        StatCell(stringResource(R.string.stats_losses), l, LossColor, Modifier.weight(1f))
                        StatCell(stringResource(R.string.stats_draws), d, DrawColor, Modifier.weight(1f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Ic.Hourglass, null, Modifier.size(16.dp), tint = pm.gold)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.stats_time_total, durText(allMs)), style = MaterialTheme.typography.bodySmall, color = pm.inkSoft)
                    }
                    if (!app.wallet.noDiamonds() && wallet.streakDays > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Ic.Flame, null, Modifier.size(16.dp), tint = pm.gold)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.stats_checkin_n, wallet.streakDays), style = MaterialTheme.typography.bodySmall, color = pm.inkSoft)
                    }
                }
            }
            if (rows.isEmpty()) {
                Text(stringResource(R.string.stats_empty), Modifier.fillMaxWidth().padding(top = 24.dp), style = MaterialTheme.typography.bodyMedium, color = pm.inkSoft, textAlign = TextAlign.Center)
            } else {
                SectionTitle(stringResource(R.string.stats_by_game))
                for ((g, s) in rows) GameStatRow(app, g, s, levelRows(wallet.detail, g.id), wallet.winStreak[g.id] ?: 0) { onOpenGame(g) }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun StatCell(label: String, n: Int, color: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$n", style = MaterialTheme.typography.titleLarge, color = color)
        Text(label, style = MaterialTheme.typography.labelMedium, color = pm.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Thanh tỉ lệ thắng / hòa / thua. */
@Composable
private fun WldBar(w: Int, l: Int, d: Int) {
    val shape = RoundedCornerShape(50)
    Row(Modifier.fillMaxWidth().height(8.dp).clip(shape).background(pm.outline.copy(alpha = .5f))) {
        if (w > 0) Box(Modifier.weight(w.toFloat()).fillMaxSize().background(WinColor))
        if (d > 0) Box(Modifier.weight(d.toFloat()).fillMaxSize().background(DrawColor))
        if (l > 0) Box(Modifier.weight(l.toFloat()).fillMaxSize().background(LossColor))
    }
}

/** Một dòng thống kê theo cấp: [level] 0-6 = cấp máy, -2 = với bạn bè, -1 = không chia cấp, -9 = ván cũ chưa ghi cấp. */
private data class LevelRow(val level: Int, val w: Long, val l: Long, val d: Long, val ms: Long)

/** Các dòng theo cấp của một game (cấp Dễ → Siêu việt, rồi với bạn bè, không chia cấp). */
private fun levelRows(detail: Map<String, List<Long>>, gameId: String): List<LevelRow> =
    detail.mapNotNull { (k, v) ->
        val cut = k.lastIndexOf('|')
        if (cut < 0 || k.substring(0, cut) != gameId) null
        else LevelRow(k.substring(cut + 1).toIntOrNull() ?: -1, v.getOrElse(0) { 0 }, v.getOrElse(1) { 0 }, v.getOrElse(2) { 0 }, v.getOrElse(3) { 0 })
    }.sortedBy { if (it.level >= 0) it.level else 100 - it.level }

/** Thời lượng dạng "1 giờ 5 phút" / "12 phút" / "40 giây". */
@Composable
private fun durText(ms: Long): String {
    val s = ms / 1000; val h = s / 3600; val m = (s % 3600) / 60
    return when {
        h > 0 -> stringResource(R.string.dur_hm, h.toInt(), m.toInt())
        m > 0 -> stringResource(R.string.dur_m, m.toInt())
        else -> stringResource(R.string.dur_s, s.toInt())
    }
}

/** Thời lượng gọn cho cột bảng: "0:45", "12:05", "1:02:33". */
private fun clock(ms: Long): String {
    val s = ms / 1000; val h = s / 3600; val m = (s % 3600) / 60; val ss = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, ss) else "%d:%02d".format(m, ss)
}

@Composable
private fun GameStatRow(app: PlayMindApp, g: GameInfo, s: List<Int>, levels: List<LevelRow>, streak: Int, onPlay: () -> Unit) {
    val w = s.getOrElse(0) { 0 }; val l = s.getOrElse(1) { 0 }; val d = s.getOrElse(2) { 0 }; val total = w + l + d
    val gameMs = levels.sumOf { it.ms }
    // ván chơi trước bản có thống kê theo cấp: chỉ biết tổng thắng / thua / hòa
    val oldW = w - levels.sumOf { it.w }; val oldL = l - levels.sumOf { it.l }; val oldD = d - levels.sumOf { it.d }
    val rows = if (oldW + oldL + oldD > 0) levels + LevelRow(-9, oldW.coerceAtLeast(0), oldL.coerceAtLeast(0), oldD.coerceAtLeast(0), 0) else levels
    var open by rememberSaveable(g.id) { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().lift(shape, 6.dp).clip(shape).background(cardBrush()).border(1.dp, hairline(), shape)) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(g.topic.color.copy(alpha = .18f)), contentAlignment = Alignment.Center) {
                GameArt(g.id, Modifier.size(46.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(g.name), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = pm.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${w * 100 / total}%", style = MaterialTheme.typography.titleSmall, color = pm.gold)
                }
                WldBar(w, l, d)
                Text(
                    "${stringResource(R.string.stats_wins)} $w · ${stringResource(R.string.stats_losses)} $l · ${stringResource(R.string.stats_draws)} $d",
                    style = MaterialTheme.typography.labelMedium, color = pm.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                val extra = buildList {
                    add(stringResource(R.string.stats_time_game, durText(gameMs)))
                    if (streak > 0) add(stringResource(R.string.stats_streak_n, streak))
                    if (hasLevels(g)) add(stringResource(R.string.stats_level, levelName(app.prefs.unlockedLevel(g.id))))
                }
                Text(extra.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = pm.inkSoft.copy(alpha = .85f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(Ic.Chevron, null, Modifier.size(18.dp).rotate(if (open) 270f else 90f), tint = pm.inkSoft)
        }
        if (open) Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // bảng: cấp | thắng | thua | hòa | thời gian
            TableRow(stringResource(R.string.stats_col_level), stringResource(R.string.stats_wins), stringResource(R.string.stats_losses), stringResource(R.string.stats_draws), stringResource(R.string.stats_col_time), header = true)
            for (r in rows) {
                val name = when {
                    r.level in 0..6 -> levelName(r.level)
                    r.level == -2 -> stringResource(R.string.stats_vs_friends)
                    r.level == -9 -> stringResource(R.string.stats_unrecorded)
                    else -> stringResource(R.string.stats_no_level)
                }
                TableRow(name, "${r.w}", "${r.l}", "${r.d}", if (r.level == -9) "–" else clock(r.ms))
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(pm.outline.copy(alpha = .6f)))
            TableRow(stringResource(R.string.stats_total), "$w", "$l", "$d", clock(gameMs), header = true)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    stringResource(R.string.stats_play), Modifier.clip(RoundedCornerShape(50)).background(pm.gold.copy(alpha = .16f)).clickable(onClick = onPlay).padding(horizontal = 16.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge, color = pm.gold,
                )
            }
        }
    }
}

@Composable
private fun TableRow(name: String, w: String, l: String, d: String, time: String, header: Boolean = false) {
    val st = if (header) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall
    val c = if (header) pm.inkSoft else pm.ink
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(2.2f), style = st, color = c, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(w, Modifier.weight(1f), style = st, color = if (header) c else WinColor, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(l, Modifier.weight(1f), style = st, color = if (header) c else LossColor, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(d, Modifier.weight(1f), style = st, color = if (header) c else DrawColor, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(time, Modifier.weight(1.6f), style = st, color = c, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Danh sách game yêu thích (gói tháng / năm), mở từ menu trang chủ. */
@Composable
fun FavoritesScreen(app: PlayMindApp, onBack: () -> Unit, onOpenGame: (GameInfo) -> Unit) {
    val favs = app.prefs.favorites
    val games = Catalog.games.filter { it.id in favs }
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.favorites), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (games.isEmpty()) {
                Icon(Ic.Heart, null, Modifier.padding(top = 40.dp).size(44.dp).align(Alignment.CenterHorizontally), tint = LossColor.copy(alpha = .6f))
                Text(stringResource(R.string.fav_empty), Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, color = pm.inkSoft, textAlign = TextAlign.Center)
            }
            for (g in games) {
                val shape = RoundedCornerShape(18.dp)
                Row(
                    Modifier.fillMaxWidth().lift(shape, 6.dp).clip(shape).background(cardBrush()).border(1.dp, hairline(), shape).clickable { onOpenGame(g) }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(g.topic.color.copy(alpha = .18f)), contentAlignment = Alignment.Center) {
                        GameArt(g.id, Modifier.size(50.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(g.name), style = MaterialTheme.typography.titleSmall, color = pm.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(stringResource(g.topic.title), style = MaterialTheme.typography.labelMedium, color = pm.inkSoft, maxLines = 1)
                    }
                    Icon(Ic.Chevron, null, Modifier.size(18.dp), tint = pm.inkSoft)
                }
            }
        }
    }
}
