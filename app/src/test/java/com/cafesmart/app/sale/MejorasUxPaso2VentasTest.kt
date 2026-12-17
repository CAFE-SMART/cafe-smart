package com.cafesmart.app.sale

import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.viewmodel.sale.claveGrupo
import com.cafesmart.app.viewmodel.MAX_CARACTERES_BUSQUEDA
import com.cafesmart.app.viewmodel.sale.MENSAJE_REVISA_CAMPOS
import com.cafesmart.app.viewmodel.sale.MENSAJE_REVISA_CAMPOS_PASO2
import com.cafesmart.app.viewmodel.sale.MENSAJE_SIN_SUBLOTES_BUSQUEDA
import com.cafesmart.app.viewmodel.sale.ModoPiePaso2
import com.cafesmart.app.viewmodel.sale.SaleViewModel
import com.cafesmart.app.viewmodel.sale.claveCantidad
import com.cafesmart.app.viewmodel.sale.clavePrecio
import com.cafesmart.app.viewmodel.sale.coincideBusquedaSublote
import com.cafesmart.app.viewmodel.sale.modoPiePaso2
import com.cafesmart.app.viewmodel.sale.resumenSublotesKg
import com.cafesmart.app.viewmodel.sale.textoSublotesElegidos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Mejoras de usabilidad del paso 2 de Ventas sobre el PR #71: buscador, contador del pie, total con precio
// invalido, salto al campo por corregir con claves estables y cuanto pie fijo cabe.
// Sublotes de ejemplo (cafe seco): 5 (200 kg) y 6 (100 kg) buena, 8 (150 kg) regular y 9 (71 kg) mala.
class MejorasUxPaso2VentasTest {

    @get:Rule val principal = PrincipalDeVentasRule()

    private fun SaleViewModel.idsVisibles() = uiState.value.grupos.flatMap { g -> g.sublotes.map { it.sublote.sublote.id } }

    // ---------- Buscador ----------

    @Test fun buscarPorNumeroCoincideConElSublote() {
        assertTrue(coincideBusquedaSublote(5, "5"))
        assertTrue(coincideBusquedaSublote(12, "1"))
        assertTrue(coincideBusquedaSublote(5, "Sublote 5"))
        assertTrue(coincideBusquedaSublote(5, "  #5 "))
        assertTrue(coincideBusquedaSublote(5, ""))
        assertFalse(coincideBusquedaSublote(5, "6"))
        assertFalse(coincideBusquedaSublote(5, "abc"))
    }

    @Test fun buscarFiltraLaListaSinCambiarLoElegidoNiLosTotales() {
        val vm = viewModelDeVentasDePrueba().apply {
            elegir(5, 8)
            cambiarPrecio(Calidad.BUENA, "20000")
            cambiarPrecio(Calidad.REGULAR, "18000")
            escribirCantidad(5, "150")
        }
        val antes = vm.uiState.value
        vm.cambiarBusquedaSublote("9")
        val despues = vm.uiState.value
        assertEquals(listOf(9L), vm.idsVisibles())
        // Lo oculto sigue elegido, con su cantidad y su precio; los totales no cambian.
        assertEquals(antes.elegidos, despues.elegidos)
        assertEquals(antes.precios, despues.precios)
        assertEquals("150", despues.textoCantidad(5))
        assertEquals(antes.totalKgPaso2Texto, despues.totalKgPaso2Texto)
        assertEquals(antes.totalARecibirPaso2Texto, despues.totalARecibirPaso2Texto)
        assertEquals("2 sublotes elegidos", despues.sublotesElegidosTexto)

        vm.cambiarBusquedaSublote("")
        assertEquals(listOf(5L, 6L, 8L, 9L), vm.idsVisibles().sorted())
        assertEquals("150", vm.uiState.value.textoCantidad(5))
    }

    @Test fun sinCoincidenciasMuestraUnMensajeYOcultaSeleccionarTodo() {
        val vm = viewModelDeVentasDePrueba()
        assertTrue(vm.uiState.value.mostrarSeleccionarTodo)
        vm.cambiarBusquedaSublote("777")
        val estado = vm.uiState.value
        assertTrue(estado.grupos.isEmpty())
        assertEquals(MENSAJE_SIN_SUBLOTES_BUSQUEDA, estado.mensajeSinResultadosSublotes)
        assertTrue(estado.mostrarBuscadorSublotes)
        assertFalse(estado.mostrarSeleccionarTodo)
    }

