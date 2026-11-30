package com.cafesmart.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.remember
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.data.purchase.NuevoProductor
import com.cafesmart.app.ui.components.BarraBusqueda
import com.cafesmart.app.ui.components.AccionDialogo
import com.cafesmart.app.ui.components.AppBottomSheet
import com.cafesmart.app.ui.components.DialogoCafeSmart
import com.cafesmart.app.ui.components.EstiloAccion
import com.cafesmart.app.ui.components.AppIcons
import com.cafesmart.app.ui.components.AvisoSuperior
import com.cafesmart.app.ui.components.EncabezadoPantalla
import com.cafesmart.app.ui.components.PieDeAccion
import com.cafesmart.app.ui.screens.purchase.NewProducerForm
import com.cafesmart.app.ui.theme.*
import com.cafesmart.app.viewmodel.contactos.ContactosUiState
import com.cafesmart.app.viewmodel.contactos.ContactosViewModel
import com.cafesmart.app.viewmodel.contactos.TipoContacto

// Propuesta basada en Figma; la edición y la sección de clientes requieren revisión del equipo.
@Composable
fun ContactosScreen(estado: ContactosUiState, vm: ContactosViewModel, onBack: () -> Unit) {
    val esCliente = estado.tipo == TipoContacto.CLIENTES
    val plural = if (esCliente) "clientes" else "productores"
    val singular = if (esCliente) "cliente" else "productor"
    // imePadding: con el teclado abierto (al buscar) la lista se acorta por encima de él y los resultados se pueden
    // ver y desplazar; sin esto quedaban tapados por el teclado.
    val hojaAbierta = estado.enEdicion != null || estado.creando
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(SurfaceScreen).imePadding()) {
        EncabezadoPantalla(titulo = "Clientes y productores", onBack = onBack)
        // La lista puede crecer con cada compra y venta: LazyColumn compone solo lo visible; cada contacto tiene su id
        // como clave, así una edición o un filtro no rehace las demás filas.
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = Spacing.s20, vertical = Spacing.s16),
            verticalArrangement = Arrangement.spacedBy(Spacing.s16),
        ) {
            item(key = "pestanas") {
                Row(Modifier.fillMaxWidth().background(SurfaceSoft, AppShapes.medium).padding(4.dp)) {
                    TipoContacto.entries.forEach { tipo ->
                        Box(
                            Modifier.weight(1f).heightIn(min = 48.dp)
                                .background(if (estado.tipo == tipo) SurfaceCard else SurfaceSoft, AppShapes.medium)
                                .selectable(selected = estado.tipo == tipo, role = Role.Tab, onClick = { vm.elegirTipo(tipo) }),
                            contentAlignment = Alignment.Center,
                        ) { Text(tipo.etiqueta, style = AppTypography.labelField) }
                    }
                }
            }
            if (esCliente && !estado.clientesDisponibles) {
                item(key = "no_disponible") {
                    Text("Los clientes aún no están disponibles.", style = AppTypography.bodyMd.copy(color = TextSecondary))
                }
            } else {
                item(key = "buscar") {
                    // La barra común de búsqueda (lupa, X y límite de caracteres) bajo la misma etiqueta de antes.
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                        Text("Buscar un contacto", style = AppTypography.labelField)
                        BarraBusqueda(
                            valor = estado.busqueda,
                            onValueChange = vm::buscar,
                            placeholder = "Nombre o documento",
                            onLimpiar = { vm.buscar("") }
                        )
                    }
                }
                when {
                    estado.cargando -> item(key = "cargando") { CircularProgressIndicator(color = Primary) }
                    estado.error != null && estado.delTipo.isEmpty() -> item(key = "error") {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s16)) {
                            Text(estado.error, style = AppTypography.bodyMd.copy(color = ErrorText))
                            TextButton(onClick = vm::cargar) { Text("Reintentar", style = AppTypography.buttonLink) }
                        }
                    }
                    else -> {
                        item(key = "cantidad") {
                            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s16)) {
                                Text("${estado.visibles.size} ${if (estado.visibles.size == 1) singular else plural}", style = AppTypography.labelField.copy(color = TextMuted))
                                if (estado.visibles.isEmpty()) Text(
                                    if (estado.delTipo.isEmpty()) "Aún no tienes $plural registrados." else "No se encontraron $plural.",
                                    style = AppTypography.bodyMd,
                                )
                            }
                        }
                        items(estado.visibles, key = { it.id }, contentType = { "contacto" }) { productor ->
                            FilaContacto(productor, onEditar = { vm.editar(productor) })
                        }
                    }
                }
            }
        }
        if ((!esCliente || estado.clientesDisponibles) && !estado.cargando && estado.error == null) {
            PieDeAccion("Agregar $singular", botonActivo = true, onBoton = vm::agregarProductor)
        }
    }
    // Éxito: se ve aquí, en la lista, después de cerrar la hoja.
    if (!hojaAbierta) AvisoSuperior(aviso = estado.aviso, onOculto = vm::ocultarAviso, modifier = Modifier.align(Alignment.TopCenter))
    }
    if (estado.enEdicion != null || estado.creando) {
        var confirmarDescarte by rememberSaveable { mutableStateOf(false) }
        val original = estado.enEdicion?.let {
            NuevoProductor(it.tipoDocumento, it.documento, it.nombre, it.telefono)
        } ?: NuevoProductor()
        val hayCambios = estado.datos != original
        val cerrar = {
            if (!estado.guardando && !estado.eliminando) {
                if (hayCambios) confirmarDescarte = true else vm.cancelarEdicion()
            }
        }
        val bloqueoCierre by rememberUpdatedState(hayCambios || estado.guardando || estado.eliminando)
        val cerrarActual by rememberUpdatedState(cerrar)
        AppBottomSheet(
            onDismiss = cerrar,
            skipPartiallyExpanded = true,
            confirmarOcultacion = {
                if (bloqueoCierre) {
                    cerrarActual()
                    false
                } else true
            },
        ) {
            Column {
                // Error al guardar o eliminar: dentro de la hoja, sin cerrarla, para reintentar con los datos escritos.
                if (estado.aviso != null) AvisoSuperior(
                    aviso = estado.aviso, onOculto = vm::ocultarAviso, bajoBarraDeEstado = false,
                    modifier = Modifier.padding(horizontal = Spacing.s20),
                )
                NewProducerForm(
                    titulo = if (estado.creando) "Agregar $singular" else "Modificar $singular",
                    esEmpresa = estado.datos.tipo == TipoDocumento.NIT,
                    documento = estado.datos.documento, nombre = estado.datos.nombre, telefono = estado.datos.telefono,
                    documentoError = estado.errores.documento, nombreError = estado.errores.nombre, telefonoError = estado.errores.telefono,
                    onTipoDocumentoChange = vm::cambiarTipoDocumento, onDocumentoChange = vm::cambiarDocumento,
                    onNombreChange = vm::cambiarNombre, onTelefonoChange = vm::cambiarTelefono,
                    textoGuardar = "Guardar $singular", guardarHabilitado = !estado.guardando,
                    onGuardar = vm::guardar, onCancelar = cerrar, cierreEnEncabezado = true,
                    accionesAdicionales = {
                        if (estado.enEdicion != null) {
                            TextButton(
                                onClick = vm::pedirEliminar, enabled = !estado.guardando,
                                modifier = Modifier.fillMaxWidth().testTag("contacto_eliminar"),
                            ) { Text("Eliminar $singular", color = ErrorText, style = AppTypography.labelField) }
                        }
                    },
                )
            }
        }
        // El mismo diálogo al cerrar la hoja o al pedir la otra pestaña con cambios sin guardar.
        val cambioDeTipo = estado.cambioDeTipoPendiente != null
        if (confirmarDescarte || cambioDeTipo) {
            val seguir = { confirmarDescarte = false; vm.seguirEditando() }
            DialogoCafeSmart(
                titulo = "¿Descartar cambios?",
                mensaje = "Perderás los cambios que no hayas guardado.",
                onDismiss = seguir,
                confirmar = AccionDialogo("Seguir editando", EstiloAccion.PRINCIPAL, seguir, tag = "contacto_seguir_editando"),
                descartar = AccionDialogo(
                    "Descartar", EstiloAccion.DESTRUCTIVA_TEXTO,
                    { confirmarDescarte = false; if (cambioDeTipo) vm.descartarYCambiarDeTipo() else vm.cancelarEdicion() },
                    tag = "contacto_descartar",
                ),
            )
        }
    }
    estado.porEliminar?.let { contacto ->
        DialogoCafeSmart(
            titulo = "¿Eliminar $singular?",
            detalle = contacto.nombre,
            mensaje = "Se eliminará de tus contactos. Esta acción no se puede deshacer.",
            onDismiss = vm::cancelarEliminar,
            confirmar = AccionDialogo(
                "Eliminar", EstiloAccion.DESTRUCTIVA, vm::confirmarEliminar,
                habilitada = !estado.eliminando, tag = "contacto_eliminar_confirmar",
            ),
            descartar = AccionDialogo(
                "Cancelar", EstiloAccion.SECUNDARIA, vm::cancelarEliminar,
                habilitada = !estado.eliminando, tag = "contacto_eliminar_cancelar",
            ),
        )
    }
    estado.avisoEliminar?.let { aviso ->
        DialogoCafeSmart(
            titulo = "No se puede eliminar",
            mensaje = aviso,
            onDismiss = vm::ocultarAvisoEliminar,
            confirmar = AccionDialogo("Entendido", EstiloAccion.PRINCIPAL, vm::ocultarAvisoEliminar, tag = "contacto_entendido"),
        )
    }
}

