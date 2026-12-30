package com.forpet.app.core.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import com.forpet.app.core.format.Formatters
import com.forpet.app.core.qr.QrCodeHelper
import com.forpet.app.core.reminders.PetReminderHelper
import com.forpet.app.core.share.ShareCardHelper
import com.forpet.app.data.model.Pet
import com.forpet.app.data.model.VaccineStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

/**
 * Generates a clean, single-page A4 (595×842 pt) Pet Health & Vaccination Card PDF
 * using Android's built-in PdfDocument API and opens the share sheet so owners can
 * send it directly to vets, groomers, boarding kennels, or travel coordinators.
 */
object PetHealthPdfHelper {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f

    private const val TEAL = 0xFF005A5B.toInt()
    private const val TEAL_SOFT = 0xFFE6F1F1.toInt()
    private const val CREAM = 0xFFFCFAF5.toInt()
    private const val INK = 0xFF182026.toInt()
    private const val MUTED = 0xFF5C6B73.toInt()
    private const val BORDER = 0xFFDCD6C8.toInt()
    private const val OK_FG = 0xFF166534.toInt()
    private const val OK_BG = 0xFFDCFCE7.toInt()
    private const val WARN_FG = 0xFF9A3412.toInt()
    private const val WARN_BG = 0xFFFFEDD5.toInt()
    private const val OVERDUE_FG = 0xFF991B1B.toInt()
    private const val OVERDUE_BG = 0xFFFEE2E2.toInt()

    suspend fun exportAndShare(
        context: Context,
        pet: Pet,
        ownerName: String,
        ownerPhone: String,
        dewormingDueDate: String = PetReminderHelper.getDewormingDueDate(context, pet.id),
    ) {
        val file = withContext(Dispatchers.IO) {
            val doc = PdfDocument()
            try {
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
                val page = doc.startPage(pageInfo)
                drawHealthCard(page.canvas, pet, ownerName, ownerPhone, dewormingDueDate)
                doc.finishPage(page)

                val dir = File(context.cacheDir, "shared").apply { mkdirs() }
                val outFile = File(dir, "forpet_health_card_${ShareCardHelper.sanitize(pet.name)}.pdf")
                FileOutputStream(outFile).use { out ->
                    doc.writeTo(out)
                }
                outFile
            } finally {
                doc.close()
            }
        }
        ShareCardHelper.launchShareIntent(
            context = context,
            file = file,
            mimeType = "application/pdf",
            caption = "${pet.name}'s Vaccination & Health Card (generated via forpet)",
            chooserTitle = "Export vet PDF",
        )
    }

    /**
     * Exports an A4 PDF with 4 cut-out QR collar/wallet ID tags in a 2×2 grid with dashed
     * cut lines so pet parents can print, laminate, and attach them to collars, crates, or bags.
     */
    suspend fun exportAndShareCollarSheet(
        context: Context,
        pet: Pet,
        ownerName: String,
        ownerPhone: String,
    ) {
        val file = withContext(Dispatchers.IO) {
            val doc = PdfDocument()
            try {
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
                val page = doc.startPage(pageInfo)
                drawCollarSheet(page.canvas, pet, ownerName, ownerPhone)
                doc.finishPage(page)

                val dir = File(context.cacheDir, "shared").apply { mkdirs() }
                val outFile = File(dir, "forpet_collar_tags_${ShareCardHelper.sanitize(pet.name)}.pdf")
                FileOutputStream(outFile).use { out -> doc.writeTo(out) }
                outFile
            } finally {
                doc.close()
            }
        }
        ShareCardHelper.launchShareIntent(
            context = context,
            file = file,
            mimeType = "application/pdf",
            caption = "${pet.name}'s printable 4-up QR Collar Tags (forpet)",
            chooserTitle = "Print or share QR collar tags",
        )
    }

