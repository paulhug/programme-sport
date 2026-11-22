package com.programmesport.adaptive

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.programmesport.LocalModels
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],application=TestSportApplication::class)
class LocalAssistantInstallFailureTest {
    private fun fixture(block:(Context,LocalAssistantRuntime,File)->Unit) {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val root=Files.createTempDirectory("SYNTHETIC-assistant-message-").toFile()
        check(root.parentFile.canonicalFile==File(System.getProperty("java.io.tmpdir")).canonicalFile)
        check(!Files.isSymbolicLink(root.toPath()))
        val context=object:ContextWrapper(app) {
            override fun getApplicationContext():Context=this
            override fun getNoBackupFilesDir()=File(root,"no-backup").apply {mkdirs()}
        }
        val runtime=LocalAssistantRuntime(context)
        try {
            runtime.select(LocalModels.GEMMA_E4B)
            assertTrue("The existing free-space guard must admit the synthetic failing read",
                runtime.availableBytes()>runtime.card.approximateBytes+256L*1024*1024)
            block(context,runtime,assistantModelDirectory(context))
        } finally {
            runtime.pauseInstall()
            runtime.releaseEngine()
            root.deleteRecursively()
        }
    }

    private fun completedImport(runtime:LocalAssistantRuntime,uri:Uri)=runBlocking {
        runtime.startImport(uri)
        val job=LocalAssistantRuntime::class.java.getDeclaredField("installJob").apply {isAccessible=true}.get(runtime) as Job
        withTimeout(10_000) {job.join()}
    }

    @Test fun failedSafReadsKeepThePartialAndPermitExplicitRetryWithoutPublishingTheirDiagnostics() = fixture {context,runtime,directory->
        val part=File(directory,runtime.card.id+".part")
        val retained=byteArrayOf(8,4,2,1)
        part.writeBytes(retained)
        runtime.refreshStage()
        assertEquals(retained.size.toLong(),runtime.downloadBytes.value)
        val opens=AtomicInteger()
        val uri=Uri.parse("content://synthetic-assistant/refused")
        val diagnostic="C:\\private\\SYNTHETIC model cache\\weights.part https://synthetic.invalid/private?token=PRIVATE-CONTENT"
        shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            when(opens.incrementAndGet()) {
                1 -> throw IOException(diagnostic)
                2 -> throw SocketTimeoutException(diagnostic)
                else -> throw UnknownHostException(diagnostic)
            }
        }
        val expected=listOf(
            "Le t\u00e9l\u00e9chargement s'est interrompu. Reprends : il repart o\u00f9 il s'est arr\u00eat\u00e9.",
            "La connexion est trop lente ou s'est interrompue. Reprends : le t\u00e9l\u00e9chargement repart o\u00f9 il s'est arr\u00eat\u00e9.",
            "D\u00e9p\u00f4t injoignable : v\u00e9rifie ta connexion, puis reprends le t\u00e9l\u00e9chargement.",
        )
        expected.forEachIndexed {index,message->
            completedImport(runtime,uri)
            assertEquals(index+1,opens.get())
            assertEquals(message,runtime.installError.value)
            assertTrue(runtime.installError.value!!.length<=300)
            assertFalse(runtime.installError.value!!.contains("PRIVATE-CONTENT"))
            assertFalse(runtime.installError.value!!.contains("https://"))
            assertArrayEquals(retained,part.readBytes())
            assertEquals(retained.size.toLong(),runtime.partialBytes(runtime.card))
            assertFalse(runtime.installed())
            assertNull(runtime.pendingDigest.value)
            assertFalse(assistantReceiptFile(context,runtime.card).exists())
            assertFalse(assistantPendingFile(context,runtime.card).exists())
            assertFalse(File(directory,"install.tmp").exists())
        }
    }

    @Test fun theRealPinnedDigestRefusalRemainsPublicAndNeverActivatesTheSyntheticBytes() = fixture {context,runtime,directory->
        val uri=Uri.parse("content://synthetic-assistant/invalid-three-bytes")
        shadowOf(context.contentResolver).registerInputStream(uri,ByteArrayInputStream(byteArrayOf(1,2,3)))
        completedImport(runtime,uri)
        assertEquals("Empreinte du mod\u00e8le incorrecte : installation refus\u00e9e.",runtime.installError.value)
        assertFalse(runtime.installed())
        assertFalse(runtime.filePresent())
        assertNull(runtime.pendingDigest.value)
        assertFalse(assistantReceiptFile(context,runtime.card).exists())
        assertFalse(assistantPendingFile(context,runtime.card).exists())
        assertFalse(File(directory,"install.tmp").exists())
    }

    @Test fun untrustedMessagesCannotImpersonateOwnedTextAndDynamicRefusalsOnlyExposePublicFacts() = fixture {_,runtime,_->
        val method=LocalAssistantRuntime::class.java.getDeclaredMethod("installFailureMessage",Throwable::class.java).apply {isAccessible=true}
        fun public(failure:Throwable)=method.invoke(runtime,failure) as String
        val fallback="L'installation n'a pas abouti. Reprends le t\u00e9l\u00e9chargement."
        val private="C:\\private\\SYNTHETIC data\\model.part https://synthetic.invalid/?token=PRIVATE-CONTENT"
        assertEquals(fallback,public(IllegalStateException(private)))
        assertEquals(fallback,public(IllegalArgumentException("Empreinte du mod\u00e8le incorrecte : installation refus\u00e9e. "+private)))
        assertEquals("Le d\u00e9p\u00f4t refuse l'acc\u00e8s \u00e0 ce fichier (HTTP 403). Ce mod\u00e8le demande peut-\u00eatre une acceptation de licence.",
            public(IllegalArgumentException("Le d\u00e9p\u00f4t refuse l'acc\u00e8s \u00e0 ce fichier (HTTP 403). Ce mod\u00e8le demande peut-\u00eatre une acceptation de licence sur "+private+".")))
        assertEquals("Le d\u00e9p\u00f4t ne contient pas le fichier attendu (HTTP 404). Choisis un autre mod\u00e8le.",
            public(IllegalArgumentException("Le d\u00e9p\u00f4t ne contient aucun fichier \u00ab "+private+" \u00bb (HTTP 404). Choisis un autre mod\u00e8le.")))
        assertEquals("Le d\u00e9p\u00f4t renvoie vers un h\u00f4te que l'application n'autorise pas.",
            public(IllegalArgumentException("Le d\u00e9p\u00f4t renvoie vers un h\u00f4te que l'application n'autorise pas (private.synthetic.invalid).")))
        assertEquals("Le d\u00e9p\u00f4t a r\u00e9pondu HTTP 503. Reprends plus tard.",
            public(IllegalArgumentException("Le d\u00e9p\u00f4t a r\u00e9pondu HTTP 503. Reprends plus tard.")))
        assertEquals("Espace libre insuffisant : il manque environ 128 Mo.",
            public(IllegalArgumentException("Espace libre insuffisant : il manque environ 128 Mo.")))
    }
}
