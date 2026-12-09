package com.cafesmart.app.viewmodel.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cafesmart.app.data.inventario.AjusteSubloteRepository
import com.cafesmart.app.data.inventario.InventoryRepository
import com.cafesmart.app.data.inventario.PesoAjusteInvalidoException
import com.cafesmart.app.data.inventario.SolicitudAjuste
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.SubloteConLote
import com.cafesmart.app.viewmodel.purchase.formatoFecha
import com.cafesmart.app.viewmodel.purchase.formatoKg
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

/**
 * Estado de "Inventario · Ajustar peso y humedad" (Figma "Ajustar sublote"). Los textos ya vienen listos.
 * - [peso] va con punto decimal ("115.5", lo que deja limpiarPeso); [humedad] con coma ("12,5").
 * - Un error de campo aparece cuando ya se escribió algo inválido, o en el peso vacío tras tocar "Guardar".
 * - [puedeGuardar]: sin errores y con el peso escrito (RF-G-32: si no, el botón queda deshabilitado).
 * - [guardado]: el ajuste ya está en Room; la pantalla cierra y el detalle se actualiza solo.
 */
data class AjusteSubloteUiState(
    val cargando: Boolean = true,
    val noEncontrado: Boolean = false,
    val codigo: String = "",
    val calidad: String = "",
    val calidadTipo: Calidad = Calidad.REGULAR,
    val descripcion: String = "",
    val disponibleKg: Double = 0.0,
    val ayudaPeso: String = "",
    val peso: String = "",
    val humedad: String = "",
    val factor: String = "",
    val motivo: String = "",
    val errorPeso: String? = null,
    val errorHumedad: String? = null,
    val errorFactor: String? = null,
    val mermaKg: String? = null,
    val mermaPorcentaje: String? = null,
    val mermaDescripcion: String = "",
    // Tipo de ajuste (ampliación de reglas, ver data/model/CostoMerma.kt): pérdida física o corrección de registro.
    val esCorreccion: Boolean = false,
    val pagoCorregido: Boolean = false,
    val mermaTitulo: String = "Merma de este ajuste",
    val mermaValor: String? = null,   // "$ 100.000": kg que bajan × costo efectivo por kg antes del ajuste
    val mermaNota: String? = null,    // qué pasa con ese costo
    val puedeGuardar: Boolean = false,
    val guardando: Boolean = false,
    val guardado: Boolean = false,
    val errorGeneral: String? = null,
)

