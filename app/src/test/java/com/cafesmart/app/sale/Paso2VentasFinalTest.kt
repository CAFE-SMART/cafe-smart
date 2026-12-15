package com.cafesmart.app.sale

import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.viewmodel.sale.ClavePrecio
import com.cafesmart.app.viewmodel.sale.GrupoCalidad
import com.cafesmart.app.viewmodel.sale.MENSAJE_REVISA_CAMPOS
import com.cafesmart.app.viewmodel.sale.SaleViewModel
import com.cafesmart.app.viewmodel.sale.mensajePrecioPendiente
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Paso 2 de Ventas, propuesta final de Figma («Ventas / Paso 2 / Propuesta final», Opción C «Precio primero»).
// Cubre lo que la propuesta promete: pie con totales, una tarjeta por calidad con su precio y subtotal,
// «Quedan X kg», «—» cuando hay una cantidad por corregir y «Continuar» que lleva a lo que falta.
// Sublotes de ejemplo (café seco): 5 (200 kg) y 6 (100 kg) de calidad buena, 8 (150 kg) regular y 9 (71 kg) mala.
// Con todo elegido son 521 kg, igual que el frame «Final · 5 · Seleccionar todo».
class Paso2VentasFinalTest {

    @get:Rule val principal = PrincipalDeVentasRule()

    private fun SaleViewModel.grupo(calidad: Calidad): GrupoCalidad =
        uiState.value.grupos.first { it.calidad == calidad }

    private fun SaleViewModel.conTodoYPrecios() = apply {
        alternarTodos()
        cambiarPrecio(Calidad.BUENA, "20000")
        cambiarPrecio(Calidad.REGULAR, "18000")
        cambiarPrecio(Calidad.MALA, "14000")
    }

    // ---------- Pie fijo: totales ----------

    @Test fun seleccionarTodoDaLosTotalesDelPie() {
        val estado = viewModelDeVentasDePrueba().conTodoYPrecios().uiState.value
        assertEquals("4 de 4 seleccionados", estado.textoSeleccionarTodo)
        assertEquals("521 kg", estado.totalKgPaso2Texto)
        // 300 kg x $ 20.000 + 150 kg x $ 18.000 + 71 kg x $ 14.000
        assertEquals("$ 9.694.000", estado.totalARecibirPaso2Texto)
    }

    @Test fun elSubtotalDeCadaCalidadSumaSusSublotes() {
        val vm = viewModelDeVentasDePrueba().conTodoYPrecios()
        assertEquals("$ 6.000.000", vm.grupo(Calidad.BUENA).subtotalTexto)
        assertEquals("$ 2.700.000", vm.grupo(Calidad.REGULAR).subtotalTexto)
        assertEquals("$ 994.000", vm.grupo(Calidad.MALA).subtotalTexto)
    }

    @Test fun elEncabezadoDeCadaCalidadResumeSusSublotes() {
        val vm = viewModelDeVentasDePrueba()
        assertEquals("2 sublotes · 300 kg", vm.grupo(Calidad.BUENA).resumen)
        assertEquals("1 sublote · 71 kg", vm.grupo(Calidad.MALA).resumen)
    }

    // ---------- Una tarjeta por calidad: el precio va arriba ----------

    @Test fun elPrecioSoloApareceEnLasCalidadesConSubloteElegido() {
        val vm = viewModelDeVentasDePrueba().apply { elegir(5) }
        assertNotNull(vm.grupo(Calidad.BUENA).precio)
        assertNull(vm.grupo(Calidad.REGULAR).precio)
        assertNull(vm.grupo(Calidad.MALA).precio)
    }

    @Test fun elSubtotalNoSeMuestraMientrasFalteElPrecio() {
        val vm = viewModelDeVentasDePrueba().apply { elegir(5) }
        assertNull(vm.grupo(Calidad.BUENA).subtotalTexto)
        vm.cambiarPrecio(Calidad.BUENA, "20000")
        assertEquals("$ 4.000.000", vm.grupo(Calidad.BUENA).subtotalTexto)
    }

    @Test fun elCostoSeDiceEnPalabrasClaras() {
        val vm = viewModelDeVentasDePrueba().apply { elegir(5) }
        assertEquals("Te costó en promedio $ 21.000 por kg.", vm.grupo(Calidad.BUENA).precio!!.costoTexto)
    }

    // ---------- «Quedan X kg» ----------

    @Test fun quedanKgSoloSaleSiSeVendeUnaParte() {
        val vm = viewModelDeVentasDePrueba().apply { elegir(5) }
        fun quedan() = vm.grupo(Calidad.BUENA).sublotes.first { it.elegido }.quedanTexto

        // Al marcarlo se vende todo lo disponible: no hay nada que quede.
        assertNull(quedan())
        vm.escribirCantidad(5, "150")
        assertEquals("Quedan 50 kg", quedan())
        vm.escribirCantidad(5, "200")
        assertNull(quedan())
    }

    // ---------- Cantidad con error: totales en «—» ----------

