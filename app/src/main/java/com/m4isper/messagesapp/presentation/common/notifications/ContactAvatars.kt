package com.m4isper.messagesapp.presentation.common.notifications

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.util.LruCache
import android.util.Size
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.net.toUri
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.ui.components.avatarInitial
import com.m4isper.messagesapp.ui.components.customChatColors

/**
 * Аватар контакта для уведомлений и ярлыков разговоров: фото из записной книжки,
 * инициал или пиктограмма группы на тональном круге. Готовит два вида иконки:
 * обычный bitmap (Person.icon и largeIcon) и adaptive (ярлык разговора и пузырь),
 * чтобы лаунчер не обрезал аватар.
 */
internal object ContactAvatars {
    private const val PLAIN_SIZE = 192
    private const val ADAPTIVE_SIZE = 216

    // Система показывает у adaptive-иконки центральные 72 из 108 dp — контент вписываем туда.
    private const val ADAPTIVE_VISIBLE_RATIO = 72f / 108f
    private const val TEXT_SIZE_RATIO = 0.38f
    private const val GLYPH_SIZE_RATIO = 0.56f
    private const val PHOTO_THUMB = 192
    private const val SAMPLE_SIZE = 2
    private const val MAX_CACHE = 12
    private const val HALF = 0.5f
    private const val TEAL_CONTAINER_LIGHT = 0xFFA6F1E4.toInt()
    private const val TEAL_CONTENT_LIGHT = 0xFF00201D.toInt()
    private const val TEAL_CONTAINER_DARK = 0xFF00504A.toInt()
    private const val TEAL_CONTENT_DARK = 0xFFA6F1E4.toInt()

    class AvatarIcons(
        val plain: IconCompat,
        val adaptive: IconCompat,
    )

    private class Art(
        val photo: Bitmap?,
        val initial: String,
        val isGroup: Boolean,
        val container: Int,
        val content: Int,
    )

    private val cache = object : LruCache<String, AvatarIcons>(MAX_CACHE) {}

    /** Аватар переписки по номеру: фото и имя подтягиваются из записной книжки. */
    fun forAddress(
        context: Context,
        address: String,
        label: String,
    ): AvatarIcons? {
        val participant =
            (context.applicationContext as? MessagesApplication)?.appGraph?.contactsLookup?.lookup(address)
        val resolvedLabel = participant?.label?.takeIf { it.isNotBlank() } ?: label
        return icons(context, participant?.photoUri, avatarInitial(resolvedLabel), isGroup = false, colorIndex = null)
    }

    /** Аватар диалога для ярлыка: группа — пиктограмма группы, иначе фото или инициал. */
    fun forConversation(
        context: Context,
        conversation: ConversationSummary,
    ): AvatarIcons? {
        val photoUri = if (conversation.isGroup) null else conversation.primary?.photoUri
        return icons(
            context,
            photoUri,
            avatarInitial(conversation.title),
            conversation.isGroup,
            conversation.customColor,
        )
    }

    private fun icons(
        context: Context,
        photoUri: String?,
        initial: String,
        isGroup: Boolean,
        colorIndex: Int?,
    ): AvatarIcons? {
        val night =
            context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                Configuration.UI_MODE_NIGHT_YES
        val cacheKey = "$photoUri|$initial|$isGroup|$colorIndex|$night"
        cache.get(cacheKey)?.let { return it }
        val built =
            runCatching {
                val colors = avatarColors(colorIndex, night)
                val art = Art(photoUri?.let { loadPhoto(context, it) }, initial, isGroup, colors.first, colors.second)
                AvatarIcons(
                    plain = IconCompat.createWithBitmap(renderAvatar(context, art, PLAIN_SIZE, 1f)),
                    adaptive =
                        IconCompat.createWithAdaptiveBitmap(
                            renderAvatar(context, art, ADAPTIVE_SIZE, ADAPTIVE_VISIBLE_RATIO),
                        ),
                )
            }.getOrNull()
        if (built != null) cache.put(cacheKey, built)
        return built
    }

    private fun avatarColors(
        colorIndex: Int?,
        night: Boolean,
    ): Pair<Int, Int> {
        val custom = colorIndex?.let(customChatColors::getOrNull)
        if (custom != null) return custom.first.toArgb() to custom.second.toArgb()
        return if (night) {
            TEAL_CONTAINER_DARK to TEAL_CONTENT_DARK
        } else {
            TEAL_CONTAINER_LIGHT to TEAL_CONTENT_LIGHT
        }
    }

    private fun loadPhoto(
        context: Context,
        photoUri: String,
    ): Bitmap? {
        val uri = photoUri.toUri()
        val resolver = context.contentResolver
        val thumb = runCatching { resolver.loadThumbnail(uri, Size(PHOTO_THUMB, PHOTO_THUMB), null) }.getOrNull()
        if (thumb != null) return thumb
        return runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                val options = BitmapFactory.Options().apply { inSampleSize = SAMPLE_SIZE }
                BitmapFactory.decodeStream(stream, null, options)
            }
        }.getOrNull()
    }

    private fun renderAvatar(
        context: Context,
        art: Art,
        size: Int,
        visibleRatio: Float,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(art.container)
        val side = size * visibleRatio
        val offset = (size - side) * HALF
        drawContent(context, canvas, art, RectF(offset, offset, offset + side, offset + side))
        return bitmap
    }

    private fun drawContent(
        context: Context,
        canvas: Canvas,
        art: Art,
        bounds: RectF,
    ) {
        val photo = art.photo
        when {
            art.isGroup -> drawGroupGlyph(context, canvas, bounds, art.content)
            photo != null -> drawPhoto(canvas, bounds, photo)
            else -> drawMonogram(canvas, bounds, art.content, art.initial)
        }
    }

    private fun drawPhoto(
        canvas: Canvas,
        bounds: RectF,
        photo: Bitmap,
    ) {
        val side = minOf(photo.width, photo.height)
        val left = (photo.width - side) * HALF
        val top = (photo.height - side) * HALF
        val src = Rect(left.toInt(), top.toInt(), (left + side).toInt(), (top + side).toInt())
        canvas.drawBitmap(photo, src, bounds, null)
    }

    private fun drawMonogram(
        canvas: Canvas,
        bounds: RectF,
        contentColor: Int,
        initial: String,
    ) {
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = contentColor
                textAlign = Paint.Align.CENTER
                textSize = bounds.width() * TEXT_SIZE_RATIO
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        val baseline = bounds.centerY() - (paint.ascent() + paint.descent()) * HALF
        canvas.drawText(initial, bounds.centerX(), baseline, paint)
    }

    private fun drawGroupGlyph(
        context: Context,
        canvas: Canvas,
        bounds: RectF,
        contentColor: Int,
    ) {
        val glyph = ContextCompat.getDrawable(context, R.drawable.ic_avatar_group) ?: return
        glyph.mutate().setTint(contentColor)
        val side = bounds.width() * GLYPH_SIZE_RATIO
        val left = bounds.centerX() - side * HALF
        val top = bounds.centerY() - side * HALF
        glyph.setBounds(left.toInt(), top.toInt(), (left + side).toInt(), (top + side).toInt())
        glyph.draw(canvas)
    }
}
