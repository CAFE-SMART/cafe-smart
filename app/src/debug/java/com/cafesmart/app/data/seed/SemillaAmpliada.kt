package com.cafesmart.app.data.seed

import androidx.room.withTransaction
import com.cafesmart.app.data.finanzas.restarDias
import com.cafesmart.app.data.local.AjusteSubloteEntity
import com.cafesmart.app.data.local.AppDatabase
import com.cafesmart.app.data.local.GastoEntity
import com.cafesmart.app.data.local.GastoSubloteEntity
import com.cafesmart.app.data.local.SubloteEntity
import com.cafesmart.app.data.local.TransaccionRoom
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.model.EPSILON_KG
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.TipoAjuste
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.data.purchase.CafeValidado
import com.cafesmart.app.data.purchase.RoomPurchaseRepository
import com.cafesmart.app.data.sale.ItemVenta
import com.cafesmart.app.data.sale.ResultadoCliente
import com.cafesmart.app.data.sale.RoomVentaRepository
import com.cafesmart.app.data.sale.costoHistoricoRoom
import com.cafesmart.app.data.secado.EnvioASecar
import com.cafesmart.app.data.secado.RoomSecadoRepository
import com.cafesmart.app.viewmodel.inventory.redondearKg
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import kotlinx.coroutines.flow.first

// Datos de ejemplo AMPLIADOS (ciclo 3, Amelia, orden 24): ventas, gastos y secados encima de la semilla de compras
// (SemillaDeEjemplo, de Carlos). SOLO DEBUG y solo con el modo demostración (-PcafeSmartDemo=true), en la base demo de
// la cuenta. Usa los mismos repositorios que la app (compras, ventas con costo histórico, secado) y el DAO de gastos con
// su reparto, así se cumplen las mismas reglas: no se vende más de lo disponible, el secado no supera lo enviado, etc.
//
// Fechas relativas al día en que se carga ([hoy]): hoy, ayer, esta semana, este mes y hace 2 a 3 meses. Se cargan una
// sola vez (no se mueven al reabrir). Todo en una transacción: si algo falla no queda una semilla a medias.

/** Documento del primer cliente de ejemplo: si ya existe, la ampliación ya se cargó (no se duplica). */
internal const val DOCUMENTO_CLIENTE_SEMILLA = "900111222"

internal val CLIENTES_SEMILLA = listOf(
    Cliente(nombre = "Trilladora El Ejemplo S.A.S.", documento = DOCUMENTO_CLIENTE_SEMILLA, tipoDocumento = TipoDocumento.NIT, telefono = "3001110000"),
    Cliente(nombre = "Comercializadora Demo S.A.S.", documento = "900333444", tipoDocumento = TipoDocumento.NIT, telefono = "3002220000"),
    Cliente(nombre = "Laura Gómez Ejemplo", documento = "1098765432", tipoDocumento = TipoDocumento.CC, telefono = "3003330000"),
)

/**
 * Agrega ventas, gastos, secados, clientes y algunas compras recientes a una base demo que ya tiene la semilla de
 * compras. Devuelve false (sin tocar nada) si la semilla de compras no está o si la ampliación ya se cargó.
 */
