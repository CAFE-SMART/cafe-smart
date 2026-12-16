package com.cafesmart.app.ui.screens.sale

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.data.sale.ModoCliente
import com.cafesmart.app.ui.components.AppBottomSheet
import com.cafesmart.app.ui.components.MarcoPasoConPie
import com.cafesmart.app.ui.components.AppIcons
import com.cafesmart.app.ui.components.ContinueButton
import com.cafesmart.app.ui.screens.purchase.PendingMessage
import com.cafesmart.app.ui.components.OptionCard
import com.cafesmart.app.ui.screens.purchase.BuscadorPersonas
import com.cafesmart.app.ui.screens.purchase.NewProducerForm
import com.cafesmart.app.ui.screens.purchase.ProducerRow
import com.cafesmart.app.ui.screens.purchase.PurchaseBottomBar
import com.cafesmart.app.ui.screens.purchase.PurchaseHeader
import com.cafesmart.app.ui.screens.purchase.PURCHASE_STEPS
import com.cafesmart.app.ui.theme.AppTypography
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.ui.theme.ErrorText
import com.cafesmart.app.ui.theme.Spacing
import com.cafesmart.app.viewmodel.sale.CampoCliente
import com.cafesmart.app.viewmodel.sale.SaleUiState

// Buscador de los clientes: el Figma de Ventas dice "documento" en lugar de "cédula o NIT".
const val PLACEHOLDER_BUSQUEDA_CLIENTE = "Buscar por nombre o documento"

