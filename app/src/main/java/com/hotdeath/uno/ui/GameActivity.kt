package com.hotdeath.uno.ui

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.hotdeath.uno.R
import com.hotdeath.uno.model.*
import com.hotdeath.uno.engine.AIPlayer

class GameActivity : AppCompatActivity() {

    private val viewModel: GameViewModel by viewModels()

    // UI References
    private lateinit var rootLayout: LinearLayout
    private lateinit var opponentsLayout: LinearLayout
    private lateinit var fieldLayout: LinearLayout
    private lateinit var topCardView: CardView
    private lateinit var deckView: CardView
    private lateinit var currentColorIndicator: View
    private lateinit var messageText: TextView
    private lateinit var stackInfoText: TextView
    private lateinit var humanHandLayout: LinearLayout
    private lateinit var unoButton: Button
    private lateinit var drawButton: Button
    private lateinit var logText: TextView
    private lateinit var horsemenText: TextView

    private var selectedCard: Card? = null
    private var pendingWildCard: Card? = null

    companion object {
        const val EXTRA_PLAYER_COUNT = "player_count"
        const val EXTRA_DIFFICULTY = "difficulty"
        const val EXTRA_GAME_MODE = "game_mode"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildLayout()
        setupObservers()

        val playerCount = intent.getIntExtra(EXTRA_PLAYER_COUNT, 3)
        val difficultyOrdinal = intent.getIntExtra(EXTRA_DIFFICULTY, 1)
        val gameModeOrdinal = intent.getIntExtra(EXTRA_GAME_MODE, 0)
        val difficulty = AIPlayer.AIDifficulty.values()[difficultyOrdinal]
        val gameMode = GameMode.values()[gameModeOrdinal]
        viewModel.initGame(playerCount, difficulty, gameMode)
    }

