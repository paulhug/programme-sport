package com.programmesport.healtharchive

/** A provider page is not a storage page. Keep the 8 MiB/tree bounds, and split only between
 * whole records. The caller MUST commit the returned group atomically with the provider token.
 * An individual oversized record still fails explicitly; no field/sample is dropped. */
object ArchivePagePartitioner {
    fun split(batch: ArchiveBatch): List<ArchiveBatch> {
        try { ArchiveLimits.batch(batch) } catch(t: Throwable) { throw healthStorageFailure(t,HealthImportStage.PAGE_VALIDATION) }
        val pieces=mutableListOf<ArchiveBatch>()
        fun divide(part: ArchiveBatch) {
            try {
                ArchiveCodec.encode(part).fill(0)
                pieces+=part
            } catch(t: IllegalArgumentException) {
                val count=part.upserts.size+part.deletions.size
                if(t.message !in setOf("HEALTH_PAGE_TOO_LARGE","HEALTH_PAGE_NODE_LIMIT") || count<=1)
                    throw healthStorageFailure(t,HealthImportStage.PAGE_ENCODING)
                val middle=count/2
                divide(part.copy(upserts=part.upserts.take(middle),deletions=part.deletions.take(maxOf(0,middle-part.upserts.size))))
                divide(part.copy(upserts=part.upserts.drop(middle),deletions=part.deletions.drop(maxOf(0,middle-part.upserts.size))))
            }
        }
        divide(batch)
        var cursor=batch.before
        return pieces.mapIndexed { index,part ->
            val last=index==pieces.lastIndex
            val after=batch.after.copy(page=cursor.page+1,complete=last && batch.after.complete,
                token=if(last)batch.after.token else "staged:${cursor.generation}:${cursor.page+1}")
            part.copy(before=cursor,after=after).also { cursor=after }
        }
    }
}
