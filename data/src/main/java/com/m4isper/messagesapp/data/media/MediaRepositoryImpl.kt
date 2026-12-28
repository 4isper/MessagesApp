package com.m4isper.messagesapp.data.media

import android.content.Context
import com.m4isper.messagesapp.domain.model.MediaItem
import com.m4isper.messagesapp.domain.repository.MediaRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class MediaRepositoryImpl(
    context: Context,
) : MediaRepository {
    private val source = MediaDataSource(context.applicationContext.contentResolver)

    override suspend fun loadMedia(): List<MediaItem> = withContext(Dispatchers.IO) { source.loadMedia() }
}
