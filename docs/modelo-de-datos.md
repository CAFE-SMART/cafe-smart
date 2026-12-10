# Café Smart · Modelo de datos

**Código:** `app/src/main/java/com/cafesmart/app/data/model/`

## 1. Entidades

| Entidad | Qué representa |
|---|---|
| **Productor** | Quien vende café. Cédula o NIT únicos.|
| **Lote** | Agrupación lógica por *tipo + calidad*. No guarda pesos; se calculan desde sus sublotes. |
| **Sublote** | Unidad real del inventario: peso, costo/kg, fecha de entrada, humedad (8–15 %) y factor de rendimiento (70–140), ambos opcionales. |
| **Compra** | Operación de compra. Una compra → N sublotes (un "Café N" = un sublote). |
| **Gasto** | Concepto, descripción, tipo, monto, fecha, estado de pago, a qué aplica. | 
| **Venta** | Operación de venta, total o parcial, de varios sublotes a la vez. |
| **Negocio** (Room, ya existe) | Datos del negocio de la cuenta: nombre, tipo, teléfono, capacidad de bodega y peso del bulto. Ver §5. |
| *Cliente* (apoyo) | A quién se vende. |
| *Secado* (apoyo) | Convierte verde en seco y origina la merma. |
| *GastoSublote, VentaSublote, SecadoSublote* | Tablas intermedias (muchos a muchos con datos propios). |

## 2. Relaciones

| Relación | Cardinalidad | Cómo se guarda |
|---|---|---|
| Productor → Compra | 1 a N (opcional) | `Compra.productorId`, `null` = compra "Sin registrar" |
| Compra → Sublote | 1 a N | `Sublote.compraId` |
| Lote → Sublote | 1 a N | `Sublote.loteId` |
| Secado → Sublote (secos resultantes) | 1 a N | `Sublote.secadoId` (compraId o secadoId, **uno solo** tiene valor) |
| Gasto ↔ Sublote | N a M | `GastoSublote(gastoId, subloteId, montoAsignado)` |
| Venta ↔ Sublote | N a M | `VentaSublote(ventaId, subloteId, pesoKg, precioKg)` |
| Cliente → Venta | 1 a N (opcional) | `Venta.clienteId`, `null` = venta "Sin registrar" |
| Secado ↔ Sublote (verdes enviados) | N a M | `SecadoSublote(secadoId, subloteId, pesoEnviadoKg)` |
| Secado → Gasto | 1 a N (opcional) | `Gasto.secadoId` cuando `aplicaA == SECADO` |

```mermaid
erDiagram
    PRODUCTOR |o--o{ COMPRA : vende
    COMPRA |o--|{ SUBLOTE : genera
    LOTE ||--o{ SUBLOTE : agrupa
    SECADO |o--o{ SUBLOTE : produce_seco
    SECADO |o--o{ GASTO : tiene
    GASTO ||--o{ GASTO_SUBLOTE : reparte
    SUBLOTE ||--o{ GASTO_SUBLOTE : recibe
    CLIENTE |o--o{ VENTA : compra
    VENTA ||--|{ VENTA_SUBLOTE : detalle
    SUBLOTE ||--o{ VENTA_SUBLOTE : vendido_en
    SECADO ||--|{ SECADO_SUBLOTE : envia
    SUBLOTE ||--o{ SECADO_SUBLOTE : enviado_a

    PRODUCTOR { long id PK  string nombre  string documento  string tipoDocumento  string telefono }
    CLIENTE   { long id PK  string nombre  string documento  string tipoDocumento  string telefono }
    LOTE      { long id PK  string tipoCafe  string calidad }
    COMPRA    { long id PK  long productorId FK  fecha fecha  long totalPagado }
    SUBLOTE   { long id PK  long loteId FK  long compraId FK  long secadoId FK  double pesoInicialKg  double pesoDisponibleKg  long costoKg  fecha fechaIngreso  double humedadPorcentaje  int factorRendimiento }
    GASTO     { long id PK  string concepto  string descripcion  string tipo  long monto  fecha fecha  string estadoPago  string aplicaA  long secadoId FK }
    VENTA     { long id PK  long clienteId FK  fecha fecha  long totalRecibido }
    SECADO    { long id PK  fecha fechaInicio  fecha fechaFin  string estado  int factorRendimiento }
    GASTO_SUBLOTE { long gastoId PK  long subloteId PK  long montoAsignado }
    VENTA_SUBLOTE { long ventaId PK  long subloteId PK  double pesoKg  long precioKg }
    SECADO_SUBLOTE { long secadoId PK  long subloteId PK  double pesoEnviadoKg }
```

