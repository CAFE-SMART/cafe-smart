# Registro de cliente nuevo en Ventas

La referencia es [main en 57a8e08](https://github.com/CAFE-SMART/cafe-smart/commit/57a8e0891ac1f8e246c40701cd08f012ad5d1cb5), con el [PR de Compras #68](https://github.com/CAFE-SMART/cafe-smart/pull/68) integrado. La tarjeta de Cliente nuevo alojaba los campos entre las opciones del paso 1 y el pie fijo. La [captura anterior](02-indice-evidencias.md) permite ver cómo quedaba el formulario en el Xiaomi.

## Implementación

- `SaleStep1Screen.kt` abre `AppBottomSheet` completamente expandida. Reutiliza `NewProducerForm`, `CamposPersona`, `OptionCard`, los estilos y el pie del flujo. La tarjeta muestra el resumen y permite editarlo.
- `NewProducerForm.kt` reenvía las salidas de foco ya admitidas por los campos. La altura mínima del botón Cancelar se configura en Ventas. Compras mantiene sus valores predeterminados y su acción Guardar productor.
- `SaleUiState.kt` representa la hoja abierta y la selección anterior. Calcula el resumen con los datos válidos y el formato de documento existente.
- `SaleViewModel.kt` abre, valida, recupera la selección al cancelar y conserva el texto al deslizar. Si se intenta continuar con un formulario incompleto se reabre la hoja. `SaleFlow.kt` conecta las acciones. El cuerpo de `continuarPaso1` sigue intacto. Solo ese método guarda el cliente. La venta requiere confirmación en otro paso.
- `HojaClienteNuevoTest.kt` comprueba la transición de estados y el guardado. `HojaClienteNuevoUiTest.kt` usa las pantallas de Compose y una base Room temporal. `ClienteNuevoValidacionUiTest.kt` monta la hoja en vez de la tarjeta anterior y prueba Aceptar datos. Se mantiene cobertura de Continuar con errores.

No cambian las reglas de validación, el formato del borrador, las tablas ni Firebase. La configuración local de QA es independiente. No se creó ninguna cuenta remota.

## Comparación con Figma

Se consultaron los estados de la [propuesta 4517:1808](https://www.figma.com/design/ctpnGACTdN2Oyubg76KG5r/Cafe-Smart?node-id=4517-1808). En Android la hoja y Productor nuevo comparten el indicador, el fondo oscurecido, las esquinas, los controles, las ayudas y la disposición de las acciones. Se conserva el indicador centrado de Compras, aunque el prototipo lo dibuja a la izquierda. El ejemplo del nombre es «Pepito Pérez», el texto vigente del formulario común. Se mantienen las medidas de Material y los márgenes del sistema en lugar de fijar la altura del prototipo. No se editó Figma.

## Verificación

La comparación de lint se hizo con el código de referencia extraído en otra carpeta y la misma variante QA. Las tareas fueron `testDebugUnitTest`, `assembleDebug`, `assembleDebugAndroidTest` y `lintDebug`. Para reproducir las pruebas físicas, usar un paquete debug aislado con su configuración local, instalar ambos APK y dirigir AndroidJUnitRunner al Xiaomi. La opción de capturas está desactivada por defecto.

La primera ejecución física obtuvo 27/31. Dos casos pedían una acción IME que el campo no define, uno esperaba un mensaje distinto al texto vigente y otro detectó 40 dp en Cancelar. Se corrigieron las pruebas para cerrar el teclado real y comprobar el mensaje existente. Se aplicó un mínimo de 48 dp a Cancelar en Ventas y se añadió una prueba de reapertura con datos incompletos.

La segunda ejecución obtuvo 30/32. Los dos recorridos llegaron al paso 2 y fallaron al buscar la confirmación. La prueba final selecciona el sublote desde la interfaz, escribe el precio, desplaza la lista hasta Continuar, comprueba que el botón esté visible y habilitado y activa su acción semántica. Además, la inspección visual detectó que Editar datos heredaba texto blanco. Se corrigió con el estilo existente `buttonLink`.

### Resultado final

- **1.745 pruebas unitarias aprobadas** en 130 archivos de resultados, incluidas 9 nuevas. Sin fallos, errores ni omisiones.
- **32 pruebas instrumentadas aprobadas** en el Xiaomi. Son 7 de la hoja, 5 de validación previa, 7 de persistencia de ventas y 13 de regresión del paso 2 de Compras. La captura anterior y la comprobación física adicional de 320 dp se cuentan aparte.
- Ambos APK de depuración compilaron. El paquete QA `com.cafesmart.app.qa.ventasux4517` está separado de la aplicación instalada. El acceso al flujo en la prueba es directo, sin registro ni inicio de sesión de Firebase.
- El análisis de lint devuelve dos errores preexistentes de sangría en NavAjustes.kt (53) y NavSecado.kt (66), y 44 advertencias. La comparación por severidad, regla, archivo y mensaje no encontró diferencias con la referencia. Un intento intermedio de lint falló al analizar el archivo en edición y se repitió con el código estable.

| VEN-UX | Verificación y alcance |
|---|---|
| 01 | Cliente nuevo abre la misma hoja que Compras. La tarjeta ya no contiene campos. |
| 02 | Cédula inicial, ayuda, cambio desde NIT y validación al perder el foco. |
| 03 | NIT cambia el nombre a Nombre de la empresa y valida la longitud. |
| 04 | Documento vacío, cédula de cinco dígitos y NIT de ocho. Los errores mantienen la hoja abierta. |
| 05 | Nombre vacío y corrección en el formulario. |
| 06 | Celular vacío válido y número incompleto rechazado con la ayuda vigente. |
| 07 | Aceptar muestra nombre y documento. Room sigue sin clientes ni ventas nuevas. |
| 08 | Documento ya existente mantiene la hoja abierta y no duplica el cliente. |
| 09 | Cancelar no registra cliente ni venta. Las pruebas de estado cubren una selección anterior y la edición del resumen. |
| 10 | Resumen visible al aceptar y cliente registrado con el identificador de Room al continuar. La comprobación del identificador se hizo en el estado del paso 2. |
| 11 | Continuar abre ¿Qué café vendes? en ambos perfiles. La hoja incompleta se reabre con errores. |
| 12 | Los tres campos reciben foco durante la escritura. La captura muestra el nombre, la ayuda y el teclado real. La evidencia visual no cubre todas las combinaciones de campo y error con teclado. |
| 13 | En el Xiaomi se verificó w320dp, h711dp, densidad 610 y letra 1,3. Se completó el formulario con desplazamiento y se comprobaron botones de al menos 48 dp. Se restauraron densidad 520 y escala 1,1. |
| 14 | Semántica de tres campos editables y acciones de Cédula, NIT, Aceptar y Cancelar. En el recorrido manual en Xiaomi, la usuaria confirmó que TalkBack leyó todo. No se registró por separado la permanencia del foco ni se grabó el audio. |
| 15 | La base en memoria muestra cero clientes al aceptar y uno al continuar. El identificador queda asociado a la venta confirmada. |
| 16 | En Productor nuevo se conservaron la hoja, el botón Guardar productor y la inserción en Room. También se ejecutó la regresión de Compras paso 2. |
| 17 | Se eligió un cliente de la lista y se restauró tras cancelar. La búsqueda se cubre en la suite unitaria. |
| 18 | Sin registrar avanza con cliente nulo. |
| 19 | Recuperación unitaria del resumen aceptado al recrear el ViewModel con el mismo almacén. No se simuló la muerte del proceso en el teléfono. |
| 20 | Para cada perfil sintético se guardó y leyó el negocio en Room, se recorrieron los pasos 1 a 3 y se confirmó una venta de 10 kg a $17.000/kg. Se comprobó una venta vinculada, $170.000 recibidos y saldo de 0 kg. No se auditó el informe financiero completo. |

### Evidencias y límites

Las [capturas locales](02-indice-evidencias.md) corresponden a datos sintéticos. El sublote usa una fecha fija de prueba, de ahí la antigüedad elevada en el paso 2. Las dos capturas del paso 3 muestran la parte superior del resumen desplazable. La verificación del valor total se hizo en Room.

## Integración

`fde9101` y `32e7ca1` de `fix/venta-paso2-precio` no son ancestros de la base revisada. Tratan recuperación de sublotes y mensajes del paso 2. La simulación de tres vías sobre SaleUiState y SaleViewModel no encontró conflictos de texto. Tampoco hubo conflicto en SaleUiState con la rama adicional de usabilidad del paso 2. No se incorporó ninguna de estas ramas. Las pruebas sobre ramas combinadas quedan fuera de este resultado y deberán repetirse si se mueve la base antes de integrar.
