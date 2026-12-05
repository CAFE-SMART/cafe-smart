package com.cafesmart.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * La app instalada es la variante con la que se compilaron estas pruebas.
 *
 * El paquete esperado no se escribe fijo: sale de `BuildConfig.APPLICATION_ID`, el applicationId de Gradle de la
 * variante compilada (`com.cafesmart.app` en la normal; otro en una copia de QA). Si se instala una app de otra
 * variante, o las pruebas apuntan a otro paquete, la prueba falla.
 */
@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {
    @Test
    fun useAppContext() {
        val instrumentacion = InstrumentationRegistry.getInstrumentation()
        val esperado = BuildConfig.APPLICATION_ID
        assertTrue("applicationId inesperado: $esperado", Regex("""^com\.cafesmart\.app(\.[a-z][a-z0-9_]*)*$""").matches(esperado))
        // La app que se está probando.
        assertEquals(esperado, instrumentacion.targetContext.packageName)
        // El APK de pruebas es el de esa misma app (Gradle le añade ".test").
        assertEquals("$esperado.test", instrumentacion.context.packageName)
    }
}