    private fun buildLayout() {
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(10, 60, 20))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Opponents row
        opponentsLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(8, 8, 8, 4)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }
        rootLayout.addView(opponentsLayout)

        // Horsemen / apocalypse indicator
        horsemenText = TextView(this).apply {
            setTextColor(Color.rgb(255, 100, 100))
            textSize = 11f
            gravity = Gravity.CENTER
            setPadding(4, 2, 4, 2)
        }
        rootLayout.addView(horsemenText)

        // Field / play area
        fieldLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(16, 8, 16, 8)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 2f
            )
        }

        // Color indicator
        currentColorIndicator = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(40, 40).apply { setMargins(8, 0, 8, 0) }
        }
        fieldLayout.addView(currentColorIndicator)

        // Deck (face down)
        deckView = CardView(this).apply {
            isFaceDown = true
            layoutParams = LinearLayout.LayoutParams(120, 180).apply { setMargins(8, 0, 8, 0) }
            setOnClickListener { viewModel.humanDrawCard() }
        }
        fieldLayout.addView(deckView)

        // Top card (discard pile)
        topCardView = CardView(this).apply {
            layoutParams = LinearLayout.LayoutParams(120, 180).apply { setMargins(8, 0, 8, 0) }
        }
        fieldLayout.addView(topCardView)

        // Stack info
        stackInfoText = TextView(this).apply {
            setTextColor(Color.YELLOW)
            textSize = 14f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(8, 0, 8, 0) }
        }
        fieldLayout.addView(stackInfoText)

        rootLayout.addView(fieldLayout)

        // Message text
        messageText = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(8, 4, 8, 4)
            setBackgroundColor(Color.argb(120, 0, 0, 0))
        }
        rootLayout.addView(messageText)

        // Human hand (scrollable horizontal)
        val handScroll = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 3f
            )
        }
        humanHandLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(8, 8, 8, 8)
        }
        handScroll.addView(humanHandLayout)
        rootLayout.addView(handScroll)

        // Action buttons
        val buttonLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(8, 4, 8, 8)
        }

        unoButton = Button(this).apply {
            text = "UNO!"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(200, 50, 50))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { setMargins(4, 0, 4, 0) }
            setOnClickListener { viewModel.humanCallUno() }
        }
        buttonLayout.addView(unoButton)

        drawButton = Button(this).apply {
            text = "Draw Card"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(50, 80, 180))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { setMargins(4, 0, 4, 0) }
            setOnClickListener { viewModel.humanDrawCard() }
        }
        buttonLayout.addView(drawButton)

        val accuseButton = Button(this).apply {
            text = "Accuse"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(150, 100, 0))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { setMargins(4, 0, 4, 0) }
            setOnClickListener { showAccuseDialog() }
        }
        buttonLayout.addView(accuseButton)

        rootLayout.addView(buttonLayout)

        // Log text (small)
        logText = TextView(this).apply {
            setTextColor(Color.rgb(180, 180, 180))
            textSize = 10f
            setPadding(8, 2, 8, 4)
            maxLines = 2
        }
        rootLayout.addView(logText)

        setContentView(rootLayout)
    }

    private fun setupObservers() {
        viewModel.uiState.observe(this) { state ->
            renderState(state)
        }
    }

    private fun renderState(state: GameUiState) {
        // Update top card
        topCardView.card = state.topCard

        // Update color indicator
        currentColorIndicator.setBackgroundColor(when (state.currentColor) {
            CardColor.RED -> Color.rgb(200, 40, 40)
            CardColor.YELLOW -> Color.rgb(220, 180, 20)
            CardColor.GREEN -> Color.rgb(40, 160, 60)
            CardColor.BLUE -> Color.rgb(40, 80, 200)
            CardColor.WILD -> Color.rgb(80, 20, 100)
        })

        // Stack info
        state.stackInfo?.let {
            stackInfoText.text = "STACK:\n+${it.totalDraw}"
            stackInfoText.visibility = View.VISIBLE
        } ?: run { stackInfoText.visibility = View.GONE }

        // Message
        messageText.text = state.message

        // Horsemen / Apocalypse
        if (state.isApocalypse) {
            horsemenText.text = "🌑 THE APOCALYPSE IS UPON US! 🌑"
            horsemenText.setTextColor(Color.rgb(255, 50, 50))
        } else if (state.horsemenActive.isNotEmpty()) {
            horsemenText.text = "☠ Active Horsemen: ${state.horsemenActive.joinToString(", ") { it.name }}"
            horsemenText.setTextColor(Color.rgb(255, 150, 0))
        } else {
            horsemenText.text = ""
        }

        // Opponents
        renderOpponents(state)

        // Human hand
        renderHumanHand(state)

        // Button states
        val isHumanTurn = state.currentPlayerIsHuman && state.phase == GamePhase.PLAYING
        drawButton.isEnabled = isHumanTurn
        unoButton.isEnabled = state.humanHand.size == 1

        // Log
        logText.text = state.actionLog.takeLast(2).joinToString("\n")

        // Dialogs
        if (state.needColorChoice) showColorChoiceDialog()
        if (state.needTargetChoice) showTargetChoiceDialog(state)
        state.showOpponentHand?.let { showHandRevealDialog(it, state.showOpponentName ?: "Opponent") }
        state.winner?.let { showWinDialog(it) }

        // Recycler indicator
        if (state.recyclerActive) {
            messageText.setBackgroundColor(Color.argb(180, 100, 0, 0))
        } else {
            messageText.setBackgroundColor(Color.argb(120, 0, 0, 0))
        }
    }

    private fun renderOpponents(state: GameUiState) {
        opponentsLayout.removeAllViews()
        state.playerInfoList.filter { it.id != 0 }.forEach { info ->
            val playerView = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(8, 4, 8, 4)
                setBackgroundColor(if (info.isCurrentPlayer) Color.argb(120, 255, 255, 0)
                else Color.argb(60, 255, 255, 255))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(4, 0, 4, 0) }
            }

            val nameText = TextView(this).apply {
                text = if (info.isEliminated) "❌ ${info.name}" else info.name
                setTextColor(if (info.isEliminated) Color.GRAY else Color.WHITE)
                textSize = 11f
                gravity = Gravity.CENTER
            }
            playerView.addView(nameText)

            val cardCountText = TextView(this).apply {
                text = if (info.hasUno) "UNO! 🃏" else "${info.cardCount} cards"
                setTextColor(if (info.hasUno) Color.YELLOW else Color.WHITE)
                textSize = 12f
                gravity = Gravity.CENTER
            }
            playerView.addView(cardCountText)

            // Status icons
            val statusText = buildString {
                if (info.hasBlueShield) append("🛡 ")
                if (info.virusCount > 0) append("🦠x${info.virusCount} ")
                if (info.deathCountdown > 0) append("💀${info.deathCountdown} ")
                if (info.fieldCardNames.isNotEmpty()) append(info.fieldCardNames.joinToString(" "))
            }
            if (statusText.isNotBlank()) {
                val statusView = TextView(this).apply {
                    text = statusText
                    textSize = 9f
                    setTextColor(Color.rgb(255, 200, 100))
                    gravity = Gravity.CENTER
                }
                playerView.addView(statusView)
            }

            // Card back representation
            val cardBack = CardView(this).apply {
                isFaceDown = true
                layoutParams = LinearLayout.LayoutParams(60, 90).apply { topMargin = 4 }
            }
            playerView.addView(cardBack)

            // UNO catch button
            if (info.hasUno && !info.isEliminated) {
                val catchBtn = Button(this).apply {
                    text = "CATCH!"
                    textSize = 9f
                    setTextColor(Color.WHITE)
                    setBackgroundColor(Color.rgb(200, 0, 0))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = 2 }
                    setOnClickListener { viewModel.humanCatchUno(info.id) }
                }
                playerView.addView(catchBtn)
            }

            opponentsLayout.addView(playerView)
        }
    }

    private fun renderHumanHand(state: GameUiState) {
        humanHandLayout.removeAllViews()
        state.humanHand.forEach { card ->
            val cardView = CardView(this).apply {
                this.card = card
                isPlayable = card.id in state.playableCardIds
                isCardSelected = card.id == selectedCard?.id
                layoutParams = LinearLayout.LayoutParams(100, 160).apply {
                    setMargins(4, if (card.id == selectedCard?.id) -20 else 0, 4, 0)
                }
                setOnClickListener {
                    if (!state.currentPlayerIsHuman || state.phase != GamePhase.PLAYING) return@setOnClickListener
                    if (card.id !in state.playableCardIds) {
                        Toast.makeText(context, "Can't play that card now", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }
                    handleCardTap(card)
                }
            }
            humanHandLayout.addView(cardView)
        }
    }

    private fun handleCardTap(card: Card) {
        if (selectedCard?.id == card.id) {
            // Second tap = play the card
            playCard(card)
        } else {
            // First tap = select
            selectedCard = card
            renderHumanHand(viewModel.uiState.value ?: return)
        }
    }

    private fun playCard(card: Card) {
        selectedCard = null
        when {
            card.isWild || card.suit in listOf(
                CardSuit.WILD, CardSuit.MYSTERY_DRAW, CardSuit.TASTE_RAINBOW,
                CardSuit.DELAYED_BLAST, CardSuit.HOT_DEATH, CardSuit.DRAW_FOUR
            ) && card.color == CardColor.WILD -> {
                // Need color choice
                pendingWildCard = card
                showColorChoiceDialog(card)
            }
            card.isDirectedAttack -> showTargetSelectionForCard(card)
            else -> viewModel.humanPlayCard(card)
        }
    }

    private fun showColorChoiceDialog(card: Card? = null) {
        val colors = arrayOf("🔴 Red", "🟡 Yellow", "🟢 Green", "🔵 Blue")
        val cardColors = arrayOf(CardColor.RED, CardColor.YELLOW, CardColor.GREEN, CardColor.BLUE)
        AlertDialog.Builder(this)
            .setTitle("Choose a Color")
            .setItems(colors) { _, which ->
                val chosenColor = cardColors[which]
                if (card != null) {
                    viewModel.humanPlayCard(card, chosenColor = chosenColor)
                } else {
                    viewModel.humanChooseColor(chosenColor)
                }
            }
            .setCancelable(false)
            .show()
    }

    private fun showTargetChoiceDialog(state: GameUiState) {
        val targets = state.availableTargets
        val names = targets.map { it.name }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Choose a Target for ${state.targetChoiceCard?.displayName}")
            .setItems(names) { _, which ->
                viewModel.humanChooseTarget(targets[which].id)
            }
            .setCancelable(false)
            .show()
    }

    private fun showTargetSelectionForCard(card: Card) {
        val state = viewModel.uiState.value ?: return
        val targets = state.playerInfoList.filter { it.id != 0 && !it.isEliminated }
        val names = targets.map { it.name }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Choose Target for ${card.displayName}")
            .setItems(names) { _, which ->
                viewModel.humanPlayCard(card, targetId = targets[which].id)
            }
            .setCancelable(true)
            .setOnCancelListener { selectedCard = null }
            .show()
    }

    private fun showAccuseDialog() {
        val state = viewModel.uiState.value ?: return
        val suspects = state.playerInfoList.filter { it.id != 0 && !it.isEliminated }
        if (suspects.isEmpty()) return
        val names = suspects.map { it.name }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("🚔 Accuse of holding Quitter")
            .setMessage("WARNING: If wrong, YOU are eliminated!")
            .setItems(names) { _, which ->
                viewModel.humanAccuseQuitter(suspects[which].id)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showHandRevealDialog(hand: List<Card>, playerName: String) {
        val handScroll = HorizontalScrollView(this)
        val handLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(8, 8, 8, 8)
        }
        hand.forEach { card ->
            val cv = CardView(this).apply {
                this.card = card
                layoutParams = LinearLayout.LayoutParams(80, 120).apply { setMargins(4, 0, 4, 0) }
            }
            handLayout.addView(cv)
        }
        handScroll.addView(handLayout)

        AlertDialog.Builder(this)
            .setTitle("$playerName's Hand (Revealed!)")
            .setView(handScroll)
            .setPositiveButton("Got it") { _, _ -> viewModel.dismissHandReveal() }
            .setCancelable(false)
            .show()
    }

    private fun showWinDialog(winnerName: String) {
        AlertDialog.Builder(this)
            .setTitle("🏆 Game Over!")
            .setMessage("$winnerName wins!\n\nCongratulations!")
            .setPositiveButton("Play Again") { _, _ ->
                startActivity(Intent(this, MainActivity::class.java))
                finish()
            }
            .setNegativeButton("Exit") { _, _ -> finish() }
            .setCancelable(false)
            .show()
    }
}