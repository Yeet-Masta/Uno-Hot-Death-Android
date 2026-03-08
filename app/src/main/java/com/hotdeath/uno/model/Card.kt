package com.hotdeath.uno.model

enum class CardColor { RED, YELLOW, GREEN, BLUE, WILD }

enum class CardSuit {
    NUMBER, SKIP, REVERSE, DRAW_TWO, DRAW_FOUR, WILD,
    // Special HDU suits
    SPREADER, DOUBLE_SKIP, REVERSE_SKIP, BACKSTAB, DODGE, CLONE,
    DELAYED_BLAST, HARVESTER, HOT_DEATH, MYSTERY_DRAW,
    COMMUNISM, RECYCLER, SWAP, BLUE_SHIELD, PENN_STATE,
    AIDS, FUCK_YOU, FUCK_THIS_PERSON, HOLY_DEFENDER, MAGIC_FIVE,
    LUCK, YIN, YANG, VIRUS, CURE, PING, GLASNOST, GIFT,
    GOLD_COIN, TASTE_RAINBOW, CHOSEN_ONE, IDONT_LIKE_THESE,
    PLAGUE, QUITTER, MAD, MARTYR, NECROMANCER, PROPHET,
    FLOOD, SIXTY_NINE,
    // Four Horsemen
    DEATH, FAMINE, WAR, CONQUEST
}

enum class CardCategory { FIELD, DEFENSE, ATTACK, GLOBAL, TECHNICAL, STANDARD }

data class Card(
    val id: Int,
    val color: CardColor,
    val suit: CardSuit,
    val number: Int? = null,        // null for non-number cards
    val displayName: String,
    val category: CardCategory = CardCategory.STANDARD,
    val isDirectedAttack: Boolean = false,
    val isUnblockable: Boolean = false
) {
    val isFourHorseman: Boolean get() = suit in listOf(CardSuit.DEATH, CardSuit.FAMINE, CardSuit.WAR, CardSuit.CONQUEST)
    val isWild: Boolean get() = color == CardColor.WILD || suit in listOf(CardSuit.WILD, CardSuit.DELAYED_BLAST, CardSuit.MYSTERY_DRAW, CardSuit.TASTE_RAINBOW, CardSuit.YIN, CardSuit.YANG)

    fun canPlayOn(topCard: Card, currentColor: CardColor): Boolean {
        // Defense cards can be played on anything when defending
        if (category == CardCategory.DEFENSE) return true
        // Wild cards
        if (isWild) return true
        // Fuck You / Fuck This can be played on any card
        if (suit == CardSuit.FUCK_YOU || suit == CardSuit.FUCK_THIS_PERSON) return true
        // Magic 5 can be played on any card
        if (suit == CardSuit.MAGIC_FIVE) return true
        // Clone can be played on any card
        if (suit == CardSuit.CLONE) return true
        // Check color match
        if (color == currentColor) return true
        // Check suit match
        if (suit == topCard.suit) return true
        // Check number match
        if (number != null && number == topCard.number) return true
        // 69 card works as 6 or 9
        if (suit == CardSuit.SIXTY_NINE && topCard.number != null && (topCard.number == 6 || topCard.number == 9)) return true
        if (topCard.suit == CardSuit.SIXTY_NINE && number != null && (number == 6 || number == 9)) return true
        return false
    }
}

object CardFactory {
    private var nextId = 0
    private fun id() = nextId++

