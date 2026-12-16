# Ventas · Paso 1 · Cliente nuevo en hoja inferior (diagnóstico y plan)

**Estado actual** · La rama `feat/ventas-registro-cliente-consistencia` avanzó de `a6d573d` a `57a8e08` por avance directo. Se implementó la opción A. El [informe de pruebas](03-implementacion-y-pruebas.md) distingue las verificaciones realizadas de los criterios pendientes.

El diagnóstico y la matriz que siguen describen el punto de partida y el plan original. Al cancelar una edición se recupera la selección previa, incluido el resumen ya aceptado. Al cancelar una primera alta sin selección, la pantalla vuelve a su estado inicial.

- **Decisión preliminar de Amelia:** opción A con el botón «Aceptar datos» (13 de diciembre). Todavía no es una aprobación del equipo.
- **Pendiente:** coordinar con la responsable de Ventas y la aprobación del equipo.

## 1. Comportamiento antes del cambio

| Tema | Ventas (antes) | Compras (referencia, no cambia) |
|---|---|---|
| Pantalla | `SaleStep1Screen.kt`: «Cliente nuevo» es una `OptionCard` con `CamposPersona` dentro | `PurchaseStep1Screen.kt`: abre `AppBottomSheet` con `NewProducerForm` |
| Campos | `CamposPersona` (en `ui/screens/purchase/NewProducerForm.kt`) | El mismo `CamposPersona` |
| Validación | Cada campo al salir de él (`salirDeCampoCliente`, PR #64) y todos al pulsar Continuar | Al pulsar «Guardar productor» |
| Guardado en Room | `SaleViewModel.continuarPaso1()` al pulsar **Continuar** (`guardarCliente`; si el documento está repetido, recarga la lista); luego modo REGISTRADO y cliente elegido | `guardarNuevoProductor()` al pulsar «Guardar productor» |
| Cancelar | No existe | `cancelarNuevoProductor()` borra los datos; deslizar la hoja la cierra y los conserva |
| Borrador | `BorradorVenta` guarda modo, clienteId y nuevoCliente | Borrador de compra |

## 2. Opción A: comportamiento

1. Tocar «Cliente nuevo» elige el modo NUEVO y abre la hoja inferior.
2. En la hoja: Tipo de documento, Número de documento, Nombre y Celular (opcional), con las mismas ayudas, límites y mensajes de hoy.
3. «Aceptar datos»:
   - Si hay errores, marca todos los campos y la hoja sigue abierta.
   - Si todo está bien, cierra la hoja.
   - **No guarda en Room.**
4. La tarjeta «Cliente nuevo» queda marcada con el nombre y el documento, y ofrece «Editar datos» para reabrir la hoja.
5. Continuar llama a `continuarPaso1()` sin cambios: guarda en Room, evita duplicados como hoy y pasa al paso 2.
6. «Cancelar» borra los datos de la hoja, la cierra y quita el modo NUEVO. No crea cliente ni venta y no mueve inventario ni dinero.
7. Deslizar la hoja la cierra y conserva lo escrito, como en Compras. Si se pulsa Continuar con datos incompletos, se marcan los errores y se reabre la hoja.

**Texto implementado** · «Aceptar datos» refleja que el registro definitivo se realiza al continuar. La revisión del equipo queda pendiente.

## 3. Plan original de implementación (opción A)

| Archivo | Cambio | Riesgo |
|---|---|---|
| `viewmodel/sale/SaleUiState.kt` | Un campo nuevo `hojaNuevoClienteAbierta: Boolean = false`. El resumen se calcula a partir de `nuevoCliente`; no se guarda un estado «aceptado» | Bajo |
| `viewmodel/sale/SaleViewModel.kt` | `elegirModo(NUEVO)` abre la hoja. Nuevas `aceptarNuevoCliente()` (marca los 3 campos como visitados y cierra solo si `puedeContinuarPaso1`), `cancelarNuevoCliente()` y `cerrarHojaNuevoCliente()`. **`continuarPaso1()` no cambia** | Medio (archivo compartido con Katherine) |
| `ui/screens/sale/SaleStep1Screen.kt` | La tarjeta muestra el resumen y «Editar datos»; `AppBottomSheet` con `NewProducerForm(titulo = "Cliente nuevo", textoGuardar = "Aceptar datos", …)` | Bajo |
| `ui/screens/sale/SaleFlow.kt` | Conectar las 3 acciones nuevas | Bajo |
| `ui/screens/purchase/NewProducerForm.kt` | Solo si se mantiene la validación al salir de cada campo: 3 callbacks opcionales `onDocumentoSalir`, `onNombreSalir` y `onTelefonoSalir` con valor por defecto `null`, que se pasan a `CamposPersona`. Productor nuevo no cambia | Bajo |
| `BorradorVenta.kt` | **Sin cambios.** La hoja no se guarda en el borrador; al recuperar, el modo NUEVO con datos muestra el resumen | Ninguno |

**Componentes que se reutilizan:** `AppBottomSheet`, `NewProducerForm`, `CamposPersona`, `OptionCard`, `PurchaseBottomBar` y las reglas `errorDocumentoNuevo`, `errorNombreNuevo`, `errorTelefonoNuevo` y `puedeContinuarPaso1`.

**Pruebas nuevas:**
- Unitarias, en `app/src/test/.../sale/HojaClienteNuevoTest.kt`:
  - Abrir, aceptar con errores, aceptar válido y cancelar.
  - Aceptar no llama a `guardarCliente`, y Continuar sí lo llama una sola vez.
  - Un documento repetido no se duplica.
  - Cancelar no deja cliente.
- Instrumentada, en `androidTest/.../sale/HojaClienteNuevoUiTest.kt`: la hoja abre, los errores se ven y la hoja cierra.
- Regresión: las pruebas actuales de `sale/` (`ClienteViewModelTest`, `DobleToqueClienteVentasTest`, `DocumentoInvalidoVentasTest`, `RecuperarVentaTest`, etc.) deben pasar sin cambios.

## 4. Coordinación con Katherine (revisado el 13 de diciembre)

- La rama `origin/fix/venta-paso2-precio` sigue con 2 commits **sin integrar en `origin/main`**:
  - `fde9101`: al recuperar una venta, se descartan los sublotes agotados.
  - `32e7ca1`: distingue la bodega vacía del tipo sin existencias.
- El PR #66 de esa rama ya está fusionado; estos commits son posteriores y no tienen PR abierto. Último commit: 9 de diciembre.
- **Archivos compartidos:** `SaleUiState.kt` y `SaleViewModel.kt`. Además, ella toca `BorradorVenta.kt`, `CafeViewModelTest.kt` y `RecuperarVentaTest.kt`, que este plan no toca.
- **Posibles conflictos:**
  - Textuales y menores. Ella cambia la recuperación del borrador (`SaleViewModel` alrededor de la línea 114 y `SaleUiState` alrededor de la 191).
  - Este plan toca el bloque del cliente (`SaleUiState` líneas 36 a 46 y 126 a 173; `SaleViewModel` líneas 224 a 264).
  - No hay conflicto de lógica: los cambios de ella son del paso 2.
- **Reutilizable:** nada directamente; son temas distintos.
- **Orden recomendado:**
  1. Katherine abre el PR de sus 2 commits y se fusiona.
  2. Esta rama se actualiza desde `origin/main` y se implementa.
  3. Se corre la regresión de `sale/`.
- Comprobación en memoria (`git merge-tree`): su rama se aplica limpia sobre `main`. No se fusionó ni se modificó ninguna rama de otra persona.

## 5. Figma

En la página Flujos, sección «Ventas / Paso 1 / Cliente nuevo - Consistencia UX» (4517:1808):
https://www.figma.com/design/ctpnGACTdN2Oyubg76KG5r/Cafe-Smart?node-id=4517-1808

Estados de la sección:
- Antes.
- Hoja abierta vacía.
- Hoja con errores.
- Formulario válido.
- Cliente nuevo elegido (todavía sin guardar).
- Versión de 320 dp.
- Notas.

No se dibujan teclados. No se tocaron el original ni «Flujos - respaldo».

## 6. Casos de prueba (IDs de la especificación; solo en el Xiaomi, después de implementar)

| ID | Caso (especificación) | Cómo se verifica | Esperado |
|---|---|---|---|
| VEN-UX-01 | Abrir ventana Cliente nuevo | Tocar la tarjeta | Hoja con título «Cliente nuevo» y campos vacíos |
| VEN-UX-02 | Seleccionar Cédula | Elegir Cédula | Ayuda «Solo números: de 6 a 10.» y nombre «Solo letras.» |
| VEN-UX-03 | Seleccionar NIT | Elegir NIT | Ayuda «Solo números: 9 o 10.» y «Nombre de la empresa» |
| VEN-UX-04 | Validar documento | Cédula de 5 números; NIT de 8 | «La cédula debe tener entre 6 y 10 números.» / «El NIT debe tener 9 o 10 números.»; la hoja sigue abierta |
| VEN-UX-05 | Validar nombre | Vacío o con números (cédula) | «Escribe el nombre del cliente.» u otro mensaje actual; la hoja sigue abierta |
| VEN-UX-06 | Registrar celular opcional | Vacío; luego mal escrito | Vacío es válido; mal escrito: «El celular debe tener 10 números y empezar por 3.» |
| VEN-UX-07 | Aceptar datos válidos | «Aceptar datos» | La hoja se cierra; la tarjeta muestra nombre y documento; **no hay cliente nuevo en Room todavía** |
| VEN-UX-08 | Impedir duplicados | Documento ya registrado | Aviso actual («ya está registrado»); no se crea otro cliente |
| VEN-UX-09 | Cancelar el formulario | «Cancelar» con datos escritos | Sin cliente, venta ni cambios en inventario o finanzas; modo sin elegir |
| VEN-UX-10 | Seleccionar el cliente registrado | Tras aceptar y continuar, volver al paso 1 | El cliente queda como registrado y elegido |
| VEN-UX-11 | Continuar al paso 2 | Continuar tras aceptar | Se guarda una sola vez y se abre el paso 2 |
| VEN-UX-12 | Teclado abierto | Escribir en cada campo | El campo activo, su etiqueta y su error quedan visibles; la hoja se desplaza |
| VEN-UX-13 | Pantallas pequeñas | 320 dp y letra grande | Sin cortes ni solapes; botones de al menos 48 dp |
| VEN-UX-14 | TalkBack | Recorrer la hoja | Título, campos, ayudas, errores y botones en orden. Lo confirma una persona con el lector, no las pruebas de semántica |
| VEN-UX-15 | Persistencia en Room | Contar clientes antes y después | +1 solo al pulsar Continuar; 0 al aceptar o cancelar |
| VEN-UX-16 | Regresión de Productor nuevo | Compras paso 1 | Hoja, textos y guardado iguales |
| VEN-UX-17 | Cliente existente | «Cliente registrado» y buscar | Sin cambios |
| VEN-UX-18 | Venta sin cliente | «Sin registrar» | Sin cambios |
| VEN-UX-19 | Recuperar borrador | Salir con datos aceptados y volver | Modo NUEVO con el resumen y los datos |
| VEN-UX-20 | Flujo completo de Ventas | Pasos 1 a 3 con cliente nuevo, en Cooperativa y Compraventa | Venta registrada con ese cliente; inventario y finanzas correctos |

**Diferencias con la versión anterior de este plan:**
- Ahora se usan los IDs y nombres de la especificación.
- Los casos de mensajes concretos (cédula, NIT y celular) quedaron dentro de 04, 05 y 06.
- Se agregaron 15 (Room), 16 (Productor nuevo) y 20 (flujo completo), que faltaban.