suspend fun ampliarDatosDeEjemplo(db: AppDatabase, hoy: Fecha): Boolean {
    val docsSemilla = PRODUCTORES_SEMILLA.map { it.documento }.toSet()
    val productores = db.productorDao().listar().filter { it.documento in docsSemilla }
    if (productores.isEmpty()) return false
    if (db.clienteDao().buscarPorDocumento(DOCUMENTO_CLIENTE_SEMILLA) != null) return false

    fun dia(n: Int) = restarDias(hoy, n)
    val transaccion = TransaccionRoom(db)
    val compras = RoomPurchaseRepository(db.productorDao(), db.compraDao(), db.loteDao(), db.subloteDao(), transaccion)
    val ventas = RoomVentaRepository(db.clienteDao(), db.ventaDao(), db.subloteDao(), transaccion, costoHistoricoRoom(db))
    val secados = RoomSecadoRepository(db.secadoDao(), db.subloteDao(), db.loteDao(), transaccion)

    db.withTransaction {
        // ---------- Clientes ----------
        val clientes = CLIENTES_SEMILLA.map { c ->
            (ventas.guardarCliente(c) as ResultadoCliente.Guardado).cliente
        }

        // ---------- Compras recientes (relativas a hoy) ----------
        suspend fun sublotesDe(compraId: Long) = db.subloteDao().listar().filter { it.compraId == compraId }
        val cA = compras.registrarCompra(productores[0].id, dia(80), listOf(CafeValidado("Verde", Calidad.BUENA, 300.0, 9_000.0)))
        val cB = compras.registrarCompra(productores[1 % productores.size].id, dia(45), listOf(CafeValidado("Seco", Calidad.BUENA, 120.0, 15_000.0)))
        val cC = compras.registrarCompra(null, dia(2), listOf(CafeValidado("Verde", Calidad.REGULAR, 200.0, 8_500.0)))
        // Hoy, una compra con dos entradas.
        val cD = compras.registrarCompra(productores[2 % productores.size].id, hoy,
            listOf(CafeValidado("Verde", Calidad.BUENA, 150.0, 9_500.0), CafeValidado("Pasilla", Calidad.MALA, 20.0, 3_000.0)))
        val verdeA = sublotesDe(cA).single()
        val secoB = sublotesDe(cB).single()
        val verdeC = sublotesDe(cC).single()
        val verdeD = sublotesDe(cD).first { it.pesoInicialKg == 150.0 }

        // Sublotes secos de la semilla de Carlos (con café suficiente), para el gasto repartido y algunas ventas.
        val tipoDeLote = db.loteDao().listar().associate { it.id to it.tipoCafe }
        val comprasNuevas = setOf(cA, cB, cC, cD)
        suspend fun deLaSemilla(tipo: TipoCafe, minimoKg: Double): List<SubloteEntity> = db.subloteDao().listar().filter {
            tipoDeLote[it.loteId] == tipo.name && it.compraId != null && it.compraId !in comprasNuevas &&
                it.secadoId == null && it.pesoDisponibleKg >= minimoKg
        }
        val secosSemilla = deLaSemilla(TipoCafe.SECO, 50.0)
        val trillado = deLaSemilla(TipoCafe.TRILLADO, 10.0).firstOrNull()

        // ---------- Gastos (generales, de un sublote, repartidos y de secado) ----------
        suspend fun gasto(concepto: String, tipo: String, monto: Long, fecha: Fecha, aplica: String, reparto: List<Pair<Long, Long>> = emptyList(),
                          pagado: Boolean = true, secadoId: Long? = null) =
            db.gastoDao().guardarConReparto(
                GastoEntity(concepto = concepto, descripcion = "Dato de ejemplo", tipo = tipo, monto = monto, fecha = fechaAMilis(fecha),
                    estadoPago = if (pagado) "PAGADO" else "PENDIENTE", aplicaA = aplica, secadoId = secadoId),
                reparto.map { (sub, m) -> GastoSubloteEntity(0, sub, m) },
            )
        gasto("Flete desde la finca", "TRANSPORTE", 120_000, dia(79), "SUBLOTES", listOf(verdeA.id to 120_000))
        if (secosSemilla.isNotEmpty()) {
            gasto("Cargue al camión", "CARGUE", 60_000, dia(44), "SUBLOTES", listOf(secoB.id to 40_000, secosSemilla[0].id to 20_000))
        } else {
            gasto("Cargue al camión", "CARGUE", 40_000, dia(44), "SUBLOTES", listOf(secoB.id to 40_000))
        }
        gasto("Arriendo de la bodega", "OTROS", 250_000, dia(30), "GENERAL")
        gasto("Almuerzo de los coteros", "COMIDA", 35_000, dia(3), "GENERAL", pagado = false)
        gasto("Descargue en bodega", "DESCARGUE", 45_000, dia(2), "SUBLOTES", listOf(verdeC.id to 45_000))
        gasto("Transporte al pueblo", "TRANSPORTE", 50_000, hoy, "SUBLOTES", listOf(verdeD.id to 50_000))

        // ---------- Secados: uno finalizado (parcial, dos calidades) y otro en curso ----------
        val s1 = secados.iniciarSecado(dia(78), listOf(EnvioASecar(verdeA.id, 200.0)))
        gasto("Gas del secado", "SECADO", 80_000, dia(73), "SECADO", secadoId = s1.id)
        val terminado = secados.finalizarSecado(s1.id, dia(72), mapOf(Calidad.BUENA to 120.0, Calidad.REGULAR to 40.0), 85)
        val secoBueno = terminado.resultantes.first { it.pesoInicialKg == 120.0 }
        val secoRegular = terminado.resultantes.first { it.pesoInicialKg == 40.0 }
        secados.iniciarSecado(dia(1), listOf(EnvioASecar(verdeC.id, 100.0)))

        // ---------- Ventas (con costo histórico): parciales, totales, de varios sublotes; utilidad +, 0 y − ----------
        // Hace 2 meses: 100 de los 120 kg secos buenos, con ganancia.
        ventas.registrarVenta(clientes[0].id, dia(65), listOf(ItemVenta(secoBueno.id, 100.0, 14_000)))
        // Hace 40 días: los 120 kg del seco comprado (venta total).
        ventas.registrarVenta(clientes[1].id, dia(40), listOf(ItemVenta(secoB.id, 120.0, 15_500)))
        // Hace 20 días: 50 kg de un seco de la semilla a su mismo costo (utilidad cero si no tiene gastos).
        secosSemilla.getOrNull(1)?.let { s -> ventas.registrarVenta(null, dia(20), listOf(ItemVenta(s.id, 50.0, s.costoKg))) }
        // Hace 5 días: trillado por debajo del costo (pérdida).
        trillado?.let { t -> ventas.registrarVenta(clientes[2].id, dia(5), listOf(ItemVenta(t.id, 10.0, t.costoKg - 2_000))) }
        // Ayer: 20 de los 40 kg secos regulares (parcial).
        ventas.registrarVenta(null, dia(1), listOf(ItemVenta(secoRegular.id, 20.0, 12_000)))
        // Hoy: una venta de dos sublotes (los 20 kg que quedan del seco bueno + 30 kg de otro seco) y una de verde.
        val otroSeco = secosSemilla.getOrNull(2) ?: secosSemilla.getOrNull(0)
        ventas.registrarVenta(clientes[0].id, hoy, listOfNotNull(
            ItemVenta(secoBueno.id, 20.0, 15_000),
            otroSeco?.let { ItemVenta(it.id, 30.0, 22_000) },
        ))
        ventas.registrarVenta(null, hoy, listOf(ItemVenta(verdeD.id, 50.0, 11_000)))
    }
    return true
}

