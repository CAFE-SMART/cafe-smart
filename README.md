# Café Smart

App móvil Android que digitaliza la compra, el almacenamiento y la venta de café. Da a los dueños de estos negocios información clara y confiable para decidir mejor y reducir pérdidas.

## Problema
- Hoy el proceso se lleva en cuadernos físicos.
- La merma y la utilidad se calculan a mano.
- Hay poca trazabilidad de los lotes y errores frecuentes.

## Flujo del MVP
Inicio → Compra → Inventario → Secado → Gastos → Venta → Resultado financiero

## Tecnologías
- Kotlin + Jetpack Compose
- Navigation Compose
- Arquitectura MVVM (ViewModel + StateFlow)
- Room (almacenamiento local) — `AppDatabase` (versión 3) con `Negocio`, `Productor`, `Compra`, `Lote`, `Sublote`, `Gasto` y `GastoSublote`; Secado y Venta se agregan después
- Firebase Authentication (inicio de sesión y registro con correo y contraseña)
- JUnit (pruebas unitarias)

## Estructura del proyecto
```
app/src/main/java/com/cafesmart/app/
├── navigation/  # Routes.kt (nombres de ruta) y AppNavHost.kt (grafo)
├── ui/          # Pantallas, tema y componentes (Compose); Compras vive en ui/screens/purchase
├── viewmodel/   # Estado y reglas puras por módulo: drying, finance, gastos, inventory, purchase, sale, settings
└── data/        # Modelos, repositorios (auth, finanzas, gastos, inventario, negocio, session), Room (`local/`) y datos de ejemplo
```

Modelo de datos: [`docs/modelo-de-datos.md`](docs/modelo-de-datos.md).

## Navegación (Navigation Compose)
Todo el grafo vive en `navigation/AppNavHost.kt` y los nombres de ruta en `navigation/Routes.kt`.
Cada ruta corresponde a una pantalla del Figma (pestaña "Flujos"). Ya son reales: cuenta (inicio de sesión, registro y recuperar contraseña con Firebase), `home`, Compras (pasos 1 a 3 y `purchase_done`), el resumen de `inventory`, sus listas (`inventory_type/{tipo}` y `inventory_list/{loteId}`), el detalle del sublote, los tres de Gastos y los Gastos del sublote (`inventory_batch_expenses`), Ajustes (`settings`, `settings_business`, `settings_warehouse`, `settings_limits` y `settings_contacts`) y las Finanzas (`finance_summary` y `finance_history`).
El resto (Ventas desde un sublote y Secado) son *placeholders* (`NavPlaceholder`) que se reemplazan por la pantalla real dentro de su `composable(...)`.

**Flujo base:** `splash` → `login` → `home` → `inventory`
(el splash y el login se sacan de la pila: "atrás" no vuelve a ellos).

**Orden de pantallas (igual que el prototipo del Figma):**
- Inventario: `inventory` (resumen) → `inventory_type/{tipo}` (calidades de un tipo: VERDE, SECO, TRILLADO o PASILLA) → `inventory_list/{loteId}` (sublotes del grupo) → `inventory_detail/{batchId}` → `inventory_movements/{batchId}`, `inventory_adjust/{batchId}` ("Ajustar peso"), `inventory_batch_expenses/{batchId}` o "Vender sublote" → `sale_step1` (Paso 1 de 2) → `sale_batch_step2` (Resumen de venta) → `sale_done`.
- Secado: `drying_step1` → `2` → `3` → `4` → `5` → `drying_step6` (sin gastos) **o** `5` → `drying_step7` (gastos) → `drying_step6`. El paso 6 siempre es el final.
- Se entra a Secado desde `inventory_type` (botón "Iniciar secado"); a "Registrar gasto" (`expense_new`) desde `home`. `settings` es la pantalla real del Figma (perfil que se edita, cuatro pestañas: Negocio, Bodega, Calidades y Usuarios, resumen financiero y "Cerrar sesión"): "Gastos operativos" abre `expenses`, "Información de empresa" abre `settings_business`, "Límites de entrada" abre `settings_limits`, "Clientes y productores" abre `settings_contacts`, "Capacidad de bodega" abre `settings_warehouse` (también la abren los botones "Ajustar bodega" de `home` e `inventory`) y la tarjeta de resumen financiero abre `finance_summary`; las demás filas muestran el aviso "Esta opción estará disponible próximamente."
- `finance_summary` pide la clave financiera propia (se crea en el primer acceso) y solo con ella muestra el resumen; desde ahí se llega a `finance_history`, que no tiene otra entrada.
- `login` lleva a `forgot_password` ("¿Olvidaste tu contraseña?").
- `home` y `settings` tienen "Salir" / "Cerrar sesión", que vuelve a `login` y borra la pila.

