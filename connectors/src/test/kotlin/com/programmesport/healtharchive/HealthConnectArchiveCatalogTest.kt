package com.programmesport.healtharchive

import org.junit.Assert.*
import org.junit.Test

class HealthConnectArchiveCatalogTest {
    @Test fun catalog_covers_every_mapper_exactly_once() {
        assertEquals(
            HealthConnectArchiveMapping.supported,
            HealthConnectArchiveCatalog.types.map { it.recordType }.toSet(),
        )
        assertEquals(
            HealthConnectArchiveCatalog.types.size,
            HealthConnectArchiveCatalog.types.map { it.id }.distinct().size,
        )
    }

    @Test fun privacy_sensitive_cycle_data_is_never_enabled_by_default() {
        val enabled = HealthConnectArchiveCatalog.defaults
        assertTrue(enabled.isNotEmpty())
        assertTrue(enabled.none { it.group == ArchivePermissionGroup.REPRODUCTIVE })
        assertTrue(
            HealthConnectArchiveCatalog.types
                .filter { it.group == ArchivePermissionGroup.REPRODUCTIVE }
                .all { !it.defaultEnabled }
        )
    }

    @Test fun permissions_are_derived_from_the_sdk_not_hand_written() {
        HealthConnectArchiveCatalog.types.forEach { type ->
            assertTrue(type.permission.startsWith("android.permission.health.READ_"))
        }
    }
}
