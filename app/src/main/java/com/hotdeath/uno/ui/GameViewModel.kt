package com.hotdeath.uno.ui

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hotdeath.uno.engine.*
import com.hotdeath.uno.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class GameUiState(
    val phase: GamePhase = GamePhase.SETUP,
    val currentPlayerName: String = "",
    val currentPlayerIsHuman: Boolean = false,
    val humanHand: List<Card> = emptyList(),
    val playerInfoList: List<PlayerInfo> = emptyList(),
    val topCard: Card? = null,
    val currentColor: CardColor = CardColor.RED,
    val message: String = "",
    val actionLog: List<String> = emptyList(),
    val playableCardIds: Set<Int> = emptySet(),
    val stackInfo: StackInfo? = null,
    val recyclerActive: Boolean = false,
    val horsemenActive: List<CardSuit> = emptyList(),
    val isApocalypse: Boolean = false,
    val eliminatedPlayers: List<String> = emptyList(),
    val winner: String? = null,
    val needColorChoice: Boolean = false,
    val needTargetChoice: Boolean = false,
    val targetChoiceCard: Card? = null,
    val availableTargets: List<PlayerInfo> = emptyList(),
    val showOpponentHand: List<Card>? = null,  // For Glasnost/Prophet
    val showOpponentName: String? = null
)

data class PlayerInfo(
    val id: Int,
    val name: String,
    val cardCount: Int,
    val isCurrentPlayer: Boolean,
    val isEliminated: Boolean,
    val hasUno: Boolean,
    val fieldCardNames: List<String>,
    val hasBlueShield: Boolean,
    val virusCount: Int,
    val deathCountdown: Int
)

class GameViewModel : ViewModel() {

    private val _uiState = MutableLiveData(GameUiState())
    val uiState: LiveData<GameUiState> = _uiState

    private lateinit var state: GameState
    private lateinit var engine: GameEngine
    private val aiPlayers = mutableMapOf<Int, AIPlayer>()
    private var humanPlayerId: Int = 0

    fun initGame(playerCount: Int, difficulty: AIPlayer.AIDifficulty = AIPlayer.AIDifficulty.MEDIUM, mode: GameMode = GameMode.STANDARD) {
        val players = mutableListOf<Player>()
        players.add(Player(0, "You", isHuman = true))
        humanPlayerId = 0
        for (i in 1 until playerCount) {
            val ai = Player(i, "CPU ${i}", isHuman = false)
            players.add(ai)
            aiPlayers[i] = AIPlayer(ai, difficulty)
        }

        state = GameState(players, mode)
        engine = GameEngine(state)
        engine.eventCallback = { event -> handleGameEvent(event) }
        engine.startGame()
        updateUiState()
    }

    private fun handleGameEvent(event: GameEvent) {
        when (event) {
            is GameEvent.TurnChanged -> {
                updateUiState()
                if (!event.player.isHuman) {
                    scheduleAiTurn(event.player)
                }
            }
            is GameEvent.NeedColorChoice -> {
                if (event.player.isHuman) {
                    _uiState.value = _uiState.value?.copy(needColorChoice = true)
                } else {
                    val ai = aiPlayers[event.player.id]
                    val color = ai?.decideTurn(state)
                    viewModelScope.launch {
                        delay(500)
                        engine.processAction(GameAction.ChooseColor(
                            (color as? GameAction.PlayCard)?.chosenColor ?: CardColor.RED
                        ))
                    }
                }
            }
            is GameEvent.NeedTargetChoice -> {
                if (event.player.isHuman) {
                    val targets = state.activePlayers
                        .filter { it.id != event.player.id }
                        .map { it.toPlayerInfo(state) }
                    _uiState.value = _uiState.value?.copy(
                        needTargetChoice = true,
                        targetChoiceCard = event.cardPlayed,
                        availableTargets = targets
                    )
                } else {
                    val ai = aiPlayers[event.player.id]
                    val targetId = state.activePlayers.filter { it.id != event.player.id }
                        .minByOrNull { it.handSize }?.id ?: state.activePlayers.first { it.id != event.player.id }.id
                    viewModelScope.launch {
                        delay(600)
                        engine.processAction(GameAction.ChooseTarget(targetId))
                    }
                }
            }
            is GameEvent.ShowHand -> {
                _uiState.value = _uiState.value?.copy(
                    showOpponentHand = event.victimPlayer.hand.toList(),
                    showOpponentName = event.victimPlayer.name
                )
            }
            is GameEvent.GameWon -> {
                _uiState.value = _uiState.value?.copy(winner = event.winner.name)
            }
            is GameEvent.ApocalypseBegins -> {
                updateUiState()
            }
            else -> updateUiState()
        }
    }

