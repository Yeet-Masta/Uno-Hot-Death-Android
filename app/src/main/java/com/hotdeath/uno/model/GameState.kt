package com.hotdeath.uno.model

enum class GamePhase {
    SETUP,
    PLAYING,
    AWAITING_COLOR_CHOICE,
    AWAITING_TARGET_CHOICE,
    AWAITING_CARD_GIFT,
    AWAITING_CONQUEST_BATTLE,
    AWAITING_CARD_TRADE,    // For Swap etc.
    GAME_OVER,
    APOCALYPSE              // All 4 Horsemen active
}

enum class Direction { CLOCKWISE, COUNTER_CLOCKWISE }

data class StackInfo(
    val totalDraw: Int = 0,
    val cards: MutableList<Card> = mutableListOf(),
    val endsWithHarvester: Boolean = false
)

data class GameState(
    val players: List<Player>,
    val gameMode: GameMode = GameMode.STANDARD
) {
    val drawPile: MutableList<Card> = mutableListOf()
    val discardPile: MutableList<Card> = mutableListOf()
    val recyclerPile: MutableList<Card> = mutableListOf()
    val neutralFieldCards: MutableList<Card> = mutableListOf()   // Four Horsemen in neutral
    val eliminatedPlayers: MutableList<Player> = mutableListOf()

    var currentPlayerIndex: Int = 0
    var direction: Direction = Direction.CLOCKWISE
    var phase: GamePhase = GamePhase.SETUP
    var currentColor: CardColor = CardColor.RED
    var stackInfo: StackInfo? = null     // Non-null when a stack is building
    var recyclerActive: Boolean = false
    var faminActive: Boolean = false      // All players must play if possible
    var plagueCarrierId: Int? = null
    var activeProphetId: Int? = null
    var prophetSeenPlayerId: Int? = null
    var pendingDirectedAttackTarget: Int? = null
    var pendingGiftCard: Card? = null
    var pendingGiftSourceId: Int? = null

    var message: String = ""             // Last event message for UI
    var actionLog: MutableList<String> = mutableListOf()

    val topCard: Card? get() = discardPile.lastOrNull()
    val activePlayers: List<Player> get() = players.filter { !it.isEliminated }
    val horsemenActive: List<CardSuit> get() {
        val active = mutableListOf<CardSuit>()
        for (p in players) {
            for (fc in p.fieldCards) {
                if (fc.isFourHorseman) active.add(fc.suit)
            }
        }
        for (nc in neutralFieldCards) {
            if (nc.isFourHorseman) active.add(nc.suit)
        }
        return active
    }
    val isApocalypse: Boolean get() {
        val active = horsemenActive
        return CardSuit.DEATH in active && CardSuit.FAMINE in active &&
               CardSuit.WAR in active && CardSuit.CONQUEST in active
    }

    fun log(msg: String) {
        actionLog.add(msg)
        message = msg
        if (actionLog.size > 100) actionLog.removeAt(0)
    }

    fun currentPlayer(): Player = activePlayers[currentPlayerIndex % activePlayers.size]

    fun nextPlayerIndex(skip: Int = 0): Int {
        val active = activePlayers
        val step = if (direction == Direction.CLOCKWISE) 1 else -1
        var idx = currentPlayerIndex
        repeat(skip + 1) {
            idx = ((idx + step) % active.size + active.size) % active.size
        }
        return idx
    }

    fun getPlayerById(id: Int): Player? = players.firstOrNull { it.id == id }

    fun drawCard(): Card? {
        if (drawPile.isEmpty()) reshuffleDeck()
        return drawPile.removeLastOrNull()
    }

    fun drawCards(count: Int): List<Card> {
        val drawn = mutableListOf<Card>()
        repeat(count) { drawCard()?.let { drawn.add(it) } }
        return drawn
    }

    private fun reshuffleDeck() {
        if (discardPile.size <= 1) return
        val top = discardPile.removeLast()
        drawPile.addAll(discardPile.shuffled())
        discardPile.clear()
        discardPile.add(top)
    }

    fun playerDrawCards(player: Player, baseCount: Int) {
        val effectiveCount = player.effectiveDrawCount(baseCount)
        // Plague carrier draws extra
        val plagueExtra = if (plagueCarrierId != null && player.id != plagueCarrierId) 0 else 0
        val cards = drawCards(effectiveCount + plagueExtra)
        player.addCards(cards)
        log("${player.name} draws $effectiveCount card(s)")
    }

    fun isInDuelMode(): Boolean = activePlayers.size == 2

    fun addToDiscard(card: Card) {
        if (recyclerActive) {
            recyclerPile.add(card)
        } else {
            discardPile.add(card)
        }
        currentColor = when {
            card.color != CardColor.WILD -> card.color
            else -> currentColor
        }
    }
}

enum class GameMode { STANDARD, ELIMINATION }