    /**
     * Exports a single-page A4 Care Handover Sheet for sitters, boarders, groomers, or family
     * watching the pet—summarizing allergies, behavior tags, vaccine status, and emergency contacts.
     */
    suspend fun exportAndShareCareHandover(
        context: Context,
        pet: Pet,
        ownerName: String,
        ownerPhone: String,
        dewormingDueDate: String = PetReminderHelper.getDewormingDueDate(context, pet.id),
    ) {
        val file = withContext(Dispatchers.IO) {
            val doc = PdfDocument()
            try {
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
                val page = doc.startPage(pageInfo)
                drawCareHandover(page.canvas, pet, ownerName, ownerPhone, dewormingDueDate)
                doc.finishPage(page)

                val dir = File(context.cacheDir, "shared").apply { mkdirs() }
                val outFile = File(dir, "forpet_care_handover_${ShareCardHelper.sanitize(pet.name)}.pdf")
                FileOutputStream(outFile).use { out -> doc.writeTo(out) }
                outFile
            } finally {
                doc.close()
            }
        }
        ShareCardHelper.launchShareIntent(
            context = context,
            file = file,
            mimeType = "application/pdf",
            caption = "${pet.name}'s Care Handover Sheet for sitters & boarding (forpet)",
            chooserTitle = "Share care handover sheet",
        )
    }

    private fun drawCollarSheet(
        canvas: android.graphics.Canvas,
        pet: Pet,
        ownerName: String,
        ownerPhone: String,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.WHITE)

        tp.color = TEAL
        tp.textSize = 18f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Printable QR Collar & Wallet Tags · ${pet.name.ifBlank { "My Pet" }}", MARGIN, 46f, tp)

        tp.color = MUTED
        tp.textSize = 10f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("Print at 100% scale on A4 paper, cut along dashed lines, and laminate for collar/crate/wallet use.", MARGIN, 64f, tp)

        val qrPayload = ShareCardHelper.buildPetQrPayload(pet, ownerName, ownerPhone)
        val qrBitmap = QrCodeHelper.generateBitmap(qrPayload, 260)

