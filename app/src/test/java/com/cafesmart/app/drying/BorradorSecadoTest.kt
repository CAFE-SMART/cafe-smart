package com.cafesmart.app.drying

import com.cafesmart.app.data.borradores.AlmacenBorradoresMemoria
import com.cafesmart.app.data.borradores.BorradorDeOperacion
import com.cafesmart.app.data.borradores.TipoOperacion
import com.cafesmart.app.data.borradores.claveBorrador
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.EstadoPago
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.Secado
import com.cafesmart.app.data.model.SecadoConDetalle
import com.cafesmart.app.data.model.TipoGasto
import com.cafesmart.app.data.secado.EnvioASecar
import com.cafesmart.app.data.secado.SecadoRepositoryEjemplo
import com.cafesmart.app.viewmodel.drying.AVISO_FINALIZACION_RECUPERADA
import com.cafesmart.app.viewmodel.drying.AVISO_GASTO_SECADO_REGISTRADO
import com.cafesmart.app.viewmodel.drying.AVISO_SECADO_CAMBIO_INVENTARIO
import com.cafesmart.app.viewmodel.drying.AVISO_SECADO_FINALIZADO
import com.cafesmart.app.viewmodel.drying.AVISO_SECADO_INICIADO
import com.cafesmart.app.viewmodel.drying.AVISO_SECADO_RECUPERADO
import com.cafesmart.app.viewmodel.drying.BorradorFinSecado
import com.cafesmart.app.viewmodel.drying.BorradorInicioSecado
import com.cafesmart.app.viewmodel.drying.FaseFinSecado
import com.cafesmart.app.viewmodel.drying.FinalizarSecadoViewModel
import com.cafesmart.app.viewmodel.drying.GastoSecadoBorrador
import com.cafesmart.app.viewmodel.drying.SecadoUiState
import com.cafesmart.app.viewmodel.drying.SecadoViewModel
import com.cafesmart.app.viewmodel.drying.decodificarBorradorFinSecado
import com.cafesmart.app.viewmodel.drying.decodificarBorradorInicioSecado
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Recuperar un secado interrumpido (inicio y finalización): borrador por cuenta, revisado contra Room, sin duplicar.
class BorradorSecadoTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val almacen = AlmacenBorradoresMemoria()
    private val claveInicio = claveBorrador(TipoOperacion.SECADO_INICIO, "uid-a")
    private val claveFin = claveBorrador(TipoOperacion.SECADO_FIN, "uid-a")
    private fun borradorInicio() = BorradorDeOperacion(almacen, claveInicio)
    private fun borradorFin() = BorradorDeOperacion(almacen, claveFin)

    private val inicio = Fecha(3, 6, 2026)
    private val hoy = Fecha(10, 6, 2026)

    // ---------------- Formato ----------------

    @Test fun inicio_codificarYDecodificarDaLoMismo() {
        val b = BorradorInicioSecado(2, listOf(1L to 120.0, 3L to 12.5), Fecha(28, 11, 2026))
        assertEquals(b, decodificarBorradorInicioSecado(b.codificar()))
    }

    @Test fun fin_codificarYDecodificarDaLoMismo_conGastoYSeparadores() {
        val b = BorradorFinSecado(
            7, FaseFinSecado.GASTO, "140", "118.5", "", "92", hoy, true,
            GastoSecadoBorrador("Gas | 50 %", "Pipeta, secadora", "40000", hoy, TipoGasto.SECADO, EstadoPago.PENDIENTE),
        )
        assertEquals(b, decodificarBorradorFinSecado(b.codificar()))
    }

    @Test fun textoDanadoOdeOtraVersion_noTumbaLaApp() {
        assertNull(decodificarBorradorInicioSecado(null))
        assertNull(decodificarBorradorInicioSecado("v9|1|1,2|1-1-2026"))
        assertNull(decodificarBorradorInicioSecado("s1|1||1-1-2026"))
        assertNull(decodificarBorradorFinSecado("f1|x"))
        assertNull(decodificarBorradorFinSecado("s1|2|1,10.0|1-1-2026"))
    }

    @Test fun lasClavesSeparanCuentaTipoYDemostracion() {
        val claves = setOf(
            claveBorrador(TipoOperacion.SECADO_INICIO, "uid-a"), claveBorrador(TipoOperacion.SECADO_INICIO, "uid-b"),
            claveBorrador(TipoOperacion.SECADO_INICIO, "uid-a", demo = true), claveBorrador(TipoOperacion.SECADO_FIN, "uid-a"),
            claveBorrador(TipoOperacion.COMPRA, "uid-a"), claveBorrador(TipoOperacion.VENTA, "uid-a"),
        )
        assertEquals(6, claves.size)
    }

    // ---------------- Inicio: reglas puras ----------------

    @Test fun inicio_formularioSinSubloteONoGuardaNada_yGuardandoOGuardadoTampoco() {
        assertNull(BorradorInicioSecado.de(SecadoUiState()))
        val elegido = SecadoUiState(inventario = inventarioFigma())
        val conUno = elegido.copy(elegidos = listOf(com.cafesmart.app.data.sale.SubloteElegido(inventarioFigma()[0], 50.0)))
        assertNotNull(BorradorInicioSecado.de(conUno))
        assertNull(BorradorInicioSecado.de(conUno.copy(iniciando = true)))
        assertNull(BorradorInicioSecado.de(conUno.copy(secadoIniciado = true)))
    }

    @Test fun inicio_aplicar_quitaLoQueYaNoEstaAjustaLoQueNoAlcanza_yVuelveAlPaso1ConAviso() {
        // El sublote 4 ya no está; al 1 le quedan 100 kg (se pedían 120); el 5 es seco y no cuenta.
        val hoyInventario = inventarioFigma().filterNot { it.sublote.id == 4L }.map {
            if (it.sublote.id == 1L) it.copy(sublote = it.sublote.copy(pesoDisponibleKg = 100.0)) else it
        }
        val r = BorradorInicioSecado(2, listOf(1L to 120.0, 3L to 60.0, 4L to 30.0), inicio).aplicar(SecadoUiState(inventario = hoyInventario))
        assertEquals(listOf(1L to 100.0, 3L to 60.0), r.estado.elegidos.map { it.id to it.cantidadKg })
        assertEquals(1, r.paso)
        assertEquals(AVISO_SECADO_CAMBIO_INVENTARIO, r.aviso)
        assertEquals(inicio, r.estado.fechaInicio)
    }

    @Test fun inicio_aplicar_sinCambiosVuelveAlPasoGuardado_yConservaLaFechaOriginal() {
        val fechaVieja = Fecha(25, 11, 2026)
        val r = BorradorInicioSecado(2, listOf(2L to 40.0), fechaVieja).aplicar(SecadoUiState(inventario = inventarioFigma()))
        assertEquals(2, r.paso)
        assertEquals(AVISO_SECADO_RECUPERADO, r.aviso)
        assertEquals(fechaVieja, r.estado.fechaInicio)
    }

    @Test fun inicio_yaIniciado_soloSiHayUnSecadoConLosMismosEnviosYFecha() = runBlocking {
        val repo = repositorioDePrueba()
        repo.iniciarSecado(inicio, listOf(EnvioASecar(1, 120.0), EnvioASecar(3, 20.0)))
        val enCurso = repo.secadosEnCurso()
        assertTrue(BorradorInicioSecado(2, listOf(1L to 120.0, 3L to 20.0), inicio).yaIniciadoEn(enCurso))
        assertFalse(BorradorInicioSecado(2, listOf(1L to 120.0), inicio).yaIniciadoEn(enCurso))
        assertFalse(BorradorInicioSecado(2, listOf(1L to 120.0, 3L to 20.0), hoy).yaIniciadoEn(enCurso))
    }

    // ---------------- Inicio: ViewModel ----------------

    @Test fun inicio_loElegidoSeGuarda_yUnViewModelNuevoLoRecuperaEnSuPaso() {
        val repo = repositorioDePrueba()
        val vm = SecadoViewModel(repo, borradorInicio())
        vm.alternarSublote(inventarioFigma()[0])
        vm.cambiarFecha(com.cafesmart.app.viewmodel.purchase.fechaAMilis(inicio))
        vm.estaEnPaso(2)
        assertNotNull(almacen.guardados[claveInicio])

        // La app se cerró: otro ViewModel con el mismo borrador.
        val otro = SecadoViewModel(repo, borradorInicio())
        val e = otro.uiState.value
        assertEquals(listOf(1L to 120.0), e.elegidos.map { it.id to it.cantidadKg })
        assertEquals(inicio, e.fechaInicio)
        assertEquals(2, e.irAPaso)
        assertEquals(AVISO_SECADO_RECUPERADO, e.avisoRecuperacion)
    }

    @Test fun inicio_sinBorradorNoHayAviso_niPasoQueAbrir() {
        val e = SecadoViewModel(repositorioDePrueba(), borradorInicio()).uiState.value
        assertNull(e.avisoRecuperacion)
        assertNull(e.irAPaso)
    }

    @Test fun inicio_alGuardarseElSecadoElBorradorSeBorra_yHayAvisoDeExito_unaSolaVez() {
        val repo = repositorioDePrueba()
        val vm = SecadoViewModel(repo, borradorInicio())
        vm.alternarSublote(inventarioFigma()[2])
        var llamadas = 0
        vm.iniciarSecado { llamadas++ }
        vm.iniciarSecado { llamadas++ }
        assertEquals(1, llamadas)
        assertNull(almacen.guardados[claveInicio])
        assertEquals(AVISO_SECADO_INICIADO, vm.uiState.value.avisoExito)
        assertEquals(1, runBlocking { repo.secadosEnCurso() }.size)
        // Volver a abrir Secado no ofrece iniciar otra vez lo mismo.
        assertNull(SecadoViewModel(repo, borradorInicio()).uiState.value.avisoRecuperacion)
    }

    @Test fun inicio_siElGuardadoFallaLosDatosSeConservan_ySinExito() {
        val repo = repositorioDePrueba()
        val vm = SecadoViewModel(repo, borradorInicio())
        vm.alternarSublote(inventarioFigma()[2])
        // Otro proceso se llevó el café antes de confirmar: el repositorio rechaza el envío.
        runBlocking { repo.iniciarSecado(inicio, listOf(EnvioASecar(3, 60.0))) }
        vm.iniciarSecado()
        assertNotNull(vm.uiState.value.errorAlIniciar)
        assertNull(vm.uiState.value.avisoExito)
        assertEquals(listOf(3L), decodificarBorradorInicioSecado(almacen.guardados[claveInicio])!!.elegidos.map { it.first })
    }

    @Test fun inicio_unBorradorYaIniciado_seDescartaSinAviso() = runBlocking {
        val repo = repositorioDePrueba()
        repo.iniciarSecado(inicio, listOf(EnvioASecar(2, 30.0)))
        // La app se cerró justo después de guardar y antes de borrar el borrador.
        almacen.guardar(claveInicio, BorradorInicioSecado(2, listOf(2L to 30.0), inicio).codificar())
        val vm = SecadoViewModel(repo, borradorInicio())
        assertNull(vm.uiState.value.avisoRecuperacion)
        assertTrue(vm.uiState.value.elegidos.isEmpty())
        assertNull(almacen.guardados[claveInicio])
    }

    @Test fun inicio_cancelarBorraSoloElBorradorDeInicio() {
        almacen.guardar(claveFin, "f1-ajeno")
        val vm = SecadoViewModel(repositorioDePrueba(), borradorInicio())
        vm.alternarSublote(inventarioFigma()[0])
        vm.reiniciar()
        assertNull(almacen.guardados[claveInicio])
        assertEquals("f1-ajeno", almacen.guardados[claveFin])
    }

    @Test fun inicio_otraCuentaNoVeElBorrador() {
        val vm = SecadoViewModel(repositorioDePrueba(), borradorInicio())
        vm.alternarSublote(inventarioFigma()[0])
        val otraCuenta = SecadoViewModel(repositorioDePrueba(), BorradorDeOperacion(almacen, claveBorrador(TipoOperacion.SECADO_INICIO, "uid-b")))
        assertTrue(otraCuenta.uiState.value.elegidos.isEmpty())
        val demo = SecadoViewModel(repositorioDePrueba(), BorradorDeOperacion(almacen, claveBorrador(TipoOperacion.SECADO_INICIO, "uid-a", demo = true)))
        assertTrue(demo.uiState.value.elegidos.isEmpty())
    }

    // ---------------- Finalización ----------------

    private fun repoConSecado(): Pair<SecadoRepositoryEjemplo, Long> {
        val repo = repositorioDePrueba(inventarioFigma().map { it.copy(sublote = it.sublote.copy(costoKg = 14_000)) })
        val id = runBlocking {
            repo.iniciarSecado(inicio, listOf(EnvioASecar(1, 120.0), EnvioASecar(2, 80.0), EnvioASecar(3, 60.0), EnvioASecar(4, 30.0))).id
        }
        return repo to id
    }

    private fun FinalizarSecadoViewModel.llenar() {
        escribirKilos(Calidad.BUENA, "140")
        escribirKilos(Calidad.REGULAR, "118")
        escribirKilos(Calidad.MALA, "12")
        escribirFactor("92")
    }

    @Test fun fin_loEscritoSeRecupera_conAviso_yElPaso5Sigue() {
        val (repo, id) = repoConSecado()
        val vm = FinalizarSecadoViewModel(repo, id, hoy, borradorFin())
        vm.llenar()
        vm.elegirGastos(true)
        // Android cerró el proceso en el paso 5: el ViewModel se recrea sin secado elegido.
        val otro = FinalizarSecadoViewModel(repo, -1L, hoy, borradorFin())
        val e = otro.uiState.value
        assertEquals(id, otro.secadoId)
        assertEquals("140", e.kilosBuena)
        assertEquals("92", e.factorTexto)
        assertTrue(e.huboGastos)
        assertEquals(AVISO_FINALIZACION_RECUPERADA, e.avisoRecuperacion)
        assertTrue(e.puedeConfirmar)
    }

    @Test fun fin_sinTocarNoGuardaNada() {
        val (repo, id) = repoConSecado()
        FinalizarSecadoViewModel(repo, id, hoy, borradorFin())
        assertNull(almacen.guardados[claveFin])
    }

    @Test fun fin_sinGastosAlFinalizarSeBorra_yAvisaExito() {
        val (repo, id) = repoConSecado()
        val vm = FinalizarSecadoViewModel(repo, id, hoy, borradorFin())
        vm.llenar()
        vm.confirmar()
        assertNull(almacen.guardados[claveFin])
        assertEquals(AVISO_SECADO_FINALIZADO, vm.uiState.value.avisoExito)
    }

    @Test fun fin_conGastos_quedaElGastoPendiente_yAlRecuperarNoSeFinalizaOtraVez() = runBlocking {
        val (repo, id) = repoConSecado()
        val vm = FinalizarSecadoViewModel(repo, id, hoy, borradorFin())
        vm.llenar()
        vm.elegirGastos(true)
        vm.confirmar()
        vm.recordarGasto(GastoSecadoBorrador("Gas del secado", monto = "40000"))
        val guardado = decodificarBorradorFinSecado(almacen.guardados[claveFin])!!
        assertEquals(FaseFinSecado.GASTO, guardado.fase)
        assertEquals("40000", guardado.gasto!!.monto)
        val inventarioAntes = repo.inventario()

        val otro = FinalizarSecadoViewModel(repo, -1L, hoy, borradorFin())
        val e = otro.uiState.value
        assertTrue(e.finalizado)
        assertTrue(e.irAGasto)
        assertEquals("Gas del secado", e.gastoParaRestaurar!!.concepto)
        assertEquals(AVISO_FINALIZACION_RECUPERADA, e.avisoRecuperacion)
        assertFalse(e.puedeConfirmar)
        otro.confirmar()
        // Ni sublotes secos nuevos ni descuentos: el inventario es el mismo.
        assertEquals(inventarioAntes, repo.inventario())
        assertEquals(3, repo.secadoFinalizado(id)!!.resultantes.size)
    }

    @Test fun fin_alLlegarAlResumenSeBorra_yElGastoSoloSeAvisaSiQuedoGuardado() {
        val (repo, id) = repoConSecado()
        val vm = FinalizarSecadoViewModel(repo, id, hoy, borradorFin())
        vm.llenar()
        vm.elegirGastos(true)
        vm.confirmar()
        vm.ocultarAvisoExito()
        vm.resumenAbierto(conGastoRegistrado = false)
        assertNull(vm.uiState.value.avisoExito)
        assertNull(almacen.guardados[claveFin])

        val (repo2, id2) = repoConSecado()
        val vm2 = FinalizarSecadoViewModel(repo2, id2, hoy, borradorFin())
        vm2.llenar()
        vm2.elegirGastos(true)
        vm2.confirmar()
        vm2.resumenAbierto(conGastoRegistrado = true)
        assertEquals(AVISO_GASTO_SECADO_REGISTRADO, vm2.uiState.value.avisoExito)
        assertNull(almacen.guardados[claveFin])
    }

    @Test fun fin_siElSecadoSeCanceloElBorradorNoSeRecupera_ySeBorra() = runBlocking {
        val (repo, id) = repoConSecado()
        FinalizarSecadoViewModel(repo, id, hoy, borradorFin()).llenar()
        repo.cancelarSecado(id)
        val otro = FinalizarSecadoViewModel(repo, -1L, hoy, borradorFin())
        assertNull(otro.uiState.value.avisoRecuperacion)
        assertNull(otro.uiState.value.secado)
        assertNull(almacen.guardados[claveFin])
    }

    @Test fun fin_elBorradorDeOtroSecadoNoSePisa() {
        val (repo, id) = repoConSecado()
        FinalizarSecadoViewModel(repo, id, hoy, borradorFin()).llenar()
        val antes = almacen.guardados[claveFin]
        // Se abre la finalización de un secado distinto (99 no existe): el borrador del primero queda igual.
        val ajeno = FinalizarSecadoViewModel(repo, 99L, hoy, borradorFin())
        ajeno.escribirKilos(Calidad.BUENA, "1")
        assertEquals(antes, almacen.guardados[claveFin])
    }

    @Test fun fin_soloRecuperaParaElSecadoCorrecto() {
        val e = BorradorFinSecado.de(
            com.cafesmart.app.viewmodel.drying.FinalizarSecadoUiState(
                secado = SecadoConDetalle(Secado(id = 4, fechaInicio = inicio), emptyList(), emptyList()), hoy = hoy, kilosBuena = "10",
            ),
            secadoId = 4,
        )
        assertEquals(4L, e!!.secadoId)
        assertEquals(FaseFinSecado.FORMULARIO, e.fase)
        assertNull(BorradorFinSecado.de(com.cafesmart.app.viewmodel.drying.FinalizarSecadoUiState(kilosBuena = "10"), secadoId = -1))
    }
}
