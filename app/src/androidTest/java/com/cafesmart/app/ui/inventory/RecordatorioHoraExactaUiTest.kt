package com.cafesmart.app.ui.inventory

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cafesmart.app.data.local.CuentaLocal
import com.cafesmart.app.data.recordatorios.gestorRecordatorios
import com.cafesmart.app.ui.theme.CafesmartTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Aviso y botón para permitir la alarma exacta en la tarjeta del recordatorio (tarjeta #98: "llega a la hora
// programada"). El permiso se simula: quitar el real haría que Android cerrara la app en plena prueba.
// Cuenta SINTÉTICA: su recordatorio y su alarma se borran al terminar.
@RunWith(AndroidJUnit4::class)
class RecordatorioHoraExactaUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val contexto = ApplicationProvider.getApplicationContext<Context>()
    private val uid = "uid-hora-exacta-${System.nanoTime()}"
    private val sesionAnterior = CuentaLocal.uidActual
    private var permitido = false

    @Before fun antes() {
        CuentaLocal.uidActual = { uid }
    }

    @After fun limpiar() {
        gestorRecordatorios(contexto, uid).quitar(1)
        // quitar() borra con apply(); commit() lo deja escrito antes de que se cierre el proceso de pruebas.
        val recordatorios = contexto.getSharedPreferences("recordatorios_humedad", Context.MODE_PRIVATE)
        recordatorios.edit().apply { recordatorios.all.keys.filter { it.startsWith("$uid|") }.forEach(::remove) }.commit()
        CuentaLocal.uidActual = sesionAnterior
    }

    private fun abrirTarjeta(conRecordatorio: Boolean) {
        if (conRecordatorio) gestorRecordatorios(contexto, uid).programar(1, System.currentTimeMillis() + 86_400_000L)
        compose.setContent { CafesmartTheme { RecordatorioHumedadCard(1, consultarHoraExacta = { permitido }) } }
        compose.onNodeWithTag("recordatorio_humedad_encabezado").performClick()
    }

    @Test fun sinPermisoElRecordatorioAvisaQuePuedeLlegarTarde() {
        abrirTarjeta(conRecordatorio = true)
        compose.onNodeWithTag("recordatorio_humedad_aviso_hora").assertIsDisplayed()
        compose.onNodeWithTag("recordatorio_humedad_hora_exacta").assertIsDisplayed()
    }

    @Test fun conPermisoNoApareceElAviso() {
        permitido = true
        abrirTarjeta(conRecordatorio = true)
        compose.onNodeWithTag("recordatorio_humedad_aviso_hora").assertDoesNotExist()
        compose.onNodeWithTag("recordatorio_humedad_hora_exacta").assertDoesNotExist()
    }

    @Test fun sinNadaElegidoNoSePideElPermiso() {
        abrirTarjeta(conRecordatorio = false)
        compose.onNodeWithTag("recordatorio_humedad_hora_exacta").assertDoesNotExist()
    }

    @Test fun alVolverDeLosAjustesConElPermisoElAvisoDesaparece() {
        abrirTarjeta(conRecordatorio = true)
        compose.onNodeWithTag("recordatorio_humedad_hora_exacta").assertIsDisplayed()
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        permitido = true
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.onNodeWithTag("recordatorio_humedad_hora_exacta").assertDoesNotExist()
    }
}