        val gap = 24f
        val cellW = (PAGE_WIDTH - 2 * MARGIN - gap) / 2f
        val cellH = 330f
        val startTop = 88f
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BORDER
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(6f, 5f), 0f)
        }

        val tagLabels = listOf("COLLAR TAG", "CRATE / CARRIER", "WALLET CARD", "BACKUP TAG")
        for (idx in 0 until 4) {
            val col = idx % 2
            val row = idx / 2
            val left = MARGIN + col * (cellW + gap)
            val top = startTop + row * (cellH + gap)
            val right = left + cellW
            val bottom = top + cellH

            // Dashed cut border
            canvas.drawRoundRect(RectF(left, top, right, bottom), 12f, 12f, dashPaint)

            // Header bar inside each tag
            paint.color = TEAL
            val headerRect = RectF(left + 10f, top + 10f, right - 10f, top + 46f)
            canvas.drawRoundRect(headerRect, 8f, 8f, paint)
            tp.color = Color.WHITE
            tp.textSize = 10f
            tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("FORPET · ${tagLabels[idx]}", left + 20f, top + 32f, tp)

            // Pet name
            tp.color = INK
            tp.textSize = 17f
            tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val nameStr = pet.name.ifBlank { "My Pet" }.take(20)
            canvas.drawText(nameStr, left + (cellW - tp.measureText(nameStr)) / 2f, top + 72f, tp)

            // QR code
            val qrSize = 136f
            val qrLeft = left + (cellW - qrSize) / 2f
            val qrTop = top + 84f
            if (qrBitmap != null) {
                canvas.drawBitmap(qrBitmap, null, RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize), null)
            }

            // Key contact details
            var lineY = qrTop + qrSize + 20f
            tp.textSize = 9.5f
            tp.color = INK
            tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val ownerLine = if (ownerPhone.isNotBlank()) "Owner: $ownerPhone" else "Owner: ${ownerName.ifBlank { "—" }}"
            canvas.drawText(ownerLine.take(30), left + 18f, lineY, tp)
            lineY += 15f

            tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            tp.color = MUTED
            if (pet.emergencyVetPhone.isNotBlank()) {
                canvas.drawText("Vet: ${pet.emergencyVetPhone}".take(32), left + 18f, lineY, tp)
                lineY += 14f
            }
            if (pet.allergies.isNotBlank()) {
                canvas.drawText("Allergy: ${pet.allergies}".take(32), left + 18f, lineY, tp)
                lineY += 14f
            }
            if (pet.microchipNumber.isNotBlank()) {
                canvas.drawText("Chip: ${pet.microchipNumber}".take(32), left + 18f, lineY, tp)
            }
        }
        qrBitmap?.recycle()

        tp.color = MUTED
        tp.textSize = 8.5f
        canvas.drawText(
            "Generated with forpet · Scan any tag to view emergency contact and safety details.",
            MARGIN,
            PAGE_HEIGHT - 24f,
            tp,
        )
    }

    private fun drawCareHandover(
        canvas: android.graphics.Canvas,
        pet: Pet,
        ownerName: String,
        ownerPhone: String,
        dewormingDueDate: String,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.WHITE)

        // Header bar
        paint.color = TEAL
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 104f, paint)
        tp.color = Color.WHITE
        tp.textSize = 21f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Pet Care Handover Sheet", MARGIN, 48f, tp)
        tp.textSize = 11f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        tp.color = Color.parseColor("#E0FFFFFF")
        canvas.drawText("For sitters, boarders, groomers & family · ${LocalDate.now(Formatters.HYDERABAD_ZONE)}", MARGIN, 74f, tp)

        var y = 132f
        val petMeta = listOf(pet.type, pet.breed, pet.age, pet.weightKg.takeIf { it.isNotBlank() }?.let { "$it kg" })
            .filterNotNull().filter { it.isNotBlank() }.joinToString(" · ")
        tp.color = INK
        tp.textSize = 20f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(pet.name.ifBlank { "My Pet" }, MARGIN, y, tp)
        y += 18f
        tp.color = MUTED
        tp.textSize = 11f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(petMeta.ifBlank { "Pet profile" }, MARGIN, y, tp)
        y += 28f

        // Safety & Behavior
        y = drawSectionHeader(canvas, "Safety, Allergies & Temperament", MARGIN, y, tp, paint)
        y = drawKeyValueRow(canvas, "Allergies", pet.allergies.ifBlank { "None reported" }, MARGIN, y, tp)
        y = drawKeyValueRow(
            canvas,
            "Behavior tags",
            pet.behaviorTags.joinToString(", ").ifBlank { "Not specified" },
            MARGIN,
            y,
            tp,
        )
        y = drawKeyValueRow(
            canvas,
            "Vaccination status",
            buildString {
                append(pet.lastVaccineName.ifBlank { "Not recorded" })
                if (pet.vaccineDueDate.isNotBlank()) append(" (due ${pet.vaccineDueDate})")
            },
            MARGIN,
            y,
            tp,
        )
        if (dewormingDueDate.isNotBlank()) {
            y = drawKeyValueRow(canvas, "Deworming due", dewormingDueDate, MARGIN, y, tp)
        }
        y = drawWrappedRow(canvas, "Care & feeding notes", pet.notes.ifBlank { "Ask owner for daily routine." }, MARGIN, y, tp)

        // Fill-in blank checklist for drop-off
        y += 12f
        y = drawSectionHeader(canvas, "Drop-Off Routine Checklist (Fill In)", MARGIN, y, tp, paint)
        val blankLines = listOf(
            "Feeding schedule & portion:",
            "Medicines / supplements:",
            "Walk times & leash notes:",
            "Return / pickup date & time:",
        )
        for (label in blankLines) {
            tp.color = MUTED
            tp.textSize = 10.5f
            tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText(label, MARGIN, y, tp)
            paint.color = BORDER
            canvas.drawRect(MARGIN + 170f, y + 2f, PAGE_WIDTH - MARGIN, y + 3f, paint)
            y += 28f
        }

        // Emergency Contacts
        y += 10f
        y = drawSectionHeader(canvas, "Emergency Contacts", MARGIN, y, tp, paint)
        y = drawKeyValueRow(
            canvas,
            "Owner",
            listOf(ownerName, ownerPhone).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Not provided" },
            MARGIN,
            y,
            tp,
        )
        y = drawKeyValueRow(
            canvas,
            "Emergency vet",
            listOf(pet.emergencyVetName, pet.emergencyVetPhone).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Not provided" },
            MARGIN,
            y,
            tp,
        )

        // Bottom QR
        val qrSize = 110f
        val qrTop = PAGE_HEIGHT - MARGIN - qrSize - 24f
        val qrPayload = ShareCardHelper.buildPetQrPayload(pet, ownerName, ownerPhone)
        val qrBitmap = QrCodeHelper.generateBitmap(qrPayload, 220)
        if (qrBitmap != null) {
            canvas.drawBitmap(qrBitmap, null, RectF(PAGE_WIDTH - MARGIN - qrSize, qrTop, PAGE_WIDTH - MARGIN, qrTop + qrSize), null)
            qrBitmap.recycle()
        }
        tp.color = TEAL
        tp.textSize = 12f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Scan QR for instant ID & contacts", MARGIN, qrTop + 42f, tp)
        tp.color = MUTED
        tp.textSize = 9.5f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("Shared via forpet · Keep this sheet handy during the stay.", MARGIN, qrTop + 60f, tp)
    }

    private fun drawHealthCard(
        canvas: android.graphics.Canvas,
        pet: Pet,
        ownerName: String,
        ownerPhone: String,
        dewormingDueDate: String,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)

        canvas.drawColor(Color.WHITE)

        // Header bar
        paint.color = TEAL
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 110f, paint)

        tp.color = Color.WHITE
        tp.textSize = 22f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Pet Health & Vaccination Card", MARGIN, 52f, tp)

        tp.textSize = 11f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        tp.color = Color.parseColor("#E0FFFFFF")
        canvas.drawText("Generated ${LocalDate.now(Formatters.HYDERABAD_ZONE)} · forpet", MARGIN, 78f, tp)

        // Pet Profile Card
        var y = 136f
        val profileRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 112f)
        paint.color = CREAM
        canvas.drawRoundRect(profileRect, 12f, 12f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = BORDER
        canvas.drawRoundRect(profileRect, 12f, 12f, paint)
        paint.style = Paint.Style.FILL

        val photo = decodeBase64Bitmap(pet.photoDataUrl)
        var textLeft = MARGIN + 18f
        if (photo != null) {
            val photoRect = RectF(MARGIN + 18f, y + 16f, MARGIN + 98f, y + 96f)
            canvas.drawBitmap(photo, null, photoRect, null)
            photo.recycle()
            textLeft = MARGIN + 114f
        }

        tp.color = INK
        tp.textSize = 20f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(pet.name.ifBlank { "Unnamed Pet" }, textLeft, y + 40f, tp)

        tp.color = MUTED
        tp.textSize = 11f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        val breedLine = listOf(pet.type, pet.breed, pet.age, pet.weightKg.takeIf { it.isNotBlank() }?.let { "$it kg" })
            .filterNotNull().filter { it.isNotBlank() }.joinToString(" · ")
        canvas.drawText(breedLine.ifBlank { "Pet profile" }, textLeft, y + 60f, tp)

        if (pet.microchipNumber.isNotBlank()) {
            canvas.drawText("Microchip ID: ${pet.microchipNumber}", textLeft, y + 80f, tp)
        }
        if (pet.behaviorTags.isNotEmpty()) {
            canvas.drawText("Temperament: ${pet.behaviorTags.joinToString(", ")}", textLeft, y + 96f, tp)
        }

        // Vaccination & Preventive Care Section
        y += 140f
        y = drawSectionHeader(canvas, "Vaccination & Preventive Care", MARGIN, y, tp, paint)
        val vacStatus = Formatters.vaccineStatus(pet.vaccineDueDate)
        val (statusText, statusFg, statusBg) = when (vacStatus) {
            VaccineStatus.UP_TO_DATE -> Triple("Up to date", OK_FG, OK_BG)
            VaccineStatus.DUE_SOON -> Triple("Due soon", WARN_FG, WARN_BG)
            VaccineStatus.OVERDUE -> Triple("Overdue", OVERDUE_FG, OVERDUE_BG)
            VaccineStatus.NONE -> Triple("Not set", MUTED, TEAL_SOFT)
        }
        y = drawKeyValueRow(canvas, "Last vaccine", pet.lastVaccineName.ifBlank { "Not recorded" }, MARGIN, y, tp)
        y = drawKeyValueRow(canvas, "Next vaccine due", pet.vaccineDueDate.ifBlank { "Not set" }, MARGIN, y, tp)

        // Status pill inline
        paint.color = statusBg
        val pillRect = RectF(MARGIN + 150f, y - 4f, MARGIN + 250f, y + 18f)
        canvas.drawRoundRect(pillRect, 9f, 9f, paint)
        tp.color = statusFg
        tp.textSize = 10f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(statusText, pillRect.left + 12f, pillRect.bottom - 7f, tp)
        y += 28f

        if (dewormingDueDate.isNotBlank()) {
            y = drawKeyValueRow(canvas, "Next deworming due", dewormingDueDate, MARGIN, y, tp)
        }

        // Medical & Care Notes
        y += 16f
        y = drawSectionHeader(canvas, "Medical & Care Notes", MARGIN, y, tp, paint)
        y = drawKeyValueRow(canvas, "Allergies", pet.allergies.ifBlank { "None reported" }, MARGIN, y, tp)
        y = drawWrappedRow(canvas, "Notes", pet.notes.ifBlank { "No additional notes." }, MARGIN, y, tp)

        // Emergency Contacts
        y += 16f
        y = drawSectionHeader(canvas, "Emergency Contacts", MARGIN, y, tp, paint)
        y = drawKeyValueRow(
            canvas,
            "Pet owner",
            listOf(ownerName, ownerPhone).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Not provided" },
            MARGIN,
            y,
            tp,
        )
        y = drawKeyValueRow(
            canvas,
            "Emergency vet",
            listOf(pet.emergencyVetName, pet.emergencyVetPhone).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Not provided" },
            MARGIN,
            y,
            tp,
        )

        // Bottom QR Block
        val qrSize = 132f
        val qrTop = PAGE_HEIGHT - MARGIN - qrSize - 38f
        val qrBox = RectF(MARGIN, qrTop - 16f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - MARGIN - 20f)
        paint.color = CREAM
        canvas.drawRoundRect(qrBox, 12f, 12f, paint)

        tp.color = TEAL
        tp.textSize = 13f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Scannable Safety ID Tag", MARGIN + 18f, qrTop + 26f, tp)

        tp.color = MUTED
        tp.textSize = 10f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        drawWrappedText(
            canvas,
            "Scan this QR code with any phone camera to view ${pet.name}'s allergies, microchip ID, vaccine due date, and emergency contact.",
            tp,
            MARGIN + 18f,
            qrTop + 42f,
            (PAGE_WIDTH - 2 * MARGIN - qrSize - 56f).toInt(),
        )

        val qrPayload = ShareCardHelper.buildPetQrPayload(pet, ownerName, ownerPhone)
        val qrBitmap = QrCodeHelper.generateBitmap(qrPayload, 264)
        if (qrBitmap != null) {
            val qrRect = RectF(PAGE_WIDTH - MARGIN - qrSize - 14f, qrTop, PAGE_WIDTH - MARGIN - 14f, qrTop + qrSize)
            canvas.drawBitmap(qrBitmap, null, qrRect, null)
            qrBitmap.recycle()
        }

        // Disclaimer footer
        tp.color = MUTED
        tp.textSize = 8.5f
        canvas.drawText(
            "Self-reported owner record exported from forpet. Confirm clinical records with a licensed veterinarian.",
            MARGIN,
            PAGE_HEIGHT - 24f,
            tp,
        )
    }

    private fun drawSectionHeader(
        canvas: android.graphics.Canvas,
        title: String,
        x: Float,
        y: Float,
        tp: TextPaint,
        paint: Paint,
    ): Float {
        tp.color = TEAL
        tp.textSize = 13f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(title, x, y, tp)
        paint.color = BORDER
        canvas.drawRect(x, y + 6f, PAGE_WIDTH - MARGIN, y + 7f, paint)
        return y + 26f
    }

    private fun drawKeyValueRow(
        canvas: android.graphics.Canvas,
        label: String,
        value: String,
        x: Float,
        y: Float,
        tp: TextPaint,
    ): Float {
        if (value.length > 52) {
            return drawWrappedRow(canvas, label, value, x, y, tp)
        }
        tp.color = MUTED
        tp.textSize = 10.5f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(label, x, y, tp)

        tp.color = INK
        tp.textSize = 11f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(value, x + 150f, y, tp)
        return y + 22f
    }

    private fun drawWrappedRow(
        canvas: android.graphics.Canvas,
        label: String,
        value: String,
        x: Float,
        y: Float,
        tp: TextPaint,
    ): Float {
        tp.color = MUTED
        tp.textSize = 10.5f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(label, x, y, tp)

        tp.color = INK
        tp.textSize = 10.5f
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        val endY = drawWrappedText(canvas, value, tp, x + 150f, y - 10f, (PAGE_WIDTH - MARGIN - (x + 150f)).toInt())
        return endY + 14f
    }

    private fun drawWrappedText(
        canvas: android.graphics.Canvas,
        text: String,
        tp: TextPaint,
        x: Float,
        y: Float,
        width: Int,
    ): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, width.coerceAtLeast(80))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(6)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return y + layout.height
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
}
