package com.cafesmart.app.navigation

/**
 * Nombres de ruta de todas las pantallas de Café Smart.
 * Convención: snake_case, en inglés, "<modulo>_<pantalla>".
 */
object Routes {

    // ── Cuenta (autenticación) ──────────────────────────────
    const val SPLASH = "splash"
    const val LOGIN = "login"                      // Cuenta · Iniciar sesión
    const val REGISTER_STEP1 = "register_step1"    // Cuenta · Crear cuenta · Paso 1
    const val REGISTER_STEP2 = "register_step2"    // Cuenta · Crear cuenta · Paso 2
    const val REGISTER_SUCCESS = "register_success" // Cuenta · Registro exitoso
    const val FORGOT_PASSWORD = "forgot_password"   // Cuenta · Recuperar contraseña (correo y enlace enviado)

    // ── Inicio ──────────────────────────────────────────────
    const val HOME = "home"                        // Inicio · Panel principal

    const val FINANCE_SUMMARY = "finance_summary"  // Finanzas · Acceso con clave y Resumen financiero
    const val FINANCE_HISTORY = "finance_history"  // Finanzas · Historial financiero (se abre desde el Resumen)

    // ── Historiales (se abren con el reloj del paso 1 de Compras y de Ventas) ──
    const val PURCHASE_HISTORY = "purchase_history"
    const val SALES_HISTORY = "sales_history"

    // ── Compras ─────────────────────────────────────────────
    const val PURCHASE_STEP1 = "purchase_step1"    // Paso 1 · Productor
    const val PURCHASE_STEP2 = "purchase_step2"    // Paso 2 · Café
    const val PURCHASE_STEP3 = "purchase_step3"    // Paso 3 · Confirmar
    const val PURCHASE_DONE = "purchase_done"      // Compra registrada

    // ── Inventario ──────────────────────────────────────────
    const val INVENTORY = "inventory"              // Inventario · Resumen (Todos)
    const val ARG_TIPO = "tipo"                    // Nombre del TipoCafe (VERDE, SECO, TRILLADO, PASILLA)
    const val INVENTORY_TYPE = "inventory_type/{$ARG_TIPO}"  // Inventario · Lista · Verde (calidades de un tipo de café)
    const val ARG_LOTE_ID = "loteId"               // Lote = un tipo de café con una calidad
    const val INVENTORY_LIST = "inventory_list/{$ARG_LOTE_ID}"  // Inventario · Detalle · Lista de sublotes (de un grupo)
    const val ARG_BATCH_ID = "batchId"
    const val INVENTORY_DETAIL = "inventory_detail/{$ARG_BATCH_ID}"                  // Detalle del sublote
    const val INVENTORY_ADJUST = "inventory_adjust/{$ARG_BATCH_ID}"                  // Ajustar peso y humedad del sublote
    const val INVENTORY_MOVEMENTS = "inventory_movements/{$ARG_BATCH_ID}"            // Movimientos del sublote (trazabilidad)
    const val INVENTORY_BATCH_EXPENSES = "inventory_batch_expenses/{$ARG_BATCH_ID}"  // Gastos del sublote

    // ── Ventas ──────────────────────────────────────────────
    const val SALE_STEP1 = "sale_step1"            // Paso 1 · Cliente
    const val SALE_STEP2 = "sale_step2"            // Paso 2 · Café
    const val SALE_STEP3 = "sale_step3"            // Paso 3 · Confirmar
    const val SALE_DONE = "sale_done"              // Venta registrada

    // ── Venta desde un sublote (2 pasos, botón "Vender sublote") ──
    const val ARG_SALE_BATCH_ID = "saleBatchId"
    const val SIN_SUBLOTE_DE_VENTA = -1L
    const val SALE_STEP1_ENTRY = "$SALE_STEP1?$ARG_SALE_BATCH_ID={$ARG_SALE_BATCH_ID}"
    fun saleStep1DesdeSublote(id: Long) = "$SALE_STEP1?$ARG_SALE_BATCH_ID=$id"
    const val SALE_BATCH_STEP2 = "sale_batch_step2"  // Venta desde un sublote · Paso 2 de 2 · Resumen de venta (el paso 1 es SALE_STEP1)

    // ── Secado ──────────────────────────────────────────────
    const val DRYING_STEP1 = "drying_step1"        // Elegir café
    const val DRYING_STEP2 = "drying_step2"        // Confirmar inicio
    const val DRYING_STEP3 = "drying_step3"        // Iniciado
    const val DRYING_STEP4 = "drying_step4"        // En curso
    const val DRYING_STEP5 = "drying_step5"        // Finalizar
    const val DRYING_STEP6 = "drying_step6"        // Secado registrado
    const val DRYING_STEP7 = "drying_step7"        // Gastos del secado (opcional: 5 → 7 → 6)

    // ── Gastos ──────────────────────────────────────────────
    const val EXPENSES = "expenses"                        // Lista general
    const val EXPENSE_NEW = "expense_new"                  // Registrar gasto
    const val EXPENSE_LINK_BATCHES = "expense_link_batches" // Asociar a sublotes

    // ── Ajustes ─────────────────────────────────────────────
    const val SETTINGS = "settings"                // Cuenta · Ajustes
    const val SETTINGS_LIMITS = "settings_limits"
    const val SETTINGS_CONTACTS = "settings_contacts"
    const val SETTINGS_BUSINESS = "settings_business" // Ajustes · Información de empresa
    const val SETTINGS_WAREHOUSE = "settings_warehouse" // Ajustes · Capacidad de bodega y peso por bulto

    // ── Helpers para rutas con argumentos ───────────────────
    fun inventoryType(tipo: String) = "inventory_type/$tipo"
    fun inventoryList(loteId: Long) = "inventory_list/$loteId"
    fun inventoryDetail(batchId: String) = "inventory_detail/$batchId"
    fun inventoryAdjust(batchId: String) = "inventory_adjust/$batchId"
    fun inventoryMovements(batchId: String) = "inventory_movements/$batchId"
    fun inventoryBatchExpenses(batchId: String) = "inventory_batch_expenses/$batchId"
}