class AjusteSubloteViewModel(
    private val inventario: InventoryRepository,
    private val ajustes: AjusteSubloteRepository,
    batchId: String,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AjusteSubloteUiState())
    val uiState: StateFlow<AjusteSubloteUiState> = _uiState

    private val subloteId = batchId.toLongOrNull()
    private var item: SubloteConLote? = null
    private var leido = false
    private var peso = ""
    private var humedad = ""
    private var factor = ""
    private var motivo = ""
    private var esCorreccion = false
    private var pagoCorregido = false
    private var intentoGuardar = false
    private var guardando = false
    private var guardado = false
    private var errorGeneral: String? = null

    init {
        if (subloteId == null) {
            _uiState.value = AjusteSubloteUiState(cargando = false, noEncontrado = true)
        } else {
            viewModelScope.launch {
                inventario.observarSublote(subloteId).collect {
                    leido = true
                    item = it
                    publicar()
                }
            }
        }
    }

    fun cambiarPeso(texto: String) { peso = texto; errorGeneral = null; publicar() }
    fun cambiarHumedad(texto: String) { humedad = limpiarHumedad(texto); errorGeneral = null; publicar() }
    fun cambiarFactor(texto: String) { factor = limpiarFactor(texto); errorGeneral = null; publicar() }
    fun cambiarMotivo(texto: String) { motivo = limpiarMotivo(texto); publicar() }

    /** false = pérdida física (merma); true = corrección de registro (el peso estaba mal anotado). */
    fun elegirCorreccion(correccion: Boolean) { esCorreccion = correccion; if (!correccion) pagoCorregido = false; publicar() }

    /** Solo en una corrección: true si lo pagado también se corrigió (esos kg nunca se pagaron). */
    fun elegirPagoCorregido(corregido: Boolean) { pagoCorregido = esCorreccion && corregido; publicar() }

    private fun tipo() = tipoAjuste(esCorreccion, pagoCorregido)

    fun guardar() {
        val actual = item ?: return
        if (guardando || guardado) return
        intentoGuardar = true
        val disponible = actual.sublote.pesoDisponibleKg
        if (!formularioValido(disponible)) { publicar(); return }
        guardando = true
        errorGeneral = null
        publicar()
        viewModelScope.launch {
            try {
                ajustes.registrar(
                    SolicitudAjuste(
                        subloteId = actual.sublote.id,
                        pesoNuevoKg = peso.toDouble(),
                        humedadPorcentaje = humedadANumero(humedad),
                        factorRendimiento = factor.toIntOrNull(),
                        motivo = motivo,
                        tipo = tipo(),
                    ),
                )
                guardado = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: PesoAjusteInvalidoException) {
                // Otra operación bajó el peso mientras se escribía: se vuelve a mostrar el error del campo con el disponible actual.
                errorGeneral = "El peso no puede ser mayor a ${formatoKg(e.disponibleKg)}."
            } catch (e: Exception) {
                errorGeneral = "No pudimos guardar el ajuste. Intenta de nuevo."
            } finally {
                guardando = false
                publicar()
            }
        }
    }

    private fun formularioValido(disponible: Double) =
        errorPesoAjuste(peso, disponible, exigir = true) == null &&
            errorHumedadAjuste(humedad) == null &&
            errorFactorAjuste(factor) == null

    private fun publicar() {
        if (!leido) return
        val actual = item
        if (actual == null) {
            _uiState.value = AjusteSubloteUiState(cargando = false, noEncontrado = true)
            return
        }
        val s = actual.sublote
        val disponible = s.pesoDisponibleKg
        val errorPeso = errorPesoAjuste(peso, disponible, exigir = intentoGuardar)
        val errorHumedad = errorHumedadAjuste(humedad)
        val errorFactor = errorFactorAjuste(factor)
        val nuevo = peso.toDoubleOrNull()
        val hayMerma = nuevo != null && errorPeso == null
        val bajaKg = if (hayMerma) mermaDelAjusteKg(disponible, nuevo!!) else 0.0
        val texto = textoCostoAjuste(tipo(), bajaKg, s.costoKg, s.costoEfectivoKg, redondearKgAjuste(disponible - bajaKg))
        _uiState.value = AjusteSubloteUiState(
            cargando = false,
            codigo = "Sublote #${s.id}",
            calidad = actual.calidad.etiqueta,
            calidadTipo = actual.calidad,
            descripcion = "Café ${actual.tipoCafe.etiqueta.lowercase()} · ${formatoKg(disponible)} disponibles · " +
                (if (s.compraId != null) "Comprado el " else "Ingresado el ") + formatoFecha(s.fechaIngreso),
            disponibleKg = disponible,
            ayudaPeso = ayudaPesoAjuste(disponible),
            peso = peso,
            humedad = humedad,
            factor = factor,
            motivo = motivo,
            errorPeso = errorPeso ?: errorGeneral?.takeIf { it.startsWith("El peso") },
            errorHumedad = errorHumedad,
            errorFactor = errorFactor,
            mermaKg = if (hayMerma) formatoKg(mermaDelAjusteKg(disponible, nuevo!!)) else null,
            mermaPorcentaje = if (hayMerma) porcentaje(mermaDelAjustePorcentaje(disponible, nuevo!!)) else null,
            mermaDescripcion = "Lo que bajó frente al peso anterior (${formatoKg(disponible)}).",
            esCorreccion = esCorreccion,
            pagoCorregido = pagoCorregido,
            mermaTitulo = texto.titulo,
            mermaValor = if (hayMerma) texto.valor else null,
            mermaNota = if (hayMerma) texto.nota else null,
            puedeGuardar = !guardando && !guardado && formularioValido(disponible),
            guardando = guardando,
            guardado = guardado,
            errorGeneral = errorGeneral?.takeUnless { it.startsWith("El peso") },
        )
    }

    // 4.1666 -> "4,2 %"
    private fun porcentaje(valor: Double) = String.format(Locale.US, "%.1f", valor).replace('.', ',') + " %"
}
