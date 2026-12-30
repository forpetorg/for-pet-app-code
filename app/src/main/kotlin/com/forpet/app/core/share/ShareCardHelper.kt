package com.forpet.app.core.share

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import android.widget.Toast
import androidx.core.content.FileProvider
import com.forpet.app.core.qr.QrCodeHelper
import com.forpet.app.data.model.AdoptionListing
import com.forpet.app.data.model.LostPetAlert
import com.forpet.app.data.model.Pet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Generates clean, WhatsApp/Instagram-friendly vertical PNG share cards (1080×1350)
 * for Lost Pet alerts, Adoption listings, and Pet QR ID collar tags, then opens the
 * Android share sheet via FileProvider.
 */
object ShareCardHelper {
    private const val CARD_WIDTH = 1080
    private const val CARD_HEIGHT = 1350
    private const val MARGIN = 64f

    private const val CREAM = 0xFFFCFAF5.toInt()
    private const val CARD_WHITE = 0xFFFFFFFF.toInt()
    private const val TEAL = 0xFF005A5B.toInt()
    private const val TEAL_SOFT = 0xFFE6F1F1.toInt()
    private const val CORAL = 0xFFC2410C.toInt()
    private const val CORAL_SOFT = 0xFFFFF1EB.toInt()
    private const val INK = 0xFF182026.toInt()
    private const val MUTED = 0xFF5C6B73.toInt()
    private const val BORDER = 0xFFE6E1D6.toInt()

    fun buildPetQrPayload(pet: Pet, ownerName: String, ownerPhone: String): String = buildString {
        appendLine("FORPET ID TAG")
        appendLine("Pet: ${pet.name} (${listOf(pet.type, pet.breed).filter { it.isNotBlank() }.joinToString(", ")})")
        if (pet.age.isNotBlank()) appendLine("Age: ${pet.age}")
        if (pet.allergies.isNotBlank()) appendLine("Allergies: ${pet.allergies}")
        if (pet.microchipNumber.isNotBlank()) appendLine("Microchip: ${pet.microchipNumber}")
        if (pet.lastVaccineName.isNotBlank() || pet.vaccineDueDate.isNotBlank()) {
            appendLine(
                "Vaccine: " + listOf(
                    pet.lastVaccineName,
                    pet.vaccineDueDate.takeIf { it.isNotBlank() }?.let { "due $it" },
                ).filterNotNull().filter { it.isNotBlank() }.joinToString(" "),
            )
        }
        if (pet.emergencyVetPhone.isNotBlank()) {
            appendLine("Vet: ${pet.emergencyVetName.ifBlank { "Emergency Vet" }} ${pet.emergencyVetPhone}")
        }
        if (ownerPhone.isNotBlank()) {
            append("Owner: ${ownerName.ifBlank { "Pet parent" }} $ownerPhone")
        }
    }

    suspend fun shareLostPetCard(context: Context, alert: LostPetAlert) {
        val file = withContext(Dispatchers.Default) {
            val qrText = buildString {
                appendLine("LOST PET ALERT · forpet")
                appendLine("${alert.petName} (${alert.petType})")
                appendLine("Last seen: ${alert.area}")
                if (alert.contactPhone.isNotBlank()) append("Call: ${alert.contactPhone}")
            }
            val bitmap = renderPoster(
                badgeText = if (alert.status == "found") "REUNITED · FOUND" else "LOST PET ALERT",
                accentColor = if (alert.status == "found") TEAL else CORAL,
                accentSoft = if (alert.status == "found") TEAL_SOFT else CORAL_SOFT,
                title = "${alert.petName} (${alert.petType})",
                subtitle = "Last seen: ${alert.area}",
                body = alert.description.ifBlank { "Please help us bring ${alert.petName} home safely." },
                contactLabel = if (alert.contactPhone.isNotBlank()) "Contact: ${alert.contactPhone}" else "Open forpet to respond",
                photoDataUrl = alert.photoDataUrl,
                qrPayload = qrText,
                footerHint = "Share in Hyderabad groups · Shared via forpet",
            )
            saveBitmapToSharedCache(context, bitmap, "lost_pet_${sanitize(alert.petName)}.png").also {
                bitmap.recycle()
            }
        }
        val caption = buildString {
            append(if (alert.status == "found") "GOOD NEWS — ${alert.petName} has been found!" else "LOST PET ALERT in ${alert.area}: ${alert.petName} (${alert.petType})")
            if (alert.description.isNotBlank()) append("\n${alert.description}")
            if (alert.contactPhone.isNotBlank()) append("\nContact: ${alert.contactPhone}")
            append("\nShared via forpet")
        }
        launchShareIntent(context, file, "image/png", caption, "Share lost pet alert")
    }