| Módulo | Ruta | Pantalla |
|---|---|---|
| Cuenta | `splash` | Pantalla de carga (pantalla inicial) |
| Cuenta | `login` | Iniciar sesión |
| Cuenta | `register_step1` | Crear cuenta · Paso 1 |
| Cuenta | `register_step2` | Crear cuenta · Paso 2 |
| Cuenta | `register_success` | Registro exitoso |
| Cuenta | `forgot_password` | Recuperar contraseña (correo y enlace enviado) |
| Inicio | `home` | Panel principal |
| Inicio | `home_today` | Hoy · Compras, ventas y gastos del día |
| Inicio | `home_oldest_coffee` | Café más antiguo · Sublotes disponibles |
| Compras | `purchase_step1` | Paso 1 · Productor |
| Inventario | `inventory` | Resumen (Todos) por tipo |
| Inventario | `inventory_type/{tipo}` | Lista · Verde (calidades de un tipo de café; el tipo viaja en la ruta) |
| Inventario | `inventory_list/{loteId}` | Lista de sublotes de un grupo (el lote viaja en la ruta) |
| Inventario | `inventory_detail/{batchId}` | Detalle del sublote |
| Inventario | `inventory_adjust/{batchId}` | Ajustar sublote (peso, humedad y factor) |
| Inventario | `inventory_movements/{batchId}` | Movimientos del sublote |
| Inventario | `inventory_batch_expenses/{batchId}` | Gastos del sublote |
| Ventas | `sale_batch_step2` | Vender sublote · Paso 2 de 2 · Resumen de venta (el Paso 1 es `sale_step1`) |
| Ventas | `sale_step1` | Paso 1 · Cliente |
| Ventas | `sale_step2` | Paso 2 · Café |
| Ventas | `sale_step3` | Paso 3 · Confirmar |
| Ventas | `sale_done` | Venta registrada |
| Secado | `drying_step1` | Paso 1 · Elegir café |
| Secado | `drying_step2` | Paso 2 · Confirmar inicio |
| Secado | `drying_step3` | Paso 3 · Iniciado |
| Secado | `drying_step4` | Paso 4 · En curso |
| Secado | `drying_step5` | Paso 5 · Finalizar |
| Secado | `drying_step6` | Paso 6 · Secado registrado |
| Secado | `drying_step7` | Paso 7 · Gastos del secado |
| Gastos | `expenses` | Lista general |
| Gastos | `expense_new` | Registrar gasto |
| Gastos | `expense_link_batches` | Asociar a sublotes |
| Ajustes | `settings` | Ajustes |
| Ajustes | `settings_business` | Información de empresa (nombre, tipo y teléfono) |
| Ajustes | `settings_warehouse` | Capacidad de bodega y peso por bulto |
| Ajustes | `settings_limits` | Límites de entrada (mínimos y máximos de peso, precio y gasto) |
| Ajustes | `settings_contacts` | Contactos registrados (productores: ver, buscar y editar) |
| Finanzas | `finance_summary` | Clave financiera y Resumen financiero (Hoy / Esta semana) |
| Compras | `purchase_history` | Historial de compras con su detalle (reloj del paso 1) |
| Ventas | `sales_history` | Historial de ventas con los sublotes afectados (reloj del paso 1) |
| Finanzas | `finance_history` | Historial financiero (compras, ventas y gastos) |

Reglas: nombres en `snake_case`; los argumentos van entre llaves (`{batchId}`) y se arman con los
helpers de `Routes` (p. ej. `Routes.inventoryDetail("12")`). Los modales y diálogos no son rutas.
Si agregas una pantalla, añade su constante en `Routes.kt`, su `composable` en `AppNavHost.kt` y su fila aquí.

## Cómo ejecutarlo
1. Clona el repositorio:
   ```
   git clone https://github.com/CAFE-SMART/cafe-smart.git
   ```
2. Ábrelo en Android Studio (versión reciente).
3. Espera a que Gradle sincronice.
4. Ejecuta en un emulador o en un celular Android.

## Configuración de Firebase
`google-services.json` no está en el repositorio. Las credenciales están en el Google Doc del equipo (pestaña "Móvil — Credenciales y Firebase"); descárgalo de ahí y colócalo en `app/`. Como referencia de su estructura está `app/google-services.json.example` (quítale el `.example` al nombre).

## Modo demostración (datos de ejemplo)
El modo demostración llena la app con datos ficticios para probar pantallas y grabar demos. Se carga por partes, cada una una sola vez:

- **Compras (semilla de Carlos):** 4 productores, 9 compras, 7 lotes y 10 sublotes, con las cifras del Figma.
- **Ampliación (versión 2):**
  - 3 clientes.
  - 4 compras con fechas relativas al día de carga; una de hoy tiene dos entradas.
  - 7 gastos: generales, de un sublote, repartidos entre dos sublotes y de secado.
  - Un secado terminado (parcial, con dos calidades) y otro en curso.
  - 7 ventas: parciales, totales y de varios sublotes; con ganancia, en cero y con pérdida.
  - Fechas de hoy, ayer, la semana, el mes y hasta casi 3 meses atrás.

  Usa los mismos repositorios y reglas de la app (costo histórico incluido) y corre en una sola transacción.
- **Kg sin explicar (versiones 4 y 5):** los sublotes que la semilla trae con menos café del que entró llevan un ajuste «Dato de ejemplo» de tipo corrección de registro y de pago. Así Movimientos cuadra y el valor en bodega no cambia.

No crea el Negocio: se crea al registrarse.

**Compilación normal (por defecto): sin datos de ejemplo.** Una cuenta nueva empieza vacía y los registros reales no se tocan.

Windows:
```
.\gradlew.bat :app:assembleDebug
```
macOS/Linux:
```
./gradlew :app:assembleDebug
```

**Compilación con demostración:** se activa solo con la propiedad `cafeSmartDemo`.

Windows:
```
.\gradlew.bat :app:assembleDebug -PcafeSmartDemo=true
```
macOS/Linux:
```
./gradlew :app:assembleDebug -PcafeSmartDemo=true
```

El comando solo compila la variante habilitada. Los datos se cargan después, al abrir esa app e iniciar sesión, no durante la compilación.