    @Test fun elBuscadorSeVeSinMinimoDeSublotes() {
        val vm = viewModelDeVentasDePrueba()
        assertTrue(vm.uiState.value.mostrarBuscadorSublotes)
        assertNull(vm.uiState.value.mensajeSinResultadosSublotes)
    }

    @Test fun cambiarDeTipoBorraLaBusqueda() {
        val vm = viewModelDeVentasDePrueba().apply { cambiarBusquedaSublote("5") }
        vm.elegirTipoCafe(TipoCafe.VERDE)
        assertEquals("", vm.uiState.value.busquedaSublote)
    }

    @Test fun laBusquedaTieneElLimiteDeCaracteres() {
        val vm = viewModelDeVentasDePrueba().apply { cambiarBusquedaSublote("1".repeat(MAX_CARACTERES_BUSQUEDA + 20)) }
        assertEquals(MAX_CARACTERES_BUSQUEDA, vm.uiState.value.busquedaSublote.length)
    }

    // ---------- Contador del pie ----------

    @Test fun contadorDeSublotes() {
        assertEquals("Ningún sublote elegido", textoSublotesElegidos(0))
        assertEquals("1 sublote elegido", textoSublotesElegidos(1))
        assertEquals("3 sublotes elegidos", textoSublotesElegidos(3))
        assertEquals("1 sublote · 200 kg", resumenSublotesKg(1, "200 kg"))
        assertEquals("3 sublotes · 450 kg", resumenSublotesKg(3, "450 kg"))
    }

    @Test fun elContadorSigueLaSeleccion() {
        val vm = viewModelDeVentasDePrueba()
        vm.elegir(5, 6, 8)
        assertEquals("3 sublotes elegidos", vm.uiState.value.sublotesElegidosTexto)
        assertEquals("3 sublotes · 450 kg", vm.uiState.value.resumenPiePaso2Texto)
        vm.elegir(6)
        assertEquals("2 sublotes elegidos", vm.uiState.value.sublotesElegidosTexto)
    }

    // ---------- Total con precio invalido (captura 11) ----------

    @Test fun unPrecioInvalidoNoEntraEnElTotal() {
        val vm = viewModelDeVentasDePrueba().apply {
            elegir(5)
            cambiarPrecio(Calidad.BUENA, "50")
        }
        val estado = vm.uiState.value
        assertTrue(estado.hayPrecioPorCorregir)
        assertEquals("—", estado.totalARecibirPaso2Texto)
        // Los kg si son validos y se siguen mostrando.
        assertEquals("200 kg", estado.totalKgPaso2Texto)
        assertFalse(estado.totalesPaso2Validos)
        assertNull(estado.grupos.first { it.calidad == Calidad.BUENA }.subtotalTexto)
    }

    @Test fun unPrecioMayorAlMaximoTampocoEntraEnElTotal() {
        val vm = viewModelDeVentasDePrueba().apply {
            elegir(5)
            cambiarPrecio(Calidad.BUENA, "500000")
        }
        assertEquals("—", vm.uiState.value.totalARecibirPaso2Texto)
    }

    // Criterio acordado en #71 sin cambios: una calidad aun sin precio cuenta 0 y el total parcial se muestra.
    @Test fun unPrecioVacioConservaElTotalParcial() {
        val vm = viewModelDeVentasDePrueba().apply {
            elegir(5, 8)
            cambiarPrecio(Calidad.BUENA, "20000")
        }
        val estado = vm.uiState.value
        assertFalse(estado.hayPrecioPorCorregir)
        assertEquals("$ 4.000.000", estado.totalARecibirPaso2Texto)
    }

    @Test fun alCorregirElPrecioVuelveElTotal() {
        val vm = viewModelDeVentasDePrueba().apply {
            elegir(5)
            cambiarPrecio(Calidad.BUENA, "50")
            cambiarPrecio(Calidad.BUENA, "20000")
        }
        assertEquals("$ 4.000.000", vm.uiState.value.totalARecibirPaso2Texto)
        assertTrue(vm.uiState.value.totalesPaso2Validos)
    }

    // ---------- Campo por corregir (claves estables) ----------

    @Test fun elPrimerCampoPorCorregirEsElPrecioDeLaPrimeraCalidad() {
        val vm = viewModelDeVentasDePrueba().apply { elegir(8, 5) }
        assertEquals(clavePrecio(Calidad.BUENA), vm.uiState.value.campoPorCorregirPaso2)
        assertEquals(Calidad.BUENA, vm.uiState.value.calidadPorCorregirPaso2)
    }