    suspend fun shareAdoptionCard(context: Context, listing: AdoptionListing) {
        val file = withContext(Dispatchers.Default) {
            val qrText = buildString {
                appendLine("ADOPT ME · forpet")
                appendLine("${listing.petName} (${listing.breed.ifBlank { listing.petType }})")
                if (listing.area.isNotBlank()) appendLine("Area: ${listing.area}")
                if (listing.shelterName.isNotBlank()) appendLine("Shelter: ${listing.shelterName}")
                if (listing.contactPhone.isNotBlank()) append("Call: ${listing.contactPhone}")
            }
            val meta = listOf(listing.age, listing.shelterName, listing.area)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            val bitmap = renderPoster(
                badgeText = "ADOPT ME",
                accentColor = TEAL,
                accentSoft = TEAL_SOFT,
                title = "${listing.petName} · ${listing.breed.ifBlank { listing.petType }}",
                subtitle = meta.ifBlank { "Hyderabad" },
                body = listing.description.ifBlank { "${listing.petName} is looking for a loving forever home." },
                contactLabel = if (listing.contactPhone.isNotBlank()) "Shelter: ${listing.contactPhone}" else "Open forpet to enquire",
                photoDataUrl = "",
                qrPayload = qrText,
                footerHint = "Adopt, don't shop · Shared via forpet",
            )
            saveBitmapToSharedCache(context, bitmap, "adopt_${sanitize(listing.petName)}.png").also {
                bitmap.recycle()
            }
        }
        val caption = buildString {
            append("Meet ${listing.petName} — looking for a home in ${listing.area.ifBlank { "Hyderabad" }}!")
            if (listing.shelterName.isNotBlank()) append("\nShelter: ${listing.shelterName}")
            if (listing.contactPhone.isNotBlank()) append("\nContact: ${listing.contactPhone}")
            append("\nShared via forpet")
        }
        launchShareIntent(context, file, "image/png", caption, "Share adoption card")
    }

    suspend fun sharePetQrCard(
        context: Context,
        pet: Pet,
        ownerName: String,
        ownerPhone: String,
    ) {
        val file = withContext(Dispatchers.Default) {
            val qrPayload = buildPetQrPayload(pet, ownerName, ownerPhone)
            val bitmap = renderQrIdCard(pet, ownerName, ownerPhone, qrPayload)
            saveBitmapToSharedCache(context, bitmap, "forpet_id_${sanitize(pet.name)}.png").also {
                bitmap.recycle()
            }
        }
        val caption = "${pet.name}'s forpet QR Collar ID Tag"
        launchShareIntent(context, file, "image/png", caption, "Share QR collar tag")
    }