/**
 * Versión 3 de la demostración: datos de calidad. Ningún sublote de ejemplo tenía humedad y Detalles mostraba
 * "Sin dato" en todos. Pone humedad (dentro del rango 8–15 %) en un sublote seco que salió de un secado (ya trae el
 * factor de rendimiento del secado, 85) y en uno seco comprado. La columna ya existe: no cambia el modelo.
 * Solo en la base demo con la semilla de compras; si algún sublote ya tiene humedad, no hace nada (no duplica ni pisa).
 */
suspend fun completarDatosDeCalidad(db: AppDatabase): Boolean {
    val docsSemilla = PRODUCTORES_SEMILLA.map { it.documento }.toSet()
    if (db.productorDao().listar().none { it.documento in docsSemilla }) return false
    val sublotes = db.subloteDao().listar()
    if (sublotes.any { it.humedadPorcentaje != null }) return false
    val tipoDeLote = db.loteDao().listar().associate { it.id to it.tipoCafe }
    val secos = sublotes.filter { tipoDeLote[it.loteId] == TipoCafe.SECO.name && it.pesoDisponibleKg > 0.0 }
    val delSecado = secos.firstOrNull { it.secadoId != null }
    val comprado = secos.firstOrNull { it.compraId != null }
    if (delSecado == null && comprado == null) return false
    val sql = db.openHelper.writableDatabase
    db.withTransaction {
        delSecado?.let { sql.execSQL("UPDATE sublote SET humedad_porcentaje = ? WHERE id = ? AND humedad_porcentaje IS NULL", arrayOf<Any>(11.5, it.id)) }
        comprado?.let { sql.execSQL("UPDATE sublote SET humedad_porcentaje = ? WHERE id = ? AND humedad_porcentaje IS NULL", arrayOf<Any>(12.0, it.id)) }
    }
    return true
}

/** Motivo de los ajustes que explican los kg que la semilla de compras ya trae descontados. */
internal const val MOTIVO_AJUSTE_SEMILLA = "Dato de ejemplo"

