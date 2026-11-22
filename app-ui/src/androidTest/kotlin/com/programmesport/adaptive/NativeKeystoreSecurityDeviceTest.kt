package com.programmesport.adaptive

import android.os.Build
import android.os.Bundle
import android.security.keystore.KeyInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.EncryptedDatabase
import java.io.File
import java.nio.file.Files
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith

/**
 * Read-only KeyInfo observation of existing production keys in the admitted D20 UID.
 * A successful JUnit result means the observation ran; SOFTWARE/UNKNOWN never qualify hardware.
 * Does not open a repository, unwrap a database password, generate/delete keys, or export material.
 */
@RunWith(AndroidJUnit4::class)
class NativeKeystoreSecurityDeviceTest {
    private var selectedClass = ""
    private var selectedMethod = ""
    @get:Rule val exactSelection = TestRule { body, description ->
        selectedClass = description.className
        selectedMethod = description.methodName
        body
    }

    @Test fun reportsExistingFactoryKeySecurityWithoutCreatingOrExportingKeys() {
        val args = InstrumentationRegistry.getArguments()
        val source = args.getString("nativeSourceSha").orEmpty()
        val run = args.getString(NativeKeystoreSecurityPolicy.RUN_ARGUMENT).orEmpty()
        check(NativeKeystoreSecurityPolicy.admits(selectedClass, selectedMethod, args.getString("class"),
            args.getString(NativeKeystoreSecurityPolicy.OPT_IN), source, run)) {
            "D20_KEYSTORE_EXACT_SELECTION_AND_OPT_IN_REQUIRED"
        }
        // No Debug fallback, fixture creation, owner repair, clear, or cleanup after a refusal.
        requireNativeD20Fixture()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val target = instrumentation.targetContext
        val root = target.noBackupFilesDir
        val journal = target.getDatabasePath(EncryptedDatabase.NAME)
        fun existingFile(file: File): Boolean = file.isFile && !Files.isSymbolicLink(file.toPath())
        check(root.isDirectory && !Files.isSymbolicLink(root.toPath()) && existingFile(journal) &&
            (existingFile(File(root, "journal-key-v1.bin")) || existingFile(File(root, "journal-key-v1.bin.bak")))) {
            "D20_KEYSTORE_EXISTING_JOURNAL_OWNER_REQUIRED"
        }

        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val journalKey = NativeKeystoreSecurityPolicy.keys.first()
        check(store.containsAlias(journalKey.alias)) { "D20_KEYSTORE_EXISTING_JOURNAL_ALIAS_REQUIRED" }
        // Only fixed, already owned aliases are requested. Missing optional stores stay uncreated.
        val levels = JSONObject()
        val details = JSONObject()
        for (factory in NativeKeystoreSecurityPolicy.keys) {
            val detail = observe(store, factory.alias)
            levels.put(factory.role, detail.level.name)
            details.put(factory.role, detail.name)
        }
        val receipt = JSONObject()
            .put("contract", NativeKeystoreSecurityPolicy.CONTRACT)
            .put("source", source).put("run", run)
            .put("sdk", Build.VERSION.SDK_INT)
            .put("measurement_api", if (Build.VERSION.SDK_INT >= 31) "KeyInfo.securityLevel" else "KeyInfo.isInsideSecureHardware")
            .put("observation_completed", true)
            .put("levels", levels)
            .put("details", details)
        // No file in the application, alias, key size, provider credential, key bytes or device ID.
        instrumentation.sendStatus(0, Bundle().apply { putString("native_keystore_security", receipt.toString()) })
    }

    private fun observe(store: KeyStore, alias: String): NativeKeystoreSecurityPolicy.Detail {
        return try {
            val entry = store.getKey(alias, null) ?: return NativeKeystoreSecurityPolicy.Detail.ALIAS_ABSENT
            val key = entry as? SecretKey ?: return NativeKeystoreSecurityPolicy.Detail.NOT_SECRET_KEY
            val info = SecretKeyFactory.getInstance("AES", "AndroidKeyStore")
                .getKeySpec(key, KeyInfo::class.java) as KeyInfo
            // Metadata must refer to the exact owner requested, never a substituted test key.
            if (info.keystoreAlias != alias) return NativeKeystoreSecurityPolicy.Detail.KEYINFO_ALIAS_MISMATCH
            if (Build.VERSION.SDK_INT >= 31) NativeKeystoreSecurityPolicy.securityDetail(info.securityLevel)
            else {
                @Suppress("DEPRECATION")
                NativeKeystoreSecurityPolicy.legacyDetail(info.isInsideSecureHardware)
            }
        } catch (_: GeneralSecurityException) {
            NativeKeystoreSecurityPolicy.Detail.GENERAL_SECURITY_EXCEPTION
        } catch (_: ProviderException) {
            NativeKeystoreSecurityPolicy.Detail.PROVIDER_EXCEPTION
        } catch (_: SecurityException) {
            NativeKeystoreSecurityPolicy.Detail.SECURITY_EXCEPTION
        }
    }
}
