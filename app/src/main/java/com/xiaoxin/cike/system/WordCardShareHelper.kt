package com.xiaoxin.cike.system

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
import com.xiaoxin.cike.data.model.cleanExplanationText
import java.io.File
import java.io.FileOutputStream

/**
 * Renders a minimalist vocabulary poster bitmap (PNG) and launches the system share sheet.
 * Sets ClipData + explicit URI grant permissions so Android 10-15 & OEM share sheets
 * reliably display and attach the generated image.
 */
object WordCardShareHelper {
    fun shareWordCard(context: Context, card: WordCard, accentColorInt: Int, isDark: Boolean) {
        val shareFile = runCatching { renderCardPng(context, card, accentColorInt, isDark) }.getOrNull()
        if (shareFile != null && shareFile.exists() && shareFile.length() > 0L) {
            val uri = runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareFile)
            }.getOrNull()
            if (uri != null) {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = ClipData.newRawUri("词刻单词卡", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(sendIntent, "分享单词卡").apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                // Grant read permission explicitly to resolved targets for strict OEM ROMs
                runCatching {
                    val resInfos = context.packageManager.queryIntentActivities(
                        sendIntent,
                        PackageManager.MATCH_DEFAULT_ONLY
                    )
                    resInfos.forEach { info ->
                        val pkg = info.activityInfo?.packageName
                        if (!pkg.isNullOrBlank()) {
                            context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    }
                }
                runCatching {
                    context.startActivity(chooser)
                    return
                }
            }
        }
        // Fallback plain text share only if image generation fails
        val cleanMeaning = card.cleanExplanationText()
        val text = buildString {
            append(card.word)
            if (card.phonetic.isNotBlank()) append("  ${card.phonetic}")
            append("\n")
            append(cleanMeaning)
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

        val bgStart = if (isDark) Color.parseColor("#0E1418") else Color.parseColor("#EEF4F3")
        val bgEnd = if (isDark) Color.parseColor("#162328") else Color.parseColor("#FFFFFF")
        val cardBg = if (isDark) Color.parseColor("#1B262B") else Color.WHITE
        val borderCol = if (isDark) Color.argb(46, 255, 255, 255) else Color.argb(26, 15, 23, 42)
        val ink = if (isDark) Color.parseColor("#F1F5F9") else Color.parseColor("#0F172A")
        val muted = if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#64748B")
        val accentBg = Color.argb(34, Color.red(accent), Color.green(accent), Color.blue(accent))

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), bgStart, bgEnd, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Card surface + subtle border (avoid shadowLayer quirks on some software canvases)
        val cardRect = RectF(74f, 130f, w - 74f, h - 130f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBg }
        canvas.drawRoundRect(cardRect, 54f, 54f, cardPaint)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderCol
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(cardRect, 54f, 54f, borderPaint)

        val leftX = 136f
        val bodyWidth = w - 272

        // Accent top pill bar
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawRoundRect(RectF(leftX, 212f, leftX + 132f, 226f), 7f, 7f, pillPaint)

        // Auto-fit word title so long words never clip
        var wordSize = 96f
        val wordPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = wordSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        while (wordPaint.measureText(card.word) > bodyWidth && wordSize > 52f) {
            wordSize -= 4f
            wordPaint.textSize = wordSize
        }
        canvas.drawText(card.word, leftX, 380f, wordPaint)

        // Phonetic
        if (card.phonetic.isNotBlank()) {
            val phPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 38f
            }
            canvas.drawText(card.phonetic, leftX, 452f, phPaint)
        }

        // Divider hairline
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (isDark) 40 else 24, 100, 116, 139)
            strokeWidth = 2.5f
        }
        canvas.drawLine(leftX, 506f, w - leftX, 506f, linePaint)

        var y = 556f
        val maxContentBottom = h - 290f

        // Clean meaning block (deduplicated)
        val meanText = card.cleanExplanationText()
        if (meanText.isNotBlank()) {
            val meanPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 42f
            }
            val meanLayout = StaticLayout.Builder.obtain(meanText, 0, meanText.length, meanPaint, bodyWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(14f, 1.08f)
                .build()
            canvas.save()
            canvas.translate(leftX, y)
            meanLayout.draw(canvas)
            canvas.restore()
            y += meanLayout.height + 42f
        }

        // Example sentence
        if (card.exampleEn.isNotBlank() && y < maxContentBottom - 80f) {
            val exPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 34f
            }
            val exLayout = StaticLayout.Builder.obtain(card.exampleEn, 0, card.exampleEn.length, exPaint, bodyWidth)
                .setLineSpacing(10f, 1.08f)
                .build()
            canvas.save()
            canvas.translate(leftX, y)
            exLayout.draw(canvas)
            canvas.restore()
            y += exLayout.height + 20f
        }

        if (card.exampleZh.isNotBlank() && y < maxContentBottom - 60f) {
            val ezPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 30f
            }
            val ezLayout = StaticLayout.Builder.obtain(card.exampleZh, 0, card.exampleZh.length, ezPaint, bodyWidth)
                .setLineSpacing(8f, 1.06f)
                .build()
            canvas.save()
            canvas.translate(leftX, y)
            ezLayout.draw(canvas)
            canvas.restore()
            y += ezLayout.height + 34f
        }

        // Mnemonic badge
        if (card.mnemonic.isNotBlank() && y < maxContentBottom - 40f) {
            val mnText = "助记：${card.mnemonic}"
            val mnPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                textSize = 32f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val mnInnerW = bodyWidth - 48
            val mnLayout = StaticLayout.Builder.obtain(mnText, 0, mnText.length, mnPaint, mnInnerW)
                .setLineSpacing(8f, 1.05f)
                .build()
            val badgeRect = RectF(leftX, y, leftX + bodyWidth, y + mnLayout.height + 34f)
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentBg }
            canvas.drawRoundRect(badgeRect, 20f, 20f, badgePaint)
            canvas.save()
            canvas.translate(leftX + 24f, y + 17f)
            mnLayout.draw(canvas)
            canvas.restore()
        }

        // Brand footer
        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("词刻 · 纯粹 · 离线 · 长久记忆", leftX, h - 196f, brandPaint)

        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        // Keep cache tidy (clean files older than 24h)
        runCatching {
            val cutoff = System.currentTimeMillis() - 86_400_000L
            dir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
        }
        val out = File(dir, "cike_${card.keyHash.take(8)}_${System.currentTimeMillis()}.png")
        FileOutputStream(out).use { stream ->
            bmp.compress(Bitmap.CompressFormat.PNG, 96, stream)
            stream.flush()
        }
        bmp.recycle()
        return out
    }
}
