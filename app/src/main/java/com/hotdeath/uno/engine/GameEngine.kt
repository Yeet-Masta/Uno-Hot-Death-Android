package com.hotdeath.uno.engine

import com.hotdeath.uno.model.*
import kotlin.random.Random

sealed class GameAction {
    data class PlayCard(val card: Card, val targetPlayerId: Int? = null, val chosenColor: CardColor? = null) : GameAction()
    object DrawCard : GameAction()
    data class CallUno(val targetPlayerId: Int? = null) : GameAction()  // null = calling for self
    data class JumpIn(val card: Card) : GameAction()
    data class ChooseColor(val color: CardColor) : GameAction()
    data class ChooseTarget(val playerId: Int) : GameAction()
    data class GiftCard(val card: Card) : GameAction()
    data class ConquestBattle(val armyCard: Card) : GameAction()
    data class AccuseQuitter(val suspectedPlayerId: Int) : GameAction()
}

sealed class GameEvent {
    data class CardPlayed(val player: Player, val card: Card) : GameEvent()
    data class CardsDrawn(val player: Player, val count: Int) : GameEvent()
    data class PlayerEliminated(val player: Player) : GameEvent()
    data class UnoCall(val player: Player, val success: Boolean) : GameEvent()
    data class GameWon(val winner: Player) : GameEvent()
    data class ApocalypseBegins(val message: String) : GameEvent()
    data class SpecialEffect(val description: String) : GameEvent()
    data class NeedColorChoice(val player: Player) : GameEvent()
    data class NeedTargetChoice(val player: Player, val cardPlayed: Card) : GameEvent()
    data class NeedGiftCard(val player: Player) : GameEvent()
    data class NeedConquestCard(val player: Player) : GameEvent()
    data class TurnChanged(val player: Player) : GameEvent()
    data class ShowHand(val victimPlayer: Player) : GameEvent()   // Glasnost / Prophet
}

class GameEngine(private val state: GameState) {

    var eventCallback: ((GameEvent) -> Unit)? = null

    private fun emit(event: GameEvent) = eventCallback?.invoke(event)

    // ─── GAME SETUP ─────────────────────────────────────────────────────────────

    fun startGame() {
        val deck = CardFactory.createFullDeck()
        state.drawPile.addAll(deck)
        state.players.forEach { it.reset() }
        state.eliminatedPlayers.clear()
        state.neutralFieldCards.clear()
        state.recyclerPile.clear()
        state.recyclerActive = false
        state.faminActive = false
        state.plagueCarrierId = null
        state.activeProphetId = null

        // Deal 8 cards to each player
        state.players.forEach { player ->
            val cards = state.drawCards(8)
            player.addCards(cards)
        }

        // Flip first card
        var firstCard = state.drawCard()!!
        while (firstCard.isFourHorseman) {
            state.neutralFieldCards.add(firstCard)
            emit(GameEvent.SpecialEffect("${firstCard.displayName} enters neutral play! First card is Red 4."))
            firstCard = state.drawCard() ?: createRedFour()
        }
        applyFirstCardStartCondition(firstCard)
        state.discardPile.add(firstCard)
        state.currentColor = firstCard.color.takeIf { it != CardColor.WILD } ?: CardColor.RED
        state.phase = GamePhase.PLAYING
        emit(GameEvent.TurnChanged(state.currentPlayer()))
    }

    private fun createRedFour(): Card {
        return Card(9999, CardColor.RED, CardSuit.NUMBER, 4, "Red 4")
    }

    private fun applyFirstCardStartCondition(card: Card) {
        when (card.suit) {
            CardSuit.REVERSE -> {
                state.direction = Direction.COUNTER_CLOCKWISE
                state.currentPlayerIndex = state.nextPlayerIndex()
                state.log("Reverse! Play starts right of dealer.")
            }
            CardSuit.SKIP -> {
                state.currentPlayerIndex = state.nextPlayerIndex(1)
                state.log("Skip! First player is skipped.")
            }
            CardSuit.DOUBLE_SKIP -> {
                state.currentPlayerIndex = state.nextPlayerIndex(2)
                state.log("Double Skip! First two players skipped.")
            }
            CardSuit.REVERSE_SKIP -> {
                state.direction = Direction.COUNTER_CLOCKWISE
                state.currentPlayerIndex = state.nextPlayerIndex(1)
                state.log("Reverse Skip!")
            }
            CardSuit.DRAW_TWO -> {
                // Attack dealer
                val dealer = state.currentPlayer()
                state.playerDrawCards(dealer, 2)
                advanceTurn()
            }
            CardSuit.DRAW_FOUR, CardSuit.HARVESTER, CardSuit.HOT_DEATH -> {
                val dealer = state.currentPlayer()
                val drawAmt = when (card.suit) { CardSuit.HOT_DEATH -> 8; else -> 4 }
                state.playerDrawCards(dealer, drawAmt)
                advanceTurn()
            }
            CardSuit.SPREADER -> {
                state.players.forEach { state.playerDrawCards(it, 2) }
            }
            CardSuit.QUITTER -> {
                eliminatePlayer(state.currentPlayer())
                state.log("Quitter as first card! Dealer is quitted!")
            }
            CardSuit.PLAGUE -> {
                state.plagueCarrierId = state.currentPlayer().id
                state.log("Plague is active! Released by dealer.")
            }
            else -> {}
        }
    }

