# Compras · Paso 2 · Implementación y validación

Fecha: 12 de diciembre de 2026. Rama `feat/compras-paso2-usabilidad`, sobre `origin/main` (a6d573d). Sin commit.

## 1. Autorización

- **Amelia autorizó implementar** la propuesta el 12 de diciembre de 2026.
- **No hay evidencia de una aprobación colectiva del equipo.** Este documento no la registra. Falta pedirla antes de abrir el PR.
- Sigue abierto: el significado de Pasilla y Trillado. La pantalla no les muestra descripción.

## 2. Diseño

Se implementó el diseño de Figma de la sección `4499:1808` (frame `4499:1900` y sus estados), descrito en `01-diagnostico-y-propuesta.md`. No se tocaron la pantalla original ni «Flujos - respaldo».

## 3. Implementación

| Archivo | Cambio |
|---|---|
| `viewmodel/purchase/TextosPaso2.kt` (nuevo) | Ayudas, leyenda, avisos y descripciones de Verde y Seco en un solo lugar. |
| `viewmodel/purchase/PurchaseRules.kt` | `loQueFaltaEnCafe` da un aviso para la tarjeta vacía y uno por cada campo que falta. `mensajeAgregarCafe` no se muestra con la tarjeta vacía. |
| `viewmodel/purchase/PurchaseViewModel.kt` | `CafeEnPantalla.descripcionTipo`. |
| `ui/screens/purchase/PurchaseStep2Screen.kt` | Ayudas, asteriscos y «* Obligatorio». Botones de opción con chulo. Peso y Precio uno debajo del otro. Continuar fijo abajo. Totales ocultos mientras el teclado está abierto. El campo con foco se desplaza para que su ayuda o error queden visibles. |
| `ui/components/ChoiceButton.kt` (compartido) | Parámetro `conMarca`, **apagado por defecto**. Las otras pantallas no cambian. |
| `ui/components/AppTextField.kt` (compartido) | Parámetro `obligatorio`, **apagado por defecto**. Añade « *» al título y «obligatorio» para TalkBack. Cambio extra, no previsto en el plan. |

**Sin cambios:** reglas de negocio, límites (peso de 1 a 99.999 kg, precio de $ 1.000 a $ 100.000), cálculos, Room, Firebase y autenticación.

La misma pantalla sirve para Cooperativa y Compraventa.

### Corrección hallada en el Xiaomi

Con el teclado abierto, el error bajo el campo de peso quedaba tapado por el pie. Se añadió `VisibleAlEscribir`, que desplaza la pantalla para mostrar el bloque completo (título, campo y ayuda o error) cuando el teclado se abre o aparece un error. Capturas 03 (antes) y 05 (después).

## 4. Pruebas

| Tipo | Archivo | Pruebas |
|---|---|---|
| Unitaria (nueva) | `test/.../purchase/Paso2MensajesTest.kt` | 10 |
| Unitaria (nueva) | `test/.../purchase/Paso2NavegacionTest.kt` | 4 |
| Unitaria (ajustada) | `test/.../purchase/PurchaseRulesTest.kt` | 26. Se actualizaron los textos y se mantienen todas las comprobaciones. |
| Instrumentada (nueva) | `androidTest/.../ui/screens/purchase/Paso2UsabilidadUiTest.kt` | 7 |
| Instrumentada (nueva) | `androidTest/.../ui/components/ChoiceButtonMarcaUiTest.kt` | 2 |

No se eliminó ni se debilitó ninguna prueba.

## 5. Resultados reales

### Compilación y pruebas unitarias

| Comando | Línea base (`main`) | Con los cambios |
|---|---|---|
| `testDebugUnitTest` | 1.713 pruebas, 0 fallas | Ver §5.1 |
| `assembleDebug` | Correcto | Ver §5.1 |
| `lintDebug` | Falla por 2 errores que ya estaban en `NavAjustes.kt:53` y `NavSecado.kt:66` | Ver §5.1 |

#### 5.1 Última corrida

Comando: `./gradlew testDebugUnitTest assembleDebug lintDebug --continue`, con la corrección del teclado incluida (12 dic, 20:47).

- **testDebugUnitTest:** 1.727 pruebas en 127 archivos de resultados, 0 fallas, 0 errores, 0 omitidas. Son 14 más que la línea base.
- **assembleDebug:** correcto (`app-debug.apk`, 22,6 MB).
- **lintDebug:** `FAILED`, por los mismos 2 errores de la línea base (`SuspiciousIndentation` en `NavAjustes.kt` y `NavSecado.kt`). No hay avisos nuevos en los archivos cambiados. Aparecen 2 avisos nuevos en `gradle/libs.versions.toml` (`AndroidGradlePluginVersion` y `GradleDependency`). Ese archivo no se modificó: los avisos dependen de las versiones publicadas en internet el día de la corrida.

