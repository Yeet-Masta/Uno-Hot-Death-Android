package com.hotdeath.uno.ui

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import com.hotdeath.uno.model.Card
import com.hotdeath.uno.model.CardColor
import com.hotdeath.uno.model.CardSuit

class CardView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var card: Card? = null
        set(value) { field = value; invalidate() }

    var isPlayable: Boolean = false
        set(value) { field = value; invalidate() }

    var isCardSelected: Boolean = false
        set(value) { field = value; invalidate() }

    var isFaceDown: Boolean = false
        set(value) { field = value; invalidate() }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val smallTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }
    private val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(180, 0, 0, 0)
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 8f
        color = Color.YELLOW
        maskFilter = BlurMaskFilter(16f, BlurMaskFilter.Blur.OUTER)
    }

    private val cornerRadius = 20f

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val rect = RectF(4f, 4f, w - 4f, h - 4f)

        if (isFaceDown) {
            drawFaceDown(canvas, rect)
            return
        }

        val c = card ?: return

        // Background
        bgPaint.color = getCardColor(c.color)
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, bgPaint)

        // Playable glow
        if (isPlayable) {
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, glowPaint)
        }

        // Selected highlight
        if (isCardSelected) {
            borderPaint.color = Color.WHITE
            borderPaint.strokeWidth = 8f
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, borderPaint)
        }

        // Inner oval
        val ovalRect = RectF(w * 0.15f, h * 0.1f, w * 0.85f, h * 0.9f)
        val ovalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(60, 255, 255, 255)
        }
        canvas.rotate(30f, w / 2, h / 2)
        canvas.drawOval(ovalRect, ovalPaint)
        canvas.rotate(-30f, w / 2, h / 2)

        // Card text
        val displayText = getDisplayText(c)
        val topText = getCornerText(c)

        textPaint.textSize = h * 0.28f
        canvas.drawText(displayText, w / 2, h / 2 + textPaint.textSize / 3, textPaint)

        // Corner labels
        smallTextPaint.textSize = h * 0.12f
        smallTextPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(topText, w * 0.1f, h * 0.18f, smallTextPaint)

        // Bottom corner (flipped)
        canvas.save()
        canvas.rotate(180f, w / 2, h / 2)
        canvas.drawText(topText, w * 0.1f, h * 0.18f, smallTextPaint)
        canvas.restore()

        // Special card label at bottom
        if (c.category != com.hotdeath.uno.model.CardCategory.STANDARD &&
            c.category != com.hotdeath.uno.model.CardCategory.TECHNICAL) {
            smallTextPaint.textAlign = Paint.Align.CENTER
            smallTextPaint.textSize = h * 0.08f
            val catText = c.category.name
            canvas.drawText(catText, w / 2, h * 0.95f, smallTextPaint)
        }

        // Directed attack marker
        if (c.isDirectedAttack) {
            smallTextPaint.textAlign = Paint.Align.RIGHT
            smallTextPaint.textSize = h * 0.1f
            canvas.drawText("*", w * 0.9f, h * 0.18f, smallTextPaint)
        }
    }

    private fun drawFaceDown(canvas: Canvas, rect: RectF) {
        bgPaint.color = Color.rgb(20, 20, 80)
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, bgPaint)
        borderPaint.color = Color.rgb(200, 50, 50)
        borderPaint.strokeWidth = 6f
        val innerRect = RectF(rect.left + 8f, rect.top + 8f, rect.right - 8f, rect.bottom - 8f)
        canvas.drawRoundRect(innerRect, cornerRadius - 4f, cornerRadius - 4f, borderPaint)
        // HDU logo text
        textPaint.textSize = height * 0.14f
        canvas.drawText("HOT", width / 2f, height * 0.38f, textPaint)
        textPaint.color = Color.rgb(255, 80, 80)
        canvas.drawText("DEATH", width / 2f, height * 0.52f, textPaint)
        textPaint.color = Color.WHITE
        canvas.drawText("UNO", width / 2f, height * 0.66f, textPaint)
    }

    private fun getCardColor(color: CardColor): Int = when (color) {
        CardColor.RED -> Color.rgb(200, 40, 40)
        CardColor.YELLOW -> Color.rgb(220, 180, 20)
        CardColor.GREEN -> Color.rgb(40, 160, 60)
        CardColor.BLUE -> Color.rgb(40, 80, 200)
        CardColor.WILD -> Color.rgb(80, 20, 100)
    }

    private fun getDisplayText(card: Card): String = when (card.suit) {
        CardSuit.NUMBER -> card.number?.toString() ?: "?"
        CardSuit.SIXTY_NINE -> "69"
        CardSuit.SKIP -> "⊘"
        CardSuit.DOUBLE_SKIP -> "⊘⊘"
        CardSuit.REVERSE -> "↺"
        CardSuit.REVERSE_SKIP -> "↺⊘"
        CardSuit.DRAW_TWO -> "+2"
        CardSuit.DRAW_FOUR -> "+4"
        CardSuit.WILD -> "W"
        CardSuit.SPREADER -> "SPR"
        CardSuit.BACKSTAB -> "BST"
        CardSuit.DODGE -> "DGE"
        CardSuit.CLONE -> "CLN"
        CardSuit.DELAYED_BLAST -> "DB"
        CardSuit.HARVESTER -> "HOV"
        CardSuit.HOT_DEATH -> "+8"
        CardSuit.MYSTERY_DRAW -> "MD"
        CardSuit.COMMUNISM -> "☭"
        CardSuit.RECYCLER -> "♻"
        CardSuit.SWAP -> "⇄"
        CardSuit.BLUE_SHIELD -> "🛡"
        CardSuit.PENN_STATE -> "PSU"
        CardSuit.AIDS -> "AIDS"
        CardSuit.FUCK_YOU -> "F.U."
        CardSuit.FUCK_THIS_PERSON -> "FTP"
        CardSuit.HOLY_DEFENDER -> "HD"
        CardSuit.MAGIC_FIVE -> "M5"
        CardSuit.LUCK -> "LCK"
        CardSuit.YIN -> "☯Y"
        CardSuit.YANG -> "Y☯"
        CardSuit.VIRUS -> "VRS"
        CardSuit.CURE -> "CUR"
        CardSuit.PING -> "PNG"
        CardSuit.GLASNOST -> "GLS"
        CardSuit.GIFT -> "GFT"
        CardSuit.GOLD_COIN -> "💰"
        CardSuit.TASTE_RAINBOW -> "🌈"
        CardSuit.CHOSEN_ONE -> "CHO"
        CardSuit.IDONT_LIKE_THESE -> "IDL"
        CardSuit.PLAGUE -> "☣"
        CardSuit.QUITTER -> "QTR"
        CardSuit.MAD -> "MAD"
        CardSuit.MARTYR -> "MRT"
        CardSuit.NECROMANCER -> "NEC"
        CardSuit.PROPHET -> "PRP"
        CardSuit.FLOOD -> "FLD"
        CardSuit.DEATH -> "💀"
        CardSuit.FAMINE -> "🌾"
        CardSuit.WAR -> "⚔"
        CardSuit.CONQUEST -> "🏰"
    }

    private fun getCornerText(card: Card): String = when {
        card.number != null -> card.number.toString()
        card.suit == CardSuit.SKIP -> "⊘"
        card.suit == CardSuit.REVERSE -> "↺"
        card.suit == CardSuit.DRAW_TWO -> "+2"
        card.suit == CardSuit.DRAW_FOUR -> "+4"
        else -> card.displayName.take(3)
    }
}