    // ─── MAIN ACTION PROCESSING ──────────────────────────────────────────────────

    fun processAction(action: GameAction): Boolean {
        if (state.phase == GamePhase.GAME_OVER) return false
        return when (action) {
            is GameAction.PlayCard -> handlePlayCard(action)
            is GameAction.DrawCard -> handleDrawCard()
            is GameAction.CallUno -> handleCallUno(action)
            is GameAction.JumpIn -> handleJumpIn(action)
            is GameAction.ChooseColor -> handleChooseColor(action)
            is GameAction.ChooseTarget -> handleChooseTarget(action)
            is GameAction.GiftCard -> handleGiftCard(action)
            is GameAction.ConquestBattle -> handleConquestBattle(action)
            is GameAction.AccuseQuitter -> handleAccuseQuitter(action)
        }
    }

    private fun handlePlayCard(action: GameAction.PlayCard): Boolean {
        val player = state.currentPlayer()
        val card = action.card
        if (!player.hand.contains(card)) return false

        val topCard = state.topCard ?: return false
        if (!card.canPlayOn(topCard, state.currentColor)) return false

        // Famine check: if Famine is active, must play if possible
        // (enforced by game logic)

        player.removeCard(card)
        emit(GameEvent.CardPlayed(player, card))

        // Apply card effect
        applyCardEffect(card, player, action.targetPlayerId, action.chosenColor)

        // Check win condition
        if (player.handSize == 0) {
            checkWinCondition(player, card)
            return true
        }

        // Handle UNO call state
        if (player.handSize == 1 && !player.hasCalledUno) {
            player.hasCalledUno = false  // Must be called explicitly
        }

        return true
    }

