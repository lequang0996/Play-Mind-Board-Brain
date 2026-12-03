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
 * Thống kê (gói tháng / năm): tổng số ván, thắng / thua / hòa, tỉ lệ thắng, chuỗi điểm danh,
 * rồi từng game (thắng / thua / hòa, thanh tỉ lệ, chuỗi thắng hiện tại, cấp đã mở). Dữ liệu lấy từ ví (WalletState.stats).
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
                for ((g, s) in rows) GameStatRow(app, g, s, wallet.winStreak[g.id] ?: 0) { onOpenGame(g) }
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

@Composable
private fun GameStatRow(app: PlayMindApp, g: GameInfo, s: List<Int>, streak: Int, onClick: () -> Unit) {
    val w = s.getOrElse(0) { 0 }; val l = s.getOrElse(1) { 0 }; val d = s.getOrElse(2) { 0 }; val total = w + l + d
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().lift(shape, 6.dp).clip(shape).background(cardBrush()).border(1.dp, hairline(), shape).clickable(onClick = onClick).padding(12.dp),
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
                if (streak > 0) add(stringResource(R.string.stats_streak_n, streak))
                if (hasLevels(g)) add(stringResource(R.string.stats_level, levelName(app.prefs.unlockedLevel(g.id))))
            }
            if (extra.isNotEmpty()) Text(extra.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = pm.inkSoft.copy(alpha = .85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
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