// Paso 1 de Ventas: ¿A quién le vendes?
// Vista (MVVM): no tiene logica. Recibe el estado del ViewModel ya listo (true/false y textos)
// y avisa cada accion con una lambda. Usa los mismos componentes que el paso 1 de Compras.
@Composable
fun SaleStep1Screen(
    estado: SaleUiState,
    onModoChange: (ModoCliente) -> Unit,
    onBusquedaChange: (String) -> Unit,
    onClienteClick: (Cliente) -> Unit,
    onBusquedaListaChange: (String) -> Unit,
    onCerrarLista: () -> Unit,
    onEditarCliente: (Cliente) -> Unit,
    onTipoEdicionChange: (TipoDocumento) -> Unit,
    onDocumentoEdicionChange: (String) -> Unit,
    onNombreEdicionChange: (String) -> Unit,
    onTelefonoEdicionChange: (String) -> Unit,
    onGuardarEdicion: () -> Unit,
    onCancelarEdicion: () -> Unit,
    onTipoDocumentoChange: (TipoDocumento) -> Unit,
    onDocumentoChange: (String) -> Unit,
    onNombreChange: (String) -> Unit,
    onTelefonoChange: (String) -> Unit,
    onContinuar: () -> Unit,
    onAceptarNuevo: () -> Unit,
    onCancelarNuevo: () -> Unit,
    onCerrarNuevo: () -> Unit,
    onSalirDeCampo: (CampoCliente) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onHistorial: (() -> Unit)? = null,
    onReintentarSublote: () -> Unit = {},
) {
    // Estado visual: si la hoja "Clientes" esta abierta
    var mostrarLista by rememberSaveable { mutableStateOf(false) }

    MarcoPasoConPie(
        modifier = modifier,
        contenido = {
            PurchaseHeader(
                paso = 1,
                pregunta = "¿A quién le vendes?",
                onBack = onBack,
                onHistorial = onHistorial,
                titulo = "Registro de venta",
                // Desde el detalle de un sublote la venta tiene 2 pasos; la venta normal, 3.
                pasos = if (estado.subloteDeInventarioId != null) 2 else PURCHASE_STEPS
            )

            Column(
                modifier = Modifier.padding(horizontal = Spacing.s20, vertical = Spacing.s16),
                verticalArrangement = Arrangement.spacedBy(Spacing.s12)
            ) {
                // Lo que va entre llaves al final solo se muestra cuando la tarjeta esta seleccionada.
                OptionCard(
                    title = "Cliente registrado",
                    description = "Elígelo de tu lista.",
                    icon = AppIcons.Search,
                    // El ViewModel dice si esta tarjeta esta seleccionada.
                    selected = estado.registradoSeleccionado,
                    // Avisa al ViewModel la opcion elegida.
                    onClick = { onModoChange(ModoCliente.REGISTRADO) }
                ) {
                    BuscadorPersonas(
                        busqueda = estado.busqueda,
                        titulo = estado.tituloLista,
                        mensajeListaVacia = estado.mensajeListaVacia,
                        hayMas = estado.hayMasClientes,
                        textoVerMas = "Ver más clientes",
                        onBusquedaChange = onBusquedaChange,
                        onVerMas = { mostrarLista = true },
                        placeholder = PLACEHOLDER_BUSQUEDA_CLIENTE
                    ) {
                        // forEach dibuja una fila por cada cliente.
                        estado.clientesEnPantalla.forEach { fila ->
                            ProducerRow(
                                nombre = fila.nombre,
                                documento = fila.documento,
                                elegido = fila.elegido,
                                // Avisa al ViewModel cual cliente se eligio.
                                onClick = { onClienteClick(fila.cliente) }
                            )
                        }
                    }
                }

                OptionCard(
                    title = "Sin registrar",
                    description = "Venta rápida, sin datos.",
                    icon = AppIcons.User,
                    selected = estado.sinRegistrarSeleccionado,
                    onClick = { onModoChange(ModoCliente.SIN_REGISTRAR) }
                )

                val abrirCliente = { onModoChange(ModoCliente.NUEVO) }
                OptionCard(
                    title = "Cliente nuevo",
                    description = estado.resumenNuevoCliente ?: "Guarda sus datos.",
                    icon = AppIcons.UserPlus,
                    selected = estado.nuevoSeleccionado,
                    onClick = abrirCliente
                ) {
                    // Si Room detecta un duplicado al continuar, el aviso queda junto a Editar datos.
                    if (estado.hojaNuevoCliente == null) {
                        estado.documentoError?.let { Text(it, style = AppTypography.caption.copy(color = ErrorText)) }
                    }
                    TextButton(onClick = abrirCliente) { Text("Editar datos", style = AppTypography.buttonLink) }
                }
            }
        },
        pie = {
            // Pie fijo abajo con el boton Continuar.
            PurchaseBottomBar {
                // Si no se pudo leer o guardar un cliente en Room (texto propuesto, falta confirmarlo con el equipo)
                estado.errorCliente?.let {
                    Text(
                        text = it,
                        style = AppTypography.caption.copy(color = ErrorText),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                PendingMessage(mensaje = estado.mensajePendientePaso1)
                if (estado.cargaSublote == com.cafesmart.app.viewmodel.sale.CargaSubloteVenta.ERROR) {
                    TextButton(onClick = onReintentarSublote) { Text("Reintentar consulta") }
                }
                ContinueButton(
                    text = "Continuar",
                    // El boton solo se activa cuando el ViewModel lo permite, y no mientras se guarda el cliente.
                    // En "Cliente nuevo" siempre esta activo: al pulsarlo con datos malos se marcan los campos.
                    enabled = estado.botonContinuarPaso1Activo && !estado.guardandoCliente,
                    onClick = onContinuar
                )
            }
        }
    )

    if (estado.hojaNuevoCliente != null) {
        AppBottomSheet(onDismiss = onCerrarNuevo, skipPartiallyExpanded = true) {
            NewProducerForm(
                titulo = "Cliente nuevo",
                textoGuardar = "Aceptar datos",
                guardarHabilitado = true,
                onGuardar = onAceptarNuevo,
                onCancelar = onCancelarNuevo,
                altoMinimoCancelar = 48.dp,
                esEmpresa = estado.esEmpresa,
                documento = estado.nuevoCliente.documento,
                nombre = estado.nuevoCliente.nombre,
                telefono = estado.nuevoCliente.telefono,
                documentoError = estado.documentoError,
                nombreError = estado.nombreError,
                telefonoError = estado.telefonoError,
                onTipoDocumentoChange = onTipoDocumentoChange,
                onDocumentoChange = onDocumentoChange,
                onNombreChange = onNombreChange,
                onTelefonoChange = onTelefonoChange,
                // Al salir de un campo, el ViewModel ya puede marcarlo en rojo si quedo mal.
                onDocumentoSalir = { onSalirDeCampo(CampoCliente.DOCUMENTO) },
                onNombreSalir = { onSalirDeCampo(CampoCliente.NOMBRE) },
                onTelefonoSalir = { onSalirDeCampo(CampoCliente.TELEFONO) }
            )
        }
    }

    if (mostrarLista) {
        ClientListSheet(
            estado = estado,
            onBusquedaChange = onBusquedaListaChange,
            // Al elegir un cliente se marca y la hoja se cierra
            onClienteClick = {
                onClienteClick(it)
                onCerrarLista()
                mostrarLista = false
            },
            onEditar = onEditarCliente,
            onTipoEdicionChange = onTipoEdicionChange,
            onDocumentoEdicionChange = onDocumentoEdicionChange,
            onNombreEdicionChange = onNombreEdicionChange,
            onTelefonoEdicionChange = onTelefonoEdicionChange,
            onGuardarEdicion = onGuardarEdicion,
            onCancelarEdicion = onCancelarEdicion,
            onCerrar = {
                onCerrarLista()
                mostrarLista = false
            }
        )
    }
}

// ---------------- Previews (con estados de ejemplo) ----------------

@Composable
// Preview comun que recibe un estado distinto en cada caso.
private fun Paso1Preview(estado: SaleUiState) {
    CafesmartTheme {
        SaleStep1Screen(
            estado = estado,
            onModoChange = {},
            onBusquedaChange = {},
            onClienteClick = {},
            onBusquedaListaChange = {},
            onCerrarLista = {},
            onEditarCliente = {},
            onTipoEdicionChange = {},
            onDocumentoEdicionChange = {},
            onNombreEdicionChange = {},
            onTelefonoEdicionChange = {},
            onGuardarEdicion = {},
            onCancelarEdicion = {},
            onTipoDocumentoChange = {},
            onDocumentoChange = {},
            onNombreChange = {},
            onTelefonoChange = {},
            onContinuar = {},
            onAceptarNuevo = {},
            onCancelarNuevo = {},
            onCerrarNuevo = {},
            onBack = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Paso1SinElegirPreview() {
    Paso1Preview(SaleUiState())
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Paso1RegistradoPreview() {
    Paso1Preview(SaleUiState(modo = ModoCliente.REGISTRADO))
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Paso1ClienteNuevoPreview() {
    Paso1Preview(SaleUiState(modo = ModoCliente.NUEVO))
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Paso1SinRegistrarPreview() {
    Paso1Preview(SaleUiState(modo = ModoCliente.SIN_REGISTRAR))
}
