package com.aistorystudio.app.domain.video

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.aistorystudio.app.domain.model.StoryScene
import com.aistorystudio.app.domain.model.SubtitleSegment
import com.aistorystudio.app.domain.model.SubtitleStyleConfig
import com.aistorystudio.app.domain.model.TimelineSceneItem
import java.text.BreakIterator
import java.util.Locale

/**
 * Unicode-safe Myanmar subtitle generator and Android StaticLayout renderer.
 * Uses BreakIterator grapheme clusters so Burmese combining marks (diacritics/virama)
 * are never split mid-syllable when wrapping or chunking subtitles.
 */
class SubtitleEngine {

    fun generateSubtitlesForTimeline(
        projectId: Long,
        scenes: List<StoryScene>,
        timeline: List<TimelineSceneItem>,
        defaultStyle: SubtitleStyleConfig = SubtitleStyleConfig()
    ): List<SubtitleSegment> {
        val sceneById = scenes.associateBy { it.id }
        val results = mutableListOf<SubtitleSegment>()

        timeline.sortedBy { it.sceneOrder }.forEach { item ->
            val scene = sceneById[item.sceneId] ?: return@forEach
            val rawText = scene.narration.trim()
            if (rawText.isEmpty()) return@forEach

            val chunks = splitIntoReadableChunks(rawText, maxClustersPerChunk = 46)
            if (chunks.isEmpty()) return@forEach

            val weights = chunks.map { countGraphemeClusters(it).coerceAtLeast(1) }
            val totalWeight = weights.sum().coerceAtLeast(1)
            val totalDuration = (item.endMs - item.startMs).coerceAtLeast(1000L)

            var cursor = item.startMs
            chunks.forEachIndexed { idx, chunk ->
                val segDuration = if (idx == chunks.lastIndex) {
                    (item.endMs - cursor).coerceAtLeast(400L)
                } else {
                    ((totalDuration * weights[idx]) / totalWeight).coerceAtLeast(500L)
                }
                val segEnd = (cursor + segDuration).coerceAtMost(item.endMs)
                if (segEnd > cursor) {
                    results.add(
                        SubtitleSegment(
                            projectId = projectId,
                            sceneId = scene.id,
                            text = chunk,
                            startMs = cursor,
                            endMs = segEnd,
                            style = defaultStyle
                        )
                    )
                }
                cursor = segEnd
            }
        }
        return results
    }

    fun splitIntoReadableChunks(text: String, maxClustersPerChunk: Int = 46): List<String> {
        val normalized = text.replace(Regex("\\s+"), " ").trim()
        if (normalized.isEmpty()) return emptyList()

        // Split first by Burmese sentence punctuation (။ / ၊) and standard punctuation
        val sentences = normalized
            .split(Regex("(?<=[။။!?\\.])\\s*"))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val output = mutableListOf<String>()
        sentences.forEach { sentence ->
            if (countGraphemeClusters(sentence) <= maxClustersPerChunk) {
                output.add(sentence)
            } else {
                // Further break by Burmese comma (၊) or spaces using grapheme-safe boundaries
                val clauses = sentence
                    .split(Regex("(?<=[၊,])\\s*|\\s+"))
                    .map { it.trim() }
                    .filter { it.isNotBlank() }

                var current = StringBuilder()
                clauses.forEach { clause ->
                    val candidate = if (current.isEmpty()) clause else "$current $clause"
                    if (countGraphemeClusters(candidate) <= maxClustersPerChunk) {
                        current = StringBuilder(candidate)
                    } else {
                        if (current.isNotEmpty()) {
                            output.add(current.toString().trim())
                        }
                        if (countGraphemeClusters(clause) <= maxClustersPerChunk) {
                            current = StringBuilder(clause)
                        } else {
                            // Grapheme cluster fallback split — never splits combining diacritics
                            val clusterPieces = splitByGraphemeClusters(clause, maxClustersPerChunk)
                            output.addAll(clusterPieces.dropLast(1))
                            current = StringBuilder(clusterPieces.lastOrNull().orEmpty())
                        }
                    }
                }
                if (current.isNotEmpty()) {
                    output.add(current.toString().trim())
                }
            }
        }
        return output
    }

