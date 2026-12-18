package com.aistorystudio.app.data.remote

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import com.aistorystudio.app.domain.model.ImageProviderOption
import com.aistorystudio.app.domain.provider.ImageAvailabilityResult
import com.aistorystudio.app.domain.provider.ImageBytesResult
import com.aistorystudio.app.domain.provider.ImageGenerationPayload
import com.aistorystudio.app.domain.provider.ImageGenerationProvider
import java.io.ByteArrayOutputStream

/**
 * Generates clearly labeled 9:16 offline placeholder PNG artwork for UI testing.
 * Always sets isMock = true so UI never presents mock images as AI output.
 */
class MockImageGenerationProvider : ImageGenerationProvider {

    override val option: ImageProviderOption = ImageProviderOption.MOCK_IMAGE
    override val supportsReferenceConditioning: Boolean = false

    override suspend fun checkAvailability(): ImageAvailabilityResult =
        ImageAvailabilityResult(
            isAvailable = true,
            supportsReferenceInput = false,
            statusMessageMy = "Mock Image Studio (UI Test Only — Real AI မဟုတ်ပါ)"
        )

    override suspend fun generateCharacterReference(payload: ImageGenerationPayload): ImageBytesResult =
        renderPlaceholderPng("CHARACTER MOCK\n(Offline Test)", payload)

    override suspend fun generateSceneImage(payload: ImageGenerationPayload): ImageBytesResult =
        renderPlaceholderPng("SCENE MOCK\n(Offline Test)", payload)

    override suspend fun regenerateSceneImage(payload: ImageGenerationPayload): ImageBytesResult =
        renderPlaceholderPng("REGEN MOCK\n(Offline Test)", payload)

    override fun cancelGeneration(requestTag: String) = Unit

    private fun renderPlaceholderPng(label: String, payload: ImageGenerationPayload): ImageBytesResult {
        val w = 720
        val h = 1280
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(
                    Color.parseColor("#0B0B0F"),
                    Color.parseColor("#1D1912"),
                    Color.parseColor("#090909")
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D4AF65")
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawRect(36f, 36f, w - 36f, h - 36f, framePaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D4AF65")
            textSize = 42f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        label.lines().forEachIndexed { idx, line ->
            canvas.drawText(line, w / 2f, h * 0.42f + idx * 58f, titlePaint)
        }

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5F1E8")
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        val snippet = payload.prompt.take(90)
        canvas.drawText(payload.artStyle.displayLabelMy, w / 2f, h * 0.56f, subPaint)
        canvas.drawText(snippet.take(45), w / 2f, h * 0.61f, subPaint)
        if (snippet.length > 45) {
            canvas.drawText(snippet.drop(45), w / 2f, h * 0.645f, subPaint)
        }

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()

        return ImageBytesResult.Success(
            bytes = out.toByteArray(),
            providerName = "Mock Image Studio (Test Only)",
            modelName = "mock-placeholder-v1",
            usedReferenceImage = false,
            isMock = true
        )
    }
}
