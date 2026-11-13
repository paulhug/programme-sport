package com.programmesport.regional

import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.util.concurrent.CancellationException
import kotlin.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class RegionalVectorDownloadTest {
    private fun plan() = RegionalVectorDownloadPlan.create(2.350, 48.850, 2.351, 48.851)
    private val date = Instant.parse("2026-11-03T12:00:00Z")
    private fun tile(t: RegionalVectorDownloadPlan.Tile) = VectorTile.encode(t.z, t.x, t.y,
        listOf(VectorTile.Line("transportation", "primary", "Synthétique",
            listOf(48.850 to 2.350, 48.851 to 2.351))), emptyList())

    @Test fun planBoundsTileCountZoomsAndRefusesHugeOrWrappedAreas() {
        val p = plan()
        assertTrue(p.tileCount in 3..3000)
        assertEquals((0..14).toSet(), p.tiles().map { it.z }.toSet())
        assertEquals(50_000_000L, p.maximumDownloadBytes)
        assertEquals(p.maximumDownloadBytes, p.maximumArchiveBytes)
        for (box in listOf(listOf(-180.0,-80.0,180.0,80.0), listOf(170.0,0.0,-170.0,1.0),
            listOf(Double.NaN,0.0,1.0,1.0))) {
            assertThrows(IllegalArgumentException::class.java) {
                RegionalVectorDownloadPlan.create(box[0],box[1],box[2],box[3])
            }
        }
    }

    @Test fun explicitActionRequiredBeforeAnyFetchOrPublication() = withStore { root, store ->
        var calls = 0
        assertThrows(IllegalArgumentException::class.java) { immediate {
            RegionalVectorDownloader(store,File(root,"staging")).download(plan(),"test-zone","Zone",date,false,{}, { _, _ ->
                calls++; error("no fetch")
            })
        } }
        assertEquals(0,calls)
        assertTrue(store.readySlugs().isEmpty())
    }

    @Test fun completeArchiveReopensReadOnlyWithExactTilesAndHonestProvenance() = withStore { root, store ->
        val p = plan()
        val opened = immediate { RegionalVectorDownloader(store,File(root,"staging")).download(
            p,"test-zone","Zone",date,true,{}, { t, limit ->
                val bytes=tile(t); assertTrue(bytes.size<=limit)
                RegionalVectorDownloader.FetchedTile(bytes,bytes.size)
            }) }
        val before=opened.file.readBytes()
        val reopened=RegionalMapStore(File(root,"maps")).open("test-zone")!!
        reopened.archive.validate()
        assertEquals(p.tileCount.toLong(),reopened.archive.header().addressedTiles)
        assertEquals(0,reopened.archive.header().minZoom)
        assertEquals(14,reopened.archive.header().maxZoom)
        p.tiles().forEach { assertArrayEquals(tile(it),reopened.archive.tile(it.z,it.x,it.y)) }
        assertEquals("inconnue",reopened.card.dataDate)
        assertEquals("source-date-unknown",reopened.card.dataDateKind)
        assertTrue(reopened.archive.metadataJson().contains(date.toString()))
        assertTrue(reopened.card.attribution.contains("OpenStreetMap"))
        assertArrayEquals(before,opened.file.readBytes())
        assertTrue(File(root,"staging").listFiles().orEmpty().isEmpty())
    }

    @Test fun cancellationAfterFetchedTilePublishesNothingAndPreservesPreviousArchive() = withStore { root, store ->
        val downloader=RegionalVectorDownloader(store,File(root,"staging"))
        val first=immediate { downloader.download(plan(),"test-zone","Ancienne",date,true,{}, { t, _ ->
            val b=tile(t); RegionalVectorDownloader.FetchedTile(b,b.size)
        }) }
        val previous=first.file.readBytes()
        var cancel=false
        assertThrows(CancellationException::class.java) { immediate {
            downloader.download(plan(),"test-zone","Nouvelle",date,true,
                { if(cancel) throw CancellationException("synthetic") }, { t, _ ->
                    cancel=true; val b=tile(t); RegionalVectorDownloader.FetchedTile(b,b.size)
                })
        } }
        assertArrayEquals(previous,store.open("test-zone")!!.file.readBytes())
        assertEquals("Ancienne",store.open("test-zone")!!.card.titleFr)
    }

    @Test fun oversizedResponseOrExhaustedAggregateNeverPublishesPartialPackage() = withStore { root, store ->
        val downloader=RegionalVectorDownloader(store,File(root,"staging"))
        assertThrows(IllegalArgumentException::class.java) { immediate {
            downloader.download(plan(),"test-zone","Zone",date,true,{}, { _, limit ->
                RegionalVectorDownloader.FetchedTile(ByteArray(limit+1),limit+1)
            })
        } }
        val larger=RegionalVectorDownloadPlan.create(2.30,48.80,2.40,48.90)
        var calls=0
        assertThrows(IllegalArgumentException::class.java) { immediate {
            downloader.download(larger,"test-zone","Zone",date,true,{}, { _, limit ->
                calls++; RegionalVectorDownloader.FetchedTile(ByteArray(limit),limit)
            })
        } }
        assertEquals(23,calls) // 22*2 MiB plus remaining raw allowance; no next request.
        assertTrue(store.readySlugs().isEmpty())
        assertEquals(RegionalMapStore.Presence.ABSENT,store.presence("test-zone"))
    }

    @Test fun streamingWriterMatchesExistingCodecAndRejectsSymlinkInput() = withStore { root, _ ->
        val p=plan()
        val files=p.tiles().map { t ->
            val f=File(root,"${t.z}-${t.x}-${t.y}.mvt").apply { writeBytes(tile(t)) }
            PmTiles.FileTile(t.z,t.x,t.y,f)
        }
        val target=File(root,"stream.pmtiles")
        PmTiles.buildToFile(files,target,"{}",p.west,p.south,p.east,p.north,13,
            (p.west+p.east)/2,(p.south+p.north)/2)
        val expected=PmTiles.build(p.tiles().map { PmTiles.BuiltTile(it.z,it.x,it.y,tile(it)) },
            "{}",p.west,p.south,p.east,p.north,13,(p.west+p.east)/2,(p.south+p.north)/2)
        assertArrayEquals(expected,target.readBytes())
        val link=File(root,"linked.mvt")
        Files.createSymbolicLink(link.toPath(),files.first().mvt.toPath())
        val rejected=File(root,"rejected.pmtiles")
        assertThrows(IllegalArgumentException::class.java) {
            PmTiles.buildToFile(listOf(files.first().copy(mvt=link)),rejected,"{}",
                p.west,p.south,p.east,p.north,13,(p.west+p.east)/2,(p.south+p.north)/2)
        }
        assertFalse(rejected.exists())
        assertFalse(root.listFiles().orEmpty().any { it.name.startsWith("pmtiles-data-") })
    }

    @Test fun streamingWriterCancellationAndOversizedSourceLeaveNoOutput() = withStore { root, _ ->
        val p=plan()
        val raw=File(root,"tile.mvt").apply { writeBytes(ByteArray(2*1024*1024+1)) }
        val t=p.tiles().first()
        val fileTile=PmTiles.FileTile(t.z,t.x,t.y,raw)
        val output=File(root,"cancelled.pmtiles")
        assertThrows(IllegalArgumentException::class.java) {
            PmTiles.buildToFile(listOf(fileTile),output,"{}",p.west,p.south,p.east,p.north,13,
                (p.west+p.east)/2,(p.south+p.north)/2)
        }
        raw.writeBytes(tile(t))
        assertThrows(CancellationException::class.java) {
            PmTiles.buildToFile(listOf(fileTile),output,"{}",p.west,p.south,p.east,p.north,13,
                (p.west+p.east)/2,(p.south+p.north)/2) {
                    if(output.exists()) throw CancellationException("synthetic after output opened")
                }
        }
        assertFalse(output.exists())
        assertFalse(root.listFiles().orEmpty().any { it.name.startsWith("pmtiles-data-") })
    }

    private fun withStore(test:(File,RegionalMapStore)->Unit) {
        val root=Files.createTempDirectory("regional-download-test").toFile()
        try { test(root,RegionalMapStore(File(root,"maps"))) } finally { root.deleteRecursively() }
    }
    private fun <T> immediate(block:suspend ()->T):T {
        var outcome:Result<T>?=null
        block.startCoroutine(object:Continuation<T> {
            override val context=EmptyCoroutineContext
            override fun resumeWith(result:Result<T>) { outcome=result }
        })
        return requireNotNull(outcome) { "Synthetic callback must not suspend" }.getOrThrow()
    }
}
