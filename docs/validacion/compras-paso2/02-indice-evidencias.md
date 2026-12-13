# Compras · Paso 2 · Índice de evidencias para Google Drive

Las capturas **no se suben al repositorio**. Se guardan en la copia local `docs/validacion/compras-paso2/capturas/` y se suben a Google Drive. En el repo solo queda este índice.

**Carpeta sugerida en Drive:** `Café Smart / Evidencias / Compras paso 2 / 2026-12-12`. Conserva las subcarpetas `estados/` y `vistas/`.

La huella es el inicio del SHA-256 del archivo. Sirve para comprobar que lo que está en Drive es lo mismo que se revisó.

| Archivo | Qué muestra | Tamaño | Huella |
|---|---|---|---|
| `comparacion-390-completado.png` | Antes y después completados, a 390 dp | 117 KB | c6a2f9768968 |
| `comparacion-320-completado.png` | Antes y después completados, a 320 dp | 114 KB | 80e2dfbda668 |
| `comparacion-390x844-primera-vista.png` | Lo que se ve sin desplazar, antes y después, en 390×844 | 82 KB | efde57c59cf6 |
| `estados/390-antes-original.png` | Copia del original, a 390 | 48 KB | f791fc27f1db |
| `estados/390-inicial.png` | Propuesta: formulario vacío, 390 | 60 KB | b55f3880ff7a |
| `estados/390-error.png` | Propuesta: incompleto y con error de peso, 390 | 63 KB | d7c1dbea9bf1 |
| `estados/390-completado.png` | Propuesta: formulario válido, 390 | 64 KB | 55ed36137a40 |
| `estados/320-antes-original.png` | Copia del original, a 320 | 47 KB | fc8dba566c7d |
| `estados/320-inicial.png` | Propuesta: formulario vacío, 320 | 61 KB | 65f3fdffe3f9 |
| `estados/320-error.png` | Propuesta: incompleto y con error, 320 | 62 KB | 155683aff035 |
| `estados/320-completado.png` | Propuesta: formulario válido, 320 | 62 KB | 374d13168ed2 |
| `vistas/390x844-antes-primera-vista.png` | Primera vista del original | 39 KB | 2a7e18ca6056 |
| `vistas/390x844-despues-primera-vista.png` | Primera vista de la propuesta | 42 KB | 8ad219aaf210 |
| `vistas/390x844-teclado-peso.png` | Teclado abierto escribiendo el peso, 390×844 | 36 KB | c98aa852d6ff |
| `vistas/390x844-teclado-precio.png` | Teclado abierto escribiendo el precio, 390×844 | 34 KB | 336246746f49 |
| `vistas/320x568-teclado-peso.png` | Teclado abierto escribiendo el peso, 320×568 | 20 KB | 731d48d07b11 |
| `vistas/320x568-teclado-precio.png` | Teclado abierto escribiendo el precio, 320×568 | 17 KB | 323b74292ab9 |
| `figma-seccion-completa.png` | Toda la sección de Figma | 677 KB | 5364c6e021cf |
| `app-antes-vacio-parte-1.png` | App real antes, parte superior (Xiaomi, 8 dic) | 3,1 MB | 25b8c240ef90 |
| `app-antes-vacio-parte-2.png` | App real antes, parte inferior (Xiaomi, 8 dic) | 3,1 MB | e39e425c4859 |

Las capturas de Figma se pueden volver a generar desde la sección `4499:1808`. Las de la app real no: guárdalas en Drive antes de borrar la copia local.

Ninguna captura muestra datos personales, cuentas ni credenciales. Las de la app real muestran solo el formulario vacío.

## Implementación en el Xiaomi (Android 16, 12 de diciembre)

Cuentas QA sintéticas en el servidor local de autenticación. Sin datos personales; la barra de estado solo muestra íconos. Subcarpeta en Drive: `implementacion/`.

| Archivo | Qué muestra | Tamaño | Huella |
|---|---|---|---|
| `implementacion/xiaomi-01-paso2-inicial.png` | Paso 2 vacío: leyenda, asteriscos, ayudas y aviso | 3,1 MB | c55129bd9ca7 |
| `implementacion/xiaomi-02-seleccion.png` | Verde y Buena con chulo; descripción de Verde | 3,1 MB | bf3895af79c2 |
| `implementacion/xiaomi-03-teclado-peso-error.png` | Antes de la corrección: error del peso tapado por el pie | 3,1 MB | 46da489fb7a1 |
| `implementacion/xiaomi-04-retorno.png` | Borrador conservado al volver a la compra | 3,1 MB | 2a4be5b900af |
| `implementacion/xiaomi-05-teclado-peso-corregido.png` | Después de la corrección: error del peso visible con teclado | 3,1 MB | 33b5cf1b00d6 |
| `implementacion/xiaomi-06-teclado-precio-error.png` | Teclado abierto en precio, ayuda visible | 3,1 MB | 98ee809d0a63 |
| `implementacion/xiaomi-07-completo-totales.png` | Formulario válido; totales de vuelta al cerrar el teclado | 3,1 MB | 3d422cea5df8 |
| `implementacion/xiaomi-08-inventario-sublote.png` | Inventario Cooperativa: Verde 125 kg, 1 sublote | 3,1 MB | a00f0750b341 |
| `implementacion/xiaomi-09-cafe2-vacio.png` | Compraventa: Café 2 vacío con aviso | 3,1 MB | 5551fc8081a5 |
| `implementacion/xiaomi-10-inventario-compraventa.png` | Inventario Compraventa: Seco 40,7 kg y Pasilla 10 kg | 3,1 MB | 11a3832ea2b3 |
| `implementacion/xiaomi-11-editar-cafe2.png` | Editar Café 2 conserva Trillado; Café 1 resumido | 3,1 MB | be42889f17d7 |
| `implementacion/xiaomi-12-productor-nuevo-cedula.png` | CP-16: Productor nuevo sin chulo | 3,0 MB | 81c9598017e9 |