    fun countGraphemeClusters(text: String): Int {
        if (text.isEmpty()) return 0
        val iterator = BreakIterator.getCharacterInstance(Locale.forLanguageTag("my-MM"))
        iterator.setText(text)
        var count = 0
        while (iterator.next() != BreakIterator.DONE) {
            count++
        }
        return count
    }

    fun splitByGraphemeClusters(text: String, maxClusters: Int): List<String> {
        if (text.isEmpty() || maxClusters <= 0) return emptyList()
        val iterator = BreakIterator.getCharacterInstance(Locale.forLanguageTag("my-MM"))
        iterator.setText(text)

        val chunks = mutableListOf<String>()
        var start = iterator.first()
        var chunkStart = start
        var count = 0

        var end = iterator.next()
        while (end != BreakIterator.DONE) {
            count++
            if (count >= maxClusters) {
                chunks.add(text.substring(chunkStart, end).trim())
                chunkStart = end
                count = 0
            }
            start = end
            end = iterator.next()
        }
        if (chunkStart < text.length) {
            val tail = text.substring(chunkStart).trim()
            if (tail.isNotEmpty()) chunks.add(tail)
        }
        return chunks
    }

    fun drawSubtitleOnCanvas(
        canvas: Canvas,
        width: Int,
        height: Int,
        text: String,
        style: SubtitleStyleConfig,
        typeface: Typeface
    ) {
        if (!style.enabled || text.isBlank() || width <= 0 || height <= 0) return

        val horizontalSafeMargin = (width * 0.08f).coerceAtLeast(24f)
        val maxTextWidth = (width - horizontalSafeMargin * 2f).toInt().coerceAtLeast(64)
        val scaledFontSize = (style.fontSizeSp * (width / 360f)).coerceIn(24f, 64f)

        val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.textColorArgb
            textSize = scaledFontSize
            this.typeface = typeface
        }

        val strokePaint = TextPaint(fillPaint).apply {
            color = style.outlineColorArgb
            this.style = Paint.Style.STROKE
            strokeWidth = (style.outlineWidthPx * (width / 720f)).coerceIn(2f, 10f)
            strokeJoin = Paint.Join.ROUND
        }

        val strokeLayout = StaticLayout.Builder
            .obtain(text, 0, text.length, strokePaint, maxTextWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(style.lineSpacingExtra, 1.15f)
            .setIncludePad(true)
            .build()

        val fillLayout = StaticLayout.Builder
            .obtain(text, 0, text.length, fillPaint, maxTextWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(style.lineSpacingExtra, 1.15f)
            .setIncludePad(true)
            .build()

        val layoutHeight = fillLayout.height.toFloat()
        val bottomMarginPx = (height * style.bottomMarginFraction.coerceIn(0.06f, 0.25f))
        val topY = (height - bottomMarginPx - layoutHeight).coerceAtLeast(height * 0.12f)

        // Subtle translucent backdrop pill strictly behind text (never black borders across frame)
        if (style.backgroundOpacity > 0.01f) {
            var maxLineW = 0f
            for (i in 0 until fillLayout.lineCount) {
                maxLineW = maxOf(maxLineW, fillLayout.getLineWidth(i))
            }
            val padX = 24f * (width / 720f)
            val padY = 12f * (width / 720f)
            val pillLeft = (width - maxLineW) * 0.5f - padX
            val pillRight = (width + maxLineW) * 0.5f + padX
            val rect = RectF(
                pillLeft.coerceAtLeast(horizontalSafeMargin * 0.5f),
                topY - padY,
                pillRight.coerceAtMost(width - horizontalSafeMargin * 0.5f),
                topY + layoutHeight + padY
            )
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(
                    (style.backgroundOpacity.coerceIn(0f, 0.85f) * 255).toInt(),
                    9, 9, 9
                )
            }
            canvas.drawRoundRect(rect, 18f, 18f, bgPaint)
        }

        canvas.save()
        canvas.translate(horizontalSafeMargin, topY)
        strokeLayout.draw(canvas)
        fillLayout.draw(canvas)
        canvas.restore()
    }
}
