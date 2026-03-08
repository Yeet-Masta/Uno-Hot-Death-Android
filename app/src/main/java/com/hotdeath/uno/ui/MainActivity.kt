package com.hotdeath.uno.ui

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.hotdeath.uno.model.GameMode

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(10, 30, 10))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(40, 60, 40, 40)
        }

        // Title
        val title = TextView(this).apply {
            text = "🔥 HOT DEATH UNO 🔥"
            textSize = 28f
            setTextColor(Color.rgb(255, 80, 50))
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, 8)
        }
        root.addView(title)

        val subtitle = TextView(this).apply {
            text = "Redux v3.1"
            textSize = 16f
            setTextColor(Color.rgb(200, 200, 100))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 40)
        }
        root.addView(subtitle)

        // Player count selector
        val playerCountLabel = TextView(this).apply {
            text = "Number of Players (including you)"
            setTextColor(Color.WHITE)
            textSize = 14f
            gravity = Gravity.CENTER_HORIZONTAL
        }
        root.addView(playerCountLabel)

        val playerCountSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_item,
                arrayOf("2 Players", "3 Players", "4 Players", "5 Players", "6 Players")).also {
                it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            setSelection(1)  // Default: 3 players
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 8, 0, 24) }
        }
        root.addView(playerCountSpinner)

        // Difficulty selector
        val difficultyLabel = TextView(this).apply {
            text = "AI Difficulty"
            setTextColor(Color.WHITE)
            textSize = 14f
            gravity = Gravity.CENTER_HORIZONTAL
        }
        root.addView(difficultyLabel)

        val difficultySpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_item,
                arrayOf("Easy", "Medium", "Hard")).also {
                it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            setSelection(1)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 8, 0, 24) }
        }
        root.addView(difficultySpinner)

        // Game mode selector
        val gameModeLabel = TextView(this).apply {
            text = "Game Mode"
            setTextColor(Color.WHITE)
            textSize = 14f
            gravity = Gravity.CENTER_HORIZONTAL
        }
        root.addView(gameModeLabel)

        val gameModeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_item,
                arrayOf("Standard (first to empty hand wins)", "Elimination (last one in loses)")).also {
                it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 8, 0, 40) }
        }
        root.addView(gameModeSpinner)

        // Play button
        val playButton = Button(this).apply {
            text = "START GAME"
            textSize = 18f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(180, 30, 30))
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 120
            ).apply { setMargins(0, 0, 0, 16) }
            setOnClickListener {
                val playerCount = playerCountSpinner.selectedItemPosition + 2
                val difficulty = difficultySpinner.selectedItemPosition
                val gameMode = gameModeSpinner.selectedItemPosition
                startGame(playerCount, difficulty, gameMode)
            }
        }
        root.addView(playButton)

        // Rules button
        val rulesButton = Button(this).apply {
            text = "HOW TO PLAY"
            textSize = 14f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(40, 80, 150))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 90
            )
            setOnClickListener { showRulesDialog() }
        }
        root.addView(rulesButton)

        setContentView(root)
    }

    private fun startGame(playerCount: Int, difficulty: Int, gameMode: Int) {
        val intent = Intent(this, GameActivity::class.java).apply {
            putExtra(GameActivity.EXTRA_PLAYER_COUNT, playerCount)
            putExtra(GameActivity.EXTRA_DIFFICULTY, difficulty)
            putExtra(GameActivity.EXTRA_GAME_MODE, gameMode)
        }
        startActivity(intent)
    }

    private fun showRulesDialog() {
        val rules = """
HOT DEATH UNO - Quick Rules

🃏 BASICS
• Start with 8 cards
• Match color, suit, or number to play
• Draw 1 card if you can't play
• Call UNO when you have 1 card!

⚡ SPECIAL CARDS
• Spreader: Everyone draws 2
• Hot Death (+8): Brutal draw 8!
• Harvester of Sorrows: Unblockable +4
• Delayed Blast: Skip 1, next draws 4
• Backstab: Player before you draws 2
• Dodge: Redirect attacks to next player

🏰 FOUR HORSEMEN (Field Cards)
• Death ☠: Victim has X rounds to live
• Famine 🌾: Must play if possible
• War ⚔: Can't play your banned color
• Conquest 🏰: Invade other players!
• If ALL 4 active: THE APOCALYPSE!

🛡 DEFENSE
• Blue Shield: Blocks most attacks
• Holy Defender: Blocks most attacks
• AIDS: Split the draws with attacker
• Penn State: Only defense vs Spreader
• Fuck You: Returns attack to sender

⭐ WILD SPECIALS  
• Communism ☭: Redistribute all hands
• Recycler ♻: Accumulate cards in pile
• Taste the Rainbow 🌈: Draw til 4 colors
• Mystery Draw: Next draws = top card #

☣ CHAOS
• Quitter: Eliminates next player
• M.A.D.*: You and a target both OUT
• Plague ☣: Everyone draws extra each turn
• Glasnost*: Target reveals their hand
• Virus*: Infected draws extra each time
• 69 card: Acts as a 6 or 9

Jump-Ins: Same color+number+text → call "Jump In!"

* = Directed Attack (you choose the target)
        """.trimIndent()

        val scrollView = ScrollView(this)
        val textView = TextView(this).apply {
            text = rules
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(24, 16, 24, 16)
            setBackgroundColor(Color.rgb(15, 40, 15))
        }
        scrollView.addView(textView)

        android.app.AlertDialog.Builder(this)
            .setTitle("📖 Hot Death Uno Rules")
            .setView(scrollView)
            .setPositiveButton("Got it!") { d, _ -> d.dismiss() }
            .show()
    }
}