    private fun scheduleAiTurn(player: Player) {
        viewModelScope.launch {
            delay(1200)
            val ai = aiPlayers[player.id] ?: return@launch
            // Check if AI should call UNO on others
            ai.shouldCallUnoOnOthers(state)?.let { targetId ->
                engine.processAction(GameAction.CallUno(targetId))
                delay(400)
            }
            val action = ai.decideTurn(state)
            engine.processAction(action)
            updateUiState()
        }
    }

    fun humanPlayCard(card: Card, targetId: Int? = null, chosenColor: CardColor? = null) {
        if (!isHumanTurn()) return
        engine.processAction(GameAction.PlayCard(card, targetId, chosenColor))
        updateUiState()
    }

    fun humanDrawCard() {
        if (!isHumanTurn()) return
        engine.processAction(GameAction.DrawCard)
        updateUiState()
    }

    fun humanCallUno() {
        engine.processAction(GameAction.CallUno(null))
        updateUiState()
    }

    fun humanCatchUno(targetPlayerId: Int) {
        engine.processAction(GameAction.CallUno(targetPlayerId))
        updateUiState()
    }

    fun humanChooseColor(color: CardColor) {
        _uiState.value = _uiState.value?.copy(needColorChoice = false)
        engine.processAction(GameAction.ChooseColor(color))
        updateUiState()
    }

    fun humanChooseTarget(targetId: Int) {
        _uiState.value = _uiState.value?.copy(needTargetChoice = false)
        engine.processAction(GameAction.ChooseTarget(targetId))
        updateUiState()
    }

    fun humanAccuseQuitter(targetId: Int) {
        engine.processAction(GameAction.AccuseQuitter(targetId))
        updateUiState()
    }

    fun dismissHandReveal() {
        _uiState.value = _uiState.value?.copy(showOpponentHand = null, showOpponentName = null)
    }

    private fun isHumanTurn(): Boolean {
        return state.phase == GamePhase.PLAYING &&
               state.currentPlayer().id == humanPlayerId
    }

    private fun updateUiState() {
        val human = state.getPlayerById(humanPlayerId) ?: return
        val top = state.topCard
        val playable = if (isHumanTurn() && top != null) {
            human.hand.filter { it.canPlayOn(top, state.currentColor) }.map { it.id }.toSet()
        } else emptySet()

        _uiState.value = _uiState.value?.copy(
            phase = state.phase,
            currentPlayerName = state.currentPlayer().name,
            currentPlayerIsHuman = state.currentPlayer().isHuman,
            humanHand = human.hand.toList(),
            playerInfoList = state.activePlayers.map { it.toPlayerInfo(state) },
            topCard = top,
            currentColor = state.currentColor,
            message = state.message,
            actionLog = state.actionLog.takeLast(20),
            playableCardIds = playable,
            stackInfo = state.stackInfo,
            recyclerActive = state.recyclerActive,
            horsemenActive = state.horsemenActive,
            isApocalypse = state.isApocalypse,
            eliminatedPlayers = state.eliminatedPlayers.map { it.name }
        )
    }
}

private fun Player.toPlayerInfo(state: GameState): PlayerInfo = PlayerInfo(
    id = id,
    name = name,
    cardCount = handSize,
    isCurrentPlayer = state.currentPlayer().id == id,
    isEliminated = isEliminated,
    hasUno = handSize == 1,
    fieldCardNames = fieldCards.map { it.displayName },
    hasBlueShield = hasBlueShield,
    virusCount = virusCount,
    deathCountdown = deathCountdown
)
