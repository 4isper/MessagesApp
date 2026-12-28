package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.mms.SmilPart
import com.m4isper.messagesapp.domain.mms.parseSmilSlides
import com.m4isper.messagesapp.domain.model.MmsSlide
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SmilSlidesTest {
    private val parts =
        listOf(
            SmilPart(
                partId = 10L,
                contentType = "text/plain",
                contentId = "text0001.txt",
                text = "Подпись к фото",
            ),
            SmilPart(
                partId = 11L,
                contentType = "image/jpeg",
                contentId = "image0001.jpg",
                contentLocation = "http://mms/image0001.jpg",
                fileName = "image0001.jpg",
            ),
            SmilPart(
                partId = 12L,
                contentType = "image/png",
                fileName = "second.png",
            ),
            SmilPart(
                partId = 13L,
                contentType = "text/plain",
                text = "Второй слайд",
            ),
        )

    @Test
    fun `parses ordered slides with captions and durations in ms and seconds`() {
        val smil =
            """
            <smil><body>
              <par dur="5s"><img src="cid:image0001.jpg"/><text src="cid:text0001.txt"/></par>
              <par dur="2500ms"><img src="second.png"/><text>Второй слайд</text></par>
            </body></smil>
            """.trimIndent()

        val slides = parseSmilSlides(smil, parts)

        assertEquals(2, slides.size)
        assertEquals(11L, slides[0].imagePartId)
        assertEquals("Подпись к фото", slides[0].caption)
        assertEquals(5_000L, slides[0].durationMillis)
        assertEquals(12L, slides[1].imagePartId)
        assertEquals("Второй слайд", slides[1].caption)
        assertEquals(2_500L, slides[1].durationMillis)
    }

    @Test
    fun `resolves images by location or file name and keeps a text-only slide`() {
        val smil =
            """
            <smil><body>
              <par dur="3s"><img src="http://mms/image0001.jpg"/></par>
              <par dur="3s"><img src="second.png"/></par>
              <par dur="3s"><text src="text0001.txt"/></par>
            </body></smil>
            """.trimIndent()

        val slides = parseSmilSlides(smil, parts)

        assertEquals(listOf(11L, 12L, null), slides.map { it.imagePartId })
        assertEquals("Подпись к фото", slides.last().caption)
        assertEquals(3_000L, slides.last().durationMillis)
    }

    @Test
    fun `unresolved pars are skipped and bad durations fall back to the default`() {
        val smil =
            """
            <smil><body>
              <par dur="oops"><img src="cid:missing.jpg"/></par>
              <par dur="999s"><img src="cid:image0001.jpg"/></par>
              <par dur="10ms"><img src="cid:image0001.jpg"/></par>
            </body></smil>
            """.trimIndent()

        val slides = parseSmilSlides(smil, parts)

        assertEquals(2, slides.size)
        assertTrue(slides.all { it.imagePartId == 11L })
        assertEquals(MmsSlide.MAX_DURATION_MILLIS, slides[0].durationMillis)
        assertEquals(MmsSlide.MIN_DURATION_MILLIS, slides[1].durationMillis)
    }

    @Test
    fun `blank or malformed smil yields no slides`() {
        assertTrue(parseSmilSlides("", parts).isEmpty())
        assertTrue(parseSmilSlides("<smil><body></body></smil>", parts).isEmpty())
        val inlineOnly =
            parseSmilSlides(
                """<smil><body><par dur="5s"><text>Без картинки и части</text></par></body></smil>""",
                parts,
            )
        assertEquals(1, inlineOnly.size)
        val malformed = parseSmilSlides("""<smil><body><par dur="bad"><img src=""></par></body></smil>""", parts)
        assertTrue(malformed.isEmpty())
    }
}