// Las fechas guardadas como día valen la medianoche UTC: con 12 horas más, el ajuste cae ese mismo día en Colombia.
private const val MEDIO_DIA_MILIS = 12 * 60 * 60 * 1000L

/**
 * Versión 4 de la demostración: kg sin explicar. La semilla de compras trae sublotes con menos café disponible del que
 * entró (las cifras del Figma) sin venta, secado ni ajuste que lo explique, y Movimientos del sublote avisaba que no
 * sumaban. Registra esos kg como un ajuste del día de la compra, de tipo corrección de registro y de pago: salen con
 * su costo, así que no cambian los kg ni el valor en bodega, las ventas ni la utilidad. Como pérdida física su costo
 * se repartiría entre lo que queda (data/model/CostoMerma.kt) y la demostración mostraría otras cifras.
 * Va después de las otras versiones para registrar solo lo que sigue sin explicar; repetirla no duplica.
 * Solo en la base demo con la semilla de compras. Devuelve true si registró algún ajuste.
 */
suspend fun explicarKilosDeLaSemilla(db: AppDatabase): Boolean {
    val docsSemilla = PRODUCTORES_SEMILLA.map { it.documento }.toSet()
    if (db.productorDao().listar().none { it.documento in docsSemilla }) return false

    // Se lee antes de la transacción: observarPorSublote es un Flow y Room no permite recogerlo dentro de ella.
    val vendidos = db.ventaDao().listarDetalles().groupBy { it.subloteId }
        .mapValues { (_, filas) -> filas.sumOf { it.pesoKg } }
    val enSecado = (db.secadoDao().listarEnCurso() + db.secadoDao().listarFinalizados()).flatMap { it.envios }
        .groupBy { it.subloteId }.mapValues { (_, filas) -> filas.sumOf { it.pesoEnviadoKg } }
    val faltantes = db.subloteDao().listar().mapNotNull { s ->
        val ajustados = db.ajusteSubloteDao().observarPorSublote(s.id).first().sumOf { it.pesoAnteriorKg - it.pesoNuevoKg }
        val sinExplicar = redondearKg(
            s.pesoInicialKg - s.pesoDisponibleKg - (vendidos[s.id] ?: 0.0) - (enSecado[s.id] ?: 0.0) - ajustados,
        )
        if (sinExplicar <= EPSILON_KG) return@mapNotNull null
        AjusteSubloteEntity(
            subloteId = s.id,
            pesoAnteriorKg = s.pesoInicialKg,
            pesoNuevoKg = redondearKg(s.pesoInicialKg - sinExplicar),
            motivo = MOTIVO_AJUSTE_SEMILLA,
            fecha = s.fechaIngreso + MEDIO_DIA_MILIS,
            tipo = TipoAjuste.CORRECCION_CON_PAGO.name,
            kgCosto = sinExplicar,
        )
    }
    db.withTransaction { faltantes.forEach { db.ajusteSubloteDao().insertar(it) } }
    return faltantes.isNotEmpty()
}

/**
 * Versión 5 de la demostración: una base demo que ya guardó los ajustes de la versión 4 como pérdida física. Los pasa
 * a corrección de registro y de pago. Solo toca los de la semilla (su motivo y su fecha exacta, el mediodía del
 * ingreso); repetirla no cambia nada. Devuelve true si corrigió alguno.
 */
suspend fun corregirAjustesDeLaSemilla(db: AppDatabase): Boolean = db.withTransaction {
    db.openHelper.writableDatabase.compileStatement(
        "UPDATE ajuste_sublote SET tipo = ?, kg_costo = ROUND(peso_anterior_kg - peso_nuevo_kg, 3) " +
            "WHERE tipo = ? AND motivo = ? " +
            "AND fecha = (SELECT s.fecha_ingreso FROM sublote s WHERE s.id = ajuste_sublote.sublote_id) + ?",
    ).use { sentencia ->
        sentencia.bindString(1, TipoAjuste.CORRECCION_CON_PAGO.name)
        sentencia.bindString(2, TipoAjuste.MERMA.name)
        sentencia.bindString(3, MOTIVO_AJUSTE_SEMILLA)
        sentencia.bindLong(4, MEDIO_DIA_MILIS)
        sentencia.executeUpdateDelete() > 0
    }
}
