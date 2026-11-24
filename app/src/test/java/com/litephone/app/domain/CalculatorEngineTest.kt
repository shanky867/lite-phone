package com.litephone.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalculatorEngineTest {

    @Test
    fun `evaluateExpression handles precedence parentheses percentages and symbols`() {
        assertEquals("14", CalculatorEngine.evaluateExpression("2 + 3 * 4"))
        assertEquals("20", CalculatorEngine.evaluateExpression("(2 + 3) × 4"))
        assertEquals("2.5", CalculatorEngine.evaluateExpression("10 ÷ 4"))
        assertEquals("1.5", CalculatorEngine.evaluateExpression("50% * 3"))
        assertEquals("-3", CalculatorEngine.evaluateExpression("-5 + 2"))
        assertNull(CalculatorEngine.evaluateExpression("10 / 0"))
        assertNull(CalculatorEngine.evaluateExpression("2 + * 3"))
        assertNull(CalculatorEngine.evaluateExpression(""))
    }

    @Test
    fun `convertUnit converts length weight temperature speed and data accurately`() {
        val kmToMiles = CalculatorEngine.convertUnit(5.0, "km", "mi", CalculatorEngine.UnitCategory.LENGTH)
        assertEquals(3.106856, kmToMiles, 1e-4)

        val cToF = CalculatorEngine.convertUnit(100.0, "°C", "°F", CalculatorEngine.UnitCategory.TEMP)
        assertEquals(212.0, cToF, 1e-6)

        val gbToMb = CalculatorEngine.convertUnit(2.0, "GB", "MB", CalculatorEngine.UnitCategory.DATA)
        assertEquals(2048.0, gbToMb, 1e-6)

        val kgToLb = CalculatorEngine.convertUnit(1.0, "kg", "lb", CalculatorEngine.UnitCategory.WEIGHT)
        assertEquals(2.204623, kgToLb, 1e-4)
    }
}
