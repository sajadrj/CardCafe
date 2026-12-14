package ir.sajadrj.cardcafe

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import kotlinx.coroutines.delay
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF472619)
private val Cream = Color(0xFFFFDFA5)
private val Paper = Color(0xFFFFF3D7)
private val Green = Color(0xFF397B22)
private val Mint = Color(0xFFFFE5B0)
private val Coffee = Color(0xFFFFC66D)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = getSharedPreferences("card_cafe_orders", Context.MODE_PRIVATE)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(
                primary = Green, onPrimary = Color.White, surface = Paper, onSurface = Ink,
                background = Cream, onBackground = Ink
            )) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Cafe(prefs)
                }
            }
        }
    }
}

private val saver = listSaver<Game, Int>(save = { it.encode() }, restore = { Game.decode(it) })

private fun load(prefs: SharedPreferences): Game {
    val raw = prefs.getString("board", null) ?: return Game()
    return Game.decode(raw.split(',').map { it.toIntOrNull() ?: return Game() }) ?: Game()
}

@Composable
private fun Cafe(prefs: SharedPreferences) {
    var game by rememberSaveable(stateSaver = saver) { mutableStateOf(load(prefs)) }
    var cleared by remember { mutableIntStateOf(prefs.getInt("cleared", 0).coerceIn(0, stages.size)) }
    var wallet by remember {
        val upgrades = prefs.getInt("upgrades", 0) and UPGRADE_MASK
        val savedCapacity = ENERGY_CAP + if ((upgrades and Upgrade.CAPACITY.bit) != 0) 20 else 0
        mutableStateOf(Wallet(
            energy = prefs.getInt("energy", ENERGY_CAP).coerceIn(0, savedCapacity),
            gems = prefs.getInt("gems", 0).coerceAtLeast(0),
            coins = prefs.getInt("coins", 0).coerceAtLeast(0),
            anchor = prefs.getLong("energy_anchor", System.currentTimeMillis()),
            upgrades = upgrades
        ).refresh(System.currentTimeMillis()))
    }
    var claimed by remember { mutableIntStateOf(prefs.getInt("milestones", 0).coerceIn(0, cleared / 5)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var menu by rememberSaveable { mutableStateOf(false) }
    var help by rememberSaveable { mutableStateOf(false) }
    var reset by rememberSaveable { mutableStateOf(false) }
    var diamondPrompt by rememberSaveable { mutableStateOf(false) }
    var shop by rememberSaveable { mutableStateOf(false) }

    fun save(next: Session) {
        if (next.game == game && next.wallet == wallet && next.cleared == cleared) return
        game = next.game
        wallet = next.wallet
        cleared = next.cleared
        prefs.edit().putInt("cleared", cleared).putInt("energy", wallet.energy)
            .putInt("gems", wallet.gems).putInt("coins", wallet.coins).putInt("upgrades", wallet.upgrades)
            .putLong("energy_anchor", wallet.anchor).putInt("milestones", claimed)
            .putString("board", game.encode().joinToString(",")).apply()
    }

    fun replaceBoard(next: Game) = save(Session(next, wallet, cleared))
    fun current() = Session(game, wallet, cleared)

    LaunchedEffect(Unit) {
        while (true) {
            val tick = System.currentTimeMillis()
            now = tick
            val snapshot = current()
            save(snapshot.copy(wallet = snapshot.wallet.refresh(tick)))
            delay(1_000)
        }
    }
    if (shop) {
        AlertDialog(
            onDismissRequest = { shop = false },
            title = { Text("ارتقای کافه") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("موجودی: " + fa(wallet.coins) + " سکهٔ بازی", fontWeight = FontWeight.Bold)
                    Text("ارتقا دائمی است و فقط با سکهٔ بازی انجام می‌شود.")
                    Upgrade.values().forEach { upgrade ->
                        Text(upgrade.title, fontWeight = FontWeight.Bold)
                        Text(upgrade.detail, fontSize = 13.sp)
                        OutlinedButton(
                            enabled = !wallet.owns(upgrade) && wallet.coins >= upgrade.price,
                            onClick = {
                                val snapshot = current()
                                snapshot.wallet.buy(upgrade, System.currentTimeMillis())?.let {
                                    save(snapshot.copy(wallet = it))
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (wallet.owns(upgrade)) "فعال است" else "ارتقا با " + fa(upgrade.price) + " سکه")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { shop = false }) { Text("بستن") } }
        )
    }
    if (diamondPrompt) {
        AlertDialog(
            onDismissRequest = { diamondPrompt = false },
            title = { Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DiamondIcon(); Text("انرژی با الماس")
            } },
            text = { Text("با یک الماس بازی تا " + fa(wallet.diamondEnergy) +
                " انرژی می‌گیری. هیچ پول واقعی خرج نمی‌شود.") },
            confirmButton = { TextButton(onClick = {
                val snapshot = current()
                snapshot.wallet.useDiamond(System.currentTimeMillis())?.let { save(snapshot.copy(wallet = it)) }
                diamondPrompt = false
            }) { Text("خرج کردن ۱ الماس") } },
            dismissButton = { TextButton(onClick = { diamondPrompt = false }) { Text("انصراف") } }
        )
    }
    BackHandler(enabled = !menu) { menu = true }
    if (help) {
        AlertDialog(
            onDismissRequest = { help = false },
            title = { Text("دستورهای کافه") },
            text = {
                Column(Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("وقتی کارتی انتخاب نشده، کیسهٔ بذر، درخت، گاو ، انبار کاکائو، فر نانوایی یا سبد میوه را لمس کن تا محصول بگیری. برای ترکیب، دو کارتِ سازگار را یکی‌یکی لمس کن؛ لازم نیست کنار هم باشند. برداشت و ترکیب موفق هرکدام یک انرژی می‌خواهند. وقتی همهٔ اقلام آماده شد، سفارش را تحویل بده.")
                    recipes.forEach { recipe ->
                        Text(recipe.first.title + " + " + recipe.second.title + " = " + recipe.result.title)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { help = false }) { Text("فهمیدم") } }
        )
    }
    if (reset) {
        AlertDialog(
            onDismissRequest = { reset = false },
            title = { Text("مرحله از اول شروع شود؟") },
            text = { Text("فقط کارت‌های همین مرحله به حالت اول برمی‌گردند.") },
            confirmButton = { TextButton(onClick = { reset = false; replaceBoard(Game(game.level)) }) { Text("شروع دوباره") } },
            dismissButton = { TextButton(onClick = { reset = false }) { Text("انصراف") } }
        )
    }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF482419), Color(0xFF985021), Color(0xFFF1B45F)))).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        key(menu, game.level) {
            Column(Modifier.widthIn(max = 460.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GamePanel(dark = true) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("☕ کافه کارت", color = Paper, fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.headlineSmall)
                            Text(if (menu) fa(cleared) + " از " + fa(stages.size) + " مرحله" else
                                "مرحلهٔ " + fa(game.level + 1) + " • " + game.stage.title,
                                color = Cream, fontSize = 13.sp)
                        }
                        TextButton(onClick = { menu = !menu }) {
                            Text(if (menu) "◀ بازگشت" else "🗺 مراحل", color = Cream)
                        }
                    }
                }
                EnergyBar(wallet, now, onDiamond = { diamondPrompt = true }, onShop = { shop = true })
                if (cleared / 5 > claimed) {
                    Button(onClick = {
                        wallet.claimMilestone(cleared, claimed)?.let { (reward, count) ->
                            claimed = count
                            save(current().copy(wallet = reward))
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("🎁 صندوق پیشرفت: ۵۰ سکه، ۲ الماس و ۲۰ انرژی") }
                }
                if (menu) {
                    stages.forEachIndexed { index, stage ->
                        if (index % 15 == 0) Text(chapter(index), fontWeight = FontWeight.Bold, color = Green)
                        OutlinedButton(
                            onClick = {
                                if (index != game.level || game.won) replaceBoard(Game(index))
                                menu = false
                            },
                            enabled = index <= cleared,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(fa(index + 1) + " • " + stage.title +
                            when { index < cleared -> " ✓"; index > cleared -> " (قفل)"; else -> "" }) }
                    }
                } else {
                    GamePanel {
                        Column(Modifier.fillMaxWidth().padding(10.dp)) {
                            val customer = customers[game.level]
                            Text("✦ " + chapter(game.level), color = Green, fontWeight = FontWeight.Bold)
                            if (game.level >= 15) Text("چالش مهارت: " + fa(game.moves) + " / " + fa(efficiencyTarget(game.level)) + " حرکت • ۲۰ سکه اضافه در اولین تحویل", fontSize = 12.sp)
                            Text("👤  " + customer.name, color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                            Text(customer.line, fontSize = 13.sp)
                            Text("پاداش بار اول: " + fa(customer.coins) + " سکهٔ بازی و " +
                                fa(customer.gems) + " الماس", fontSize = 12.sp)

                            game.stage.goals.forEach { need ->
                                Text(need.card.icon + " " + need.card.title + ": " +
                                    fa(if (game.won) need.count else game.count(need.card).coerceAtMost(need.count)) +
                                    " از " + fa(need.count), fontSize = 13.sp)
                            }
                        }
                    }
                    if (game.won) {
                        Text(if (game.level == stages.lastIndex) "تبریک! تمام سفارش‌های کافه آماده شد."
                            else "سفارش تحویل داده شد!", color = Green, fontWeight = FontWeight.Bold)
                        Button(onClick = {
                            if (game.level < stages.lastIndex) replaceBoard(Game(game.level + 1))
                            else menu = true
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (game.level < stages.lastIndex) "مرحلهٔ بعد" else "دیدن مرحله‌ها")
                        }
                    } else {
                        Text(message(game), color = Paper, fontSize = 12.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        if (game.readyToServe) {
                            Button(onClick = { save(current().serve()) }, modifier = Modifier.fillMaxWidth()) {
                                Text("تحویل سفارش به مشتری")
                            }
                        }
                    }
                    GamePanel(dark = true) {
                    Column(Modifier.padding(7.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (row in 0 until SIZE / COLS) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            repeat(COLS) { col ->
                                val i = row * COLS + col
                                Tile(game.cells[i], i == game.selected, !game.won, Modifier.weight(1f)) {
                                    save(current().tap(i, System.currentTimeMillis()))
                                }
                            }
                        }
                    }
                    }
                    }
                    if (game.canDiscard) {
                        OutlinedButton(onClick = { replaceBoard(game.discard()) }, modifier = Modifier.fillMaxWidth()) {
                            Text("حذف کارت انتخاب‌شده")
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = { help = true }, modifier = Modifier.weight(1f)) { Text("📖 دستورها") }
                        Button(onClick = { reset = true }, modifier = Modifier.weight(1f)) { Text("↻ شروع دوباره") }
                    }
                }
            }
        }
    }
}

