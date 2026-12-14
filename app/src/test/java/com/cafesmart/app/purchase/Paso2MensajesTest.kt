package com.cafesmart.app.purchase

import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.purchase.CafeFormulario
import com.cafesmart.app.data.purchase.tiposCafe
import com.cafesmart.app.viewmodel.purchase.AVISO_FALTA_CALIDAD
import com.cafesmart.app.viewmodel.purchase.AVISO_FALTA_PESO
import com.cafesmart.app.viewmodel.purchase.AVISO_FALTA_TIPO
import com.cafesmart.app.viewmodel.purchase.AVISO_TARJETA_VACIA
import com.cafesmart.app.viewmodel.purchase.DESCRIPCION_TIPO
import com.cafesmart.app.viewmodel.purchase.MENSAJE_PESO
import com.cafesmart.app.viewmodel.purchase.MENSAJE_PRECIO
import com.cafesmart.app.viewmodel.purchase.cafesCompletos
import com.cafesmart.app.viewmodel.purchase.crearSublote
import com.cafesmart.app.viewmodel.purchase.descripcionTipo
import com.cafesmart.app.viewmodel.purchase.loQueFaltaEnCafe
import com.cafesmart.app.viewmodel.purchase.mensajeAgregarCafe
import com.cafesmart.app.viewmodel.purchase.mensajePendientePaso2
import com.cafesmart.app.viewmodel.purchase.tarjetaVacia
import com.cafesmart.app.viewmodel.purchase.totalEstimado
import com.cafesmart.app.viewmodel.purchase.totalKg
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Mejora de usabilidad del paso 2 de Compras: textos nuevos con las mismas condiciones para avanzar.
// Textos acordados en docs/validacion/compras-paso2/01-diagnostico-y-propuesta.md §6.
class Paso2MensajesTest {

    private val completo = CafeFormulario(tipoCafe = "Verde", calidad = Calidad.BUENA, peso = "25", precio = "14000")

    @Test
    fun textosAcordados() {
        assertEquals("Completa los campos obligatorios para continuar.", AVISO_TARJETA_VACIA)
        assertEquals("Selecciona el tipo de café.", AVISO_FALTA_TIPO)
        assertEquals("Elige la calidad del café.", AVISO_FALTA_CALIDAD)
        assertEquals("Ingresa el peso del café en kg.", AVISO_FALTA_PESO)
    }

    @Test
    fun tarjetaVacia_pideLosCamposObligatorios() {
        assertTrue(tarjetaVacia(CafeFormulario()))
        assertEquals(AVISO_TARJETA_VACIA, loQueFaltaEnCafe(CafeFormulario()))
        assertEquals(AVISO_TARJETA_VACIA, mensajePendientePaso2(listOf(CafeFormulario())))
    }

    @Test
    fun cadaDatoQueFalta_tieneSuAvisoEnOrden() {
        // Con solo el peso escrito ya no es tarjeta vacia: falta el tipo.
        assertEquals(AVISO_FALTA_TIPO, loQueFaltaEnCafe(CafeFormulario(peso = "25")))
        assertEquals(AVISO_FALTA_CALIDAD, loQueFaltaEnCafe(CafeFormulario(tipoCafe = "Seco")))
        assertEquals(AVISO_FALTA_PESO, loQueFaltaEnCafe(completo.copy(peso = "")))
        assertEquals(MENSAJE_PRECIO, loQueFaltaEnCafe(completo.copy(precio = "")))
        assertNull(loQueFaltaEnCafe(completo))
    }

    @Test
    fun pesoEnLosBordes_mismosLimitesDeAntes() {
        assertEquals(MENSAJE_PESO, loQueFaltaEnCafe(completo.copy(peso = "0.5")))
        assertNull(loQueFaltaEnCafe(completo.copy(peso = "1")))
        assertNull(loQueFaltaEnCafe(completo.copy(peso = "99999")))
        assertEquals(MENSAJE_PESO, loQueFaltaEnCafe(completo.copy(peso = "100000")))
    }

    @Test
    fun precioEnLosBordes_mismosLimitesDeAntes() {
        assertEquals(MENSAJE_PRECIO, loQueFaltaEnCafe(completo.copy(precio = "999")))
        assertNull(loQueFaltaEnCafe(completo.copy(precio = "1000")))
        assertNull(loQueFaltaEnCafe(completo.copy(precio = "100000")))
        assertEquals(MENSAJE_PRECIO, loQueFaltaEnCafe(completo.copy(precio = "100001")))
    }

    @Test
    fun variasTarjetas_elAvisoDiceCualCafe() {
        assertEquals("Café 2: $AVISO_TARJETA_VACIA", mensajePendientePaso2(listOf(completo, CafeFormulario())))
        assertEquals("Café 2: $AVISO_FALTA_CALIDAD", mensajePendientePaso2(listOf(completo, CafeFormulario(tipoCafe = "Seco"))))
        assertNull(mensajePendientePaso2(listOf(completo, completo.copy(tipoCafe = "Seco"))))
    }

    @Test
    fun agregarOtroCafe_noRepiteElAvisoConLaTarjetaVacia() {
        // Tarjeta vacia: el pie ya pide los datos, no se repite debajo del boton.
        assertNull(mensajeAgregarCafe(listOf(CafeFormulario())))
        assertNull(mensajeAgregarCafe(listOf(completo, CafeFormulario())))
        // A medias: si se explica por que el boton esta bloqueado.
        assertEquals(
            "Recuerda terminar de diligenciar los datos de Café 1 antes de agregar otro.",
            mensajeAgregarCafe(listOf(CafeFormulario(tipoCafe = "Verde")))
        )
        assertNull(mensajeAgregarCafe(listOf(completo)))
    }

    @Test
    fun elBloqueoParaAvanzarNoCambia() {
        // La regla es la misma: todas las tarjetas completas y en rango.
        assertFalse(cafesCompletos(listOf(CafeFormulario())))
        assertFalse(cafesCompletos(listOf(completo, CafeFormulario(tipoCafe = "Verde"))))
        assertTrue(cafesCompletos(listOf(completo)))
        assertNotNull(crearSublote(completo))
    }

    @Test
    fun soloVerdeYSecoTienenDescripcion() {
        assertEquals(setOf(TipoCafe.VERDE, TipoCafe.SECO), DESCRIPCION_TIPO.keys)
        assertEquals("Verde: café que aún requiere secado.", descripcionTipo("Verde"))
        assertEquals("Seco: café que ya pasó por el proceso de secado.", descripcionTipo("Seco"))
        assertNull(descripcionTipo("Pasilla"))
        assertNull(descripcionTipo("Trillado"))
        assertNull(descripcionTipo(null))
        // Las cuatro opciones siguen siendo las mismas.
        assertEquals(listOf("Verde", "Seco", "Pasilla", "Trillado"), tiposCafe)
    }

    @Test
    fun losTotalesNoCambian() {
        assertEquals(25.0, totalKg(listOf(completo)), 0.0)
        assertEquals(350_000.0, totalEstimado(listOf(completo)), 0.0)
        assertEquals(35.0, totalKg(listOf(completo, completo.copy(peso = "10"))), 0.0)
    }
}
