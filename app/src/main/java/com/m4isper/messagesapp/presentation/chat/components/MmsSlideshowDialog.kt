package com.m4isper.messagesapp.presentation.chat.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.MmsSlide
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import kotlinx.coroutines.delay

/** Полноэкранный показ слайдов входящей MMS с автопереходом по длительностям SMIL. */
@Composable
internal fun MmsSlideshowDialog(
    slides: List<MmsSlide>,
    onDismiss: () -> Unit,
) {
    if (slides.isEmpty()) return
    var index by remember(slides.size) { mutableStateOf(0) }
    val slide = slides[index.coerceIn(0, slides.size - 1)]
    LaunchedEffect(index, slides.size) {
        if (slides.size > 1) {
            delay(slide.durationMillis)
            index = (index + 1) % slides.size
        }
    }
    val spacing = LocalSpacing.current
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().testTag("mms_slideshow"),
            color = Color.Black,
        ) {
            Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.xs, vertical = spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("mms_slides_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = Color.White,
                        )
                    }
                    Text(
                        text = stringResource(R.string.mms_slides_counter, index + 1, slides.size),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f).testTag("mms_slides_counter"),
                    )
                }
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clickable(enabled = slides.size > 1) {
                                index = (index + 1) % slides.size
                            }.padding(spacing.m),
                    contentAlignment = Alignment.Center,
                ) {
                    val imagePartId = slide.imagePartId
                    if (imagePartId != null) {
                        AsyncImage(
                            model =
                                ImageRequest
                                    .Builder(context)
                                    .data(mmsPartUri(imagePartId))
                                    .build(),
                            contentDescription =
                                slide.caption.ifBlank {
                                    stringResource(R.string.mms_slides_counter, index + 1, slides.size)
                                },
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().testTag("mms_slides_image"),
                        )
                    } else {
                        Text(
                            text = slide.caption,
                            color = Color.White,
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("mms_slides_text"),
                        )
                    }
                }
                if (slide.imagePartId != null && slide.caption.isNotBlank()) {
                    Text(
                        text = slide.caption,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.m, vertical = spacing.s)
                                .testTag("mms_slides_caption"),
                    )
                }
                if (slides.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = spacing.s),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                    ) {
                        IconButton(
                            onClick = { index = (index - 1 + slides.size) % slides.size },
                            modifier = Modifier.testTag("mms_slides_prev"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.mms_slides_prev),
                                tint = Color.White,
                            )
                        }
                        IconButton(
                            onClick = { index = (index + 1) % slides.size },
                            modifier = Modifier.testTag("mms_slides_next"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = stringResource(R.string.mms_slides_next),
                                tint = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}
