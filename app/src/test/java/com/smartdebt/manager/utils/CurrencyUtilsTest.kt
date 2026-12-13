package com.smartdebt.manager.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class CurrencyUtilsTest {

    @Test
    fun `formats IQD amounts with thousands separators`() {
        assertEquals("1,234,567 د.ع", formatCurrency(1_234_567L))
        assertEquals("0 د.ع", formatCurrency(0L))
        assertEquals("500 د.ع", formatCurrency(500L))
    }

    @Test
    fun `parses amounts ignoring separators and symbols`() {
        assertEquals(1234567L, parseCurrency("1,234,567 د.ع"))
        assertEquals(500L, parseCurrency(" 500 "))
        assertEquals(0L, parseCurrency(""))
        assertEquals(0L, parseCurrency("abc"))
    }
}