Para instalar el APK (`app/build/outputs/apk/debug/app-debug.apk`), usa Run en Android Studio (agrega `-PcafeSmartDemo=true` en *Settings › Build › Gradle › Command-line options*) o ejecuta:
```
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Cómo funciona:
- **Aislada de los datos reales.** Los datos de ejemplo van en una base aparte por cuenta, `cafesmart-demo-<uid>.db`. Nunca se mezclan con la base real de la cuenta (`cafesmart-<uid>.db`) ni con la de otra cuenta.
- **Una vez por cuenta.** Se cargan una sola vez para cada cuenta que inicia sesión. Reiniciar no duplica nada.
- **Siempre visible.** Toda la app muestra arriba la franja «Modo demostración: los datos son ficticios».
- **Accesos provisionales.** Solo en esta variante aparece «Vender sublote» en el Detalle del sublote. Hoy abre pantallas de relleno, porque la venta desde el detalle aún no está desarrollada. En la app normal se vende desde Ventas.
- **Volver al modo normal.** Compila sin la propiedad e instala encima. La app vuelve a abrir la base real de cada cuenta. La base demo no se borra, pero no se usa.
- **Activarlo más tarde.** Si se usó la app en modo normal, después se puede activar la demostración: el modo normal no marca nada.
- **En release no existe.** Allí `BuildConfig.DATOS_DEMO` es siempre `false` y `app/src/release/.../SemillaDeEjemplo.kt` no hace nada, aunque se pase la propiedad.

Las pantallas de solo lectura se abren desde registros reales. Por ejemplo, el **Detalle del sublote** se abre desde Inventario › tipo › calidad › sublote, o desde «Sublotes más antiguos» en Inicio, siempre con el id del sublote elegido.

## Datos de cada cuenta
Cada cuenta (uid de Firebase) tiene su propia base Room en el teléfono, `cafesmart-<uid>.db`, y sus propios límites de entrada. Una cuenta no puede ver las compras, ventas, gastos, inventario, contactos, secados ni el negocio de otra: la otra base ni siquiera se abre. Cerrar sesión no borra nada; al volver a entrar, la cuenta encuentra sus datos.

También son de cada cuenta los límites de entrada, la preferencia de notificaciones, los borradores de compra y venta y la clave financiera. «Recordar mi cuenta» es del teléfono: decide si al abrir la app se conserva la sesión.

Los repositorios se crean con la base de la cuenta que inició la operación: si la sesión cambia a mitad de una operación, esta termina en la base de su cuenta, nunca en la de otra. Al cerrar sesión se descartan las pantallas y sus ViewModels.

La base compartida de versiones anteriores (`cafesmart.db`) no se asigna a ninguna cuenta, porque no se sabe de quién son sus registros. Queda intacta en el teléfono y la app no la abre. Asignarla a una cuenta es una decisión manual: copiar el archivo como `cafesmart-<uid>.db` con la app cerrada.

## Compras y ventas interrumpidas
Una compra o una venta a medio hacer se guarda como borrador de su cuenta: lo escrito y el paso en que iba. Se recupera al girar la pantalla, si Android cierra el proceso (SavedStateHandle) y si se cierra la app (preferencias del teléfono).

- **Qué no hace:** el borrador no crea la operación ni cambia el inventario o Finanzas.
- **Cuándo se borra:** al confirmar o con «Sí, cancelar». Un error al guardar lo conserva.
- **Al recuperar una venta se revisa contra la base:**
  - si el cliente ya no existe, vuelve al paso 1;
  - si un sublote ya no está, vuelve al paso 2;
  - si falta café, marca la cantidad para corregirla.

  Nunca se confirma sola.
- **Separación:** los borradores de la demostración van aparte de los reales.
- **Sin duplicados:** cada compra y venta lleva un identificador único (RN-G-35). Si la app se interrumpe justo después de confirmar, confirmar otra vez no la guarda de nuevo.

## Versiones de la base
Room versión 10. Las migraciones conservan los datos y nunca borran la base:

| Migración | Qué agrega |
|---|---|
| 3→4 | Ventas y clientes |
| 4→5 | Secado, con respaldo de las referencias sin secado en `migracion_5_secado_huerfano` |
| 5→6 | Costo histórico de cada venta |
| 6→7 | Identificador de operación en compras y ventas |
| 7→8 | Ajustes de peso y humedad del sublote (`ajuste_sublote`) |
| 8→9 | Tipo de ajuste (pérdida física o corrección) y kg de compra (`kg_costo`) en ajustes, ventas y envíos a secado |
| 9→10 | Kg de gasto (`kg_gasto`) en ventas y envíos a secado: una corrección con pago no borra gastos |

## Contactos registrados
En Ajustes › Usuarios › Clientes y productores hay dos pestañas: productores (del repositorio de Compras) y clientes (del repositorio de Ventas, los mismos que se eligen en el paso 1 de una venta).

- **Buscar:** por nombre (sin importar mayúsculas ni tildes) o por documento.
- **Editar:** nombre, documento y teléfono; el contacto conserva su id. Los errores se muestran por campo y no se aceptan documentos repetidos.
- **En Ventas:** un cliente editado se ve con sus datos nuevos, también si ya estaba elegido o en un borrador.
- **Cerrar:** la X junto al título cierra sin guardar. Si hay cambios sin guardar, pregunta antes («¿Descartar cambios?»); lo mismo con el gesto de bajar la hoja o Atrás.
- **Eliminar:** pide confirmación. Un contacto con compras o ventas no se elimina.

Las ventas guardadas antes de la versión 6 de la base no tienen su costo guardado al vender. Se calculan con los datos actuales del sublote, y el Resumen financiero avisa cuántas son.

## Inicio de sesión en pruebas locales (Firebase Auth Emulator)
Las variantes de QA usan el **Firebase Auth Emulator** del computador, nunca Firebase real. El teléfono lo alcanza por `127.0.0.1:9099` gracias a `adb reverse`.

**Ese reenvío se pierde** al reconectar el USB, al reiniciar `adb` o al reiniciar el teléfono. Si el emulador está apagado, el resultado es el mismo. En cualquiera de los dos casos la app muestra «El servicio de autenticación no está disponible en este momento» con el botón Reintentar. Antes salía «Algo salió mal».

Para recuperar la conexión:
1. Con el emulador iniciado, ejecuta `adb reverse tcp:9099 tcp:9099`.
2. Pulsa Reintentar.

En Logcat, la etiqueta `CafeSmartAuth` muestra la clase y el mensaje del fallo. Nunca guarda credenciales.

**Para que las cuentas de prueba no se pierdan al reiniciar el emulador,** inícialo con un directorio de datos fuera del repositorio:
```
firebase emulators:start --only auth --project <proyecto-demo> --import <carpeta> --export-on-exit <carpeta>
```

`--export-on-exit` solo guarda si el emulador se cierra de forma ordenada (Ctrl+C). Ante un cierre abrupto, exporta antes en caliente:
```
firebase emulators:export <carpeta>
```

**Nunca subas al repositorio** las cuentas exportadas ni las contraseñas de prueba. Tampoco vuelvas a crear con el mismo correo una cuenta que ya tiene datos: tendría otro uid y no vería su base.

## Pruebas
El proyecto usa **JUnit 4** para las pruebas unitarias. Están en `app/src/test/java/com/cafesmart/app/` y no necesitan emulador ni celular.

### Cómo correrlas en Android Studio
1. Abre la carpeta `app/src/test/java/` en el panel *Project*.
2. Clic derecho sobre una clase de prueba (por ejemplo `WarehouseCapacityTest`) → **Run 'WarehouseCapacityTest'**.
3. Para correr todas: clic derecho sobre la carpeta `app/src/test/java` → **Run 'Tests in ...'**.
4. El resultado aparece abajo, en la pestaña *Run* (verde = pasa, rojo = falla).

### Cómo correrlas en la terminal
Desde la raíz del proyecto (necesitas el `google-services.json`; ver *Configuración de Firebase*):
```
./gradlew testDebugUnitTest
```
Para una sola clase:
```
./gradlew :app:testDebugUnitTest --tests "*WarehouseCapacityTest"
```
El reporte en HTML queda en `app/build/reports/tests/testDebugUnitTest/index.html` (ábrelo en el navegador) y los resultados en XML en `app/build/test-results/testDebugUnitTest/`.

### Pruebas instrumentadas sin perder datos
Las pruebas de `androidTest` necesitan un celular o emulador. En el CI corren en un emulador aparte (job `instrumentadas`; ver *Reporte en GitHub Actions*).

**Cuidado:** `connectedAndroidTest`, y «Run» de Android Studio sobre la carpeta `androidTest`, **desinstalan la app y su APK de pruebas al terminar**, con todos sus datos. En un celular donde la app tiene datos que quieres conservar:

1. **Respalda primero.** Detén la app con `am force-stop` (no borra nada). Copia cada `cafesmart-*.db` junto con su `-wal` y su `-shm`. Comprueba la copia con `pragma integrity_check`.
2. **Instala conservando los datos:** `adb install -r app.apk` y `adb install -r app-androidTest.apk`. Si falla por firma distinta, detente: no desinstales.
3. **Corre las pruebas sin desinstalar:**
   ```
   adb shell am instrument -w <paquete>.test/androidx.test.runner.AndroidJUnitRunner
   ```
   Para una clase, añade `-e class <clase>`.
4. Si de todas formas usas `connectedAndroidTest`, añade en tu `~/.gradle/gradle.properties` (no en el repo) `android.injected.androidTest.leaveApksInstalledAfterRun=true`.

Las pruebas usan bases y cuentas sintéticas: nunca la base de la cuenta con la sesión abierta.

### Reporte en GitHub Actions
En cada pull request el workflow `CI` tiene dos jobs:
- **`build`** (el check requerido por la protección de `main`): corre las pruebas unitarias con cobertura y compila el APK debug, todo en una sola ejecución de Gradle.
- **`instrumentadas`**: corre las pruebas de `androidTest` en un emulador (Android 15, API 35) con cobertura. Tarda bastante más que `build` (el emulador arranca en cada ejecución). No es un check requerido.

Los dos fallan si alguna prueba falla. En la pestaña *Summary* de la ejecución hay una tabla con las pruebas de cada archivo (unitarias) y un resumen de cobertura por tipo de prueba. Al final de esa página, en *Artifacts* (se conservan 14 días), se descargan:

| Artefacto | Contenido |
|---|---|
| `reporte-pruebas-junit` | HTML y XML de las pruebas unitarias |
| `cobertura-unitarias` | Reporte de cobertura de las unitarias (HTML y `report.xml`) y los datos de ejecución de JaCoCo |
| `reporte-pruebas-instrumentadas` | HTML y XML de las pruebas instrumentadas |
| `cobertura-instrumentadas` | Reporte de cobertura de las instrumentadas y los datos de ejecución (`.ec`) |

Los artefactos se suben aunque un paso falle, cuando el paso alcanzó a generarlos. Si una prueba falla, AGP no genera el reporte de cobertura de ese tipo. Si las pruebas pasan pero el reporte esperado no aparece (por ejemplo, una ruta incorrecta), el paso de resumen de cobertura falla a propósito para que no pase inadvertido.

### Cobertura de las pruebas
La cobertura usa JaCoCo a través del Android Gradle Plugin y está **apagada por defecto**: se activa con `-Pcobertura=unitarias`, `-Pcobertura=instrumentadas` o `-Pcobertura=true` (las dos) para no instrumentar el APK ni frenar las pruebas del día a día. Mide la variante `debug`. La de instrumentadas sí instrumenta el APK; la de unitarias no.

| Qué | Comando | Reporte |
|---|---|---|
| Unitarias (JUnit) | `./gradlew -Pcobertura=unitarias testDebugUnitTest createDebugUnitTestCoverageReport` | `app/build/reports/coverage/test/debug/index.html` |
| Instrumentadas (celular o emulador conectado) | `./gradlew -Pcobertura=instrumentadas createDebugAndroidTestCoverageReport` | `app/build/reports/coverage/androidTest/debug/connected/index.html` |

Ábrelos en el navegador. La segunda tarea corre `connectedDebugAndroidTest`, así que vale el aviso de *Pruebas instrumentadas sin perder datos*: nunca en un celular con datos que quieras conservar.

**Limitaciones**
- **No hay un reporte combinado** (unitarias + instrumentadas). El reporte unificado de AGP (`testAllSuites`) requiere AGP 9.5.0-alpha05 o superior y es experimental; el proyecto usa AGP 9.3.3. Sumar o promediar los dos porcentajes daría una cifra engañosa, así que se publican por separado. El 80,62 % «combinado» que se ha compartido sale de Android Studio y este pipeline no lo reproduce.
- **Origen de las cifras** El reporte de las unitarias de este pipeline reproduce el 28,07 % de «General (JUnit)» que se había compartido (6.050 de 21.552 líneas, medido el 17 de diciembre de 2026). Las cifras de instrumentadas y combinada (70,28 % y 80,62 %) todavía no se han contrastado con el CI.
- **No hay umbral de cobertura** que haga fallar el CI. Para fijar uno después: tomar los totales de varias ejecuciones del CI en `main`, comprobar que sean estables y usarlos como línea base de no-regresión (no bajar de ese valor), no como un porcentaje arbitrario.

### Archivos de prueba
| Archivo | Qué prueba                                                                                                                                                    | Pruebas |
|---|---------------------------------------------------------------------------------------------------------------------------------------------------------------|---------|
| `viewmodel/historial/HistorialOperacionesTest.kt` | Armado, periodos, totales y días de los historiales de compras y ventas | 11 |
| `viewmodel/historial/HistorialOperacionesViewModelTest.kt` | Detalle, filtro y error al leer el historial | 3 |
| `data/model/ModeloDatosTest.kt` | Cálculos del modelo de datos (merma del secado, valor en bodega, costos)                                                                                      | 12      |
| `data/model/ReglasModeloTest.kt` | Validaciones de las entidades (sublotes, gastos, repartos)                                                                                                    | 15      |
| `purchase/PurchaseRulesTest.kt` | Reglas del registro de compra (productores, peso con punto de miles y coma decimal, precios, total redondeado al peso)                                        | 25      |
| `purchase/PurchaseViewModelTest.kt` | Estado y pasos del flujo de compra                                                                                                                            | 24      |
| `purchase/Paso2MensajesTest.kt` | Paso 2 de Compras: avisos de lo que falta, campos obligatorios, límites de peso y precio, descripción de Verde y Seco y totales | 10 |
| `purchase/Paso2NavegacionTest.kt` | Paso 2 de Compras con el ViewModel: ir al paso 1 y volver sin perder datos, dos cafés y descripción del tipo | 4 |
| `purchase/FechaCortaTest.kt` | Paso 2 de Compras: fecha corta («Hoy, 12 dic. 2026»), los doce meses y la fecha larga sin cambios | 4 |
| `purchase/AvisoCapacidadTest.kt` | Avisos de capacidad en Compras (90 %, más de 100 % y compra registrada)                                                                                       | 10      |
| `purchase/LimitesDeCamposTest.kt` | Nombre del productor (persona o empresa) y topes de escritura                                                                                                 | 5       |
| `purchase/PurchaseViewModelGuardadoTest.kt` | Compras en Room con repositorio falso: guardar la compra, avisos de bodega sin contar dos veces, productores, errores al guardar o leer, límite de reintentos | 20      |
| `data/purchase/PurchaseRepositoryTest.kt` | Repositorio de compras con DAOs falsos: sublotes generados, lotes, total pagado, todo o nada y productores                                                    | 12      |
| `data/gastos/GastoMapeosTest.kt` | Mapeos de Gasto y GastoSublote entre Room y el modelo | 12      |
| `data/inventario/InventoryRepositoryTest.kt` | Repositorio de inventario con DAOs falsos: lotes con sus sublotes, agotados y compras que llegan sin reiniciar                                                | 8       |
| `data/inventario/RoomMovimientosSubloteRepositoryTest.kt` | Movimientos del sublote: une compra, ventas, secados (sin los cancelados), ajustes y gastos | 5 |
| `data/gastos/RoomGastosRepositoryTest.kt` | Repositorio de gastos con DAO falso: validaciones del reparto, id definitivo, sublote inexistente y gastos por sublote | 8 |
| `data/inventario/OrigenOcupacionRoomTest.kt` | Kilos en bodega desde los sublotes (los agotados no suman)                                                                                                    | 4       |
| `sale/SaleRulesTest.kt` | Reglas de la venta (cantidad disponible, precio por kg y total)                                                                                               | 13      |
| `sale/SaleViewModelTest.kt` | Estado del registro de venta (sublotes, cantidad escrita con su error, reiniciar)                                                                             | 15      |
| `sale/MejorasUxPaso2VentasTest.kt` | Paso 2 de Ventas: buscador, contador del pie, total con precio inválido, campo por corregir y pie según el espacio | 24 |
| `sale/SaleViewModelErroresTest.kt` | Ventas con fallas: clientes que no cargan, documento repetido al editar, error al guardar y borrador de una venta ya guardada | 5 |
| `data/sale/VentaRepositoryCasosTest.kt` | Repositorio de ventas: eliminar cliente con y sin ventas, operación repetida, validaciones de los items y costo histórico en el detalle | 10 |
| `sale/ClientesEjemploTest.kt` | Los clientes de ejemplo cumplen las reglas de documento                                                                                                       | 4       |
| `data/auth/AuthErrorTest.kt` | Traducción de los errores de Firebase a errores de la app                                                                                                     | 8       |
| `data/session/SesionInicialTest.kt` | Qué hace el Splash según la sesión y "Recordar mi cuenta"                                                                                                     | 3       |
| `data/finanzas/ClaveFinancieraTest.kt` | Clave financiera: reglas y hash con sal                                                                                                                       | 8       |
| `data/finanzas/LimiteIntentosTest.kt` | 3 intentos fallidos en 15 minutos y bloqueo de 5 minutos                                                                                                      | 9       |
| `ui/auth/AuthErrorDialogDataTest.kt` | Textos y botones de los diálogos de error de cuenta                                                                                                           | 7       |
| `ui/auth/AuthViewModelFirebaseTest.kt` | Inicio de sesión y registro con un Firebase simulado                                                                                                          | 7       |
| `viewmodel/auth/AuthNavegacionTest.kt` | Navegación del registro: volver, avanzar con el paso 1 válido o con errores e ir al inicio de sesión | 5 |
| `ui/auth/LoginValidationTest.kt` | Validaciones de inicio de sesión (correo y contraseña)                                                                                                        | 15      |
| `ui/auth/RecuperarContrasenaViewModelTest.kt` | Recuperar contraseña: validar el correo, enviar y reenviar el enlace                                                                                          | 11      |
| `ui/auth/RequisitosContrasenaTest.kt` | Requisitos de la contraseña de la cuenta (mínimo 8, minúscula, mayúscula y número) y coincidencia                                                             | 5       |
| `viewmodel/drying/MermaCalculatorTest.kt` | Porcentaje de merma del secado                                                                                                                                | 7       |
| `viewmodel/gastos/GastosValidationTest.kt` | Validaciones del formulario de gastos                                                                                                                         | 28      |
| `viewmodel/gastos/GastosViewModelTest.kt` | Estado de la lista y del registro de gastos                                                                                                                   | 10      |
| `viewmodel/gastos/GastosFuenteDeSublotesTest.kt` | Fuente de sublotes de Gastos | 7       |
| `viewmodel/gastos/GastosSubloteTest.kt` | Gastos del sublote | 7       |
| `viewmodel/inventory/InventorySummaryTest.kt` | Resumen de inventario por tipo, orden y conversión a bultos                                                                                                   | 19      |
| `viewmodel/inventory/InventoryListsTest.kt` | Datos de Lista por tipo (calidades de un tipo) y Sublotes del grupo: pesos, agotados y orden                                                                  | 12      |
| `viewmodel/inventory/SublotesGrupoTest.kt` | Agrupamiento por calidad y totales, orden, filtro por tipo y calidad y estado vacío de Sublotes del grupo | 6 |
| `viewmodel/inventory/InventoryViewModelTest.kt` | Estado de Inventario con repositorio falso: resumen, estado vacío, cargando y compra nueva que aparece sola                                                   | 9       |
| `viewmodel/inventory/DetalleSubloteViewModelTest.kt` | Detalle del sublote con repositorio falso: datos, actualización automática, no encontrado, agotado, tiempo en bodega, datos de calidad y bultos según el negocio | 16      |
| `viewmodel/inventory/MovimientosSubloteViewModelTest.kt` | Movimientos del sublote: id inválido o inexistente, cambios en vivo y textos de cada fila | 9 |
| `viewmodel/inventory/WarehouseCapacityTest.kt` | Ocupación de la bodega y sus estados (normal, advertencia, crítica, sin capacidad)                                                                            | 36      |
| `viewmodel/finance/ProfitCalculatorTest.kt` | Utilidad de una venta (ingresos − costo de compra − gastos)                                                                                                   | 25      |
| `viewmodel/finance/ExpenseRulesTest.kt` | Validaciones de un gasto (concepto, tipo, valor, fecha, descripción)                                                                                          | 45      |
| `viewmodel/finance/ResumenFinancieroTest.kt` | Resumen financiero (periodo, costo de venta, compras, gastos y merma) y su ViewModel                                                                          | 19      |
| `viewmodel/finance/HistorialFinancieroTest.kt` | Historial financiero (orden, filtro por tipo, días y paginación)                                                                                              | 15      |
| `viewmodel/finance/AccesoFinancieroViewModelTest.kt` | Clave financiera: crear, ingresar, bloqueo y recuperación con la cuenta                                                                                       | 30      |
| `data/negocio/NegocioRulesTest.kt` | Negocio que se guarda al registrarse (recorta nombre y teléfono)                                                                                              | 4       |
| `viewmodel/settings/ProfileRulesTest.kt` | Perfil de Ajustes ("Sin nombre", correo y tipo de negocio)                                                                                                    | 11      |
| `viewmodel/settings/NombrePerfilRulesTest.kt` | Validación del nombre del perfil (Editar perfil)                                                                                                              | 7       |
| `viewmodel/settings/SettingsViewModelTest.kt` | Estado de Ajustes: pestañas, notificaciones, editar el nombre y cerrar sesión                                                                                 | 26      |
| `viewmodel/settings/NegocioInfoRulesTest.kt` | Validación y guardado de Información de empresa (conserva capacidad y bulto)                                                                                  | 10      |
| `viewmodel/settings/NegocioInfoViewModelTest.kt` | Estado de la pantalla Información de empresa                                                                                                                  | 7       |
| `viewmodel/settings/CapacidadBodegaTest.kt` | Capacidad de bodega y peso por bulto (reglas, guardado y lectura en Inventario)                                                                               | 13      |
| `viewmodel/recordatorios/RecordatorioHumedadTest.kt` | Recordatorio de humedad: programar, apagar y encender, reinicio, atajos, texto del aviso y aislamiento por cuenta | 17 |
| `ExampleUnitTest.kt` | Prueba de ejemplo de Android Studio                                                                                                                           | 1       |

La tabla muestra las pruebas principales. En total `./gradlew testDebugUnitTest` corre 1.877 pruebas unitarias. El job `build` del CI corre `./gradlew -Pcobertura=unitarias testDebugUnitTest createDebugUnitTestCoverageReport assembleDebug`.

Las pruebas instrumentadas (`androidTest`: Room real en `data/local/AppDatabaseTest`, `data/local/ComprasRoomTest` e `data/local/InventarioRoomTest`, pantallas de Gastos, selector de fecha, paso 2 de Compras en `ui/screens/purchase/Paso2UsabilidadUiTest` el chulo de `ui/components/ChoiceButtonMarcaUiTest`, pantallas sin prueba previa en `ui/PantallasCuentaYAjustesUiTest`, `ui/inventory/PantallasInventarioUiTest` y `ui/screens/PantallasSecadoYCompraUiTest`, repositorios sobre Room en memoria en `data/local/RepositoriosSobreRoomTest` y preferencias locales en `data/PersistenciaLocalTest`) corren en el CI en un emulador (job `instrumentadas`) y también se pueden correr en local. Para correr una clase: clic derecho sobre ella en Android Studio → Run, o `./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.cafesmart.app.data.local.ComprasRoomTest"` (Cubre el documento repetido que podría colarse. Aclaración:cambia la clase por la que se desea probar; `--tests` no funciona con esta tarea).
Ojo: ese comando desinstala la app del emulador al terminar (borra la sesión y el negocio guardado).

## Flujo de trabajo en Git (trunk-based)
- Un solo tronco: `main`, siempre compilable.
- Ramas cortas (1-2 días) con prefijo `feat/` o `fix/`.
- Commits pequeños con mensaje claro.
- Pull de `main` antes de abrir cada PR.
- PR pequeño, revisado por otra persona.
- `main` está protegida: no se borra ni se fuerza, y todo entra por PR con **1 aprobación** y el check `build` del CI en verde. Si el PR cambia después de aprobado, hay que aprobarlo otra vez.
- Si el CI falla por una descarga de Gradle (error de red), repítelo: `gh run rerun <id> --failed`.

## Equipo
- Andrés Mauricio Peña López
- Katherine López Unás
- Luz Amelia Ibargüen Ibarra
- Carlos Manuel Arango Guerrero

## Contexto académico
Proyecto del curso Desarrollo de Aplicaciones para Dispositivos Móviles.