    fun createStandardDeck(): MutableList<Card> {
        val cards = mutableListOf<Card>()
        // Standard numbers 0-9 per color (with doubles for 1-9)
        for (color in listOf(CardColor.RED, CardColor.YELLOW, CardColor.GREEN, CardColor.BLUE)) {
            cards.add(Card(id(), color, CardSuit.NUMBER, 0, "${color.name} 0"))
            for (n in 1..9) {
                repeat(2) { cards.add(Card(id(), color, CardSuit.NUMBER, n, "${color.name} $n")) }
            }
            // Standard skips, reverses, draw 2s (2 each)
            repeat(2) {
                cards.add(Card(id(), color, CardSuit.SKIP, null, "${color.name} Skip", CardCategory.TECHNICAL))
                cards.add(Card(id(), color, CardSuit.REVERSE, null, "${color.name} Reverse", CardCategory.TECHNICAL))
                cards.add(Card(id(), color, CardSuit.DRAW_TWO, null, "${color.name} Draw 2", CardCategory.ATTACK))
            }
        }
        // Wilds (4 each)
        repeat(4) {
            cards.add(Card(id(), CardColor.WILD, CardSuit.WILD, null, "Wild", CardCategory.TECHNICAL))
            cards.add(Card(id(), CardColor.WILD, CardSuit.DRAW_FOUR, null, "Wild Draw 4", CardCategory.ATTACK))
        }
        return cards
    }