    private fun renderPoster(
        badgeText: String,
        accentColor: Int,
        accentSoft: Int,
        title: String,
        subtitle: String,
        body: String,
        contactLabel: String,
        photoDataUrl: String,
        qrPayload: String,
        footerHint: String,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(CREAM)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        // Outer rounded white card
        val cardRect = RectF(40f, 40f, CARD_WIDTH - 40f, CARD_HEIGHT - 40f)
        bgPaint.color = CARD_WHITE
        canvas.drawRoundRect(cardRect, 44f, 44f, bgPaint)
        bgPaint.style = Paint.Style.STROKE
        bgPaint.strokeWidth = 3f
        bgPaint.color = BORDER
        canvas.drawRoundRect(cardRect, 44f, 44f, bgPaint)
        bgPaint.style = Paint.Style.FILL

        // Top accent header banner
        val headerRect = RectF(40f, 40f, CARD_WIDTH - 40f, 190f)
        bgPaint.color = accentColor
        canvas.drawRoundRect(headerRect, 44f, 44f, bgPaint)
        // Square off bottom corners of banner
        canvas.drawRect(40f, 130f, CARD_WIDTH - 40f, 190f, bgPaint)

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        textPaint.color = Color.WHITE
        textPaint.textSize = 46f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(badgeText, MARGIN + 16f, 128f, textPaint)

        textPaint.textSize = 30f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.color = Color.parseColor("#E6FFFFFF")
        val brandWidth = textPaint.measureText("forpet")
        canvas.drawText("forpet", CARD_WIDTH - MARGIN - 16f - brandWidth, 126f, textPaint)

        var y = 232f

        // Optional photo
        val photo = decodeBase64Bitmap(photoDataUrl)
        if (photo != null) {
            val photoRect = RectF(MARGIN + 16f, y, CARD_WIDTH - MARGIN - 16f, y + 430f)
            drawCenterCroppedRounded(canvas, photo, photoRect, 28f)
            photo.recycle()
            y += 468f
        } else {
            // Soft placeholder accent band so card stays balanced without a photo
            val bandRect = RectF(MARGIN + 16f, y, CARD_WIDTH - MARGIN - 16f, y + 110f)
            bgPaint.color = accentSoft
            canvas.drawRoundRect(bandRect, 24f, 24f, bgPaint)
            textPaint.color = accentColor
            textPaint.textSize = 34f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("Please share to help locally", MARGIN + 48f, y + 68f, textPaint)
            y += 156f
        }

        // Title
        textPaint.color = INK
        textPaint.textSize = 54f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        y = drawWrappedText(canvas, title, textPaint, MARGIN + 16f, y, (CARD_WIDTH - 2 * MARGIN - 32f).toInt(), maxLines = 2) + 18f

        // Subtitle
        textPaint.color = accentColor
        textPaint.textSize = 34f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        y = drawWrappedText(canvas, subtitle, textPaint, MARGIN + 16f, y, (CARD_WIDTH - 2 * MARGIN - 32f).toInt(), maxLines = 2) + 28f

        // Body
        textPaint.color = MUTED
        textPaint.textSize = 32f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        drawWrappedText(
            canvas,
            body,
            textPaint,
            MARGIN + 16f,
            y,
            (CARD_WIDTH - 2 * MARGIN - 32f).toInt(),
            maxLines = if (photoDataUrl.isNotBlank()) 4 else 7,
        )

        // Footer contact bar + QR code
        val footerTop = CARD_HEIGHT - 295f
        bgPaint.color = BORDER
        canvas.drawRect(MARGIN + 16f, footerTop - 24f, CARD_WIDTH - MARGIN - 16f, footerTop - 21f, bgPaint)

        val contactBox = RectF(MARGIN + 16f, footerTop, CARD_WIDTH - 280f, footerTop + 126f)
        bgPaint.color = accentSoft
        canvas.drawRoundRect(contactBox, 24f, 24f, bgPaint)

        textPaint.color = accentColor
        textPaint.textSize = 34f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        drawWrappedText(
            canvas,
            contactLabel,
            textPaint,
            contactBox.left + 28f,
            contactBox.top + 38f,
            (contactBox.width() - 56f).toInt(),
            maxLines = 2,
        )

        textPaint.color = MUTED
        textPaint.textSize = 24f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(footerHint, MARGIN + 16f, CARD_HEIGHT - 78f, textPaint)

        val qrBitmap = QrCodeHelper.generateBitmap(qrPayload, 240)
        if (qrBitmap != null) {
            val qrRect = RectF(CARD_WIDTH - 256f, footerTop - 4f, CARD_WIDTH - MARGIN - 16f, footerTop + 172f)
            canvas.drawBitmap(qrBitmap, null, qrRect, null)
            qrBitmap.recycle()
        }

        return bitmap
    }