    private fun applyCardEffect(card: Card, player: Player, targetId: Int?, chosenColor: CardColor?) {
        if (state.isApocalypse && !card.isFourHorseman) {
            // Apocalypse: all specials revert to base value, only color/number matter
            state.addToDiscard(card)
            advanceTurn()
            return
        }

        when (card.suit) {
            CardSuit.NUMBER, CardSuit.SIXTY_NINE -> {
                state.addToDiscard(card)
                advanceTurn()
            }
            CardSuit.SKIP -> {
                state.addToDiscard(card)
                advanceTurnSkipping(1)
            }
            CardSuit.REVERSE -> {
                state.addToDiscard(card)
                if (state.isInDuelMode()) advanceTurnSkipping(1)
                else {
                    state.direction = state.direction.flip()
                    advanceTurn()
                }
            }
            CardSuit.DRAW_TWO -> {
                state.addToDiscard(card)
                applyDrawAttack(player, 2, card)
            }
            CardSuit.DRAW_FOUR -> {
                state.addToDiscard(card)
                state.phase = GamePhase.AWAITING_COLOR_CHOICE
                applyDrawAttack(player, 4, card)
            }
            CardSuit.WILD -> {
                state.addToDiscard(card)
                state.phase = GamePhase.AWAITING_COLOR_CHOICE
                emit(GameEvent.NeedColorChoice(player))
            }
            CardSuit.SPREADER -> {
                state.addToDiscard(card)
                // Check Penn State holders
                val pennHolders = state.activePlayers.filter { it.hand.any { c -> c.suit == CardSuit.PENN_STATE } && it.id != player.id }
                if (pennHolders.isNotEmpty()) {
                    pennHolders.forEach { pennPlayer ->
                        state.playerDrawCards(player, 2)  // user of Spreader draws victim's 2
                        state.log("${pennPlayer.name} used Penn State! ${player.name} draws 2.")
                    }
                } else {
                    state.activePlayers.filter { it.id != player.id }.forEach {
                        state.playerDrawCards(it, 2)
                    }
                    state.log("${player.name} played Spreader! Everyone draws 2.")
                }
                // User goes again
                emit(GameEvent.SpecialEffect("${player.name} goes again!"))
            }
            CardSuit.DOUBLE_SKIP -> {
                state.addToDiscard(card)
                if (state.isInDuelMode()) advanceTurnSkipping(1)
                else advanceTurnSkipping(2)
            }
            CardSuit.REVERSE_SKIP -> {
                state.addToDiscard(card)
                if (state.isInDuelMode()) advanceTurnSkipping(1)
                else {
                    state.direction = state.direction.flip()
                    advanceTurnSkipping(1)
                }
            }
            CardSuit.BACKSTAB -> {
                state.addToDiscard(card)
                // Player before draws 2, direction reverses
                val prevDir = state.direction
                state.direction = prevDir.flip()
                val prevPlayer = state.activePlayers[state.nextPlayerIndex()]
                state.direction = prevDir
                state.playerDrawCards(prevPlayer, 2)
                state.direction = state.direction.flip()
                advanceTurn()
                state.log("${player.name} played Backstab! ${prevPlayer.name} draws 2.")
            }
            CardSuit.DELAYED_BLAST -> {
                state.addToDiscard(card)
                if (state.isInDuelMode()) {
                    // Acts as Draw 4
                    applyDrawAttack(player, 4, card)
                } else {
                    // Skip next, player after draws 4
                    advanceTurnSkipping(1)
                    // TODO: flag next player to draw 4 on their turn
                    val target = state.activePlayers[state.nextPlayerIndex()]
                    state.playerDrawCards(target, 4)
                    advanceTurnSkipping(1)
                    state.log("${player.name} played Delayed Blast! ${target.name} is hit for 4!")
                }
            }
            CardSuit.HARVESTER -> {
                state.addToDiscard(card)
                applyUnblockableDrawAttack(player, 4)
            }
            CardSuit.HOT_DEATH -> {
                state.addToDiscard(card)
                applyDrawAttack(player, 8, card)
                state.log("🔥 HOT DEATH! 🔥 Next player draws 8!")
            }
            CardSuit.DODGE -> {
                state.addToDiscard(card)
                // Redirect attack to next player
                val nextPlayer = state.activePlayers[state.nextPlayerIndex()]
                state.log("${player.name} dodged! ${nextPlayer.name} is now the target.")
                // The stack/attack transfers; advance and let next player be affected
                advanceTurn()
            }
            CardSuit.CLONE -> {
                state.addToDiscard(card)
                // Copies effect of card below it
                val below = state.discardPile.getOrNull(state.discardPile.size - 2)
                if (below != null) {
                    state.log("${player.name} cloned ${below.displayName}!")
                    applyCardEffect(below.copy(id = -1), player, targetId, chosenColor)
                } else {
                    advanceTurn()
                }
            }
            CardSuit.AIDS -> {
                state.addToDiscard(card)
                val stackAmt = state.stackInfo?.totalDraw ?: 0
                if (stackAmt > 0) {
                    val share = stackAmt / 2
                    val lastAttacker = findLastAttacker()
                    state.playerDrawCards(player, share)
                    lastAttacker?.let { state.playerDrawCards(it, share) }
                    state.stackInfo = null
                    state.log("${player.name} played AIDS! Draw split: $share each.")
                }
                advanceTurn()
            }
            CardSuit.BLUE_SHIELD -> {
                player.hasBlueShield = true
                player.fieldCards.add(card)
                state.addToDiscard(card)
                state.log("${player.name} activated Blue Shield!")
                advanceTurn()
            }
            CardSuit.FUCK_YOU -> {
                state.addToDiscard(card)
                state.direction = state.direction.flip()
                state.log("${player.name} played FUCK YOU! Attacks return!")
                // Attack reflects back to origin
                advanceTurn()
            }
            CardSuit.FUCK_THIS_PERSON -> {
                state.addToDiscard(card)
                if (targetId != null) {
                    val target = state.getPlayerById(targetId)
                    target?.let {
                        if (it.hasBlueShield) {
                            it.hasBlueShield = false
                            it.removeFieldCard(CardSuit.BLUE_SHIELD)
                            state.log("${it.name}'s Blue Shield was broken by Fuck This Person!")
                        }
                        state.log("${player.name} redirected all attacks to ${it.name}!")
                    }
                } else {
                    state.phase = GamePhase.AWAITING_TARGET_CHOICE
                    emit(GameEvent.NeedTargetChoice(player, card))
                }
                advanceTurn()
            }
            CardSuit.HOLY_DEFENDER -> {
                state.addToDiscard(card)
                state.stackInfo = null  // Block the attack
                // Can remove a Horseman
                state.log("${player.name} played Holy Defender! Attack blocked.")
                // Check if any Horsemen are active - prompt player in UI
                advanceTurn()
            }
            CardSuit.MAGIC_FIVE -> {
                state.addToDiscard(card)
                // Remove Hot Death contributions from stack
                val stack = state.stackInfo
                if (stack != null) {
                    val hotDeaths = stack.cards.filter { it.suit == CardSuit.HOT_DEATH }
                    val removedDraw = hotDeaths.size * 8
                    state.stackInfo = stack.copy(
                        totalDraw = (stack.totalDraw - removedDraw).coerceAtLeast(0),
                        cards = stack.cards.filter { it.suit != CardSuit.HOT_DEATH }.toMutableList()
                    )
                    state.log("${player.name} played Magic 5! Removed ${hotDeaths.size} Hot Death(s) from stack.")
                }
                advanceTurn()
            }
            CardSuit.COMMUNISM -> {
                state.addToDiscard(card)
                performCommunism()
            }
            CardSuit.RECYCLER -> {
                state.addToDiscard(card)
                state.recyclerActive = true
                state.direction = state.direction.flip()
                state.log("${player.name} played Recycler! Cards will accumulate in recycler pile.")
                advanceTurn()
            }
            CardSuit.SWAP -> {
                state.addToDiscard(card)
                state.direction = state.direction.flip()
                val prevPlayer = state.activePlayers[state.nextPlayerIndex()]
                // Swap hands
                val myHand = player.hand.toList()
                val theirHand = prevPlayer.hand.filter { it.category != CardCategory.FIELD }.toList()
                player.hand.clear()
                player.hand.addAll(theirHand)
                prevPlayer.hand.removeAll { it.category != CardCategory.FIELD }
                prevPlayer.hand.addAll(myHand)
                state.log("${player.name} swapped hands with ${prevPlayer.name}!")
                advanceTurn()
            }
            CardSuit.TASTE_RAINBOW -> {
                state.addToDiscard(card)
                val target = state.activePlayers[state.nextPlayerIndex()]
                performTasteRainbow(target)
            }
            CardSuit.CHOSEN_ONE -> {
                state.addToDiscard(card)
                performChosenOne(player)
            }
            CardSuit.IDONT_LIKE_THESE -> {
                val originalCount = player.handSize + 1  // +1 because we already removed this card
                state.addToDiscard(card)
                player.hand.clear()
                val newCards = state.drawCards(originalCount - 1)
                player.addCards(newCards)
                state.log("${player.name} played I Don't Like These! Discarded hand and drew ${ originalCount - 1} new cards.")
                advanceTurn()
            }
            CardSuit.LUCK -> {
                player.activateFieldCard(card)
                state.log("${player.name} activated Luck! Draws 1 less card.")
                advanceTurn()
            }
            CardSuit.YIN, CardSuit.YANG -> {
                player.activateFieldCard(card)
                state.log("${player.name} activated ${card.displayName}!")
                checkYinYangTeam()
                advanceTurn()
            }
            CardSuit.VIRUS -> {
                if (targetId != null) {
                    val target = state.getPlayerById(targetId)
                    target?.virusCount = (target?.virusCount ?: 0) + 1
                    target?.fieldCards?.add(card)
                    state.addToDiscard(card)
                    state.log("${player.name} infected ${target?.name} with Virus!")
                } else {
                    state.phase = GamePhase.AWAITING_TARGET_CHOICE
                    emit(GameEvent.NeedTargetChoice(player, card))
                }
                advanceTurn()
            }
            CardSuit.CURE -> {
                state.addToDiscard(card)
                if (player.virusCount > 0) {
                    player.virusCount--
                    state.log("${player.name} used Cure!")
                }
                advanceTurn()
            }
            CardSuit.PING -> {
                val target = targetId?.let { state.getPlayerById(it) }
                    ?: state.activePlayers[state.nextPlayerIndex()]
                state.addToDiscard(card)
                state.playerDrawCards(target, 1)
                state.log("${player.name} pinged ${target.name}! They draw 1.")
                advanceTurn()
            }
            CardSuit.GLASNOST -> {
                val target = targetId?.let { state.getPlayerById(it) }
                    ?: state.activePlayers[state.nextPlayerIndex()]
                state.addToDiscard(card)
                emit(GameEvent.ShowHand(target))
                state.log("${player.name} played Glasnost on ${target.name}! Hand revealed!")
                advanceTurn()
            }
            CardSuit.GIFT -> {
                state.addToDiscard(card)
                if (player.handSize == 0) {
                    // Can't gift last card (already played this one, so hand is whatever's left)
                    advanceTurn()
                } else {
                    state.pendingGiftSourceId = player.id
                    state.phase = GamePhase.AWAITING_CARD_GIFT
                    emit(GameEvent.NeedGiftCard(player))
                }
            }
            CardSuit.GOLD_COIN -> {
                state.addToDiscard(card)
                performGoldCoin(player, targetId)
            }
            CardSuit.PLAGUE -> {
                player.fieldCards.add(card)
                state.plagueCarrierId = player.id
                state.addToDiscard(card)
                state.log("☣️ ${player.name} played Plague! Everyone draws an extra card each turn.")
                advanceTurn()
            }
            CardSuit.QUITTER -> {
                state.addToDiscard(card)
                val target = state.activePlayers[state.nextPlayerIndex()]
                if (target.isYinYangImmune) {
                    state.log("${target.name} is immune (Yin+Yang)! Quitter had no effect.")
                } else {
                    eliminatePlayer(target)
                    state.log("💀 ${player.name} played Quitter! ${target.name} is out!")
                }
                advanceTurn()
            }
            CardSuit.MAD -> {
                state.addToDiscard(card)
                val target = targetId?.let { state.getPlayerById(it) }
                if (target != null) {
                    eliminatePlayer(player)
                    eliminatePlayer(target)
                    state.log("💥 M.A.D.! ${player.name} and ${target.name} are BOTH eliminated!")
                } else {
                    state.phase = GamePhase.AWAITING_TARGET_CHOICE
                    emit(GameEvent.NeedTargetChoice(player, card))
                }
            }
            CardSuit.MARTYR -> {
                state.addToDiscard(card)
                val target = targetId?.let { state.getPlayerById(it) }
                if (target != null) {
                    target.addCards(player.hand.toList())
                    player.hand.clear()
                    eliminatePlayer(player)
                    state.log("🕊️ ${player.name} martyred themselves! Gave all cards to ${target.name}.")
                } else {
                    state.phase = GamePhase.AWAITING_TARGET_CHOICE
                    emit(GameEvent.NeedTargetChoice(player, card))
                }
            }
            CardSuit.MYSTERY_DRAW -> {
                state.addToDiscard(card)
                val below = state.discardPile.getOrNull(state.discardPile.size - 2)
                val target = state.activePlayers[state.nextPlayerIndex()]
                val drawAmt = below?.number ?: 0
                if (drawAmt > 0) {
                    state.playerDrawCards(target, drawAmt)
                    state.log("${player.name} played Mystery Draw! ${target.name} draws $drawAmt.")
                } else {
                    state.log("${player.name} played Mystery Draw on a non-number card. Acts as Wild.")
                    state.phase = GamePhase.AWAITING_COLOR_CHOICE
                    emit(GameEvent.NeedColorChoice(player))
                    return
                }
                advanceTurn()
            }
            CardSuit.NECROMANCER -> {
                state.addToDiscard(card)
                if (state.eliminatedPlayers.isNotEmpty()) {
                    // In UI: show list of eliminated, pick one to revive
                    state.log("${player.name} played Necromancer!")
                    // TODO: emit event for UI to show eliminated players choice
                }
                advanceTurn()
            }
            CardSuit.PROPHET -> {
                player.fieldCards.add(card)
                state.activeProphetId = player.id
                state.addToDiscard(card)
                state.log("${player.name} is now the Prophet!")
                // Prophet chooses a victim to see hand
                state.phase = GamePhase.AWAITING_TARGET_CHOICE
                emit(GameEvent.NeedTargetChoice(player, card))
            }
            CardSuit.FLOOD -> {
                state.addToDiscard(card)
                performFlood()
            }
            CardSuit.PENN_STATE -> {
                // Penn State is a defense card; can only be played in response to Spreader
                state.addToDiscard(card)
                advanceTurn()
            }
            // Four Horsemen
            CardSuit.DEATH -> {
                player.fieldCards.add(card)  // Stays in play
                val target = targetId?.let { state.getPlayerById(it) }
                if (target != null) {
                    performDeath(player, target, card)
                } else {
                    state.phase = GamePhase.AWAITING_TARGET_CHOICE
                    emit(GameEvent.NeedTargetChoice(player, card))
                }
                checkApocalypse()
            }
            CardSuit.FAMINE -> {
                state.faminActive = true
                state.neutralFieldCards.add(card)  // Global field
                state.log("🌾 Famine is active! All players must play if possible.")
                checkApocalypse()
                advanceTurn()
            }
            CardSuit.WAR -> {
                state.neutralFieldCards.add(card)
                performWar()
                checkApocalypse()
                advanceTurn()
            }
            CardSuit.CONQUEST -> {
                player.activateFieldCard(card)
                state.log("⚔️ ${player.name} activates Conquest!")
                checkApocalypse()
                advanceTurn()
            }
            else -> {
                state.addToDiscard(card)
                advanceTurn()
            }
        }
    }

