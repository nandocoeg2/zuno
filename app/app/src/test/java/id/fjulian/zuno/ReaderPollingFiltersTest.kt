package id.fjulian.zuno

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderPollingFiltersTest {
    @Test
    fun `every nonempty frame has exactly one Android 16 compatible prefix filter`() {
        val platformSyntax = Regex("[0-9A-Fa-f]{2,}[0-9A-Fa-f,?*.]*")
        val patterns = ReaderPollingFilters.patterns
        val compiled = patterns.map(::Regex)

        assertFalse(platformSyntax.matches(".*"))
        assertEquals(256, patterns.toSet().size)
        assertTrue(patterns.all(platformSyntax::matches))
        assertTrue(compiled.none { it.matches("") })
        for (byte in 0..255) {
            val hex = "%02X".format(byte)
            assertEquals(1, compiled.count { it.matches(hex) })
            assertEquals(1, compiled.count { it.matches(hex + "A81000") })
        }
    }

    @Test
    fun `rejected registrations do not stop capture setup and are not removed`() {
        val filters = ReaderPollingFilters()
        val patterns = ReaderPollingFilters.patterns
        val attempted = mutableListOf<String>()
        val removed = mutableListOf<String>()
        val count = filters.register {
            attempted.add(it)
            when (it) {
                "00.*" -> false
                "01.*" -> throw IllegalArgumentException("Rejected by Android")
                else -> true
            }
        }

        assertEquals(patterns, attempted)
        assertEquals(254, count)
        val failedRemovals = filters.unregister {
            removed.add(it)
            it != "02.*"
        }
        assertEquals(patterns.drop(2), removed)
        assertEquals(1, failedRemovals)
        assertEquals(0, filters.unregister { error("Filters already released") })
    }

    @Test
    fun `successfully registered filters are reused and only missing patterns are retried`() {
        val filters = ReaderPollingFilters()
        assertEquals(255, filters.register { it != "00.*" })

        val retried = mutableListOf<String>()
        assertEquals(256, filters.register { retried.add(it) })
        assertEquals(256, filters.register { retried.add(it) })
        assertEquals(listOf("00.*"), retried)
    }

    @Test
    fun `observed power cycle invalidates cached registrations once`() {
        val cache = Android15PollingFilterCache()
        val before = cache.filters
        assertEquals(256, before.register { true })

        cache.onAdapterPowerChanged(enabled = false)
        val after = cache.filters
        cache.onAdapterPowerChanged(enabled = false)
        cache.onAdapterPowerChanged(enabled = true)

        val attempted = mutableListOf<String>()
        assertEquals(256, cache.filters.register { attempted.add(it) })
        assertTrue(after === cache.filters)
        assertEquals(ReaderPollingFilters.patterns, attempted)
    }

    @Test
    fun `an on notification alone invalidates and stops a stale registration pass`() {
        val cache = Android15PollingFilterCache()
        val attempted = mutableListOf<String>()
        assertEquals(1, cache.filters.register {
            attempted.add(it)
            cache.onAdapterPowerChanged(enabled = true)
            true
        })

        assertEquals(listOf(ReaderPollingFilters.patterns.first()), attempted)
        assertEquals(256, cache.filters.register { true })
    }

    @Test
    fun `stopping the session skips remaining registrations and cleans up the in-flight filter`() {
        val filters = ReaderPollingFilters()
        val attempted = mutableListOf<String>()
        val removed = mutableListOf<String>()

        assertEquals(1, filters.register {
            attempted.add(it)
            filters.cancel()
            true
        })
        assertEquals(0, filters.unregister { removed.add(it) })

        assertEquals(listOf(ReaderPollingFilters.patterns.first()), attempted)
        assertEquals(attempted, removed)
    }
}
