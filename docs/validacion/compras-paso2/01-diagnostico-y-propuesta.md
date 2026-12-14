# Compras · Paso 2 · Propuesta de mejora UX (versión para aprobación)

- **Responsable:** Amelia.
- **Fecha:** 12 de diciembre de 2026.
- **Rama:** `feat/compras-paso2-usabilidad`, desde `origin/main` a6d573d (PR #67), en la copia aparte `cs-compras-paso2`. Sin commits. La carpeta principal, `main` y los 4 stashes no se tocaron.
- **Estado:** propuesta final en Figma, **pendiente de aprobación del equipo**. No hay cambios en el código de la app.

## 1. Propuesta en Figma

- **Frame principal:** https://www.figma.com/design/ctpnGACTdN2Oyubg76KG5r/Cafe-Smart?node-id=4499-1900
- **Sección completa** (`Compras / Paso 2 / Mejora UX - Amelia`, página Flujos): https://www.figma.com/design/ctpnGACTdN2Oyubg76KG5r/Cafe-Smart?node-id=4499-1808

| Fila | Frames (id) |
|---|---|
| 390 dp | Antes (copia del original) 4499:1809 · Inicial 4499:1900 · Seleccionado 4499:1995 · Incompleto y error 4499:2097 · Completado 4499:2196 |
| 320 dp | Antes 4503:1998 · Inicial 4503:1808 · Incompleto y error 4503:1901 · Completado 4499:2297 |
| Vistas de pantalla | Primera vista 390×844 antes 4503:2092 / después 4503:2193 · Teclado peso 390 4503:2298 · Teclado precio 390 4503:2447 · Teclado peso 320 4503:2594 · Teclado precio 320 4503:2736 |

Los frames son duplicados del original: conservan sus colores, la letra Inter, los radios y el Auto Layout. Las ayudas usan el estilo `helper` del archivo. No se crearon ni modificaron componentes compartidos.

### Lo que no se tocó (verificado con lecturas)
- **Flujos - respaldo** (`4006:6`): leída tres veces a lo largo del trabajo. Siempre 60 nodos de primer nivel y 4.657 en total, y ninguno de la propuesta.
- **Original `250:2`** (sección Compras): 390 × 979, 89 nodos, sin asteriscos, separación de la tarjeta en 20, Peso y Precio lado a lado.
- El paso 2 es **una sola pantalla para Cooperativa y Compraventa**, en el código y en Figma; la propuesta la mantiene así.

## 2. Evidencia de la encuesta (10 de diciembre de 2026)

**Fuente:** Zite, base `cafesmart`, tabla `Respuestas`. Solo lectura, sin cambiar registros. Las respuestas V4 están en el campo JSON "Respuestas V3". Las columnas "Comprension Compras", "Funcion Compra", "Q5"… están vacías en V4. El texto de las preguntas sale de `PREGUNTAS_V4` en `apps/caf-smart-evaluaci-n/src/lib/encuesta.ts`.

### Procedencia de las 13 respuestas
| Control | Resultado |
|---|---|
| Registros en la tabla | 13 (participaciones 11 a 23). Las 1 a 10 no existen o están borradas. |
| Versión y commit | Las 13 son `v4-8p` con el commit de Android `abc2793`. |
| Marcadas como prueba | 0 |
| Origen | Las 13 por la API pública de la encuesta (`public_api`), sin usuario de Zite. |
| Fecha | 10 dic 2026, de 15:45:11 a 15:57:08 (12 minutos). Ninguna editada después. |
| Duplicados | 13 tokens distintos, 13 identificadores distintos y 13 respuestas distintas (huella md5). |

**11 frente a 13:** la tabla tiene 13 registros válidos y no hay motivo para excluir 2.
- El panel de la encuesta no oculta respuestas reales. Solo excluye las de prueba (hay 0) y pagina de 20 en 20.
- Las respuestas llegaron así (hora de Colombia): la 11.ª a las 10:53:09, la 12.ª a las 10:54:41 y la 13.ª a las 10:57:08. **Si la vista se consultó entre las 10:53 y las 10:54, mostraba 11**: es la explicación más probable.
- La otra posibilidad es un filtro en la vista de Zite, cuya configuración no se puede leer con las herramientas disponibles.
- No se puede descartar que una persona respondiera dos veces desde navegadores distintos: la encuesta es anónima.
- Se cuentan las 13.

### Resultados de Compras (n = 13)
| Pregunta V4 (captura del paso 2 de Compras) | Resultado |
|---|---|
| p3 · Los textos de ayuda permiten comprender qué ingresar en «Registrar compra» | Completamente 5 (38,5 %) · En gran medida 4 (30,8 %) · Moderadamente 4 (30,8 %) |
| p4 · Facilidad para entender cómo corregir el error | Muy fácil 6 (46,2 %) · Fácil 4 (30,8 %) · Ni fácil ni difícil 3 (23,1 %) |
| p8 · Compras como módulo por mejorar | 2 (15,4 %). Más elegidos: Inicio 3 e Interfaz general 3. |

- Las 2 personas que marcaron Compras respondieron "Moderadamente" en p3 y no dejaron comentario.
- Comentarios generales que apoyan simplificar (no nombran Compras): "Un poco más simple para los cafeteros" y "Algunas interfaces te llena de mucha información en una sola interfaz".

### Lectura para esta propuesta
- 5 de 13 comprendieron **completamente** los textos de ayuda, 4 **en gran medida** y 4 **moderadamente**.
- **8 de 13 (61,5 %) no reportaron una comprensión completa.** Eso no significa que no entendieran: todos reportaron al menos comprensión moderada. Indica margen para aclarar, sobre todo en Tipo de café y Calidad, que hoy no tienen ninguna ayuda.
- **2 de 13 (15,4 %)** señalaron Compras como módulo por mejorar.
- La corrección de errores salió mejor (10 de 13 la vieron fácil o muy fácil). Por eso se conservan los mensajes de error en rojo bajo el campo y solo se aclaran los avisos de lo que falta.
- La muestra es pequeña (13) y de un solo grupo. Sirve como señal, no como medida definitiva.

## 3. Problemas que resuelve

| # | Problema | Heurística de Nielsen |
|---|---|---|
| P1 | Tipo de café y Calidad no tienen explicación. | Relación con el mundo real; reconocimiento antes que memoria. |
| P2 | En la app, Continuar queda al final del desplazamiento (`pie` vacío). En Figma y en los pasos 1 y 3 está fijo. | Consistencia y estándares. |
| P3 | La opción elegida se nota solo por el color. | Accesibilidad (WCAG 1.4.1). |
| P4 | TalkBack no anuncia los grupos de opciones. | Accesibilidad. |
| P5 | Peso y Precio lado a lado: las ayudas se parten en 3 líneas. | Diseño minimalista. |
| P6 | Con el formulario vacío salen dos avisos a la vez. | Diseño minimalista. |
| P7 | "Elige la calidad del café que te interesa" suena a venta. | Relación con el mundo real. |
| P8 | El aviso de peso vacío repetía la ayuda del campo. | Diseño minimalista. |

## 4. Resumen de mejoras

| # | Mejora | Por qué |
|---|---|---|
| M1 | Ayuda bajo **Tipo de café** y bajo **Calidad**. | Responde a p3 de la encuesta; se elige sin pedir ayuda. |
| M2 | Definición de **Verde** y **Seco** al elegirlos. Pasilla y Trillado, sin texto (pendiente). | Explica la opción sin llenar la pantalla. |
| M3 | **Asterisco** en los 4 campos obligatorios y la leyenda «* Obligatorio» a la derecha de «Café 1» (en lugar de la nota general). | Identifica cada campo y explica el símbolo sin sumar altura. |
| M4 | **Chulo** en la opción elegida. | La selección no depende solo del color. |
| M5 | **Peso y Precio uno debajo del otro**. | Ayudas en una línea (dos a 320 dp), campos más anchos. |
| M6 | **Continuar fijo abajo** con los totales. | La acción principal siempre a la vista. |
| M7 | Con el **teclado abierto se ocultan los totales**; al cerrarlo vuelven. | Más espacio para el campo que se escribe. |
| M8 | **Avisos** que dicen lo que falta (ver §6). | Sin repetir las ayudas. |
| M9 | **TalkBack**: grupos de opciones, "obligatorio" en cada campo y "Café 1" como encabezado. | Lectura correcta del estado. |

Sin cambios en: categorías (Verde, Seco, Pasilla, Trillado), calidades (Buena, Regular, Mala) y sus criterios, kg y COP, subtotal automático, límites, base de datos, sublotes, inventario y navegación.

## 5. Validación visual

### Capturas (locales en `capturas/`, no van al repo; índice para Drive en `02-indice-evidencias.md`)
| Archivo | Qué muestra |
|---|---|
| `comparacion-390-completado.png` | Antes y después completados, a 390, en el mismo lienzo |
| `comparacion-320-completado.png` | Lo mismo a 320 |
| `comparacion-390x844-primera-vista.png` | Lo que se ve sin desplazar, las dos a 390×844 |
| `estados/390-*.png`, `estados/320-*.png` | Antes, inicial, error y completado en los dos anchos |
| `vistas/*-teclado-*.png` | Teclado abierto escribiendo peso y precio en 390×844 y 320×568 |
| `figma-seccion-completa.png` | Toda la sección de Figma |
| `app-antes-vacio-parte-1.png`, `-parte-2.png` | La app real antes (Xiaomi, 8 dic) |

### Altura (medida en Figma, 390×844)
| | Antes | Primera versión | Final |
|---|---|---|---|
| Alto del frame (estado inicial) | 979 | 1.211 | **1.168** |
| Contenido desplazable | 822 | 1.024 | **981** (+159 frente al original) |
| Campos visibles sin desplazar | Los 4 | Tipo y Calidad | Tipo y Calidad |

Se recortaron 43 px: quitando la nota general (los asteriscos la reemplazan) y bajando la separación interna de la tarjeta de 20 a 16, que es la misma que usa la app (`Spacing.s16`). Para recortar más habría que cambiar textos ya decididos o volver a poner Peso y Precio lado a lado, cosa que se descartó.

**Conclusión:** en 390×844 hay que desplazar una vez para llegar a Peso y Precio. Continuar sigue a la vista y ningún campo queda tapado. Frente a la **app de hoy** el cambio es mejor, porque allí también había que desplazar y además Continuar quedaba escondido.

### Teclado abierto (simulación; totales ocultos)
| Vista | Zona visible | Campo con foco (y ayuda) | ¿Tapado? |
|---|---|---|---|
| 390×844 · peso | 424 px | 345–393 (ayuda hasta 416) | No |
| 390×844 · precio | 454 px | 375–423 (ayuda hasta 446) | No |
| 320×568 · peso | 183 px | 89–137 (ayuda hasta 175) | No |
| 320×568 · precio | 229 px | 150–198 (ayuda hasta 221) | No |

Al ocultar los totales, la zona visible gana entre 30 y 58 px. El teclado se simuló con un alto aproximado (291 dp a 390 de ancho, 240 dp a 320). **Falta confirmarlo en el dispositivo** (CP-10).

## 6. Textos

| Lugar | Texto | Estado |
|---|---|---|
| Ayuda de Tipo de café | Selecciona el tipo de café que estás comprando. | Decidido por Amelia, falta el equipo |
| Verde | Verde: café que aún requiere secado. | Ídem |
| Seco | Seco: café que ya pasó por el proceso de secado. | Ídem |
| Pasilla / Trillado | Sin descripción | **Pendiente del equipo** |
| Ayuda de Calidad | Elige la calidad del café según la clasificación de tu negocio. | Ídem |
| Aviso con la tarjeta vacía | Completa los campos obligatorios para continuar. | Ídem |
| Aviso de tipo | Selecciona el tipo de café. | Ídem |
| Aviso de calidad | Elige la calidad del café. | Ídem |
| Aviso de peso vacío | Ingresa el peso del café en kg. | Ídem |
| Peso fuera de rango | Escribe un peso entre 1 y 99.999 kg. | Ya existe (`MENSAJE_PESO`), sin cambio |
| Marca de obligatorio | `*` al final de cada título; TalkBack dice "obligatorio" | Decisión preliminar de Amelia |
| Leyenda | * Obligatorio | Decisión preliminar de Amelia |

## 7. Plan definitivo de implementación (después de la aprobación)

Solo archivos de Compras, más un parámetro opcional en un componente compartido. Sin dependencias nuevas.

1. **`viewmodel/purchase/TextosPaso2.kt`** (nuevo, puro): `AYUDA_TIPO_CAFE`, `AYUDA_CALIDAD`, `DESCRIPCION_TIPO: Map<TipoCafe, String>` (solo VERDE y SECO) y los cuatro avisos de §6.
2. **`viewmodel/purchase/PurchaseRules.kt` · `loQueFaltaEnCafe`**:
   - tarjeta sin ningún dato → aviso de tarjeta vacía;
   - sin tipo → "Selecciona el tipo de café.";
   - sin calidad → "Elige la calidad del café.";
   - peso vacío → "Ingresa el peso del café en kg."; fuera de rango → `MENSAJE_PESO`;
   - precio: sin cambio (`MENSAJE_PRECIO`).
   - `mensajeAgregarCafe`: solo cuando la tarjeta ya tiene algún dato.
3. **`ui/screens/purchase/PurchaseStep2Screen.kt`**:
   - Mover `BloqueDeTotales` y el aviso de capacidad al `pie` de `MarcoPasoConPie` (como los pasos 1 y 3).
   - Leer si el teclado está abierto con `WindowInsets.isImeVisible`. Si lo está, mostrar solo el aviso y Continuar; al cerrarse, vuelven los totales (`AnimatedVisibility`).
   - Títulos con ` *` y `semantics { contentDescription = "Tipo de café, obligatorio" }`; leyenda «* Obligatorio» en la fila de «Café N» (TalkBack la lee una vez).
   - Ayudas con `AppTypography.helper`, y la línea de descripción del tipo elegido.
   - Peso y Precio en una `Column`; se conserva `testTag("compra_precio_N")`.
   - `selectableGroup()` en los grupos, `Role.RadioButton` en cada opción, `heading()` en "Café N".
   - Chulo en `SelectorCalidad` (es local).
   - Separación de la tarjeta: se queda en `Spacing.s16`.
4. **`ui/components/ChoiceButton.kt`** (compartido): parámetro opcional `conMarca: Boolean = false`. Solo el paso 2 lo enciende. Las otras pantallas que lo usan (`NewProducerForm`, `AjusteSubloteScreen`, `SecadoStep5Screen`) no cambian; se comprueba en CP-16.
5. **`README.md`**: fila del archivo de pruebas nuevo y total corregido.
6. **No se tocan:** ViewModel (salvo lo que lea de las reglas), Room, navegación, autenticación ni otros módulos.

## 8. Plan de pruebas

### Unitarias (nuevo `app/src/test/.../viewmodel/purchase/Paso2MensajesTest.kt`)
- Tarjeta vacía → aviso de tarjeta vacía. Solo tipo vacío → "Selecciona el tipo de café.". Calidad vacía → "Elige la calidad del café.".
- Peso vacío → "Ingresa el peso del café en kg.". 0,5 → rango. 1 y 99.999 → válido. 100.000 → rango.
- Varias tarjetas: el aviso lleva "Café 2: …".
- `mensajeAgregarCafe`: null con la tarjeta vacía; aparece con datos a medias.
- `DESCRIPCION_TIPO` tiene Verde y Seco y no tiene Pasilla ni Trillado.
- Sin cambios en `crearSublote` y los totales (25 kg × $ 14.000 = $ 350.000).

### Instrumentadas (emulador; no corren en CI)
| ID | Caso | Resultado esperado |
|---|---|---|
| CP-01 | Abrir el paso 2 | Carga con el aviso de tarjeta vacía. |
| CP-02 | Ayuda de Tipo | Visible. |
| CP-03 | Ayuda de Calidad | Visible. |
| CP-04 | Elegir tipo | Seleccionado, con chulo y descripción si es Verde o Seco. |
| CP-05 | Elegir calidad | Seleccionada, con chulo. |
| CP-06 | Continuar sin datos | Desactivado, con el aviso. |
| CP-07 | Datos completos | Continuar lleva al paso 3. |
| CP-08 | Ir al paso 1 y volver | Los datos se conservan. |
| CP-09 | Cambiar selección | Solo queda la nueva. |
| CP-10 | 320 dp, letra 1,3 y teclado | Sin cortes; el campo con foco visible; los totales se ocultan con el teclado y vuelven al cerrarlo. Manual con capturas. |
| CP-11 | Confirmar la compra | Se guarda con los mismos totales. |
| CP-12 | Inventario | Aparece el sublote con sus kg y costo. |
| CP-13 | Dos cafés | "Editar" conserva los datos de cada uno. |
| CP-14 | Regresión | `./gradlew testDebugUnitTest assembleDebug`, más `PrecioCompraErrorUiTest` y `BuscadorPersonasLimpiarUiTest`. |
| CP-16 | Otras pantallas con `ChoiceButton` | Nuevo productor, Ajuste de sublote y Secado paso 5 se ven igual que antes, sin chulo. Capturas antes y después. |
| CP-15 | TalkBack | "Tipo de café, obligatorio"; "Verde, botón de opción, seleccionado". Manual. |

Dispositivos: emulador Pixel 9 Pro y Xiaomi Android 16. Las cuentas de Cooperativa y Compraventa deben ver la misma pantalla.

### Prueba con usuarios (pendiente)
Cronometrar el paso 2 antes y después, contar toques y errores, preguntar qué entienden por "Tipo de café" y "Calidad", y pedir una nota de facilidad de 1 a 5. No hay participantes ni resultados todavía.

## 9. Estado de las decisiones

Amelia tomó decisiones **preliminares** el 12 de diciembre. **No equivalen a la aprobación del equipo**; la implementación empieza solo cuando Amelia confirme esa aprobación.

| # | Tema | Decisión preliminar |
|---|---|---|
| 1 | Diseño de Figma | Se conserva (frame 4499:1900 y sus estados). |
| 2 | Ayudas de Tipo de café y Calidad | Se conservan los textos de §6. |
| 3 | Pasilla y Trillado | Sin definición hasta que el equipo confirme su significado en el negocio. |
| 4 | Campos obligatorios | Asterisco y leyenda «* Obligatorio». |
| 5 | Altura | Se acepta desplazar para llegar a Peso y Precio. |
| 6 | Teclado | Ocultar los totales mientras está abierto y mostrarlos al cerrarlo. |
| 7 | Chulo | Parámetro opcional `conMarca` en `ChoiceButton`, apagado por defecto. |
| 8 | Reglas | Sin cambios en reglas, validaciones, cálculos ni Room. |
| 9 | Capturas | Fuera del repo; se guardan en Drive (ver `02-indice-evidencias.md`). |
| 10 | Encuesta | Se cuentan las 13 respuestas (ver §2). |

**Sigue abierto:** el significado de Pasilla y Trillado.

## 10. Optimización final

Después de implementar se redujeron espacios, alturas y el pie fijo, sin cambiar funciones ni textos de ayuda. Detalle, medidas reales y frames nuevos de Figma en `03-implementacion.md` §8. La justificación de la encuesta no cambia: se cuentan 13 respuestas y la diferencia con 11 sigue explicada en §2.

El 13 de diciembre se completaron Cooperativa y la regresión de componentes compartidos, se auditó el commit `e2486e5` y se aclaró la cifra de lint (ver `03-implementacion.md` §9 y §10). Amelia confirmó TalkBack real en el Xiaomi. En Figma se respetó que ya no haya teclados dibujados.