    // ─── SPECIAL ACTIONS ────────────────────────────────────────────────────────

    private fun applyDrawAttack(attacker: Player, amount: Int, card: Card) {
        val stack = state.stackInfo
        if (stack != null) {
            // Add to stack
            val newStack = stack.copy(
                totalDraw = stack.totalDraw + amount,
                cards = (stack.cards + card).toMutableList(),
                endsWithHarvester = card.suit == CardSuit.HARVESTER
            )
            state.stackInfo = newStack
        } else {
            state.stackInfo = StackInfo(amount, mutableListOf(card), card.suit == CardSuit.HARVESTER)
        }
        advanceTurn()
        val target = state.currentPlayer()
        state.log("${attacker.name} attacks! Stack is now ${state.stackInfo?.totalDraw ?: amount} cards.")
        // If next player can't defend, force draw
        val canDefend = target.hand.any { canDefend(it, state.stackInfo!!) }
        if (!canDefend) {
            resolveStack(target)
        }
    }

    private fun applyUnblockableDrawAttack(attacker: Player, amount: Int) {
        val target = state.activePlayers[state.nextPlayerIndex()]
        // Harvester breaks Blue Shield
        if (target.hasBlueShield) {
            target.hasBlueShield = false
            target.removeFieldCard(CardSuit.BLUE_SHIELD)
            state.log("${attacker.name}'s Harvester broke ${target.name}'s Blue Shield!")
        }
        state.playerDrawCards(target, amount)
        advanceTurnSkipping(1)
    }