@Composable
private fun EnergyBar(wallet: Wallet, now: Long, onDiamond: () -> Unit, onShop: () -> Unit) {
    val waitSeconds = ((wallet.refillMs - (now - wallet.anchor).coerceAtLeast(0L) + 999L) / 1_000L)
        .coerceIn(0L, wallet.refillMs / 1_000L).toInt()
    GamePanel(dark = true) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                ResourceChip("⚡", "${wallet.energy}/${wallet.capacity}", Modifier.weight(1f))
                ResourceChip("🪙", wallet.coins.toString(), Modifier.weight(1f))
                ResourceChip("💎", wallet.gems.toString(), Modifier.weight(1f))
            }
            if (wallet.energy < wallet.capacity) Text("شارژ رایگان: ${waitSeconds / 60}:${(waitSeconds % 60).toString().padStart(2, '0')}", color = Cream, fontSize = 11.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = onShop, modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) { Text("🏠 ارتقای کافه", fontSize = 12.sp) }
                Button(onClick = onDiamond, enabled = wallet.energy < wallet.capacity && wallet.gems > 0, modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) { Text("💎 انرژی", fontSize = 12.sp) }
            }
        }
    }
}

@Composable
private fun DiamondIcon() {
    Canvas(Modifier.size(19.dp)) {
        val w = size.width
        val h = size.height
        fun at(x: Float, y: Float) = Offset(w * x, h * y)
        val silhouette = Path().apply {
            moveTo(w * 0.10f, h * 0.36f)
            lineTo(w * 0.27f, h * 0.16f)
            lineTo(w * 0.73f, h * 0.16f)
            lineTo(w * 0.90f, h * 0.36f)
            lineTo(w * 0.50f, h * 0.88f)
            close()
        }
        drawPath(silhouette, Color(0xFF147C98))
        val facet = Path().apply {
            moveTo(w * 0.10f, h * 0.36f)
            lineTo(w * 0.90f, h * 0.36f)
            lineTo(w * 0.73f, h * 0.16f)
            lineTo(w * 0.27f, h * 0.16f)
            close()
        }
        drawPath(facet, Color(0xFF72D9E7))
        drawLine(Color(0xFFB2F0F5), at(0.35f, 0.36f), at(0.50f, 0.84f), strokeWidth = w * 0.035f)
        drawLine(Color(0xFFB2F0F5), at(0.65f, 0.36f), at(0.50f, 0.84f), strokeWidth = w * 0.035f)
    }
}

