package com.programmesport.regional

import java.io.File
import java.nio.file.Files
import java.time.Instant
import kotlin.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class RegionalVectorPublicationBoundaryTest {
    @Test fun publicationNotificationFollowsLastCancellationCheckAndPrecedesAtomicImport() = fixture { root,store ->
        var publishing=false
        val p=RegionalVectorDownloadPlan.create(2.350,48.850,2.351,48.851)
        val result=immediate { RegionalVectorDownloader(store,File(root,"staging")).download(
            p,"test-zone","Synthetic",Instant.parse("2026-11-03T12:00:00Z"),true,
            {assertFalse("No cancellation checkpoint after publication transition",publishing)},
            fetch={t,_->
                val bytes=VectorTile.encode(t.z,t.x,t.y,listOf(VectorTile.Line("transportation","primary","Synthetic",
                    listOf(48.850 to 2.350,48.851 to 2.351))),emptyList())
                RegionalVectorDownloader.FetchedTile(bytes,bytes.size)
            },
            onPublishing={assertTrue(store.readySlugs().isEmpty());publishing=true}) }
        assertTrue(publishing)
        assertEquals(RegionalMapStore.Presence.READY,store.presence(result.card.slug))
    }

    @Test fun failureBeforePublicationNeverImportsAndCleansStaging() = fixture { root,store ->
        val p=RegionalVectorDownloadPlan.create(2.350,48.850,2.351,48.851)
        assertThrows(IllegalStateException::class.java) {immediate {
            RegionalVectorDownloader(store,File(root,"staging")).download(p,"test-zone","Synthetic",Instant.EPOCH,true,{},
                fetch={t,_->
                    val bytes=VectorTile.encode(t.z,t.x,t.y,listOf(VectorTile.Line("transportation","primary","Synthetic",
                        listOf(48.850 to 2.350,48.851 to 2.351))),emptyList())
                    RegionalVectorDownloader.FetchedTile(bytes,bytes.size)
                },onPublishing={error("synthetic prepublication refusal")})
        }}
        assertTrue(store.readySlugs().isEmpty())
        assertTrue(File(root,"staging").listFiles().orEmpty().isEmpty())
    }

    private fun fixture(test:(File,RegionalMapStore)->Unit) {
        val root=Files.createTempDirectory("regional-publication-").toFile()
        try {test(root,RegionalMapStore(File(root,"maps")))} finally {root.deleteRecursively()}
    }
    private fun <T> immediate(block:suspend ()->T):T {
        var result:Result<T>?=null
        block.startCoroutine(object:Continuation<T>{
            override val context=EmptyCoroutineContext
            override fun resumeWith(outcome:Result<T>){result=outcome}
        })
        return requireNotNull(result).getOrThrow()
    }
}
