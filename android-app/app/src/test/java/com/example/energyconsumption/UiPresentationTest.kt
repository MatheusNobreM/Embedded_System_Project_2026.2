package com.example.energyconsumption

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UiPresentationTest {
    @Test fun converteWhParaKwhSemZerarLeiturasPequenas() {
        assertEquals("0,000462 kWh", consumoEmKwh(0.462))
        assertEquals("3,20 kWh", consumoEmKwh(3200.0))
        assertEquals("—", consumoEmKwh(null))
    }

    @Test fun custoUtilizaTarifaLocalPorKwh() {
        assertTrue(custoEstimado(15000.0, "0,80").contains("12,00"))
        assertEquals("menos de R$ 0,01", custoEstimado(0.462, "0,80"))
        assertEquals("—", custoEstimado(null, "0,80"))
    }
}