@Composable
private fun GamePanel(dark: Boolean = false, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(Modifier.fillMaxWidth().shadow(5.dp, shape).clip(shape)
        .background(Brush.verticalGradient(if (dark) listOf(Color(0xFF9B5528), Color(0xFF542B19)) else listOf(Color(0xFFFFF6D9), Color(0xFFFFD58C))))
        .border(2.dp, Color(0xFFE8A83F), shape).padding(3.dp)) { content() }
}

@Composable
private fun ResourceChip(icon: String, value: String, modifier: Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Row(modifier.clip(shape).background(Color(0xFF3B2018)).border(1.dp, Color(0xFFD99A42), shape).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Text(icon, fontSize = 19.sp)
        Text(value, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
private fun Tile(card: Card?, active: Boolean, enabled: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val top by animateColorAsState(if (active) Color(0xFFFFF5A0) else if (card == null) Color(0xFF9C6037) else if (card.harvest != null) Color(0xFFC5F09A) else Color(0xFFFFF4D0))
    val bottom by animateColorAsState(if (active) Color(0xFFFFB92D) else if (card == null) Color(0xFF754323) else if (card.harvest != null) Color(0xFF79B74B) else Color(0xFFE9AA55))
    val scale by animateFloatAsState(if (active) 0.94f else 1f)
    Box(modifier.aspectRatio(1.35f).graphicsLayer { scaleX = scale; scaleY = scale }
        .shadow(if (card == null) 0.dp else 4.dp, shape).clip(shape)
        .background(Brush.verticalGradient(listOf(top, bottom)))
        .border(if (active) 3.dp else 1.dp, if (active) Color(0xFFFFE34D) else Color(0xFFD9A15B), shape)
        .semantics { selected = active }.clickable(enabled = enabled, role = Role.Button, onClick = onTap), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(card?.icon ?: "·", fontSize = if (card == null) 20.sp else 30.sp, color = Cream, maxLines = 1)
            if (card != null) Text(card.title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 2, textAlign = TextAlign.Center)
        }
        if (card?.harvest != null) Text("+", color = Green, fontWeight = FontWeight.ExtraBold, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
    }
}

private fun message(game: Game): String = when (game.note) {
    Note.READY -> "برای ترکیب، دو کارت سازگار را یکی‌یکی لمس کن."
    Note.PICKED -> "انتخاب شد: " + (game.lastCard?.title ?: "") + " • کارت دوم را بزن."
    Note.HARVESTED -> "برداشت شد: " + (game.lastCard?.title ?: "")
    Note.MERGED -> "ساخته شد: " + (game.lastCard?.title ?: "")
    Note.NO_RECIPE -> "این دو کارت دستور مشترک ندارند. کارت دیگری را بزن یا انتخاب را لغو کن."
    Note.FULL -> "جای خالی نداری. دو کارت را ترکیب کن یا یک کارت اضافی را حذف کن."
    Note.MOVED -> "کارت جابه‌جا شد."
    Note.DISCARDED -> "کارت اضافی حذف شد."
    Note.NO_ENERGY -> "انرژی تمام شده. منتظر شارژ رایگان بمان یا از الماس بازی استفاده کن."
    Note.SERVED -> "سفارش تحویل داده شد."
}

private fun fa(value: Int): String =
    value.toString().map { if (it in '0'..'9') "۰۱۲۳۴۵۶۷۸۹"[it - '0'] else it }.joinToString("")