    private fun resolveStack(target: Player) {
        val stack = state.stackInfo ?: return
        var drawAmt = stack.totalDraw

        // Blue Shield logic
        if (target.hasBlueShield && !stack.endsWithHarvester) {
            if (drawAmt >= 4) {
                target.hasBlueShield = false
                target.removeFieldCard(CardSuit.BLUE_SHIELD)
                state.log("${target.name}'s Blue Shield absorbed the attack and broke!")
            } else {
                target.hasBlueShield = false
                target.removeFieldCard(CardSuit.BLUE_SHIELD)
                state.log("${target.name}'s Blue Shield blocked the attack!")
                drawAmt = 0
            }
            state.stackInfo = null
            advanceTurn()
            return
        }

        // Yin/Yang immunity (unless Harvester)
        if (target.isYinYangImmune && !stack.endsWithHarvester) {
            state.log("${target.name} is immune (Yin+Yang)! Stack blocked.")
            state.stackInfo = null
            advanceTurn()
            return
        }

        state.playerDrawCards(target, drawAmt)
        state.stackInfo = null
        advanceTurnSkipping(1)
    }

    private fun canDefend(card: Card, stack: StackInfo): Boolean {
        return when (card.suit) {
            CardSuit.DRAW_TWO, CardSuit.BACKSTAB -> stack.cards.any { it.suit == CardSuit.DRAW_TWO }
            CardSuit.DRAW_FOUR, CardSuit.HARVESTER, CardSuit.HOT_DEATH, CardSuit.DELAYED_BLAST ->
                stack.cards.any { it.suit in listOf(CardSuit.DRAW_FOUR, CardSuit.HARVESTER, CardSuit.HOT_DEATH) }
            CardSuit.AIDS -> true
            CardSuit.DODGE -> !stack.endsWithHarvester
            CardSuit.HOLY_DEFENDER -> !stack.endsWithHarvester
            CardSuit.BLUE_SHIELD -> true
            CardSuit.MAGIC_FIVE -> stack.cards.any { it.suit == CardSuit.HOT_DEATH }
            else -> false
        }
    }

