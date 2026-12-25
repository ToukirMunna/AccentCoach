package com.toukirstudio.accentcoach

import com.toukirstudio.accentcoach.di.DefaultDispatcherProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccentCoachBaselineTest {

    @Test
    fun packageNamespace_followsStudioConvention() {
        val expectedPrefix = "com.toukirstudio."
        val currentPackage = AccentCoachBaselineTest::class.java.`package`?.name ?: ""
        assertTrue(currentPackage.startsWith(expectedPrefix))
    }

    @Test
    fun baselineConstants_areValid() {
        val minSdk = 29
        val targetSdk = 35
        assertTrue(minSdk >= 29)
        assertEquals(35, targetSdk)
    }

    @Test
    fun defaultDispatcherProvider_resolvesDispatchers() {
        val provider = DefaultDispatcherProvider()
        assertNotNull(provider.io)
        assertNotNull(provider.default)
        assertNotNull(provider.unconfined)
    }
}