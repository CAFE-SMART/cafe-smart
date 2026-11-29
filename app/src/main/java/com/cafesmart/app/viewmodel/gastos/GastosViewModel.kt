package com.cafesmart.app.viewmodel.gastos

// ============================================================
// 1. IMPORTACIONES POR RESPONSABILIDAD
// ============================================================
// ViewModel y corrutinas ligadas a su ciclo de vida.
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
// Contrato del repositorio y fuente de demostración de Gastos.
import com.cafesmart.app.data.gastos.DemoGastosRepository
import com.cafesmart.app.data.gastos.GastosRepository
// Modelos oficiales que transportan los datos del módulo.
import com.cafesmart.app.data.model.Sublote
import com.cafesmart.app.data.model.AplicaGasto
import com.cafesmart.app.data.model.TipoGasto
import com.cafesmart.app.data.sample.lotesEjemplo
// Corrutinas, cambios de hilo y manejo de cancelación.
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
// Flujos observables para publicar y leer el estado.
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
// Corrutinas, cambios de hilo y manejo de cancelación.
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ============================================================
// 2. VIEWMODEL Y PROPIEDAD DEL ESTADO
// ============================================================
/**
 * Único propietario del borrador, filtros y resultados. Las dos pantallas reciben estado
 * y emiten acciones; no escriben datos. Sobrevive a recomposiciones y rotaciones, no al proceso.
 * [repository] permite verificar fallos sin conectar servicios externos.
 * [sublotes] es una lista fija (ejemplos del inventario, para pruebas y vistas previas); con null, que es lo que usa
 * la app, los sublotes con café disponible se leen del repositorio y se actualizan solos.
 *
 * ViewModel separa la lógica de presentación de las funciones Composable. Recibe eventos,
 * actualiza un estado y se comunica con el repositorio; no dibuja pantallas. El propietario HOME
 * permite compartir el borrador entre rutas y conservarlo durante cambios de configuración.
 *
 * @param repository Fuente de Gastos; la app usa Room (RoomGastosRepository) y por defecto es una demostración en memoria.
 * @param sublotes Opciones para asociar: una lista fija (por defecto, los ejemplos de Inventario) o null para leerlas del repositorio.
 */
