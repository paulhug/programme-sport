package com.programmesport.adaptive

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import com.programmesport.LocalDatabase
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.security.*
import java.security.cert.Certificate
import java.util.Collections
import java.util.Date
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import org.junit.rules.ExternalResource

/** Framework SQLite fixture with the REAL authenticated automatic-archive owner.
 * Only Android Keystore is software-emulated. No SQLCipher/JNI/device guarantee.
 * Reflection assembles the same private owner as LocalDatabase.open; no restore
 * guard, encryption, archive validation or transaction is replaced. */
class RestoreBackupOwnerRule:ExternalResource() {
    private lateinit var root:File
    private val owners=java.util.IdentityHashMap<LocalDatabase,Context>()
    private var installed:FixtureProvider?=null
    private var directorySync:RestoreFixtureDirectorySync.Registration?=null

    class FixtureProvider:Provider(PROVIDER,1.0,"Ephemeral software Keystore fixture, never hardware evidence") {
        val wrappingKey:SecretKey=KeyGenerator.getInstance("AES").apply {init(256)}.generateKey()
        init {put("KeyStore.AndroidKeyStore",FixtureKeyStore::class.java.name)}
    }
    class FixtureKeyStore:KeyStoreSpi() {
        private val fixture get()=requireNotNull(Security.getProvider(PROVIDER) as? FixtureProvider)
        override fun engineGetKey(alias:String?,password:CharArray?):Key?=if(alias==ALIAS)fixture.wrappingKey else null
        override fun engineGetCertificateChain(alias:String?):Array<Certificate>?=null
        override fun engineGetCertificate(alias:String?):Certificate?=null
        override fun engineGetCreationDate(alias:String?)=Date(0)
        override fun engineSetKeyEntry(alias:String?,key:Key?,password:CharArray?,chain:Array<Certificate>?)=error("Fixture key is immutable")
        override fun engineSetKeyEntry(alias:String?,key:ByteArray?,chain:Array<Certificate>?)=error("Fixture key is immutable")
        override fun engineSetCertificateEntry(alias:String?,cert:Certificate?)=error("Fixture has no certificates")
        override fun engineDeleteEntry(alias:String?)=error("Fixture key is immutable")
        override fun engineAliases()=Collections.enumeration(listOf(ALIAS))
        override fun engineContainsAlias(alias:String?)=alias==ALIAS
        override fun engineSize()=1
        override fun engineIsKeyEntry(alias:String?)=alias==ALIAS
        override fun engineIsCertificateEntry(alias:String?)=false
        override fun engineGetCertificateAlias(cert:Certificate?):String?=null
        override fun engineStore(stream:OutputStream?,password:CharArray?)=Unit
        override fun engineLoad(stream:InputStream?,password:CharArray?)=Unit
    }

    override fun before() {
        check(Security.getProvider(PROVIDER)==null) {"Another fixture owns this provider"}
        root=Files.createTempDirectory("SYNTHETIC-restore-owner-").toFile()
        try {
            directorySync=RestoreFixtureDirectorySync.register(root)
            val provider=FixtureProvider()
            check(Security.insertProviderAt(provider,1)==1)
            installed=provider
            check(KeyStore.getInstance("AndroidKeyStore").provider===provider)
        } catch(failure:Throwable) {after();throw failure}
    }

    fun attach(database:LocalDatabase) {
        val provider=requireNotNull(installed)
        check(!owners.containsKey(database))
        val base=ApplicationProvider.getApplicationContext<Context>()
        val namespace=File(root,"owner-${owners.size}").apply {check(mkdirs())}
        val ownerContext=object:ContextWrapper(base) {
            override fun getApplicationContext():Context=this
            override fun getNoBackupFilesDir()=namespace
        }
        // Seed only this database fixture's private wrapped key. Production
        // DatabaseKeyStore.load(true) authenticates this exact AES-GCM envelope.
        val material=ByteArray(32).also(SecureRandom()::nextBytes)
        try {
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE,provider.wrappingKey)
            cipher.updateAAD("ProgrammeSport/database-key/1".toByteArray(Charsets.US_ASCII))
            val envelope=byteArrayOf(1)+cipher.iv+cipher.doFinal(material)
            check(envelope.size==61)
            File(namespace,"journal-key-v1.bin").outputStream().use {it.write(envelope);it.fd.sync()}
        } finally {material.fill(0)}
        val ownerClass=Class.forName("com.programmesport.JournalRestoreBackups")
        val owner=ownerClass.getDeclaredConstructor(Context::class.java).apply {isAccessible=true}.newInstance(ownerContext)
        val field=LocalDatabase::class.java.getDeclaredField("automaticRestoreBackups").apply {isAccessible=true}
        check(field.type==ownerClass && field.get(database)==null)
        field.set(database,owner)
        check(field.get(database)===owner)
        owners[database]=ownerContext
    }

    fun assertPrivateArchive(database:LocalDatabase,backup:com.programmesport.AutomaticJournalBackup) {
        val namespace=requireNotNull(owners[database]).noBackupFilesDir.canonicalFile
        val archive=File(namespace,"journal-restore-backups-v1/${backup.id}.psbackup")
        check(archive.isFile && !Files.isSymbolicLink(archive.toPath()) && archive.length()>0)
        check(archive.canonicalFile.parentFile.parentFile==namespace)
        check(requireNotNull(directorySync).forcedDirectories.get()>0) {"No real host directory force recorded"}
    }

    override fun after() {
        try {
            try {directorySync?.close()} finally {
                directorySync=null
                if(::root.isInitialized)check(root.deleteRecursively()) {"Fixture namespace cleanup failed"}
            }
        } finally {
            owners.clear()
            val provider=installed
            if(provider!=null) {
                check(Security.getProvider(PROVIDER)===provider)
                Security.removeProvider(PROVIDER)
                installed=null
                check(Security.getProvider(PROVIDER)==null)
            }
        }
    }

    companion object {
        private const val PROVIDER="SYNTHETIC-RESTORE-OWNER"
        private const val ALIAS="programme-sport-database-wrap-v1"
    }
}
