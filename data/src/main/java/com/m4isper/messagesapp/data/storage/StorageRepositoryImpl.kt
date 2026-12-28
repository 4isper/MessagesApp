package com.m4isper.messagesapp.data.storage

import android.content.Context
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.model.PhotoCompressionResult
import com.m4isper.messagesapp.domain.model.StorageUsage
import com.m4isper.messagesapp.domain.repository.StorageRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class StorageRepositoryImpl(
    context: Context,
) : StorageRepository {
    private val source = StorageDataSource(context.applicationContext.contentResolver)

    override suspend fun loadUsage(): StorageUsage = withContext(Dispatchers.IO) { source.loadUsage() }

    override suspend fun deleteAllMessages(): Boolean = withContext(Dispatchers.IO) { source.deleteAllMessages() }

    override suspend fun deleteMmsAttachments(): Boolean = withContext(Dispatchers.IO) { source.deleteMmsAttachments() }

    override suspend fun compressMmsPhotos(quality: MmsQuality): PhotoCompressionResult =
        withContext(Dispatchers.IO) { source.compressMmsPhotos(quality) }
}
