package com.hotdeath.uno.engine

import com.hotdeath.uno.model.*

class AIPlayer(private val player: Player, private val difficulty: AIDifficulty = AIDifficulty.MEDIUM) {

    enum class AIDifficulty { EASY, MEDIUM, HARD }

    fun decideTurn(state: GameState): GameAction {
        val topCard = state.topCard ?: return GameAction.DrawCard
        val playable = player.hand.filter { it.canPlayOn(topCard, state.currentColor) }

        // Call UNO if at 1 card
        if (player.handSize == 1 && !player.hasCalledUno) {
            return GameAction.CallUno(null)
        }

        // If stack is building, try to stack or defend
        val stack = state.stackInfo
        if (stack != null) {
            val stackers = playable.filter { canContributeToStack(it, stack) }
            if (stackers.isNotEmpty()) return GameAction.PlayCard(stackers.first())
            val defenders = playable.filter { it.category == CardCategory.DEFENSE }
            if (defenders.isNotEmpty()) return GameAction.PlayCard(defenders.first())
            // Must draw
            return GameAction.DrawCard
        }

        if (playable.isEmpty()) return GameAction.DrawCard

        // Choose best card to play
        val chosen = chooseBestCard(playable, state)
        val targetId = chooseTarget(chosen, state)
        val chosenColor = if (chosen.isWild) chooseBestColor() else null

        return GameAction.PlayCard(chosen, targetId, chosenColor)
    }

    private fun canContributeToStack(card: Card, stack: StackInfo): Boolean {
        val topStackCard = stack.cards.lastOrNull() ?: return false
        return when (topStackCard.suit) {
            CardSuit.DRAW_TWO -> card.suit == CardSuit.DRAW_TWO || card.suit == CardSuit.CLONE
            CardSuit.DRAW_FOUR, CardSuit.HARVESTER, CardSuit.HOT_DEATH ->
                card.suit in listOf(CardSuit.DRAW_FOUR, CardSuit.HARVESTER, CardSuit.HOT_DEATH)
            else -> false
        }
    }

    private fun chooseBestCard(playable: List<Card>, state: GameState): Card {
        // Priority: attack cards > wilds > field cards > number cards
        val priority = listOf(
            CardSuit.HOT_DEATH, CardSuit.HARVESTER, CardSuit.DRAW_FOUR,
            CardSuit.QUITTER, CardSuit.MAD, CardSuit.SPREADER,
            CardSuit.DELAYED_BLAST, CardSuit.DRAW_TWO, CardSuit.BACKSTAB,
            CardSuit.SKIP, CardSuit.DOUBLE_SKIP, CardSuit.REVERSE_SKIP,
            CardSuit.REVERSE, CardSuit.DODGE, CardSuit.FUCK_YOU,
            CardSuit.PING, CardSuit.VIRUS, CardSuit.GLASNOST,
            CardSuit.LUCK, CardSuit.BLUE_SHIELD,
            CardSuit.WILD, CardSuit.MYSTERY_DRAW, CardSuit.TASTE_RAINBOW,
            CardSuit.COMMUNISM, CardSuit.RECYCLER,
        )
        for (suit in priority) {
            val found = playable.firstOrNull { it.suit == suit }
            if (found != null) return found
        }
        // Play highest number card to get rid of deadweight
        return playable.maxByOrNull { it.number ?: 0 } ?: playable.first()
    }

    private fun chooseTarget(card: Card, state: GameState): Int? {
        if (!card.isDirectedAttack) return null
        // Target player with least cards (threat)
        val others = state.activePlayers.filter { it.id != player.id }
        return when (difficulty) {
            AIDifficulty.EASY -> others.randomOrNull()?.id
            AIDifficulty.MEDIUM -> others.minByOrNull { it.handSize }?.id
            AIDifficulty.HARD -> {
                // Target whoever is closest to winning
                others.minByOrNull { it.handSize }?.id
            }
        }
    }

    private fun chooseBestColor(): CardColor {
        val colorCounts = player.hand.groupingBy { it.color }.eachCount()
        return colorCounts.maxByOrNull { it.value }?.key?.takeIf { it != CardColor.WILD }
            ?: CardColor.RED
    }

    fun shouldCallUnoOnOthers(state: GameState): Int? {
        return state.activePlayers
            .firstOrNull { it.id != player.id && it.handSize == 1 && !it.hasCalledUno }?.id
    }

    fun shouldAccuseQuitter(state: GameState): Int? {
        if (difficulty != AIDifficulty.HARD) return null
        // In hard mode, AI might sometimes accuse (not perfectly, as it can't see hands)
        return null  // AI can't really know who has Quitter without Prophet
    }
}