    @Test fun conPreciosBienElCampoEsLaCantidadInvalida() {
        val vm = viewModelDeVentasDePrueba().apply {
            elegir(5, 8)
            cambiarPrecio(Calidad.BUENA, "20000")
            cambiarPrecio(Calidad.REGULAR, "18000")
            escribirCantidad(8, "999")
        }
        assertEquals(claveCantidad(8), vm.uiState.value.campoPorCorregirPaso2)
        assertEquals(Calidad.REGULAR, vm.uiState.value.calidadPorCorregirPaso2)
    }

    @Test fun sinNadaPorCorregirNoHayCampo() {
        val vm = viewModelDeVentasDePrueba().apply {
            elegir(5)
            cambiarPrecio(Calidad.BUENA, "20000")
        }
        assertNull(vm.uiState.value.campoPorCorregirPaso2)
        assertNull(vm.uiState.value.calidadPorCorregirPaso2)
    }

    @Test fun continuarBorraLaBusquedaSiOcultaElCampoPorCorregir() {
        val vm = viewModelDeVentasDePrueba().apply {
            elegir(5, 9)
            cambiarPrecio(Calidad.MALA, "14000")
            cambiarBusquedaSublote("9")
        }
        assertFalse(vm.uiState.value.campoPorCorregirVisible)
        assertFalse(vm.intentarContinuarPaso2())
        assertEquals("", vm.uiState.value.busquedaSublote)
        assertTrue(vm.uiState.value.campoPorCorregirVisible)
    }

    @Test fun continuarConservaLaBusquedaSiElCampoSeVe() {
        val vm = viewModelDeVentasDePrueba().apply {
            elegir(5)
            cambiarBusquedaSublote("5")
        }
        assertFalse(vm.intentarContinuarPaso2())
        assertEquals("5", vm.uiState.value.busquedaSublote)
    }

    // Regla de #66 sin cambios: «Continuar» activo con un sublote aunque falte el precio, y no avanza.
    @Test fun laReglaDeContinuarDe66SeMantiene() {
        val vm = viewModelDeVentasDePrueba()
        assertFalse(vm.uiState.value.botonContinuarPaso2Activo)
        vm.elegir(5)
        assertTrue(vm.uiState.value.botonContinuarPaso2Activo)
        assertFalse(vm.intentarContinuarPaso2())
        vm.cambiarPrecio(Calidad.BUENA, "20000")
        assertTrue(vm.intentarContinuarPaso2())
    }

    // ---------- Mensaje ----------

    @Test fun elAvisoDelPaso2HablaDeDatosQueFaltanOEstanMal() {
        val vm = viewModelDeVentasDePrueba().apply {
            elegir(5)
            cambiarPrecio(Calidad.BUENA, "20000")
            escribirCantidad(5, "9999")
        }
        assertEquals(MENSAJE_REVISA_CAMPOS_PASO2, vm.uiState.value.mensajePendientePaso2)
        // El del paso 1 («Cliente nuevo») no cambia.
        assertNotEquals(MENSAJE_REVISA_CAMPOS, MENSAJE_REVISA_CAMPOS_PASO2)
        assertTrue(MENSAJE_REVISA_CAMPOS_PASO2.contains("no válidos"))
    }

    // ---------- Pie fijo segun el espacio ----------

    @Test fun pieCompletoEnPantallaAltaSinTeclado() {
        assertEquals(ModoPiePaso2.COMPLETO, modoPiePaso2(800f, 1f, tecladoAbierto = false))
    }

    // Telefono girado: ~340 dp de alto.
    @Test fun pieCompactoEnHorizontal() {
        assertEquals(ModoPiePaso2.COMPACTO, modoPiePaso2(340f, 1f, tecladoAbierto = false))
    }

    @Test fun pieCompactoConLetraGrande() {
        assertEquals(ModoPiePaso2.COMPACTO, modoPiePaso2(800f, 2f, tecladoAbierto = false))
    }

    @Test fun conTecladoSoloQuedaElBoton() {
        assertEquals(ModoPiePaso2.SOLO_BOTON, modoPiePaso2(500f, 1f, tecladoAbierto = true))
    }

    @Test fun conTecladoYCasiSinAltoElPieSeOculta() {
        assertEquals(ModoPiePaso2.OCULTO, modoPiePaso2(150f, 1f, tecladoAbierto = true))
    }
    @Test
    fun claveGrupoIncluyeElNombreDeLaCalidad() {
        assertEquals("calidad-BUENA", claveGrupo(Calidad.BUENA))
        assertEquals("calidad-REGULAR", claveGrupo(Calidad.REGULAR))
    }
}
