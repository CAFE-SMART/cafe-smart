package com.cafesmart.app.data.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import kotlin.coroutines.cancellation.CancellationException
import org.junit.Test

class SesionInicialTest {

    @Test
    fun conSesionYRecordarEntraDirectoAInicio() {
        assertEquals(
            DecisionInicial(DestinoInicial.INICIO, cerrarSesion = false),
            decidirInicio(hayUsuario = true, recordar = true)
        )
    }

    @Test
    fun conSesionSinRecordarLaCierraYPideElLogin() {
        assertEquals(
            DecisionInicial(DestinoInicial.LOGIN, cerrarSesion = true),
            decidirInicio(hayUsuario = true, recordar = false)
        )
    }

    @Test
    fun sinSesionVaAlLoginAunqueRecordarEsteActivo() {
        assertEquals(
            DecisionInicial(DestinoInicial.LOGIN, cerrarSesion = false),
            decidirInicio(hayUsuario = false, recordar = true)
        )
        assertEquals(
            DecisionInicial(DestinoInicial.LOGIN, cerrarSesion = false),
            decidirInicio(hayUsuario = false, recordar = false)
        )
    }
    @Test
    fun alFallarLaLecturaDirigeALoginYReportaElError() {
        val fallo = IllegalStateException("Sesión no disponible")
        var reportado: Exception? = null

        val destino = resolverInicio(
            hayUsuario = { throw fallo },
            preferencia = preferencias,
            cerrarSesion = { error("No se debe cerrar sesión tras una lectura fallida") },
            informarError = { reportado = it },
        )

        assertEquals(DestinoInicial.LOGIN, destino)
        assertSame(fallo, reportado)
    }

    @Test(expected = CancellationException::class)
    fun noConvierteUnaCancelacionEnNavegacion() {
        resolverInicio(
            hayUsuario = { throw CancellationException() },
            preferencia = preferencias,
            cerrarSesion = { error("No se debe cerrar sesión al cancelar") },
            informarError = { error("No se debe reportar un fallo al cancelar") },
        )
    }

    private val preferencias = object : PreferenciaSesion {
        override fun recordar() = true
        override fun guardarRecordar(valor: Boolean) = Unit
        override fun olvidar() = Unit
    }
}