    private fun renderQrIdCard(
        pet: Pet,
        ownerName: String,
        ownerPhone: String,
        qrPayload: String,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(CREAM)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cardRect = RectF(48f, 48f, CARD_WIDTH - 48f, CARD_HEIGHT - 48f)
        paint.color = CARD_WHITE
        canvas.drawRoundRect(cardRect, 48f, 48f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        paint.color = TEAL
        canvas.drawRoundRect(cardRect, 48f, 48f, paint)
        paint.style = Paint.Style.FILL

        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
        tp.color = TEAL
        tp.textSize = 36f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val tagHeader = "FORPET · QR COLLAR ID TAG"
        canvas.drawText(tagHeader, (CARD_WIDTH - tp.measureText(tagHeader)) / 2f, 132f, tp)

        tp.color = INK
        tp.textSize = 68f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val nameText = pet.name.ifBlank { "My Pet" }
        canvas.drawText(nameText, (CARD_WIDTH - tp.measureText(nameText)) / 2f, 224f, tp)

        val subtitle = listOf(pet.type, pet.breed, pet.age).filter { it.isNotBlank() }.joinToString(" · ")
        if (subtitle.isNotBlank()) {
            tp.color = MUTED
            tp.textSize = 32f
            tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText(subtitle, (CARD_WIDTH - tp.measureText(subtitle)) / 2f, 276f, tp)
        }

        val qrSize = 520f
        val qrLeft = (CARD_WIDTH - qrSize) / 2f
        val qrTop = 330f
        val qrFrame = RectF(qrLeft - 24f, qrTop - 24f, qrLeft + qrSize + 24f, qrTop + qrSize + 24f)
        paint.color = CREAM
        canvas.drawRoundRect(qrFrame, 32f, 32f, paint)
        val qrBitmap = QrCodeHelper.generateBitmap(qrPayload, 520)
        if (qrBitmap != null) {
            canvas.drawBitmap(qrBitmap, null, RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize), null)
            qrBitmap.recycle()
        }

        var y = qrTop + qrSize + 72f
        val details = buildList {
            if (pet.microchipNumber.isNotBlank()) add("Microchip: ${pet.microchipNumber}")
            if (pet.allergies.isNotBlank()) add("Allergies: ${pet.allergies}")
            if (pet.emergencyVetPhone.isNotBlank()) {
                add("Vet: ${pet.emergencyVetName.ifBlank { "Emergency Vet" }} · ${pet.emergencyVetPhone}")
            }
            if (ownerPhone.isNotBlank()) {
                add("Owner: ${ownerName.ifBlank { "Pet parent" }} · $ownerPhone")
            }
        }
        tp.color = INK
        tp.textSize = 30f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        for (line in details.take(4)) {
            y = drawWrappedText(canvas, line, tp, 108f, y, CARD_WIDTH - 216, maxLines = 2) + 14f
        }

        tp.color = TEAL
        tp.textSize = 26f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val footer = "Scan to help reunite ${pet.name.ifBlank { "this pet" }} with family"
        canvas.drawText(footer, (CARD_WIDTH - tp.measureText(footer)) / 2f, CARD_HEIGHT - 96f, tp)

        return bitmap
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int,
        maxLines: Int,
    ): Float {
        if (text.isBlank()) return y
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(100))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(6f, 1.0f)
            .setMaxLines(maxLines)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return y + layout.height
    }

    private fun drawCenterCroppedRounded(canvas: Canvas, bitmap: Bitmap, dest: RectF, radius: Float) {
        val path = android.graphics.Path().apply { addRoundRect(dest, radius, radius, android.graphics.Path.Direction.CW) }
        val save = canvas.save()
        canvas.clipPath(path)
        val srcRatio = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)
        val dstRatio = dest.width() / dest.height().coerceAtLeast(1f)
        val srcRect = if (srcRatio > dstRatio) {
            val newW = (bitmap.height * dstRatio).toInt()
            val left = (bitmap.width - newW) / 2
            Rect(left, 0, left + newW, bitmap.height)
        } else {
            val newH = (bitmap.width / dstRatio).toInt()
            val top = (bitmap.height - newH) / 2
            Rect(0, top, bitmap.width, top + newH)
        }
        canvas.drawBitmap(bitmap, srcRect, dest, null)
        canvas.restoreToCount(save)
    }

    private fun decodeBase64Bitmap(dataUrl: String): Bitmap? {
        if (dataUrl.isBlank()) return null
        val commaIdx = dataUrl.indexOf(',')
        if (commaIdx <= 0 || commaIdx >= dataUrl.lastIndex) return null
        return runCatching {
            val bytes = Base64.decode(dataUrl.substring(commaIdx + 1), Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    internal fun saveBitmapToSharedCache(context: Context, bitmap: Bitmap, fileName: String): File {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 92, out)
        }
        return file
    }

    internal fun launchShareIntent(
        context: Context,
        file: File,
        mimeType: String,
        caption: String,
        chooserTitle: String,
    ) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            if (caption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No app available to share this file.", Toast.LENGTH_LONG).show()
        }
    }

    internal fun sanitize(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "pet" }.take(32)
}