## Optimización final en el Xiaomi (12 de diciembre)

Misma cuenta QA de Compraventa, sin datos personales. Subcarpeta en Drive: `optimizacion-final/`. No reemplazan las capturas anteriores.

| Archivo | Qué muestra | Tamaño | Huella |
|---|---|---|---|
| `optimizacion-final/of-01-dos-cafes-resumen.png` | Resumen del café 1 con subtotal en una línea; café 2 abierto (antes de centrar Calidad) | 3,1 MB | ea8bde6f7a5b |
| `optimizacion-final/of-02-calidad-campos-fecha.png` | Calidad centrada, campos de 48 dp, Agregar y fecha corta | 3,1 MB | 5fe75bacac44 |
| `optimizacion-final/of-03-teclado-error-peso.png` | Teclado abierto: totales ocultos, error del peso visible | 3,1 MB | bddb5a971aed |
| `optimizacion-final/of-04-paso3-compraventa.png` | Paso 3 con los dos cafés y fecha larga | 3,1 MB | 1f39a7cc8106 |
| `optimizacion-final/of-05-compra-confirmada.png` | Compra registrada: 20,5 kg y $ 259.500 | 3,0 MB | f50104f4300b |
| `optimizacion-final/of-06-inventario.png` | Inventario: 71,2 kg en bodega | 3,1 MB | eca9a39b532b |
| `optimizacion-final/of-07-regresion-productor-nuevo.png` | Regresión: hoja Productor nuevo sin marca y con campos de 56 dp | 3,0 MB | 77e73ee3ae06 |
| `optimizacion-final/of-08-cooperativa-inicial.png` | Cooperativa: paso 2 vacío con la versión optimizada | 3,1 MB | 782e4dbe4652 |
| `optimizacion-final/of-09-cooperativa-seleccion.png` | Cooperativa: Verde y Buena con marca; descripción de Verde | 3,1 MB | 8f42110bdfeb |
| `optimizacion-final/of-10-cooperativa-peso-invalido-teclado.png` | Cooperativa: peso 0 con teclado; totales ocultos y error visible | 3,1 MB | 9806fe876569 |
| `optimizacion-final/of-11-cooperativa-precio-invalido.png` | Cooperativa: precio 500 con teclado | 3,1 MB | 17551649fb0d |
| `optimizacion-final/of-12-cooperativa-valido-totales.png` | Cooperativa: 62,5 kg × $ 13.500; totales de vuelta ($ 843.750) | 3,1 MB | b0379d1835e6 |
| `optimizacion-final/of-13-cooperativa-paso3.png` | Cooperativa: paso 3 tras recuperar el borrador | 3,1 MB | f0a8b0852019 |
| `optimizacion-final/of-14-cooperativa-confirmada.png` | Cooperativa: compra registrada | 3,0 MB | 2e95a765baae |
| `optimizacion-final/of-15-cooperativa-inventario.png` | Cooperativa: inventario 187,5 kg, 2 sublotes Verde | 3,1 MB | 14915f79e426 |
| `optimizacion-final/of-16-regresion-ajuste-sublote.png` | Regresión: Ajustar sublote sin marca ni asteriscos | 3,1 MB | a651191164f0 |
| `optimizacion-final/of-17-regresion-secado-paso2-fecha.png` | Regresión: Iniciar secado paso 2, TarjetaFecha con fecha larga | 3,0 MB | 308c50ca42ed |
| `optimizacion-final/of-18-regresion-secado-finalizar-fecha.png` | Regresión: Finalizar secado, TarjetaFecha y campos sin cambios | 3,0 MB | 8a05752c84d3 |
| `optimizacion-final/of-19-talkback-preparado.png` | Formulario preparado para la prueba con TalkBack | 3,1 MB | 35051569b9ed |

Las capturas de Cooperativa y de regresión son del 13 de diciembre, con la cuenta QA de Cooperativa. En total hay 19 capturas en `optimizacion-final/` (unos 58 MB), que no van en el repositorio.
