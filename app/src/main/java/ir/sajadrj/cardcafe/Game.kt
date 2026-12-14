package ir.sajadrj.cardcafe

internal const val COLS = 3
internal const val SIZE = 15

internal enum class Card(val code: Char, val title: String, val icon: String) {
    SACK('A', "کیسهٔ بذر", "🧺"),
    SEED('S', "بذر قهوه", "🌰"),
    BUSH('B', "بوته", "🌱"),
    SAPLING('Y', "درختچه", "🌿"),
    TREE('T', "درخت قهوه", "🌳"),
    BEAN('C', "دانهٔ برداشت‌شده", "🫘"),
    GROUNDS('G', "پودر قهوه", "🥄"),
    COW('W', "گاو", "🐄"),
    MILK('M', "شیر", "🥛"),
    LATTE('L', "لاته", "☕"),
    CREAM('R', "خامه", "🍶"),
    CREAMY('X', "لاتهٔ خامه‌ای", "🍨"),
    DOUBLE('D', "لاتهٔ دوبل", "☕☕"),
    PANTRY('O', "انبار کاکائو", "📦"),
    COCOA('K', "کاکائو", "🍫"),
    MOCHA('H', "موکا", "🍫☕"),
    HOT_CHOC('J', "هات‌چاکلت", "🍫🥛"),
    DESSERT('F', "دسر شکلاتی", "🍮"),
    BAKERY('P', "فر نانوایی", "🥐"),
    DOUGH('Q', "خمیر", "🥟"),
    COOKIE('U', "کوکی", "🍪"),
    CAKE('V', "کیک شکلاتی", "🍰"),
    FRUIT_BOX('I', "سبد میوه", "🧺"),
    FRUIT('E', "توت‌فرنگی", "🍓"),
    SMOOTHIE('N', "اسموتی", "🥤"),
    PARFAIT('Z', "پارافه", "🍧");

    val harvest: Card? get() = when (this) {
        SACK -> SEED
        TREE -> BEAN
        COW -> MILK
        PANTRY -> COCOA
        BAKERY -> DOUGH
        FRUIT_BOX -> FRUIT
        else -> null
    }

    companion object {
        fun fromCode(code: Char): Card? = values().firstOrNull { it.code == code }
    }
}

internal data class Recipe(val first: Card, val second: Card, val result: Card)

internal val recipes = listOf(
    Recipe(Card.SEED, Card.SEED, Card.BUSH),
    Recipe(Card.BUSH, Card.BUSH, Card.SAPLING),
    Recipe(Card.SAPLING, Card.SAPLING, Card.TREE),
    Recipe(Card.BEAN, Card.BEAN, Card.GROUNDS),
    Recipe(Card.GROUNDS, Card.MILK, Card.LATTE),
    Recipe(Card.MILK, Card.MILK, Card.CREAM),
    Recipe(Card.LATTE, Card.CREAM, Card.CREAMY),
    Recipe(Card.LATTE, Card.LATTE, Card.DOUBLE),
    Recipe(Card.GROUNDS, Card.COCOA, Card.MOCHA),
    Recipe(Card.MILK, Card.COCOA, Card.HOT_CHOC),
    Recipe(Card.CREAM, Card.COCOA, Card.DESSERT),
    Recipe(Card.DOUGH, Card.DOUGH, Card.COOKIE),
    Recipe(Card.COOKIE, Card.COCOA, Card.CAKE),
    Recipe(Card.FRUIT, Card.MILK, Card.SMOOTHIE),
    Recipe(Card.FRUIT, Card.CREAM, Card.PARFAIT)
)

internal fun merge(a: Card, b: Card): Card? = recipes.firstOrNull {
    (it.first == a && it.second == b) || (it.first == b && it.second == a)
}?.result

internal data class Need(val card: Card, val count: Int)
internal data class Stage(val title: String, val start: String, val goals: List<Need>) {
    init { require(start.length <= SIZE && start.all { it == '.' || Card.fromCode(it) != null }) }
    fun board(): List<Card?> = start.padEnd(SIZE, '.').map { Card.fromCode(it) }
}
private fun stage(title: String, start: String, vararg targets: Pair<Card, Int>) =
    Stage(title, start, targets.map { Need(it.first, it.second) })