## 3. Decisiones de diseño (y por qué)

1. **Sublote es la unidad; Lote solo agrupa.** El tipo y la calidad viven únicamente en `Lote`, así un sublote no puede contradecir a su lote. Al registrar una compra: buscar el lote (tipo, calidad) y crearlo si no existe.
2. **Nada derivado se guarda.** Peso total del lote, merma (kg, % y $), valor en bodega, subtotales y estado "agotado" se calculan al leer (propiedades en las data classes). Así no se desactualizan.
3. **Excepción: `Compra.totalPagado` y `Venta.totalRecibido` sí se guardan** como "foto" de lo confirmado (RF-13, RN-V-18: trazabilidad; "ingresos y salidas no deben modificarse").
4. **Venta y Gasto con tabla intermedia.** El Figma permite vender varios sublotes en una venta, cada uno con su kg y su precio, y asociar un gasto a varios sublotes. `montoAsignado` evita la duda de si el gasto cuenta completo en cada sublote.
5. **"Sin registrar" = FK nula**, no un productor ficticio (Tony Café no registra nombre ni cédula, RN-V-01).
6. **Dinero en `Long` (pesos enteros), kg en `Double`.** La app ya fuerza precios enteros; con `Long` los totales no pierden centavos.
7. **Fechas con la clase `Fecha` existente** (minSdk 24, sin `LocalDate`). Para Room: convertir con `fechaAMilis` / `milisAFecha`, que ya están en `Formatters.kt`.
8. **Room ya tiene `Negocio`, `Productor`, `Compra`, `Lote`, `Sublote`, `Gasto` y `GastoSublote`** (ver sección 5). Los ids (`Long = 0`) son `@PrimaryKey(autoGenerate = true)` y las relaciones son `@ForeignKey` con `RESTRICT`. Faltan las entidades de Secado y Venta (con sus tablas intermedias) y las `@Relation`: las clases `*ConSublotes` / `*ConDetalle` siguen siendo vistas de lectura que Room llenará con `@Relation` cuando se conecten las pantallas.

## 4. Reglas que el modelo valida

Las data classes validan al construirse (`init { require(...) }`); un dato inválido lanza `IllegalArgumentException`.

| Entidad | Regla |
|---|---|
| Sublote | `compraId` o `secadoId`, nunca los dos · `pesoInicialKg > 0` · `0 ≤ pesoDisponibleKg ≤ pesoInicialKg` · `costoKg ≥ 0` · humedad entre **8 y 15 %** · factor entre **70 y 140** |
| Secado | EN_CURSO no tiene `fechaFin` · factor entre 70 y 140 |
| SecadoSublote | `pesoEnviadoKg > 0` |
| Gasto | `concepto` no vacío · `monto > 0` · `secadoId != null` si y solo si `aplicaA == SECADO` |
| GastoSublote | `montoAsignado > 0`; `Gasto.repartoEsValido(reparto)` comprueba que la suma sea igual al monto |
| Compra / Venta | `totalPagado` / `totalRecibido` ≥ 0 |
| VentaSublote | `pesoKg > 0` y `precioKg > 0` |