    private fun performCommunism() {
        val allCards = state.activePlayers.flatMap { it.hand }.shuffled().toMutableList()
        val perPlayer = allCards.size / state.activePlayers.size
        state.activePlayers.forEach { player ->
            player.hand.clear()
        }
        var idx = 0
        state.activePlayers.forEach { player ->
            val cards = allCards.subList(idx, minOf(idx + perPlayer, allCards.size))
            player.addCards(cards.toList())
            idx += perPlayer
            // Activate any field cards found in new hand
            player.hand.filter { it.category == CardCategory.FIELD }.forEach { fc ->
                player.activateFieldCard(fc)
            }
        }
        state.log("☭ Communism! Cards redistributed among all players.")
        advanceTurn()
    }

    private fun performTasteRainbow(target: Player) {
        val colorsFound = mutableSetOf<CardColor>()
        val drawn = mutableListOf<Card>()
        while (colorsFound.size < 4) {
            val card = state.drawCard() ?: break
            drawn.add(card)
            if (card.isWild) break
            colorsFound.add(card.color)
        }
        target.addCards(drawn)
        state.log("🌈 ${target.name} tastes the rainbow! Drew ${drawn.size} cards.")
        advanceTurnSkipping(1)
    }

    private fun performChosenOne(player: Player) {
        val drawn = state.drawCards(5)
        // In UI: show 5 cards, player picks 1 to keep, other 4 go back on top in order chosen
        // For AI: pick the best card
        player.addCards(drawn)
        state.log("${player.name} is The Chosen One! Drew 5, picks 1.")
        advanceTurn()
    }

    private fun performDeath(caster: Player, target: Player, deathCard: Card) {
        val flipped = state.drawCard()
        val countdown = if (flipped?.number != null) flipped.number else 4
        target.deathCountdown = countdown
        flipped?.let { state.discardPile.add(it) }
        state.log("💀 Death is upon ${target.name}! They have $countdown round(s) to live.")
        advanceTurn()
    }

    private fun performWar() {
        state.activePlayers.forEach { player ->
            val warCard = state.drawCard()
            if (warCard != null && !warCard.isWild) {
                player.warBannedColor = warCard.color
                player.hand.add(warCard)  // Placed face-up but put in hand for reference
                state.log("⚔️ War! ${player.name} cannot play ${warCard.color.name} cards.")
            }
        }
    }

    private fun performGoldCoin(player: Player, targetId: Int?) {
        val cardBank = state.activePlayers.size
        // Simulate coin flip
        val faceUp = Random.nextBoolean()
        if (faceUp) {
            state.log("${player.name} flipped Gold Coin — FACE UP! Distributing $cardBank cards.")
            // In UI: let player choose who gets cards
            // For now, distribute to random players
            repeat(cardBank) {
                val randPlayer = state.activePlayers.filter { it.id != player.id }.randomOrNull()
                randPlayer?.let {
                    state.drawCard()?.let { card -> it.addCard(card) }
                }
            }
        } else {
            state.log("${player.name} flipped Gold Coin — FACE DOWN! No cards distributed.")
        }
        advanceTurn()
    }

    private fun performFlood() {
        state.log("🌊 The Flood! All field cards discarded (except Horsemen and Yin/Yang).")
        state.activePlayers.forEach { player ->
            val preserved = listOf(CardSuit.DEATH, CardSuit.WAR, CardSuit.CONQUEST, CardSuit.YIN, CardSuit.YANG)
            val toDiscard = player.fieldCards.filter { it.suit !in preserved }
            toDiscard.forEach { card ->
                player.fieldCards.remove(card)
                state.discardPile.add(card)
                when (card.suit) {
                    CardSuit.LUCK -> player.hasLuck = false
                    CardSuit.BLUE_SHIELD -> player.hasBlueShield = false
                    CardSuit.PLAGUE -> state.plagueCarrierId = null
                    else -> {}
                }
            }
        }
        // Remove Plague and Famine from neutral
        val plagueCard = state.neutralFieldCards.firstOrNull { it.suit == CardSuit.PLAGUE }
        plagueCard?.let { state.neutralFieldCards.remove(it); state.plagueCarrierId = null }
        val famineCard = state.neutralFieldCards.firstOrNull { it.suit == CardSuit.FAMINE }
        famineCard?.let { state.neutralFieldCards.remove(it); state.faminActive = false }
        advanceTurn()
    }

