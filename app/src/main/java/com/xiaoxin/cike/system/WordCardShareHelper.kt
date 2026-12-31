package com.xiaoxin.cike.system

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.xiaoxin.cike.data.model.WordCard
import java.io.File
import java.io.FileOutputStream

/**
 * Renders a minimalist vocabulary poster bitmap and launches the system share sheet.
 */
object WordCardShareHelper {
    fun shareWordCard(context: Context, card: WordCard, accentColorInt: Int, isDark: Boolean) {
        val shareFile = runCatching { renderCardPng(context, card, accentColorInt, isDark) }.getOrNull()
        if (shareFile != null) {
            val uri = runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareFile)
            }.getOrNull()
            if (uri != null) {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, "${card.word} ${card.phonetic} — ${card.explanation.ifBlank { card.coreMeanings.joinToString("；") }}")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "分享单词卡"))
                return
            }
        }
        // Fallback plain text share
        val text = buildString {
            append(card.word)
            if (card.phonetic.isNotBlank()) append("  ${card.phonetic}")
            append("\n")
            append(card.explanation.ifBlank { card.coreMeanings.joinToString("；") })
            if (card.exampleEn.isNotBlank()) append("\n\n${card.exampleEn}")
            if (card.exampleZh.isNotBlank()) append("\n${card.exampleZh}")
            if (card.mnemonic.isNotBlank()) append("\n\n助记：${card.mnemonic}")
        }
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(fallback, "分享单词"))
    }

    private fun renderCardPng(context: Context, card: WordCard, accent: Int, isDark: Boolean): File {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgStart = if (isDark) Color.parseColor("#0E1418") else Color.parseColor("#F1F5F4")
        val bgEnd = if (isDark) Color.parseColor("#162126") else Color.parseColor("#FFFFFF")
        val cardBg = if (isDark) Color.parseColor("#1C252A") else Color.WHITE
        val ink = if (isDark) Color.parseColor("#F1F5F9") else Color.parseColor("#0F172A")
        val muted = if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#64748B")

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), bgStart, bgEnd, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Subtle card surface
        val cardRect = RectF(78f, 150f, w - 78f, h - 150f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cardBg
            setShadowLayer(42f, 0f, 16f, Color.argb(if (isDark) 90 else 28, 15, 23, 42))
        }
        canvas.drawRoundRect(cardRect, 56f, 56f, cardPaint)

        // Accent top pill bar
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawRoundRect(RectF(140f, 236f, 290f, 250f), 8f, 8f, pillPaint)

        // Word title
        val wordPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 98f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(card.word, 140f, 415f, wordPaint)

        // Phonetic
        if (card.phonetic.isNotBlank()) {
            val phPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 40f
            }
            canvas.drawText(card.phonetic, 140f, 488f, phPaint)
        }

        // Divider hairline
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (isDark) 36 else 22, 100, 116, 139)
            strokeWidth = 2.5f
        }
        canvas.drawLine(140f, 548f, w - 140f, 548f, linePaint)

        // Meaning block
        val bodyWidth = (w - 280)
        var y = 602f
        val meanText = card.explanation.ifBlank { card.coreMeanings.joinToString("；") }
        val meanPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 46f
        }
        val meanLayout = StaticLayout.Builder.obtain(meanText, 0, meanText.length, meanPaint, bodyWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(16f, 1.1f)
            .build()
        canvas.save(); canvas.translate(140f, y); meanLayout.draw(canvas); canvas.restore()
        y += meanLayout.height + 52f

        // Example sentence
        if (card.exampleEn.isNotBlank()) {
            val exPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 36f
            }
            val exLayout = StaticLayout.Builder.obtain(card.exampleEn, 0, card.exampleEn.length, exPaint, bodyWidth)
                .setLineSpacing(12f, 1.08f)
                .build()
            canvas.save(); canvas.translate(140f, y); exLayout.draw(canvas); canvas.restore()
            y += exLayout.height + 24f
        }
        if (card.exampleZh.isNotBlank()) {
            val ezPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 32f
            }
            val ezLayout = StaticLayout.Builder.obtain(card.exampleZh, 0, card.exampleZh.length, ezPaint, bodyWidth).build()
            canvas.save(); canvas.translate(140f, y); ezLayout.draw(canvas); canvas.restore()
            y += ezLayout.height + 36f
        }
        if (card.mnemonic.isNotBlank()) {
            val mnText = "助记：${card.mnemonic}"
            val mnPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                textSize = 34f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val mnLayout = StaticLayout.Builder.obtain(mnText, 0, mnText.length, mnPaint, bodyWidth).build()
            canvas.save(); canvas.translate(140f, y); mnLayout.draw(canvas); canvas.restore()
        }

        // Brand footer
        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("词刻 · 纯粹 · 离线 · 长久记忆", 140f, h - 220f, brandPaint)

        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val out = File(dir, "cike_${card.keyHash.take(8)}.png")
        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        bmp.recycle()
        return out
    }
}