### Instrumentadas

El paquete QA aislado es `com.cafesmart.app.qa.compraspaso2`. Se usó para no desinstalar otras apps. Se corrieron con `adb shell am instrument` estas clases: `Paso2UsabilidadUiTest`, `ChoiceButtonMarcaUiTest`, `PrecioCompraErrorUiTest` y `BuscadorPersonasLimpiarUiTest`.

| Dispositivo | Resultado |
|---|---|
| Xiaomi 24090RA29G, Android 16 (antes de la corrección del teclado) | `OK (11 tests)` |
| Xiaomi 24090RA29G, Android 16 (con la corrección) | `OK (11 tests)` |
| Emulador Pixel 9 Pro (con la corrección) | `OK (11 tests)`. La prueba del teclado corrió; no se omitió. |

`connectedDebugAndroidTest` no se usó porque desinstala las apps del dispositivo. Por decisión de Amelia, la validación manual se hizo solo en el celular.

### Validación manual en el Xiaomi

Se hizo con el servidor local de autenticación (Auth Emulator) y cuentas sintéticas:
- `qacooppaso2@example.invalid` (Cooperativa).
- `qacvpaso2@example.invalid` (Compraventa).

No se usaron cuentas reales ni datos de producción.

| ID | Caso | Resultado |
|---|---|---|
| CP-01 a 03 | Carga, ayudas y aviso de tarjeta vacía | Correcto (captura 01) |
| CP-04, 05 | Chulo en Verde y Buena; descripción de Verde | Correcto (02) |
| CP-06 | Continuar desactivado con aviso | Correcto (01, 02) |
| CP-08 | Salir de la compra y volver conserva el borrador | Correcto (04) |
| CP-10 | Teclado: totales ocultos y campo con su error visible | Correcto tras la corrección (05, 06). Totales de vuelta al cerrar (07) |
| CP-07, 11 | Cooperativa: 125 kg × $ 14.000 = $ 1.750.000, confirmada | Correcto |
| CP-12 | Inventario de Cooperativa: Verde 125 kg, 1 sublote | Correcto (08) |
| CP-13 | Compraventa con dos cafés; «Editar» en el Café 2 conserva sus datos | Correcto (09, 11) |
| CP-11, 12 | Compraventa: Seco 40,7 kg × $ 20.000 y Pasilla 10 kg × $ 8.000 = $ 894.000; dos sublotes | Correcto (10) |
| CP-16 | Productor nuevo: «Cédula» seleccionada sin chulo | Correcto (12) |
| Aislamiento | Cada cuenta ve solo su inventario (125 kg y 50,7 kg) | Correcto |

## 6. Evidencias

Las capturas están en `capturas/implementacion/` (copia local) y no van al repositorio. Su índice para Drive está en `02-indice-evidencias.md`.

En el Xiaomi, el teclado sugirió el correo personal de la dueña del teléfono. No se usó, y esa captura se borró.

## 7. Pendiente

- **Aprobación del equipo** antes del PR.
- Significado de Pasilla y Trillado.
- **TalkBack con lector real (CP-15):** solo está cubierto por la prueba de semántica; falta la prueba manual.
- CP-16 en Ajuste de sublote y Secado paso 5: cubierto por `ChoiceButtonMarcaUiTest` (valor por defecto); falta revisarlo a mano.
- Prueba con usuarios (tiempos, toques y errores).
- Subir las capturas a Drive.
- Commit, push y PR: esperan la autorización de Amelia.

## 8. Optimización final (12 de diciembre)

Ajuste visual sin rediseño: menos alto y menos desplazamiento, con las mismas funciones, reglas, límites y cálculos.

### Cambios

| Zona | Antes | Después |
|---|---|---|
| Contenido | Margen vertical 16 dp | 12 dp |
| Tarjeta del café | Relleno 16, separación 16 | Relleno superior 12, separación 12 |
| Resumen del café | Título, detalle y subtotal en un bloque | Título con Editar y Quitar; detalle; «Subtotal: $ 187.500» en su línea. El `$` y los `kg` no se separan de la cifra (espacio duro) |
| Calidad | 88 dp fijos, ícono en círculo de 36 | Mínimo 72 dp, contenido centrado, círculo de 32 (ícono 18) |
| Peso y Precio | Campos de 56 dp, separación 16 | Campos de 48 dp (`compact`), separación 12 |
| Agregar otro café | 52 dp | 48 dp |
| Fecha | «Hoy, 12 de diciembre de 2026» | «Hoy, 12 dic. 2026». TalkBack lee la fecha larga; el paso 3 la sigue mostrando larga |
| Pie fijo | Relleno 16 arriba y 28 abajo, separación 12 | Relleno 12 y 12, separación 8 |