    private fun checkYinYangTeam() {
        val yinHolder = state.activePlayers.firstOrNull { it.yinActive && !it.yangActive }
        val yangHolder = state.activePlayers.firstOrNull { it.yangActive && !it.yinActive }
        if (yinHolder != null && yangHolder != null && yinHolder.id != yangHolder.id) {
            // Form a team - keep hand of whoever has bigger hand
            val keep = if (yinHolder.handSize >= yangHolder.handSize) yinHolder else yangHolder
            val discard = if (keep == yinHolder) yangHolder else yinHolder
            keep.addCards(discard.hand.toList())
            discard.hand.clear()
            keep.teamPartnerId = discard.id
            state.log("☯️ Yin and Yang unite! ${yinHolder.name} and ${yangHolder.name} form a team!")
        }
    }

    private fun checkApocalypse() {
        if (state.isApocalypse && state.phase != GamePhase.APOCALYPSE) {
            state.phase = GamePhase.APOCALYPSE
            emit(GameEvent.ApocalypseBegins("THE APOCALYPSE BEGINS! All special effects are nullified. Original 1971 Uno rules apply!"))
            state.log("🌑 THE APOCALYPSE! All special cards return to base values.")
        }
    }

    private fun findLastAttacker(): Player? {
        val stack = state.stackInfo ?: return null
        // Find who played the last card in the stack
        return null  // Simplified; would need attack source tracking
    }

    // ─── TURN MANAGEMENT ────────────────────────────────────────────────────────

    private fun advanceTurn() {
        tickDeathCountdowns()
        tickPlague()
        state.currentPlayerIndex = state.nextPlayerIndex()
        checkWinConditions()
        emit(GameEvent.TurnChanged(state.currentPlayer()))
    }

    private fun advanceTurnSkipping(skips: Int) {
        tickDeathCountdowns()
        tickPlague()
        state.currentPlayerIndex = state.nextPlayerIndex(skips)
        checkWinConditions()
        emit(GameEvent.TurnChanged(state.currentPlayer()))
    }

    private fun tickDeathCountdowns() {
        state.activePlayers.forEach { player ->
            if (player.deathCountdown > 0) {
                player.deathCountdown--
                if (player.deathCountdown <= 0) {
                    eliminatePlayer(player)
                    state.log("💀 Death's clock ran out! ${player.name} has been eliminated!")
                }
            }
        }
    }

    private fun tickPlague() {
        val carrierId = state.plagueCarrierId ?: return
        if (state.currentPlayer().id == carrierId) {
            // Plague carrier plays their plague on top this turn
            val carrier = state.currentPlayer()
            val plagueCard = carrier.fieldCards.firstOrNull { it.suit == CardSuit.PLAGUE }
            if (plagueCard != null) {
                carrier.fieldCards.remove(plagueCard)
                state.discardPile.add(plagueCard)
                state.plagueCarrierId = null
                state.log("☣️ ${carrier.name}'s Plague ends!")
            }
        } else {
            // All non-skipped players draw extra card due to plague
            // (handled in playerDrawCards / turn processing)
        }
    }

    private fun handleDrawCard(): Boolean {
        val player = state.currentPlayer()
        val card = state.drawCard() ?: return false
        player.addCard(card)

        // Plague causes extra draw
        if (state.plagueCarrierId != null) {
            val extra = state.drawCard()
            extra?.let { player.addCard(it) }
        }

        // Virus extra draw
        if (player.virusCount > 0) {
            repeat(player.virusCount) {
                state.drawCard()?.let { player.addCard(it) }
            }
        }

        // Plague card auto-played if drawn
        if (card.suit == CardSuit.PLAGUE) {
            player.hand.remove(card)
            player.fieldCards.add(card)
            state.plagueCarrierId = player.id
            state.log("${player.name} drew Plague! It is immediately put into play.")
        }

        emit(GameEvent.CardsDrawn(player, 1))
        state.log("${player.name} draws a card.")
        advanceTurn()
        return true
    }

    private fun handleCallUno(action: GameAction.CallUno): Boolean {
        if (action.targetPlayerId == null) {
            // Calling UNO for self
            val player = state.currentPlayer()
            if (player.handSize == 1) {
                player.hasCalledUno = true
                emit(GameEvent.UnoCall(player, true))
                state.log("${player.name} calls UNO!")
                return true
            }
        } else {
            // Catching someone who didn't call UNO
            val target = state.getPlayerById(action.targetPlayerId)
            if (target != null && target.handSize == 1 && !target.hasCalledUno) {
                target.addCards(state.drawCards(2))
                emit(GameEvent.UnoCall(target, false))
                state.log("${target.name} didn't call UNO! They draw 2 cards.")
                return true
            } else {
                // Wrong accusation, caller draws 2
                val caller = state.currentPlayer()
                caller.addCards(state.drawCards(2))
                state.log("Wrong UNO accusation! ${caller.name} draws 2.")
            }
        }
        return false
    }