private val originalStages = listOf(
        stage("بذرهای اول", "ASS", Card.BUSH to 1),
        stage("بوته‌های دوقلو", "ABSS", Card.SAPLING to 1),
        stage("درختچهٔ دوم", "AYBSS", Card.TREE to 1),
        stage("اولین برداشت", "AYBSS", Card.BEAN to 2),
        stage("پودر تازه", "ATC", Card.GROUNDS to 1),
        stage("شیر تازه", "W", Card.MILK to 2),
        stage("اولین لاته", "TW", Card.LATTE to 1),
        stage("یک سفارش، دو فنجان", "TWG", Card.LATTE to 2),
        stage("لاته و شیر اضافه", "TWCM", Card.LATTE to 1, Card.MILK to 1),
        stage("از باغ تا فنجان", "AWYBSS", Card.LATTE to 1),
        stage("شکلات داغ", "WOM", Card.HOT_CHOC to 1),
        stage("موکای عصر", "TOG", Card.MOCHA to 2),
        stage("لاته و دسر", "TWOGM", Card.LATTE to 1, Card.DESSERT to 1),
        stage("سفارش میز دونفره", "TWOGMR", Card.DOUBLE to 1, Card.MOCHA to 1),
        stage("جشن کافه", "AWOYBSSG", Card.DOUBLE to 1, Card.CREAMY to 1, Card.DESSERT to 1)
)

internal val chapters = listOf("باغ قهوه", "کافه شکلاتی", "نانوایی", "بار میوه", "کافه بزرگ", "جشنواره")
internal fun chapter(level: Int): String = chapters[(level / 15).coerceAtMost(chapters.lastIndex)]
internal val stages = originalStages + (15 until 90).map { level ->
    val chapter = level / 15
    val options = when (chapter) {
        1 -> listOf(Card.MOCHA, Card.HOT_CHOC, Card.DESSERT, Card.CREAMY, Card.DOUBLE)
        2 -> listOf(Card.COOKIE, Card.CAKE, Card.MOCHA, Card.LATTE, Card.DESSERT)
        3 -> listOf(Card.SMOOTHIE, Card.PARFAIT, Card.CAKE, Card.COOKIE, Card.CREAMY)
        else -> listOf(Card.DOUBLE, Card.CAKE, Card.PARFAIT, Card.SMOOTHIE, Card.MOCHA, Card.CREAMY, Card.DESSERT)
    }
    val n = level % 15
    val goals = linkedMapOf(options[n % options.size] to (1 + n / 10))
    if (n >= 3) goals[options[(n + 1) % options.size]] = 1
    if (n >= 8) goals[options[(n + 2) % options.size]] = 1
    val start = when (chapter) { 1 -> "TWO"; 2 -> "TWOP"; else -> "TWOPI" }
    Stage((if (n == 14) "★ جشن فصل" else chapters[chapter]) + " • " + (n + 1), start,
        goals.map { Need(it.key, it.value) })
}

internal data class Customer(val name: String, val line: String, val coins: Int, val gems: Int)

private val originalCustomers = listOf(
    Customer("ناهید", "برای باغچهٔ کافه یه بوته می‌خوام.", 8, 1),
    Customer("کیان", "یه درختچه برام آماده می‌کنی؟", 10, 1),
    Customer("سارا", "جلوی کافه یه درخت قهوه کم داریم.", 12, 1),
    Customer("آرمان", "دو دانه از اولین برداشت می‌خوام.", 14, 1),
    Customer("مهسا", "قهوه رو برای فردا آسیاب کن.", 16, 1),
    Customer("نیما", "دو شیر تازه برای میز صبحانه.", 18, 1),
    Customer("یلدا", "یه لاته برای من لطفاً.", 20, 1),
    Customer("آرش", "دو لاته برای ما کنار پنجره.", 22, 1),
    Customer("رویا", "یه لاته و یه شیر جدا.", 24, 1),
    Customer("سامان", "یه لاته از قهوهٔ همین باغ.", 28, 1),
    Customer("ترانه", "برای این هوای سرد یه هات‌چاکلت می‌خوام.", 32, 2),
    Customer("امیر", "دو موکا برای عصرانه.", 36, 2),
    Customer("نیلوفر", "یه لاته با دسر شکلاتی لطفاً.", 40, 2),
    Customer("رامین", "برای میز ما یه دوبل و یه موکا.", 44, 2),
    Customer("مریم", "برای جشن، دوبل و لاتهٔ خامه‌ای و دسر می‌خوام.", 60, 3)
)