class GastosViewModel(
    private val repository: GastosRepository = DemoGastosRepository(),
    sublotes: List<Sublote>? = lotesEjemplo().flatMap { it.sublotesConExistencia }
) : ViewModel() {
    // MutableStateFlow permite publicar cambios. uiState se expone como StateFlow de lectura
    // para que las pantallas observen el estado sin escribir directamente en este contenedor.
    private val mutableState = MutableStateFlow(
        GastosUiState(gastos = repository.gastos.value, sublotes = sublotes.orEmpty())
    )
    val uiState: StateFlow<GastosUiState> = mutableState

    /** batchId de navegación representa Sublote.id; nunca Lote.id ni Gasto.id. */
    fun observarGastosSublote(batchId: String?): Flow<GastosSubloteUiState> {
        val id = batchId?.toLongOrNull()?.takeIf { it > 0 }
            ?: return flowOf(GastosSubloteUiState(error = "El identificador del sublote no es válido."))
        // Se guarda aparte para seguir mostrando el sublote si falla la consulta de sus gastos.
        var conocido: Sublote? = null
        return flow {
            // Primero entre los sublotes ya cargados y, si no está (por ejemplo, está agotado), en la fuente.
            val sublote = uiState.value.sublotes.find { it.id == id } ?: repository.buscarSublote(id)
            if (sublote == null) {
                emit(GastosSubloteUiState(error = "No se encontró este sublote en la fuente de inventario disponible."))
                return@flow
            }
            conocido = sublote
            emit(GastosSubloteUiState(sublote = sublote, cargando = true))
            emitAll(repository.observarGastosSublote(id).map { GastosSubloteUiState(sublote = sublote, gastos = it) })
        }.catch { error ->
            if (error is CancellationException) throw error
            emit(GastosSubloteUiState(sublote = conocido, error = "No se pudieron consultar los gastos. Inténtalo nuevamente.", recuperable = true))
        }
    }

    /** Solo la demostración en memoria tiene datos de ejemplo; con Room no se inventan gastos en la base real. */
    val permiteEjemplos: Boolean get() = repository is DemoGastosRepository

    // El contador y el ID del borrador viven en esta instancia; no se guardan en disco.
    private var siguienteId = (repository.gastos.value.maxOfOrNull { it.id } ?: 0L) + 1L
    private var idBorrador = siguienteId

    // La corrutina observa las listas emitidas por el repositorio. Cada emisión crea una copia
    // del estado con esos gastos; collectAsState, en la ruta, hace que la UI lea la lista actual.
    init {
        viewModelScope.launch {
            repository.gastos.collect { gastos -> mutableState.update { it.copy(gastos = gastos) } }
        }
        // Con sublotes null (la app real) se leen de la fuente: una compra nueva aparece sin reabrir la pantalla.
        if (sublotes == null) viewModelScope.launch {
            repository.observarSublotesDisponibles().collect { lista -> mutableState.update { it.copy(sublotes = lista) } }
        }
    }

    // ============================================================
    // 3. EVENTOS DE LOS CAMPOS
    // ============================================================
    /**
     * Aplica los topes de escritura de ExpenseRules: concepto de 60 caracteres, descripción de 200
     * y valores solo con dígitos (hasta 8). Lo que no cabe no entra al borrador.
     *
     * Solo permite cambios en EDICION. update aplica la transformación recibida, la normaliza y elimina
     * los errores anteriores; los valores se comprobarán de nuevo al solicitar confirmación.
     *
     * @param cambio Función que recibe el borrador actual y devuelve una copia con los campos editados.
     */
    fun editar(cambio: (GastoFormulario) -> GastoFormulario) {
        if (uiState.value.resultado != ResultadoGasto.EDICION) return
        mutableState.update {
            it.copy(formulario = GastosValidation.normalizar(cambio(it.formulario)), errores = GastoErrores())
        }
    }

    /**
     * "¿Hubo gastos en el secado?" → Sí: borrador nuevo con la categoría "Secado" y el secado como destino. Si la
     * persona cambia la categoría, [GastosValidation.alinearConSecado] lo deja como gasto general.
     * No hace nada mientras se guarda otro gasto.
     */
    fun nuevoRegistroParaSecado(secadoId: Long) {
        if (uiState.value.resultado == ResultadoGasto.GUARDANDO) return
        nuevoRegistro()
        editar { it.copy(secadoId = secadoId, tipo = TipoGasto.SECADO) }
    }

    /**
     * "Registrar gasto" desde Gastos del sublote (Figma): borrador nuevo asociado SOLO a [sublote], con su monto por
     * escribir. Se asocia aunque la lista de sublotes disponibles todavía no haya llegado de Room (así nunca queda
     * general sin avisar); al guardar, la validación vuelve a comprobar que siga disponible y, si no, lo dice.
     * Un sublote agotado no admite gastos nuevos: devuelve false y no toca el borrador en curso.
     */
    fun nuevoRegistroParaSublote(sublote: Sublote): Boolean {
        if (uiState.value.resultado == ResultadoGasto.GUARDANDO || sublote.estaAgotado) return false
        nuevoRegistro()
        editar { it.copy(aplicaA = AplicaGasto.SUBLOTES, asignaciones = mapOf(sublote.id to "")) }
        return true
    }

    /** La selección se escribe en el mismo borrador que contiene los montos manuales. */
    fun alternarSublote(id: Long) {
        if (uiState.value.sublotes.none { it.id == id }) return
        editar { form ->
            form.copy(aplicaA = AplicaGasto.SUBLOTES, asignaciones =
                if (id in form.asignaciones) form.asignaciones - id
                else form.asignaciones + (id to ""))
        }
    }

    /** Ejemplos opcionales: nunca reemplazan gastos ni el borrador que está en curso. */
    fun cargarEjemplos() {
        if (uiState.value.resultado != ResultadoGasto.EDICION) return
        val demo = repository as? DemoGastosRepository ?: return
        demo.cargarEjemplos()
        mutableState.update { it.copy(gastos = demo.gastos.value, filtro = FiltroGasto.TODOS) }
        // Reservar un ID libre también si ya se había comenzado un borrador vacío.
        siguienteId = maxOf(siguienteId, (demo.gastos.value.maxOfOrNull { it.id } ?: 0L) + 1L)
        idBorrador = siguienteId
    }

    // ============================================================
    // 4. CAMBIO DEL FILTRO DEL LISTADO
    // ============================================================
    /**
     * Solo actualiza la selección visual. GastosUiState.visibles aplica el filtro y
     * totalPendiente sigue calculándose sobre todos los registros pendientes.
     *
     * @param filtro Pendientes, pagados o todos según la opción pulsada.
     */
    fun filtrar(filtro: FiltroGasto) { mutableState.update { it.copy(filtro = filtro) } }

    // ============================================================
    // 5. ACTUALIZACIÓN DE LA FUENTE DEMO
    // ============================================================
    /**
     * Relee la fuente demo observable; no simula una sincronización remota inexistente.
     *
     * Lee el valor actual del StateFlow del repositorio. No hace una petición de red
     * ni convierte la demostración en una base de datos permanente.
     */
    fun actualizar() { mutableState.update { it.copy(gastos = repository.gastos.value) } }

    // ============================================================
    // 6. VALIDACIÓN ANTES DE CONFIRMAR
    // ============================================================
    /**
     * Confirma disponibilidad y reparto antes de mostrar la hoja, sin guardar todavía.
     *
     * Se valida el mismo borrador que ve la pantalla. Con errores se mantiene EDICION y
     * se publican mensajes; sin errores se pasa a CONFIRMACION. Todavía no se llama a guardar.
     */
    fun solicitarConfirmacion() {
        if (uiState.value.resultado != ResultadoGasto.EDICION) return
        val estado = uiState.value
        // Las reglas están en GastosValidation; la pantalla no decide por sí sola si los datos son válidos.
        val errores = GastosValidation.validar(estado.formulario, estado.sublotes)
        mutableState.update { it.copy(errores = errores, resultado =
            if (errores.hayErrores) ResultadoGasto.EDICION else ResultadoGasto.CONFIRMACION) }
    }

    // ============================================================
    // 7. REGRESO AL FORMULARIO
    // ============================================================
    /**
     * Cambia únicamente la etapa del flujo y conserva los campos. Durante GUARDANDO
     * no permite salir de la operación, para no iniciar otro envío al mismo tiempo.
     */
    fun volverAEditar() {
        if (uiState.value.resultado != ResultadoGasto.GUARDANDO) {
            mutableState.update { it.copy(resultado = ResultadoGasto.EDICION) }
        }
    }

    // ============================================================
    // 8. GUARDADO, CORRUTINAS Y ERRORES
    // ============================================================
    /**
     * Bloquea el doble toque antes de lanzar la corrutina. El ID se mantiene al reintentar;
     * un error nunca pasa por EXITO. La cancelación de la sesión se propaga correctamente.
     *
     * El paso a GUARDANDO es inmediato, antes de lanzar la corrutina: un segundo toque
     * no encuentra una etapa aceptada para reenviar. viewModelScope liga el trabajo a la vida
     * del ViewModel; withContext(IO) ejecuta el repositorio fuera del hilo de interfaz.
     * La idempotencia del repositorio complementa este bloqueo usando el mismo ID al reintentar.
     */
    fun confirmar() {
        val estado = uiState.value
        if (estado.resultado !in listOf(ResultadoGasto.CONFIRMACION, ResultadoGasto.ERROR)) return
        mutableState.update { it.copy(resultado = ResultadoGasto.GUARDANDO) }
        viewModelScope.launch {
            try {
                val (gasto, reparto) = GastosValidation.convertir(estado.formulario, idBorrador, estado.sublotes)
                withContext(Dispatchers.IO) { repository.guardar(gasto, reparto) }
                // EXITO se publica después de terminar guardar. TODOS permite ver también un gasto recién pagado.
                mutableState.update { it.copy(resultado = ResultadoGasto.EXITO, filtro = FiltroGasto.TODOS) }
            // La cancelación del ciclo de vida se propaga. Las demás excepciones producen ERROR,
            // sin mostrar un éxito falso ni borrar el borrador que puede corregirse o reintentarse.
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (_: Exception) {
                mutableState.update { it.copy(resultado = ResultadoGasto.ERROR) }
            }
        }
    }

    // ============================================================
    // 9. NUEVO BORRADOR E IDENTIFICADOR LOCAL
    // ============================================================
    /**
     * Nuevo ID solo al descartar o terminar el borrador anterior. El listado permanece.
     *
     * El siguiente ID se elige con el contador y los IDs ya publicados en esta demostración.
     * Se reinician formulario, errores y resultado; copy conserva gastos, sublotes y filtro.
     * Este identificador local no sustituye una estrategia futura de IDs de base de datos.
     */
    fun nuevoRegistro() {
        if (uiState.value.resultado == ResultadoGasto.GUARDANDO) return
        siguienteId = maxOf(siguienteId, uiState.value.gastos.maxOfOrNull { it.id } ?: 0L) + 1
        idBorrador = siguienteId
        mutableState.update { it.copy(formulario = GastoFormulario(), errores = GastoErrores(), resultado = ResultadoGasto.EDICION) }
    }
}
