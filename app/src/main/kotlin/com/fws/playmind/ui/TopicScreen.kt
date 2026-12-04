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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fws.playmind.PlayMindApp
import com.fws.playmind.R
import com.fws.playmind.catalog.Catalog
import com.fws.playmind.catalog.GameInfo
import com.fws.playmind.catalog.Tag
import com.fws.playmind.catalog.Topic

/**
 * Màn "Xem thêm" của một chủ đề: chỉ hiển thị game của chủ đề đó, xếp theo độ phổ biến tăng dần (game độc lạ lên trước,
 * [GameInfo.popularity]). Hàng thẻ ở trên (nội dung + thời lượng): chọn một thẻ thì game có thẻ đó lên đầu,
 * game còn lại mờ đi ở phía dưới; chạm lại thẻ đang chọn để bỏ chọn.
 * Hai nút nhỏ ở góc trên phải mỗi thẻ: ghim (game đã ghim lên đầu danh sách này và đầu hàng thẻ của chủ đề ở trang chủ,
 * ghim bao nhiêu game cũng được) và yêu thích (cần gói tháng / năm, chưa có gói thì [onFavLocked]).
 */
@Composable
fun TopicScreen(app: PlayMindApp, topic: Topic, onBack: () -> Unit, onFavLocked: () -> Unit, onOpenGame: (GameInfo) -> Unit) {
    val wallet by app.wallet.state.collectAsState()
    @Suppress("UNUSED_VARIABLE") val keepRecomposing = wallet.diamonds
    var tagName by rememberSaveable(topic) { mutableStateOf<String?>(null) }
    val tag = tagName?.let { n -> Tag.entries.firstOrNull { it.name == n } }
    var pins by remember { mutableStateOf(app.prefs.pinned) }
    var favs by remember { mutableStateOf(app.prefs.favorites) }
    val games = Catalog.pinnedFirst(Catalog.byTopic(topic), pins, tag)

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(topic.title), onBack) { if (!app.wallet.noDiamonds()) DiamondChip(wallet.diamonds) }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Ic.Flame, null, Modifier.size(16.dp), tint = pm.gold)
                Text(stringResource(R.string.sorted_hint), style = MaterialTheme.typography.bodySmall, color = pm.inkSoft)
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TagChip(stringResource(R.string.tag_all), tag == null, topic) { tagName = null }
                for (t in Catalog.tagsOf(topic)) TagChip(stringResource(t.label), tag == t, topic) { tagName = if (tag == t) null else t.name }
            }
            games.forEachIndexed { i, g ->
                key(g.id) {
                    TopicRow(
                        app, g, topic, i + 1, tag, g.id in pins, g.id in favs,
                        onPin = { app.prefs.togglePin(g.id); pins = app.prefs.pinned },
                        onFav = {
                            if (app.wallet.currentPlan() == com.fws.playmind.data.Plan.NONE) onFavLocked()
                            else { app.prefs.toggleFavorite(g.id); favs = app.prefs.favorites }
                        },
                        onOpen = onOpenGame,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun TagChip(label: String, selected: Boolean, t: Topic, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Text(
        label,
        Modifier.clip(shape).background(if (selected) t.color.copy(alpha = .9f) else pm.surface)
            .border(1.dp, if (selected) t.color else t.color.copy(alpha = .35f), shape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp),
        style = MaterialTheme.typography.labelLarge, color = if (selected) Color.White else pm.ink,
    )
}

@Composable
private fun TopicRow(
    app: PlayMindApp, g: GameInfo, t: Topic, rank: Int, tag: Tag?, pinned: Boolean, fav: Boolean,
    onPin: () -> Unit, onFav: () -> Unit, onOpen: (GameInfo) -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    val src = rememberPress()
    val free = app.wallet.freeLeft(g.id)
    Box(Modifier.alpha(if (tag == null || tag in g.tags) 1f else .5f).bounce(src, .98f).fillMaxWidth().lift(shape, 10.dp).clip(shape).background(cardBrush()).border(1.dp, hairline(), shape).tap(src) { onOpen(g) }) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(width = 104.dp, height = 124.dp)
                .background(Brush.linearGradient(listOf(t.color.copy(alpha = .28f), pm.surfaceHigh), Offset(0f, 0f), Offset(400f, 400f))),
            contentAlignment = Alignment.Center,
        ) {
            GameArt(g.id, Modifier.size(84.dp))
            // Số thứ tự trong danh sách (game đã ghim hiện biểu tượng ghim)
            Box(
                Modifier.align(Alignment.TopStart).padding(8.dp).size(24.dp).clip(CircleShape).background(if (pinned) t.color else pm.surface).border(1.dp, t.color.copy(alpha = .6f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (pinned) Icon(Ic.PinOn, null, Modifier.size(14.dp), tint = Color.White)
                else Text(rank.toString(), style = MaterialTheme.typography.labelMedium, color = t.tint())
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // chừa chỗ cho hai nút nhỏ ở góc trên phải
            Text(stringResource(g.name), Modifier.padding(end = 54.dp), style = MaterialTheme.typography.titleLarge, color = pm.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(g.desc), style = MaterialTheme.typography.bodySmall, color = pm.inkSoft, maxLines = 2, overflow = TextOverflow.Ellipsis)
            // thẻ nội dung (thẻ đang chọn tô màu chủ đề)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (x in g.contentTags) Pill(stringResource(x.label), color = if (x == tag) t.tint() else pm.inkSoft, filled = x == tag)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val timeTag = g.tags.last()
                Pill(stringResource(R.string.minutes_n, g.minutes), color = if (timeTag == tag) t.tint() else pm.inkSoft, filled = timeTag == tag)
                if (app.wallet.noDiamonds()) { }
                else if (free > 0) Pill(if (free == Int.MAX_VALUE) "∞" else stringResource(R.string.free_n, free), color = pm.good, filled = true)
                else Pill(stringResource(R.string.cost_one_gem), color = pm.goldBright)
            }
        }
    }
    // Góc trên phải: nút ghim và yêu thích nhỏ (chạm phần còn lại của thẻ để mở game)
    Row(Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp)) {
        CornerToggle(if (pinned) Ic.PinOn else Ic.Pin, stringResource(if (pinned) R.string.unpin else R.string.pin), if (pinned) t.tint() else pm.inkSoft.copy(alpha = .7f), onPin)
        CornerToggle(Ic.Heart, stringResource(R.string.favorite), if (fav) Color(0xFFE5483D) else pm.inkSoft.copy(alpha = .35f), onFav)
    }
    }
}

/** Nút nhỏ ở góc thẻ: biểu tượng 16 dp, vùng chạm 30 dp. */
@Composable
private fun CornerToggle(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(30.dp).clip(CircleShape).clickable(onClickLabel = desc, onClick = onClick).semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(16.dp), tint = tint) }
}
