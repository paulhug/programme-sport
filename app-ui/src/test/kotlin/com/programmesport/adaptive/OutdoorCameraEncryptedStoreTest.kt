package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.outdoor.*
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.*
import org.junit.Test

class OutdoorCameraEncryptedStoreTest {
    @Test fun existingOutdoorCipherReopensExactPrivateCameraWithoutPlainCoordinates() {
        val root=kotlin.io.path.createTempDirectory("synthetic-camera-cipher-").toFile()
        try {
            // Test-only injected material; production retains EncryptedOutingPersistence's existing alias.
            val key=SecretKeySpec(ByteArray(32){(it+17).toByte()},"AES")
            val store=OutdoorUniverseStore(EncryptedOutingPersistence(root){key})
            val pose=OutdoorCameraPose(GeoPoint(45.0007,6.0014),14.25,37.0,12.0)
            val expected=OutdoorCameraSnapshot(pose,true)
            val access=store.openCamera("route-planner")
            assertTrue(store.saveCamera(access,expected))
            val encrypted=root.listFiles()!!.single().readBytes()
            val bytesAsText=encrypted.toString(Charsets.ISO_8859_1)
            assertFalse(bytesAsText.contains("45.0007"));assertFalse(bytesAsText.contains("6.0014"))
            assertFalse(bytesAsText.contains("route-planner"))
            val reopened=OutdoorUniverseStore(EncryptedOutingPersistence(root){key})
            assertEquals(expected,reopened.openCamera("route-planner").snapshot)
            store.purgeLocalData()
            assertTrue(root.listFiles()!!.isEmpty())
            assertFalse(store.saveCamera(access,expected))
        } finally {root.deleteRecursively()}
    }
}