    private fun handleJumpIn(action: GameAction.JumpIn): Boolean {
        val card = action.card
        val topCard = state.topCard ?: return false
        // Must match color, number, AND text
        if (card.color != topCard.color || card.number != topCard.number || card.suit != topCard.suit) {
            // Wrong jump-in = penalty
            val jumper = state.players.firstOrNull { it.hand.contains(card) } ?: return false
            jumper.addCards(state.drawCards(2))
            state.log("Wrong jump-in! ${jumper.name} draws 2.")
            return false
        }
        val jumper = state.players.firstOrNull { it.hand.contains(card) } ?: return false
        jumper.removeCard(card)
        state.addToDiscard(card)
        state.currentPlayerIndex = state.activePlayers.indexOf(jumper)
        emit(GameEvent.CardPlayed(jumper, card))
        state.log("${jumper.name} JUMPS IN with ${card.displayName}!")
        applyCardEffect(card, jumper, null, null)
        return true
    }

    private fun handleChooseColor(action: GameAction.ChooseColor): Boolean {
        state.currentColor = action.color
        state.phase = GamePhase.PLAYING
        state.log("Color changed to ${action.color.name}.")
        advanceTurn()
        return true
    }

    private fun handleChooseTarget(action: GameAction.ChooseTarget): Boolean {
        state.phase = GamePhase.PLAYING
        // Handle based on last card played
        val lastCard = state.topCard ?: return false
        val player = state.currentPlayer()
        val target = state.getPlayerById(action.playerId) ?: return false
        applyCardEffect(lastCard, player, action.playerId, null)
        return true
    }

    private fun handleGiftCard(action: GameAction.GiftCard): Boolean {
        val sourceId = state.pendingGiftSourceId ?: return false
        val source = state.getPlayerById(sourceId) ?: return false
        // In a real game, gift is discreet. For digital, we handle secretly.
        // The recipient is specified via pendingDirectedAttackTarget
        val targetId = state.pendingDirectedAttackTarget
        val target = targetId?.let { state.getPlayerById(it) } ?: return false
        if (source.hand.contains(action.card)) {
            source.removeCard(action.card)
            target.addCard(action.card)
            state.log("${source.name} gifted a card to ${target.name}.")
        }
        state.pendingGiftCard = null
        state.pendingGiftSourceId = null
        state.phase = GamePhase.PLAYING
        advanceTurn()
        return true
    }

    private fun handleConquestBattle(action: GameAction.ConquestBattle): Boolean {
        // Handled separately when both players have committed army cards
        advanceTurn()
        return true
    }

    private fun handleAccuseQuitter(action: GameAction.AccuseQuitter): Boolean {
        val accused = state.getPlayerById(action.suspectedPlayerId) ?: return false
        val hasQuitter = accused.hand.any { it.suit == CardSuit.QUITTER }
        if (hasQuitter) {
            eliminatePlayer(accused)
            state.log("${accused.name} was caught with Quitter! They're out!")
        } else {
            eliminatePlayer(state.currentPlayer())
            state.log("Wrong Quitter accusation! ${state.currentPlayer().name} is eliminated!")
        }
        return true
    }

    // ─── ELIMINATION & WIN CONDITIONS ────────────────────────────────────────────

    fun eliminatePlayer(player: Player) {
        player.isEliminated = true
        player.hand.clear()
        state.eliminatedPlayers.add(player)
        emit(GameEvent.PlayerEliminated(player))
        state.log("💀 ${player.name} has been eliminated!")
        checkWinConditions()
    }

    private fun checkWinCondition(player: Player, lastCard: Card) {
        // Card's ending effects
        if (state.gameMode == GameMode.ELIMINATION) {
            // In elimination mode, ending activates effects
        } else {
            // In standard, ending on a special card does not activate
        }
        if (player.hand.isEmpty()) {
            // Special ending rules
            if (lastCard.suit == CardSuit.GOLD_COIN) {
                val faceUp = Random.nextBoolean()
                if (!faceUp) {
                    state.playerDrawCards(player, 1)
                    state.log("${player.name} ended on Gold Coin — face DOWN! They're back in!")
                    return
                }
            }
            if (!player.hasCalledUno) {
                // Must have called UNO
                state.playerDrawCards(player, 2)
                state.log("${player.name} forgot to call UNO! Drawing 2.")
                return
            }
            declareWinner(player)
        }
    }

    private fun checkWinConditions() {
        val remaining = state.activePlayers
        if (remaining.size == 1) {
            if (state.gameMode == GameMode.STANDARD) {
                // Last remaining player wins only if they have no cards, but in HDU the winner is who goes out first
            } else {
                // Elimination: last one standing loses
                state.log("${remaining[0].name} is the last one standing — they LOSE in elimination mode!")
            }
        }
        if (remaining.isEmpty()) {
            state.phase = GamePhase.GAME_OVER
        }
    }

    private fun declareWinner(winner: Player) {
        state.phase = GamePhase.GAME_OVER
        emit(GameEvent.GameWon(winner))
        state.log("🏆 ${winner.name} wins the game!")
    }
}

fun Direction.flip(): Direction =
    if (this == Direction.CLOCKWISE) Direction.COUNTER_CLOCKWISE else Direction.CLOCKWISE