internal val customers = originalCustomers + (15 until stages.size).map { level ->
    Customer(listOf("آوا", "مانی", "هانا", "سام", "رها")[level % 5],
        if (level % 15 == 14) "سفارش ویژه جشن فصل!" else "سفارش امروز من رو آماده کن.",
        30 + level * 2 + if (level % 15 == 14) 100 else 0,
        if (level % 15 == 14) 6 else 2)
}

internal enum class Note { READY, PICKED, HARVESTED, MERGED, NO_RECIPE, FULL, MOVED, DISCARDED, NO_ENERGY, SERVED }

internal data class Game(
    val level: Int = 0,
    val cells: List<Card?> = stages[level].board(),
    val selected: Int? = null,
    val note: Note = Note.READY,
    val lastCard: Card? = null,
    val served: Boolean = false,
    val moves: Int = 0
) {
    val stage: Stage get() = stages[level]
    fun count(card: Card): Int = cells.count { it == card }
    val won: Boolean get() = served
    val readyToServe: Boolean get() = !served && stage.goals.all { count(it.card) >= it.count }

    fun serve(): Game {
        if (!readyToServe) return this
        val next = cells.toMutableList()
        stage.goals.forEach { need ->
            repeat(need.count) { next[next.indexOf(need.card)] = null }
        }
        return copy(cells = next, served = true, selected = null, note = Note.SERVED, lastCard = null)
    }
    val selectedCard: Card? get() = selected?.let { cells[it] }
    val canDiscard: Boolean get() = selectedCard?.let { it.harvest == null } == true && !won

    fun tap(at: Int): Game {
        if (at !in cells.indices || won) return this
        val card = cells[at]
        val from = selected
        if (from == at) return copy(selected = null, note = Note.READY, lastCard = null)
        val next = cells.toMutableList()
        if (from == null) {
            val output = card?.harvest
            if (output != null) {
                val open = cells.indexOf(null)
                if (open < 0) return copy(note = Note.FULL, lastCard = null)
                next[open] = output
                return copy(cells = next, note = Note.HARVESTED, lastCard = output, moves = moves + 1)
            }
            return if (card != null) copy(selected = at, note = Note.PICKED, lastCard = card) else this
        }
        val source = cells[from] ?: return copy(selected = null)
        if (card == null) {
            next[from] = null
            next[at] = source
            return copy(cells = next, selected = null, note = Note.MOVED, lastCard = source)
        }
        val output = merge(source, card)
            ?: return copy(note = Note.NO_RECIPE, lastCard = null)
        next[from] = null
        next[at] = output
        return copy(cells = next, selected = null, note = Note.MERGED, lastCard = output, moves = moves + 1)
    }

    fun discard(): Game {
        val at = selected ?: return this
        if (!canDiscard) return this
        val next = cells.toMutableList()
        next[at] = null
        return copy(cells = next, selected = null, note = Note.DISCARDED, lastCard = null)
    }

    fun encode(): List<Int> = listOf(level, selected ?: -1, note.ordinal, lastCard?.ordinal ?: -1, if (served) 1 else 0) +
        cells.map { it?.ordinal ?: -1 } + moves

    companion object {
        fun decode(values: List<Int>): Game? {
            if (values.size !in listOf(SIZE + 5, SIZE + 6) || values[0] !in stages.indices) return null
            val cards = Card.values()
            if (values.drop(5).take(SIZE).any { it < -1 || it >= cards.size }) return null
            val cells = values.drop(5).take(SIZE).map { cards.getOrNull(it) }
            val selected = values[1].takeIf { it in cells.indices && cells[it]?.let { c -> c.harvest == null } == true }
            return Game(values[0], cells, selected, Note.values().getOrNull(values[2]) ?: Note.READY,
                cards.getOrNull(values[3]), values[4] == 1, values.getOrNull(SIZE + 5)?.coerceAtLeast(0) ?: 0)
        }
    }
}


internal const val ENERGY_CAP = 100
internal const val REFILL_MS = 5 * 60 * 1000L
internal const val GEM_REFILL = 25

internal enum class Upgrade(val price: Int, val title: String, val detail: String, val bit: Int) {
    CAPACITY(35, "باتری بزرگ‌تر", "سقف انرژی از ۱۰۰ به ۱۲۰ می‌رسد و همان لحظه ۲۰ انرژی می‌گیری.", 1),
    FASTER(55, "شارژ سریع‌تر", "به‌جای هر ۵ دقیقه، هر ۴ دقیقه یک انرژی رایگان می‌گیری.", 2),
    BOOST(75, "الماس پُرانرژی", "هر الماس به‌جای ۲۵، تا ۳۵ انرژی برمی‌گرداند.", 4)
}