Componentes compartidos: `TarjetaFecha` recibe el parámetro opcional `descripcionFecha` (por defecto `null`, sin cambio para Secado). `ChoiceButton` y `AppTextField` no cambiaron en esta fase.

Textos de ayuda sin cambios, por decisión:
- Peso: se mantiene «Entre 1 y 99.999 kg. Decimales con coma: 12,5». Es el texto aprobado y dice cómo se escriben los decimales; la versión «De 1 a 99.999 kg. Ejemplo: 12,5» no lo explica.
- Precio: «Entre $ 1.000 y $ 100.000.» (igual).
- Calidad: «Elige la calidad del café según la clasificación de tu negocio.» (igual; no se inventan criterios).
- Pasilla y Trillado siguen sin descripción.

### Medidas reales

`Paso2AlturaUiTest` (nueva, instrumentada) dibuja el paso 2 con datos fijos y mide en dp. Se corrió en el Xiaomi antes y después del cambio. Datos: café 1 Verde, Buena, 12,5 kg × $ 15.000; café 2 Trillado, Mala, 8 kg × $ 9.000.

| Caso | Pie fijo | Desplazamiento | Contenido |
|---|---|---|---|
| 1 café vacío, 390×844, letra 1,0 | 178 → 158 (−20) | 243 → 176 (−67) | 767 → 720 |
| 2 cafés, 390×844, letra 1,0 | 152 → 132 (−20) | 334 → 289 (−46) | 885 → 859 |
| 1 café vacío, 320×568, letra 1,3 | 209 → 190 (−19) | 699 → 619 (−80) | 906 → 847 |
| 2 cafés, 320×568, letra 1,3 | 160 → 140 (−20) | 849 → 716 (−133) | 1.106 → 993 |

Lo visible al abrir no cambió: a 390 dp siguen a la vista Tipo, Calidad y el campo Peso (con 1 café). El resumen del café 1 crece de 80 a 100 dp a 390 dp porque el subtotal va en su propia línea. Medidas completas en `medidas-antes.txt` y `medidas-despues.txt` (carpeta local de QA).

### Figma

En la sección «Compras / Paso 2 / Mejora UX propuesta» se agregaron:
- «Optimización final · 1 café» (4513:1808), con el mismo estado que «Formulario válido»: 1.163 → 1.072 px de alto.
- «Optimización final · 2 cafés» (4514:1808), con el resumen compacto del café 1.
- «Comparación · medidas reales» (4515:1808), con la tabla de arriba.

No se tocaron la pantalla original, «Flujos - respaldo» ni propuestas de otras personas.

### Resultados

- Pruebas unitarias: **1.731, 0 fallas, 0 errores, 0 omitidas** (128 archivos de resultados). Nueva: `FechaCortaTest` (4).
- `assembleDebug`: correcto (APK de 22,6 MB).
- `lintDebug`: **falla** por los 2 errores que ya estaban (`SuspiciousIndentation` en `NavAjustes.kt:53` y `NavSecado.kt:66`). 46 issues en total (2 errores y 44 advertencias), igual que la corrida anterior. Dos de las advertencias son de versiones en `libs.versions.toml` y dependen de la red. Ninguna está en los archivos cambiados. Esos archivos no se tocaron.
- Instrumentadas, **solo en el Xiaomi**: `OK (15 tests)` (`Paso2UsabilidadUiTest`, `ChoiceButtonMarcaUiTest`, `Paso2AlturaUiTest`, `PrecioCompraErrorUiTest`, `BuscadorPersonasLimpiarUiTest`).
- Manual en el Xiaomi (Compraventa, cuenta QA): dos cafés con resumen nuevo; peso 0 con teclado abierto → totales ocultos y error visible; corregido a 8 → totales de vuelta (20,5 kg, $ 259.500); paso 3 con datos y fecha larga; compra confirmada; Inventario pasa de 50,7 a 71,2 kg.

### Sin validar

- **TalkBack real:** no se hizo. La prueba de semántica no lo reemplaza.
- **Regresión a mano** de Ajuste de sublote y Secado paso 5: solo cubierta por los valores por defecto y `ChoiceButtonMarcaUiTest`.
- Flujo Cooperativa con la versión optimizada (se probó con la versión anterior).
