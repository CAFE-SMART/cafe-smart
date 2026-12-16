# Evidencias de Ventas · Cliente nuevo

Índice preparado para Google Drive. Carpeta sugerida `Café Smart / Validación / Ventas / Cliente nuevo`. Las imágenes originales se guardan localmente en `capturas/` y se excluyen del commit. Antes de compartir, revisar las barras de sistema, notificaciones y sugerencias del teclado. No hay enlace de Drive publicado.

Dispositivo físico Xiaomi 24090RA29G con Android 16. Se utiliza un paquete QA independiente. Las pantallas se montan en una actividad instrumentada y los registros son sintéticos.

| Archivo local | Caso | Qué revisar |
|---|---|---|
| antes.png | Referencia 57a8e08 | Formulario dentro de la tarjeta azul y pie fijo. En esta prueba de referencia el contenedor no aplica el margen de las barras del sistema. |
| 01-inicial.png | VEN-UX-01, 02 | Hoja inferior vacía, cédula y ayudas. |
| 02-errores.png | VEN-UX-04 a 06 | Validación después de intentar aceptar. |
| 03-pequena.png | VEN-UX-13 | Contenedor Compose reducido. La ventana usa su propia densidad. |
| 03-real.png | VEN-UX-13 | Android a 320 × 711 dp y escala de letra 1,3. Hoja desplazada hasta las acciones. |
| 04-teclado-PERFIL.png | VEN-UX-12 | Nombre con foco, teclado real y desplazamiento. |
| 05-completo-PERFIL.png | VEN-UX-07 | Cliente de prueba antes de aceptar. |
| 06-seleccion-PERFIL.png | VEN-UX-07, 10 | Resumen, documento y acción Editar datos. |
| 07-paso2-PERFIL.png | VEN-UX-11, 15 | Paso 2 tras guardar el cliente. |
| 08-confirmacion-PERFIL.png | VEN-UX-20 | Resumen antes de confirmar la venta. |
| 09-productor.png | VEN-UX-16 | Hoja de Compras con Guardar productor. |

PERFIL se sustituye por `COOPERATIVA` o `COMPRAVENTA`. El tipo de negocio se configura en Room y no se imprime en la pantalla del paso 1. El [informe](03-implementacion-y-pruebas.md) indica qué capturas se obtuvieron y qué verificaciones quedaron pendientes. Una imagen por sí sola no comprueba la persistencia.
