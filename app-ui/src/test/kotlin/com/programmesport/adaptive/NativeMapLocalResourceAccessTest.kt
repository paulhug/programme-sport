package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class NativeMapLocalResourceAccessTest {
    @Test fun onlyTheInstalledBackendWithALiveOwnerCanOverrideSdkReachability() {
        val published=mutableListOf<Boolean?>()
        val access=NativeMapLocalResourceAccess {published+=it}
        access.update(false,true,false)
        access.update(true,false,false)
        assertTrue(published.isEmpty())
        access.update(true,true,false)
        access.update(true,true,false)
        assertEquals(listOf(true),published)
        access.update(true,false,false)
        assertEquals(listOf(true,null),published)
    }
    @Test fun purgeRestoresSystemConnectivityAndCannotReactivateAnOwnerItRemoved() {
        val published=mutableListOf<Boolean?>()
        val access=NativeMapLocalResourceAccess {published+=it}
        access.update(true,true,false)
        access.update(true,true,true)
        access.update(true,false,true)
        access.update(true,false,false)
        assertEquals(listOf(true,null),published)
    }
    @Test fun aConcurrentCloseCannotBeOvertakenByAnEarlierSdkEnable() {
        val entered=CountDownLatch(1)
        val release=CountDownLatch(1)
        val disabled=CountDownLatch(1)
        val published=mutableListOf<Boolean?>()
        val access=NativeMapLocalResourceAccess {
            if(it==true) {entered.countDown();check(release.await(2,TimeUnit.SECONDS))}
            published+=it
            if(it==null)disabled.countDown()
        }
        val enable=Thread {access.update(true,true,false)}
        val close=Thread {access.update(true,false,false)}
        try {
            enable.start();assertTrue(entered.await(2,TimeUnit.SECONDS))
            close.start()
            assertEquals(1L,disabled.count)
            release.countDown()
            assertTrue(disabled.await(2,TimeUnit.SECONDS))
        } finally {release.countDown();enable.join(2_000);close.join(2_000)}
        assertFalse(enable.isAlive);assertFalse(close.isAlive)
        assertEquals(listOf(true,null),published)
    }
}