    @Test fun cantidadMayorALaDisponibleMarcaElCampoYOcultaLosTotales() {
        val vm = viewModelDeVentasDePrueba().apply {
            elegir(5)
            cambiarPrecio(Calidad.BUENA, "20000")
            escribirCantidad(5, "250")
        }
        val estado = vm.uiState.value
        assertEquals("Debe ser menor o igual a 200 kg.", estado.errorDeCantidad(5))
        assertEquals("—", estado.totalKgPaso2Texto)
        assertEquals("—", estado.totalARecibirPaso2Texto)
        assertEquals(MENSAJE_REVISA_CAMPOS, estado.mensajePendientePaso2)
        assertFalse(estado.puedeContinuar)
    }

    @Test fun cantidadVaciaPideEscribirlaSinMarcarError() {
        val vm = viewModelDeVentasDePrueba().apply {
            elegir(5)
            escribirCantidad(5, "")
        }
        val estado = vm.uiState.value
        assertNull(estado.errorDeCantidad(5))
        assertEquals("—", estado.totalKgPaso2Texto)
        assertEquals("Escribe la cantidad a vender de cada sublote elegido.", estado.mensajePendientePaso2)
        // El botón sigue activo: al pulsarlo se marca lo que falta.
        assertTrue(estado.botonContinuarPaso2Activo)
    }

    @Test fun elMinimoDeKgSeMarcaArribaYNoSeRepiteSobreElBoton() {
        val vm = viewModelDeVentasDePrueba().apply {
            elegir(5)
            cambiarPrecio(Calidad.BUENA, "20000")
            escribirCantidad(5, "4")
        }
        val estado = vm.uiState.value
        assertNotNull(estado.errorDeTotal)
        assertNull(estado.mensajePendientePaso2)
        assertFalse(estado.puedeContinuar)
    }

    // ---------- «Continuar» lleva a lo que falta ----------

    @Test fun continuarConElPrecioPendienteLoMarcaYSenalaLaCalidad() {
        val vm = viewModelDeVentasDePrueba().apply { elegir(5) }
        assertTrue(vm.uiState.value.botonContinuarPaso2Activo)

        assertFalse(vm.intentarContinuarPaso2())

        val estado = vm.uiState.value
        assertEquals(MENSAJE_REVISA_CAMPOS, estado.mensajePendientePaso2)
        assertEquals(mensajePrecioPendiente(Calidad.BUENA, ""), vm.grupo(Calidad.BUENA).precio!!.error)
        assertEquals(0, estado.indiceGrupoPorCorregir)
    }

    @Test fun elIndiceApuntaALaPrimeraCalidadConAlgoPorCorregir() {
        val vm = viewModelDeVentasDePrueba().apply {
            elegir(5, 8)
            cambiarPrecio(Calidad.BUENA, "20000")
        }
        assertFalse(vm.intentarContinuarPaso2())
        // grupos = buena (0), regular (1), mala (2): falta el precio de la regular.
        assertEquals(1, vm.uiState.value.indiceGrupoPorCorregir)

        vm.cambiarPrecio(Calidad.REGULAR, "18000")
        assertEquals(-1, vm.uiState.value.indiceGrupoPorCorregir)
        assertTrue(vm.intentarContinuarPaso2())
    }

    @Test fun sinSublotesElBotonSeApagaYSeDiceQueFalta() {
        val vm = viewModelDeVentasDePrueba()
        val estado = vm.uiState.value
        assertFalse(estado.botonContinuarPaso2Activo)
        assertEquals("Elige al menos un sublote para continuar.", estado.mensajePendientePaso2)
        assertFalse(vm.intentarContinuarPaso2())
    }

    // ---------- Selección ----------

    @Test fun seleccionarTodoDosVecesLoDejaTodoSinElegir() {
        val vm = viewModelDeVentasDePrueba()
        vm.alternarTodos()
        assertTrue(vm.uiState.value.todosElegidos)
        vm.alternarTodos()
        assertEquals("0 de 4 seleccionados", vm.uiState.value.textoSeleccionarTodo)
        assertTrue(vm.uiState.value.elegidos.isEmpty())
    }

    @Test fun elegirAlgunosDejaLaCasillaDeSeleccionarTodoAMedias() {
        val vm = viewModelDeVentasDePrueba().apply { elegir(5) }
        assertEquals("1 de 4 seleccionados", vm.uiState.value.textoSeleccionarTodo)
        assertTrue(vm.uiState.value.algunosElegidos)
        assertFalse(vm.uiState.value.todosElegidos)
    }

    @Test fun cambiarDeTipoDeCafeConservaLoElegidoYLosPrecios() {
        val vm = viewModelDeVentasDePrueba().apply {
            elegir(5, 8)
            cambiarPrecio(Calidad.BUENA, "20000")
            escribirCantidad(5, "150")
        }
        vm.elegirTipoCafe(TipoCafe.VERDE)
        val estado = vm.uiState.value
        assertEquals(listOf(5L, 8L), estado.elegidos.map { it.id })
        assertEquals("20000", estado.precios[ClavePrecio(TipoCafe.SECO, Calidad.BUENA)])
        assertEquals("150", estado.textosCantidad[5L])
    }

    @Test fun alMarcarUnSubloteSeVendeTodoLoDisponible() {
        val vm = viewModelDeVentasDePrueba().apply { elegir(5) }
        assertEquals("200", vm.uiState.value.campoCantidad(5))
        assertEquals("200 kg", vm.uiState.value.totalKgPaso2Texto)
    }
}