package com.hotdeath.uno.model

data class Player(
    val id: Int,
    val name: String,
    val isHuman: Boolean = false
) {
    val hand: MutableList<Card> = mutableListOf()
    val fieldCards: MutableList<Card> = mutableListOf()    // Active field cards in front of player
    var isEliminated: Boolean = false
    var hasCalledUno: Boolean = false
    var virusCount: Int = 0                 // Number of active Virus infections
    var hasBlueShield: Boolean = false
    var hasLuck: Boolean = false
    var deathCountdown: Int = -1            // -1 = no Death active
    var warBannedColor: CardColor? = null   // Color banned by War card
    var conquestCard: Card? = null          // Active Conquest field card
    var conquestCaptured: MutableList<Card> = mutableListOf()  // Armies captured
    var isConqueror: Boolean = false
    var yinActive: Boolean = false
    var yangActive: Boolean = false
    var teamPartnerId: Int? = null          // For Yin/Yang team mechanic
    var plagueActive: Boolean = false       // Is this player the Plague carrier
    var prophetsVictimOf: Int? = null       // Player ID of Prophet who saw this hand

    val handSize: Int get() = hand.size
    val isYinYangImmune: Boolean get() = yinActive && yangActive

    fun addCard(card: Card) {
        hand.add(card)
        hasCalledUno = false
    }

    fun addCards(cards: List<Card>) {
        hand.addAll(cards)
        hasCalledUno = false
    }

    fun removeCard(card: Card): Boolean = hand.remove(card)

    fun hasFieldCard(suit: CardSuit): Boolean = fieldCards.any { it.suit == suit }

    fun activateFieldCard(card: Card) {
        fieldCards.add(card)
        when (card.suit) {
            CardSuit.LUCK -> hasLuck = true
            CardSuit.YIN -> yinActive = true
            CardSuit.YANG -> yangActive = true
            CardSuit.CONQUEST -> conquestCard = card
            else -> {}
        }
    }

    fun removeFieldCard(suit: CardSuit): Card? {
        val card = fieldCards.firstOrNull { it.suit == suit }
        card?.let {
            fieldCards.remove(it)
            when (suit) {
                CardSuit.LUCK -> hasLuck = false
                CardSuit.YIN -> yinActive = false
                CardSuit.YANG -> yangActive = false
                CardSuit.CONQUEST -> { conquestCard = null; isConqueror = false }
                else -> {}
            }
        }
        return card
    }

    fun getPlayableCards(topCard: Card, currentColor: CardColor, isDefending: Boolean = false, underAttack: Boolean = false): List<Card> {
        return hand.filter { card ->
            if (underAttack && !isDefending) {
                // Can only play defense cards
                card.category == CardCategory.DEFENSE || canStack(card, topCard)
            } else {
                card.canPlayOn(topCard, currentColor)
            }
        }
    }

    private fun canStack(card: Card, topCard: Card): Boolean {
        return when (topCard.suit) {
            CardSuit.DRAW_TWO, CardSuit.BACKSTAB, CardSuit.GLASNOST ->
                card.suit in listOf(CardSuit.DRAW_TWO, CardSuit.BACKSTAB)
            CardSuit.DRAW_FOUR, CardSuit.HARVESTER, CardSuit.HOT_DEATH, CardSuit.DELAYED_BLAST ->
                card.suit in listOf(CardSuit.DRAW_FOUR, CardSuit.HARVESTER, CardSuit.HOT_DEATH, CardSuit.DELAYED_BLAST)
            else -> false
        }
    }

    fun effectiveDrawCount(baseCount: Int): Int {
        var count = baseCount
        if (hasLuck) count = (count - 1).coerceAtLeast(0)
        if (virusCount > 0) count += virusCount
        return count
    }

    fun reset() {
        hand.clear()
        fieldCards.clear()
        isEliminated = false
        hasCalledUno = false
        virusCount = 0
        hasBlueShield = false
        hasLuck = false
        deathCountdown = -1
        warBannedColor = null
        conquestCard = null
        conquestCaptured.clear()
        isConqueror = false
        yinActive = false
        yangActive = false
        teamPartnerId = null
        plagueActive = false
        prophetsVictimOf = null
    }
}
