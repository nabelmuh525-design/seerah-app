package com.dhikri.islamic.domain.util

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
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.dhikri.islamic.R
import java.io.File
import java.io.FileOutputStream

object AyahImageShareHelper {

    fun shareAyahAsImage(
        context: Context,
        surahName: String,
        ayahNumber: Int,
        ayahText: String
    ): Boolean {
        return runCatching {
            val width = 1080
            val height = 1080
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            // Original DHIKRI Navy Gradient Background
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, height.toFloat(),
                    Color.parseColor("#14345E"),
                    Color.parseColor("#0B1F3B"),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

            // Gold Double Border
            val outerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D4AF37")
                style = Paint.Style.STROKE
                strokeWidth = 6f
            }
            canvas.drawRoundRect(RectF(42f, 42f, width - 42f, height - 42f), 40f, 40f, outerBorder)

            val innerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(110, 212, 175, 55)
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            }
            canvas.drawRoundRect(RectF(62f, 62f, width - 62f, height - 62f), 30f, 30f, innerBorder)

            val hafsTypeface = runCatching {
                ResourcesCompat.getFont(context, R.font.hafs_20)
            }.getOrNull() ?: Typeface.SERIF

            // Top Surah Label
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D4AF37")
                textSize = 44f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("﴿ سورة $surahName ﴾", width / 2f, 165f, headerPaint)

            // Subtle divider line
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(130, 212, 175, 55)
                strokeWidth = 2.5f
            }
            canvas.drawLine(width * 0.25f, 200f, width * 0.75f, 200f, linePaint)

            // Dynamic font size so long verses fit cleanly
            val textSizePx = when {
                ayahText.length > 340 -> 34f
                ayahText.length > 220 -> 40f
                ayahText.length > 130 -> 48f
                else -> 58f
            }
            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = textSizePx
                typeface = hafsTypeface
            }

            val contentWidth = width - 180
            val formattedText = "﴿ $ayahText ﴾"
            val layout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                StaticLayout.Builder.obtain(formattedText, 0, formattedText.length, textPaint, contentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setLineSpacing(18f, 1.35f)
                    .build()
            } else {
                @Suppress("DEPRECATION")
                StaticLayout(
                    formattedText, textPaint, contentWidth,
                    Layout.Alignment.ALIGN_CENTER, 1.35f, 18f, false
                )
            }

            val availableTop = 230f
            val availableBottom = 860f
            val startY = availableTop + ((availableBottom - availableTop - layout.height) / 2f).coerceAtLeast(0f)
            canvas.save()
            canvas.translate(90f, startY)
            layout.draw(canvas)
            canvas.restore()

            // Bottom Ayah Reference
            val refPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F6EBD1")
                textSize = 36f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("الآية $ayahNumber", width / 2f, 920f, refPaint)

            // Branding Footer
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D4AF37")
                textSize = 30f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            canvas.drawText("عبر تطبيق ذِكري | DHIKRI", width / 2f, 985f, footerPaint)

            val cardsDir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            val outFile = File(cardsDir, "dhikri_ayah_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "﴿$ayahText﴾ [سورة $surahName: $ayahNumber]\nعبر تطبيق ذِكري")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "مشاركة الآية كصورة"))
            true
        }.getOrDefault(false)
    }
}