Las constantes de rango están en `Sublote.kt` (`HUMEDAD_MIN/MAX_PORCENTAJE`, `FACTOR_RENDIMIENTO_MIN/MAX`).

## 5. Observaciones

- `Calidad`, `TipoDocumento` y `Fecha` ahora **viven en `data/model`** (antes estaban en `data/purchase`), así el modelo no depende del paquete del formulario.
- **Nombres sin choque:** se borró el `Productor` viejo de `data/purchase` (el formulario usa el de `data.model`, con `id = 0` por defecto) y el `Sublote` viejo pasó a llamarse `CafeValidado`.
- **`tiposCafe`** (lista de textos del formulario) se arma desde el enum `TipoCafe`: hay una sola fuente. `TipoCafe.desdeEtiqueta("Verde")` convierte el texto al enum.
- **Dinero:** el formulario aún usa `Double` (`CafeValidado.precioKg`); el modelo usa `Long`. Convertir siempre con `Double.aPesos()` (redondea al peso más cercano).Al mostrar dinero pasa lo mismo:\formatoDinero´usa 'aPesos()' para que el total del paso 3 se guarde en el Room (truncar con 'toLong()´mostraba 1 peso menos.
- **Merma:** `SecadoConDetalle.mermaPorcentaje` usa `calcularMermaPorcentaje`. Sin kg enviados devuelve `0.0` (la función exige `kgInicial > 0`).
- **Al confirmar una compra (paso 3)** el ViewModel haría: productor (o `null`) → `Compra` → por cada `CafeValidado`: buscar/crear `Lote` → `Sublote(pesoInicialKg = pesoDisponibleKg = peso, costoKg = precio.aPesos())`.
- **Pendiente de confirmar con el equipo:** la regla de reparto de un gasto entre sublotes (hoy se propone en proporción a los kg). El modelo solo valida que la suma coincida con el monto.

## 6. Verificación

Los archivos del paquete `data/model` compilan con la versión de Kotlin del proyecto y la suite de pruebas completa pasa (`./gradlew testDebugUnitTest`). Las pruebas del modelo reproducen las cifras del Figma: secado 290 kg → 270 kg secos, merma 20 kg (6,9 %), valor de la merma $ 280.000; sublote de 120 kg × $ 14.000 = $ 1.680.000; venta de 150 kg × $ 20.000 = $ 3.000.000.

## 5. Negocio (primera entidad de Room)

**Código:** `data/local/` (`NegocioEntity`, `NegocioDao`, `AppDatabase`) y `data/negocio/` (repositorio y reglas).

| Campo | Notas |
|---|---|
| `uid` (PK) | uid de Firebase Auth. Un negocio por cuenta. |
| `nombre`, `telefono` | Texto recortado. Teléfono: celular colombiano de 10 dígitos que empieza por 3. |
| `tipo` | Nombre del enum: `COMPRAVENTA`, `COOPERATIVA` o `PERSONALIZADO`. |
| `capacidadBodegaKg` | `0` = "sin configurar" (estado propio); no confundir con bodega vacía. |
| `pesoBultoKg` | Valor inicial 40,7. |
| `creadoEn` | Milisegundos. |

- Firebase Auth solo guarda correo, contraseña y nombre; nombres y apellidos **no** se copian a Room y la contraseña nunca.
- Se crea al terminar el registro (`AuthEvent.Registered`). Si una cuenta no lo tiene (o se reinstaló la app), se crea desde Ajustes → Información de empresa, que conserva capacidad, bulto y fecha de creación al editar.
- `AppDatabase` (archivo `cafesmart.db`, versión 2, sin esquema exportado) es la base única. La versión 2 agrega `ProductorEntity`, `CompraEntity`, `LoteEntity` y `SubloteEntity` (en `data/local/`, cada una con su DAO: `insertar`, `listar`, `buscarPorId`). Además: `LoteDao.buscarPorTipoYCalidad`, `ProductorDao.buscarPorDocumento` y `ProductorDao.actualizar`.
- Las entidades de Room son clases aparte de las data classes de `data/model` (que siguen validando las reglas). Enums como texto (nombre del enum), fechas en milisegundos UTC (`fechaAMilis`), dinero en `Long`.
- En compras, ventas y gastos nuevos, `fecha` conserva el día elegido y la hora local de registro. Inicio usa esa hora para ordenar los movimientos del día. Los registros anteriores conservan su fecha original y se ordenan por id dentro de cada tipo cuando no tienen hora.
- Llaves foráneas con `RESTRICT`: `compra.productor_id`, `sublote.lote_id`, `sublote.compra_id`, `gasto_sublote.gasto_id` y `gasto_sublote.sublote_id`. `sublote.secado_id` y `gasto.secado_id` quedan sin llave foránea hasta que exista la tabla de Secado.
- **Gastos (la base sube a la versión 3):** `GastoEntity` y `GastoSubloteEntity` con `GastoDao`, que guarda el gasto y su reparto en una sola transacción (si un sublote del reparto no existe, no se guarda nada) y lee los gastos de un sublote con lo que le tocó (`montoAsignado`). El repositorio es `RoomGastosRepository` (`data/gastos/`); `gastosRegistrados()` entrega todos los gastos, con su monto completo, para el Resumen y el Historial financiero.
- Índices únicos: `productor.documento` y `lote(tipo_cafe, calidad)`.
- Si cambias el esquema mientras la app no esté publicada, desinstálala del emulador (borra también el Negocio: se vuelve a llenar en Ajustes → Información de empresa).

## 7. Compras en Room

**Código:** `data/purchase/PurchaseRepository.kt` (interfaz + `RoomPurchaseRepository`), `data/local/Transaccion.kt` y `data/inventario/OrigenOcupacionRoom.kt`.

- **Confirmar la compra** (`PurchaseViewModel.confirmarCompra` → `PurchaseRepository.registrarCompra`) guarda en **una sola transacción** la `Compra` (`totalPagado` = suma de peso × precio, en pesos), el `Lote` de cada café (se busca por tipo y calidad y se crea si no existe) y un `Sublote` por cada café (`pesoInicialKg = pesoDisponibleKg`, `costoKg` = precio por kg, `fechaIngreso` = fecha de la compra). Si algo falla no queda nada guardado.
- **Productores:** se leen y se guardan en Room (`listarProductores`, `guardarProductor`, `actualizarProductor`). Antes de guardar se busca el documento (`buscarPorDocumento`); si ya existe el resultado es `DocumentoRepetido` y la pantalla muestra "Este documento ya está registrado" en vez de una falla de la base. "Sin registrar" se guarda con `productorId = null`.
- **Kilos en bodega:** `OrigenOcupacionRoom.kgOcupados()` = suma del peso disponible de los sublotes con existencia (los agotados no cuentan). El aviso de "Compra registrada" se calcula **antes** de guardar, con la ocupación de ese momento, para no contar la compra dos veces.
- Versión de la base: sigue en 2 (`Productor`, `Compra`, `Lote` y `Sublote` ya estaban). Quien tenga instalada una versión anterior debe desinstalar la app y volver a llenar Información de empresa; no se escribe migración mientras la app no esté publicada.

## Ventas en el Resumen y el Historial financiero

- `OrigenFinancieroRoom.ventas()` (`data/finanzas/`) lee las ventas de Room y arma una `VentaRegistrada` por cada sublote vendido con `ventasRegistradas` (`VentasYMermaRoom.kt`, una función pura): fecha, kg, precio de venta, costo por kg del sublote, cliente ("Sin registrar" si la venta no tiene) y detalle ("Café seco · 200 kg"). `VentaDao.listarDetalles()` entrega las filas de `venta_sublote`. Con ellas `ventasConectadas` pasa a `true` y el Resumen deja de mostrar "No disponible". Las ventas guardadas desde la versión 6 usan el costo y los gastos registrados al vender (costo histórico); los gastos que llegan después se reconocen como ajustes en su fecha.
- **Gastos asociados a una venta** (`VentaRegistrada.gastos`): los repartidos al sublote en `gasto_sublote` más la parte que le toca de los gastos del secado del que nació el sublote (un secado deja un sublote por calidad, así que su gasto se reparte entre ellos en proporción a los kg iniciales de cada uno: cada gasto de secado cuenta una sola vez entre todos), y todo eso en proporción a `kg vendidos ÷ peso inicial` del sublote (nunca más del 100 %). El reparto por kg es el que el equipo ya usa por defecto para los gastos de sublotes (ver `GastoSublote`). Si el sublote seco salió de un secado, también recibe la parte de los gastos de los sublotes verdes que se enviaron (por kg enviado). Los gastos generales no se cargan a ninguna venta: el Resumen los resta aparte de la utilidad, como dice RF-G-58. **Pendiente de confirmar con el equipo** esa regla y el reparto en ventas parciales.

## Merma de los ajustes de peso (tarjeta #87, PR #58)

Extensión de las reglas de negocio (RF-G-31), decidida por el equipo. Base de datos versión 10 (`MIGRACION_8_9` y `MIGRACION_9_10`). Código: `data/model/CostoMerma.kt` y `data/local/CostoSubloteDao.kt`.

- **Tipos de ajuste** (`ajuste_sublote.tipo`):
  - `MERMA` (pérdida física por almacenamiento o manipulación). Es merma: se ve en kg, % y pesos.
  - `CORRECCION` (corrección de registro sin cambio en lo pagado). No es merma, pero lo pagado sigue: su costo se reparte igual.
  - `CORRECCION_CON_PAGO` (también se corrigió lo pagado). Los kg corregidos nunca se pagaron: cada uno resta su precio de compra (`kg_costo` del ajuste = kg corregidos). La merma anterior sigue repartida.
  - Los ajustes anteriores a la versión 9 quedan como `MERMA`.
- **Costo:** el precio de compra (`sublote.costo_kg`) no cambia. Cada sublote tiene "kg de compra pendientes": peso inicial − kg de compra de ventas − kg de compra de envíos a secado (sin los cancelados) − kg de compra de ajustes con pago corregido. El costo efectivo por kg = `costo_kg × pendientes ÷ disponibles`. Solo se calcula si el sublote tiene un ajuste que bajó el peso; sin ajustes nada cambia.
- **Ventas y envíos a secado** guardan sus kg de compra al registrarse (`kg_costo`). No se recalculan después: un ajuste posterior no cambia ventas ya confirmadas.
- **Ejemplo:** compra de 100 kg a $ 10.000 ($ 1.000.000), baja a 90 kg y se venden a $ 12.000.
  - Pérdida física o corrección sin cambio de pago: costo $ 1.000.000, utilidad $ 80.000.
  - Corrección con pago corregido (se pagaron $ 900.000): costo $ 900.000, utilidad $ 180.000.
- **Ventas parciales y varios ajustes:** cada venta lleva su parte de los kg de compra. El redondeo a pesos se reparte por sublote en orden de venta, para que la suma dé el costo exacto.
- **Gastos del sublote:** ya se pagaron, así que ningún ajuste los borra. Se reconocen en proporción a los "kg de gasto" (`kg_gasto` de ventas y envíos a secado): la misma cuenta de los kg de compra pero sin restar las correcciones. Así salen completos una sola vez. Los gastos generales se restan aparte, como antes.
- **Ejemplo con gasto:** a la compra anterior se le carga un gasto de $ 50.000 y se corrige a 90 kg con pago: costo $ 900.000 y gastos $ 50.000, utilidad $ 130.000.
- **Peso nuevo > 0:** se mantiene la regla actual (decisión del equipo).