    fun createHotDeathCards(): MutableList<Card> {
        val cards = mutableListOf<Card>()

        // 69 card (x2) - Red & Yellow 6
        cards.add(Card(id(), CardColor.RED, CardSuit.SIXTY_NINE, 69, "69", CardCategory.STANDARD))
        cards.add(Card(id(), CardColor.YELLOW, CardSuit.SIXTY_NINE, 69, "69", CardCategory.STANDARD))

        // AIDS (x2) - Green 3
        repeat(2) { cards.add(Card(id(), CardColor.GREEN, CardSuit.AIDS, 3, "AIDS", CardCategory.DEFENSE)) }

        // Backstab (x4) - One of each Reverse
        for (color in listOf(CardColor.RED, CardColor.YELLOW, CardColor.GREEN, CardColor.BLUE)) {
            cards.add(Card(id(), color, CardSuit.BACKSTAB, null, "Backstab", CardCategory.ATTACK))
        }

        // Blue Shield (x2) - Blue 2
        repeat(2) { cards.add(Card(id(), CardColor.BLUE, CardSuit.BLUE_SHIELD, 2, "Blue Shield", CardCategory.DEFENSE)) }

        // Clone (x2) - Green 2
        repeat(2) { cards.add(Card(id(), CardColor.GREEN, CardSuit.CLONE, 2, "Clone", CardCategory.TECHNICAL)) }

        // Communism (x1) - Red 7
        cards.add(Card(id(), CardColor.RED, CardSuit.COMMUNISM, 7, "Communism", CardCategory.GLOBAL))

        // Conquest (x1) - Red 4 (Four Horseman)
        cards.add(Card(id(), CardColor.RED, CardSuit.CONQUEST, 4, "Conquest", CardCategory.FIELD, isDirectedAttack = false))

        // Cure (x4) - One of each 1
        for (color in listOf(CardColor.RED, CardColor.YELLOW, CardColor.GREEN, CardColor.BLUE)) {
            cards.add(Card(id(), color, CardSuit.CURE, 1, "Cure", CardCategory.TECHNICAL))
        }

        // Death (x1) - Red 4 (Four Horseman)
        cards.add(Card(id(), CardColor.RED, CardSuit.DEATH, 4, "Death", CardCategory.FIELD, isDirectedAttack = true, isUnblockable = true))

        // Delayed Blast (x2) - Wild
        repeat(2) { cards.add(Card(id(), CardColor.WILD, CardSuit.DELAYED_BLAST, null, "Delayed Blast", CardCategory.ATTACK)) }

        // Dodge (x4) - One of each 8
        for (color in listOf(CardColor.RED, CardColor.YELLOW, CardColor.GREEN, CardColor.BLUE)) {
            cards.add(Card(id(), color, CardSuit.DODGE, 8, "Dodge", CardCategory.DEFENSE))
        }

        // Double Skip (x4) - One of each Skip
        for (color in listOf(CardColor.RED, CardColor.YELLOW, CardColor.GREEN, CardColor.BLUE)) {
            cards.add(Card(id(), color, CardSuit.DOUBLE_SKIP, null, "Double Skip", CardCategory.TECHNICAL))
        }

        // Famine (x1) - Red 4 (Four Horseman)
        cards.add(Card(id(), CardColor.RED, CardSuit.FAMINE, 4, "Famine", CardCategory.FIELD, isDirectedAttack = true))

        // Fuck This Person In Particular (x1) - Blue 0
        cards.add(Card(id(), CardColor.BLUE, CardSuit.FUCK_THIS_PERSON, 0, "Fuck This Person In Particular", CardCategory.TECHNICAL, isDirectedAttack = true))

        // Fuck You (x1) - Blue 0
        cards.add(Card(id(), CardColor.BLUE, CardSuit.FUCK_YOU, 0, "Fuck You", CardCategory.DEFENSE))

        // Gift (x4) - One of each 5
        for (color in listOf(CardColor.RED, CardColor.YELLOW, CardColor.GREEN, CardColor.BLUE)) {
            cards.add(Card(id(), color, CardSuit.GIFT, 5, "Gift", CardCategory.TECHNICAL, isDirectedAttack = true, isUnblockable = true))
        }

        // Glasnost (x2) - Red 2
        repeat(2) { cards.add(Card(id(), CardColor.RED, CardSuit.GLASNOST, 2, "Glasnost", CardCategory.ATTACK, isDirectedAttack = true)) }

        // Gold Coin (x1) - Yellow 0
        cards.add(Card(id(), CardColor.YELLOW, CardSuit.GOLD_COIN, 0, "Gold Coin", CardCategory.TECHNICAL, isDirectedAttack = true, isUnblockable = true))

        // Harvester of Sorrows (x2) - Draw 4
        repeat(2) { cards.add(Card(id(), CardColor.WILD, CardSuit.HARVESTER, null, "Harvester of Sorrows", CardCategory.ATTACK, isUnblockable = true)) }

        // Holy Defender (x2) - Red 0, Yellow 0
        cards.add(Card(id(), CardColor.RED, CardSuit.HOLY_DEFENDER, 0, "Holy Defender", CardCategory.DEFENSE))
        cards.add(Card(id(), CardColor.YELLOW, CardSuit.HOLY_DEFENDER, 0, "Holy Defender", CardCategory.DEFENSE))

        // Hot Death (x2) - Draw 4
        repeat(2) { cards.add(Card(id(), CardColor.WILD, CardSuit.HOT_DEATH, null, "Hot Death", CardCategory.ATTACK)) }

        // I Don't Like These (x1) - Yellow 1
        cards.add(Card(id(), CardColor.YELLOW, CardSuit.IDONT_LIKE_THESE, 1, "I Don't Like These", CardCategory.TECHNICAL))

        // Luck (x1) - Green 4
        cards.add(Card(id(), CardColor.GREEN, CardSuit.LUCK, 4, "Luck", CardCategory.FIELD))

        // M.A.D. (x1) - Yellow 2
        cards.add(Card(id(), CardColor.YELLOW, CardSuit.MAD, 2, "M.A.D.", CardCategory.ATTACK, isDirectedAttack = true))

        // Magic 5 (x1) - Red 5
        cards.add(Card(id(), CardColor.RED, CardSuit.MAGIC_FIVE, 5, "Magic 5", CardCategory.DEFENSE))

        // Martyr (x1) - Red 1
        cards.add(Card(id(), CardColor.RED, CardSuit.MARTYR, 1, "Martyr", CardCategory.TECHNICAL, isDirectedAttack = true, isUnblockable = true))

        // Mystery Draw (x3) - Wild
        repeat(3) { cards.add(Card(id(), CardColor.WILD, CardSuit.MYSTERY_DRAW, null, "Mystery Draw", CardCategory.ATTACK)) }

        // Necromancer (x1) - Green 7
        cards.add(Card(id(), CardColor.GREEN, CardSuit.NECROMANCER, 7, "Necromancer", CardCategory.TECHNICAL))

        // Penn State (x2) - Blue 2
        repeat(2) { cards.add(Card(id(), CardColor.BLUE, CardSuit.PENN_STATE, 2, "Penn State", CardCategory.DEFENSE)) }

        // Ping (x3) - Blue 1
        repeat(3) { cards.add(Card(id(), CardColor.BLUE, CardSuit.PING, 1, "Ping", CardCategory.ATTACK, isDirectedAttack = true)) }

        // Plague (x1) - Green 6
        cards.add(Card(id(), CardColor.GREEN, CardSuit.PLAGUE, 6, "Plague", CardCategory.FIELD))

        // Prophet (x1) - Red 0
        cards.add(Card(id(), CardColor.RED, CardSuit.PROPHET, 0, "Prophet", CardCategory.FIELD, isDirectedAttack = true))

        // Quitter (x1) - Red 9
        cards.add(Card(id(), CardColor.RED, CardSuit.QUITTER, 9, "Quitter", CardCategory.ATTACK))

        // Recycler (x1) - Blue Reverse
        cards.add(Card(id(), CardColor.BLUE, CardSuit.RECYCLER, null, "Recycler", CardCategory.TECHNICAL))

        // Reverse Skip (x4) - One of each Skip
        for (color in listOf(CardColor.RED, CardColor.YELLOW, CardColor.GREEN, CardColor.BLUE)) {
            cards.add(Card(id(), color, CardSuit.REVERSE_SKIP, null, "Reverse Skip", CardCategory.TECHNICAL))
        }

        // Spreader (x4) - One of each Draw 2
        for (color in listOf(CardColor.RED, CardColor.YELLOW, CardColor.GREEN, CardColor.BLUE)) {
            cards.add(Card(id(), color, CardSuit.SPREADER, null, "Spreader", CardCategory.ATTACK, isUnblockable = false))
        }

        // Swap (x2) - Green & Yellow Reverse
        cards.add(Card(id(), CardColor.GREEN, CardSuit.SWAP, null, "Swap", CardCategory.TECHNICAL))
        cards.add(Card(id(), CardColor.YELLOW, CardSuit.SWAP, null, "Swap", CardCategory.TECHNICAL))

        // Taste the Rainbow (x1) - Wild
        cards.add(Card(id(), CardColor.WILD, CardSuit.TASTE_RAINBOW, null, "Taste the Rainbow", CardCategory.ATTACK))

        // The Chosen One (x1) - Yellow 1
        cards.add(Card(id(), CardColor.YELLOW, CardSuit.CHOSEN_ONE, 1, "The Chosen One", CardCategory.TECHNICAL))

        // The Flood (x1) - Blue 8
        cards.add(Card(id(), CardColor.BLUE, CardSuit.FLOOD, 8, "The Flood", CardCategory.GLOBAL))

        // Virus (x2) - Green 0
        repeat(2) { cards.add(Card(id(), CardColor.GREEN, CardSuit.VIRUS, 0, "Virus", CardCategory.ATTACK, isDirectedAttack = true)) }

        // War (x1) - Red 4 (Four Horseman)
        cards.add(Card(id(), CardColor.RED, CardSuit.WAR, 4, "War", CardCategory.FIELD))

        // Yin & Yang (x1 each) - Wild
        cards.add(Card(id(), CardColor.WILD, CardSuit.YIN, null, "Yin", CardCategory.FIELD))
        cards.add(Card(id(), CardColor.WILD, CardSuit.YANG, null, "Yang", CardCategory.FIELD))

        return cards
    }

    fun createFullDeck(): MutableList<Card> {
        val deck = createStandardDeck()
        deck.addAll(createHotDeathCards())
        deck.shuffle()
        return deck
    }
}