internal const val UPGRADE_MASK = 7

internal data class Wallet(
    val energy: Int = ENERGY_CAP, val gems: Int = 0,
    val coins: Int = 0, val anchor: Long, val upgrades: Int = 0
) {
    val capacity: Int get() = if (owns(Upgrade.CAPACITY)) ENERGY_CAP + 20 else ENERGY_CAP
    val refillMs: Long get() = if (owns(Upgrade.FASTER)) 4 * 60 * 1000L else REFILL_MS
    val diamondEnergy: Int get() = if (owns(Upgrade.BOOST)) GEM_REFILL + 10 else GEM_REFILL
    fun owns(upgrade: Upgrade): Boolean = (upgrades and upgrade.bit) != 0

    fun refresh(now: Long): Wallet {
        if (now < anchor) return copy(anchor = now)
        if (energy >= capacity) return this
        val ticks = (now - anchor) / refillMs
        if (ticks <= 0L) return this
        val earned = ticks.coerceAtMost((capacity - energy).toLong()).toInt()
        val after = energy + earned
        return copy(energy = after, anchor = if (after == capacity) now else anchor + earned * refillMs)
    }

    fun spend(now: Long): Wallet? {
        val current = refresh(now)
        if (current.energy == 0) return null
        return current.copy(energy = current.energy - 1,
            anchor = if (current.energy == current.capacity) now else current.anchor)
    }

    fun useDiamond(now: Long): Wallet? {
        val current = refresh(now)
        if (current.gems < 1 || current.energy == current.capacity) return null
        val after = (current.energy + current.diamondEnergy).coerceAtMost(current.capacity)
        return current.copy(energy = after, gems = current.gems - 1,
            anchor = if (after == current.capacity) now else current.anchor)
    }

    fun buy(upgrade: Upgrade, now: Long): Wallet? {
        val current = refresh(now)
        if (current.owns(upgrade) || current.coins < upgrade.price) return null
        val anchorAfter = if (upgrade == Upgrade.FASTER && current.energy < current.capacity) {
            val elapsed = (now - current.anchor).coerceIn(0L, current.refillMs - 1)
            now - elapsed * 4 / 5
        } else current.anchor
        return current.copy(
            energy = current.energy + if (upgrade == Upgrade.CAPACITY) 20 else 0,
            coins = current.coins - upgrade.price,
            upgrades = current.upgrades or upgrade.bit,
            anchor = anchorAfter
        )
    }
}

internal data class Session(
    val game: Game, val wallet: Wallet, val cleared: Int = 0
) {
    fun tap(at: Int, now: Long): Session {
        val next = game.tap(at)
        val current = wallet.refresh(now)
        val paid = next.cells != game.cells && next.note in listOf(Note.HARVESTED, Note.MERGED)
        if (!paid) return copy(game = next, wallet = current)
        val spent = current.spend(now)
            ?: return copy(game = game.copy(note = Note.NO_ENERGY, lastCard = null), wallet = current)
        return copy(game = next, wallet = spent)
    }

    fun serve(): Session {
        val next = game.serve()
        if (next == game) return this
        if (cleared > game.level) return copy(game = next)
        val prize = customers[game.level]
        val bonus = if (game.level >= 15 && game.moves <= efficiencyTarget(game.level)) 20 else 0
        return copy(game = next, cleared = game.level + 1,
            wallet = wallet.copy(gems = wallet.gems + prize.gems, coins = wallet.coins + prize.coins + bonus))
    }
}

internal fun efficiencyTarget(level: Int): Int {
    fun cost(card: Card): Int = recipes.firstOrNull { it.result == card }?.let { 1 + cost(it.first) + cost(it.second) } ?: 1
    return stages[level].goals.sumOf { cost(it.card) * it.count } + 2
}
internal fun Wallet.claimMilestone(cleared: Int, claimed: Int): Pair<Wallet, Int>? {
    if (claimed >= cleared / 5) return null
    return copy(coins = coins + 50, gems = gems + 2, energy = (energy + 20).coerceAtMost(capacity)) to (claimed + 1)
}