@Composable
private fun FilaContacto(productor: com.cafesmart.app.data.model.Productor, onEditar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(SurfaceCard, AppShapes.medium)
            .border(BorderStroke(1.dp, BorderDefault), AppShapes.medium)
            .clickable(role = Role.Button, onClickLabel = "Editar ${productor.nombre}", onClick = onEditar)
            .padding(Spacing.s16),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s12), verticalAlignment = Alignment.CenterVertically,
    ) {
        val iniciales = remember(productor.nombre) {
            productor.nombre.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull() }.joinToString("").uppercase()
        }
        Box(Modifier.size(44.dp).background(SurfaceSelected, CircleShape), contentAlignment = Alignment.Center) {
            Text(iniciales, style = AppTypography.labelField.copy(color = Primary))
        }
        Column(Modifier.weight(1f)) {
            Text(productor.nombre, style = AppTypography.labelField)
            Text("${if (productor.tipoDocumento == TipoDocumento.NIT) "NIT" else "Cédula"} ${productor.documento}", style = AppTypography.helper.copy(color = TextMuted))
            if (productor.telefono.isNotBlank()) Text(productor.telefono, style = AppTypography.helper.copy(color = TextMuted))
        }
        Icon(AppIcons.ChevronRight, contentDescription = null, tint = TextMuted)
    }
}
