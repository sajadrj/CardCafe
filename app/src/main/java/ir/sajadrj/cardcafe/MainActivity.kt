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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF3A281F)
private val Cream = Color(0xFFFFF2D9)
private val Paper = Color(0xFFFFFAEF)
private val Green = Color(0xFF155D4F)
private val Mint = Color(0xFFDAEEE0)
private val Coffee = Color(0xFFF2D5B4)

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
        mutableStateOf(Wallet(
            energy = prefs.getInt("energy", ENERGY_CAP).coerceIn(0, ENERGY_CAP),
            gems = prefs.getInt("gems", 0).coerceAtLeast(0),
            coins = prefs.getInt("coins", 0).coerceAtLeast(0),
            anchor = prefs.getLong("energy_anchor", System.currentTimeMillis())
        ).refresh(System.currentTimeMillis()))
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var menu by rememberSaveable { mutableStateOf(false) }
    var help by rememberSaveable { mutableStateOf(false) }
    var reset by rememberSaveable { mutableStateOf(false) }
    var gemPrompt by rememberSaveable { mutableStateOf(false) }

    fun save(next: Session) {
        if (next.game == game && next.wallet == wallet && next.cleared == cleared) return
        game = next.game
        wallet = next.wallet
        cleared = next.cleared
        prefs.edit().putInt("cleared", cleared).putInt("energy", wallet.energy)
            .putInt("gems", wallet.gems).putInt("coins", wallet.coins)
            .putLong("energy_anchor", wallet.anchor)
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
    if (gemPrompt) {
        AlertDialog(
            onDismissRequest = { gemPrompt = false },
            title = { Text("افزایش انرژی با جم بازی") },
            text = { Text("یک جمِ به‌دست‌آمده از سفارش را خرج می‌کنی و تا ۲۵ انرژی می‌گیری. سقف انرژی ۱۰۰ است. هیچ پول واقعی خرج نمی‌شود.") },
            confirmButton = { TextButton(onClick = {
                val snapshot = current()
                snapshot.wallet.useGem(System.currentTimeMillis())?.let { save(snapshot.copy(wallet = it)) }
                gemPrompt = false
            }) { Text("خرج کردن ۱ جم") } },
            dismissButton = { TextButton(onClick = { gemPrompt = false }) { Text("انصراف") } }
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
                    Text("وقتی کارتی انتخاب نشده، کیسهٔ بذر، درخت، گاو یا انبار کاکائو را لمس کن تا محصول بگیری. برای ترکیب، دو کارتِ سازگار را یکی‌یکی لمس کن؛ لازم نیست کنار هم باشند. برداشت و ترکیب موفق هرکدام یک انرژی می‌خواهند. وقتی همهٔ اقلام آماده شد، سفارش را تحویل بده.")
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
    Box(Modifier.fillMaxSize().background(Cream).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        key(menu, game.level) {
            Column(Modifier.widthIn(max = 460.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(color = Ink, shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("کافهٔ کارتی", color = Paper, fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.headlineSmall)
                            Text(if (menu) fa(cleared) + " از ۱۵ مرحله" else
                                "مرحلهٔ " + fa(game.level + 1) + " • " + game.stage.title,
                                color = Cream, fontSize = 13.sp)
                        }
                        TextButton(onClick = { menu = !menu }) {
                            Text(if (menu) "بازگشت" else "مرحله‌ها", color = Cream)
                        }
                    }


                }
                EnergyBar(wallet, now) { gemPrompt = true }
                if (menu) {
                    stages.forEachIndexed { index, stage ->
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
                    Surface(color = Mint, shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.fillMaxWidth().padding(10.dp)) {
                            val customer = customers[game.level]
                            Text("مشتری: " + customer.name, color = Green, fontWeight = FontWeight.Bold)
                            Text(customer.line, fontSize = 13.sp)
                            Text("پاداش بار اول: " + fa(customer.coins) + " سکهٔ بازی و " +
                                fa(customer.gems) + " جم", fontSize = 12.sp)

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
                        Text(message(game), color = Ink, fontSize = 13.sp)
                        if (game.readyToServe) {
                            Button(onClick = { save(current().serve()) }, modifier = Modifier.fillMaxWidth()) {
                                Text("تحویل سفارش به مشتری")
                            }
                        }
                    }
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
                    if (game.canDiscard) {
                        OutlinedButton(onClick = { replaceBoard(game.discard()) }, modifier = Modifier.fillMaxWidth()) {
                            Text("حذف کارت انتخاب‌شده")
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { help = true }, modifier = Modifier.weight(1f)) { Text("دستورها") }
                        TextButton(onClick = { reset = true }, modifier = Modifier.weight(1f)) { Text("شروع دوباره") }
                    }
                }
            }
        }
    }
}

@Composable
private fun EnergyBar(wallet: Wallet, now: Long, onGem: () -> Unit) {
    val waitSeconds = ((REFILL_MS - (now - wallet.anchor).coerceAtLeast(0L) + 999L) / 1_000L)
        .coerceIn(0L, REFILL_MS / 1_000L).toInt()
    Surface(color = Paper, shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp)) {
            Text("انرژی: " + fa(wallet.energy) + " از ۱۰۰  •  جم: " + fa(wallet.gems) +
                "  •  سکهٔ بازی: " + fa(wallet.coins), color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            if (wallet.energy < ENERGY_CAP) {
                val seconds = if (waitSeconds % 60 < 10) "۰" + fa(waitSeconds % 60) else fa(waitSeconds % 60)
                Text("یک انرژی رایگان دیگر تا " + fa(waitSeconds / 60) + ":" + seconds, fontSize = 12.sp)
            }
            if (wallet.energy < ENERGY_CAP && wallet.gems > 0) {
                TextButton(onClick = onGem, contentPadding = PaddingValues(horizontal = 0.dp)) {
                    Text("تا ۲۵ انرژی با ۱ جم بازی")
                }
            }
        }
    }
}

@Composable
private fun Tile(card: Card?, active: Boolean, enabled: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val shade = when {
        card == null -> Color(0xFFF4E6CF)
        card.harvest != null -> Mint
        else -> Coffee
    }
    Surface(
        color = shade, shape = RoundedCornerShape(13.dp),
        border = BorderStroke(if (active) 3.dp else 1.dp, if (active) Green else Color(0xFFC5A781)),
        modifier = modifier.aspectRatio(1.45f).semantics { selected = active }
            .clickable(enabled = enabled, role = Role.Button, onClick = onTap)
    ) {
        Column(Modifier.padding(2.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Text(card?.icon ?: "·", fontSize = 23.sp, maxLines = 1)
            Text(card?.title ?: "جای خالی", color = Ink, fontSize = 11.sp, maxLines = 2)
        }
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
    Note.NO_ENERGY -> "انرژی تمام شده. منتظر شارژ رایگان بمان یا از جم بازی استفاده کن."
    Note.SERVED -> "سفارش تحویل داده شد."
}

private fun fa(value: Int): String =
    value.toString().map { if (it in '0'..'9') "۰۱۲۳۴۵۶۷۸۹"[it - '0'] else it }.joinToString("")
