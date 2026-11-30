package com.cafesmart.app.ui.finance

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/** Filtros del Historial: cuatro en una fila si caben; si no, de a dos; si ni así, uno por fila. */
class FiltrosPorFilaTest {
    @Test fun cuatroSiCaben() = assertEquals(4, filtrosPorFila(335.dp, 76.dp, 8.dp))
    @Test fun dosConLetraGrande() = assertEquals(2, filtrosPorFila(335.dp, 100.dp, 8.dp))
    @Test fun unoSiNiDosCaben() = assertEquals(1, filtrosPorFila(335.dp, 170.dp, 8.dp))
    @Test fun elBordeExactoCabe() = assertEquals(4, filtrosPorFila(80.dp * 4 + 8.dp * 3, 80.dp, 8.dp))
}
