package com.cafesmart.app.ui.home

import android.content.Context
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.cafesmart.app.data.local.AppDatabase
import com.cafesmart.app.data.local.CompraEntity
import com.cafesmart.app.data.local.CuentaLocal
import com.cafesmart.app.data.local.GastoEntity
import com.cafesmart.app.data.local.LoteEntity
import com.cafesmart.app.data.local.SubloteEntity
import com.cafesmart.app.data.local.VentaEntity
import com.cafesmart.app.data.local.VentaSubloteEntity
import com.cafesmart.app.navigation.AppNavHost
import com.cafesmart.app.navigation.Routes
import com.cafesmart.app.ui.gastos.usarGastosEnMemoria
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import com.cafesmart.app.viewmodel.purchase.fechaDeHoy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class RedisenoInicioNavTest {
    @get:Rule val compose = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val uid = "prueba-rediseno-inicio-${System.nanoTime()}"
    private val cuentaAnterior = CuentaLocal.uidActual
    private lateinit var nav: NavHostController
    private lateinit var db: AppDatabase
    private val hoy = fechaAMilis(fechaDeHoy())

    @Before fun abrirBaseAislada() {
        CuentaLocal.uidActual = { uid }
        db = AppDatabase.obtener(context, uid)
    }

    @After fun borrarBaseDePruebas() {
        CuentaLocal.uidActual = cuentaAnterior
        db.close()
        context.deleteDatabase(CuentaLocal.nombreDeBase(uid))
    }

    private fun abrirInicio() {
        compose.setContent {
            nav = rememberNavController()
            CafesmartTheme { Scaffold { AppNavHost(Modifier.padding(it), nav) } }
            LaunchedEffect(Unit) {
                nav.currentBackStackEntryFlow.first()
                nav.navigate(Routes.HOME) { popUpTo(Routes.SPLASH) { inclusive = true } }
                nav.usarGastosEnMemoria()
            }
        }
        compose.onNodeWithText("Bienvenido a").assertIsDisplayed()
    }

    @Test fun ambasAccionesAbrenHoyConLosFlowsDeRoomYElCafeAbreElDetalleReal() {
        val sublote = runBlocking {
            val lote = db.loteDao().insertar(LoteEntity(tipoCafe = "SECO", calidad = "BUENA"))
            val compra = db.compraDao().insertar(CompraEntity(fecha = hoy + 100, totalPagado = 2_800_000))
            val sublote = db.subloteDao().insertar(SubloteEntity(
                loteId = lote, compraId = compra, pesoInicialKg = 200.0, pesoDisponibleKg = 195.0,
                costoKg = 14_000, fechaIngreso = hoy,
            ))
            val venta = db.ventaDao().insertar(VentaEntity(fecha = hoy + 200, totalRecibido = 75_000))
            db.ventaDao().insertarDetalle(VentaSubloteEntity(venta, sublote, 5.0, 15_000))
            sublote
        }
        abrirInicio()
        esperarTexto("Ver más")
        compose.onNodeWithText("Ver más").performClick()
        verificarRuta(Routes.HOME_TODAY)
        compose.onNodeWithText("$ 75.000").assertIsDisplayed()
        compose.onNodeWithText("Sin gastos hoy").assertIsDisplayed()

        runBlocking {
            db.gastoDao().insertar(GastoEntity(
                concepto = "Flete", tipo = "TRANSPORTE", monto = 25_000, fecha = hoy + 300,
                estadoPago = "PAGADO", aplicaA = "GENERAL",
            ))
        }
        esperarTexto("Flete")
        compose.onNodeWithText("Transporte").assertIsDisplayed()
        compose.onNodeWithContentDescription("Volver").performClick()
        verificarRuta(Routes.HOME)

        compose.onNode(hasText("Ver todos") and hasAnyAncestor(hasTestTag("inicio_movimientos"))).performClick()
        verificarRuta(Routes.HOME_TODAY)
        compose.onNodeWithContentDescription("Volver").performClick()

        compose.onNode(hasText("Ver todos") and !hasAnyAncestor(hasTestTag("inicio_movimientos"))).performClick()
        verificarRuta(Routes.HOME_OLDEST_COFFEE)
        compose.onNodeWithTag("inicio_sublote_$sublote").performClick()
        verificarRuta(Routes.INVENTORY_DETAIL)
        compose.runOnIdle {
            assertEquals(sublote.toString(), nav.currentBackStackEntry?.arguments?.getString(Routes.ARG_BATCH_ID))
        }
        compose.onNodeWithContentDescription("Volver").performClick()
        verificarRuta(Routes.HOME_OLDEST_COFFEE)
    }

    @Test fun atajosDeAjustesFuncionanEnLasCuatroPestanasYVuelvenAlOrigen() {
        abrirInicio()
        esperarTexto("Registrar compra")
        compose.onNodeWithText("Ajustes").performClick()
        verificarRuta(Routes.SETTINGS)

        compose.onNodeWithText("Registrar\ngasto").performScrollTo().performClick()
        verificarRuta(Routes.EXPENSE_NEW)
        pulsarAtras()
        verificarRuta(Routes.SETTINGS)

        compose.onNodeWithText("Bodega").performScrollTo().performClick()
        compose.onNodeWithText("Capacidad de bodega").assertExists()
        compose.onNodeWithText("Ver\nsecados").performScrollTo().performClick()
        verificarRuta(Routes.DRYING_STEP4)
        compose.onNodeWithText("Secados en curso").assertIsDisplayed()
        pulsarAtras()
        verificarRuta(Routes.SETTINGS)
        compose.onNodeWithText("Capacidad de bodega").assertExists()

        compose.onNodeWithText("Calidades").performScrollTo().performClick()
        compose.onNodeWithText("Ver\ngastos").performScrollTo().performClick()
        verificarRuta(Routes.EXPENSES)
        pulsarAtras()
        verificarRuta(Routes.SETTINGS)

        compose.onNodeWithText("Usuarios").performScrollTo().performClick()
        compose.onNodeWithText("Iniciar\nsecado").performScrollTo().performClick()
        verificarRuta(Routes.DRYING_STEP1)
        pulsarAtras()
        verificarRuta(Routes.SETTINGS)
    }

    private fun esperarTexto(texto: String) {
        compose.waitUntil(5_000) { compose.onAllNodesWithText(texto).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun verificarRuta(ruta: String) {
        compose.runOnIdle { assertEquals(ruta, nav.currentDestination?.route) }
    }

    private fun pulsarAtras() {
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
    }
}
