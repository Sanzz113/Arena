# Registro de ingeniería (AI_WORKFLOW)

> **Plantilla a completar por el alumno.** Las decisiones y errores de abajo son reales del desarrollo de esta
> base del proyecto; añade tus prompts reales a Junie y tus propias refactorizaciones. No inventes
> interacciones que no hayas tenido.

## 1. Prompts clave dados a Junie

| # | Prompt (literal) | Resultado | Qué cambié a mano |
|---|---|---|---|
| 1 | _(pega aquí tu prompt)_ | | |
| 2 | | | |

## 2. Decisiones arquitectónicas

| Decisión | Motivo |
|---|---|
| Servlets + JDBC puro (sin framework) | Es lo que pide el módulo: se ve explícito el acceso a datos |
| Capas Controlador → Servicio → DAO → BD | Desacoplamiento estricto; los controladores no tienen SQL ni reglas de negocio |
| Entidades como `record` y DTOs separados | Las entidades no se exponen; los DTOs admiten `null` para detectar campos ausentes |
| `TransactionManager` con `ThreadLocal<Connection>` | Los DAO no gestionan transacciones; el servicio delimita la unidad de trabajo y se hace rollback ante cualquier excepción |
| `SELECT … FOR UPDATE` en torneo y material | Evita sobrepasar aforo/stock con inscripciones o reservas concurrentes |
| Stock reservado = asignaciones de torneos activos | Cancelar o finalizar un torneo libera el material sin lógica adicional |
| HikariCP + variables de entorno | Pool eficiente y cero credenciales en el código |
| Excepciones propias mapeadas a HTTP | 400 validación, 404 no existe, 409 regla de negocio/integridad, 500 técnico |
| H2 (modo MySQL) en los tests | Tests de DAO rápidos y reproducibles sin necesitar Docker |

## 3. Errores detectados y corregidos

| Error | Causa | Corrección |
|---|---|---|
| `catch (DataAccessException \| RuntimeException e)` no compilaba | Multi-catch con tipos emparentados por herencia | Capturar solo `RuntimeException` |
| Posible desfase de horas en las fechas con MySQL | `Timestamp.valueOf` depende de la zona horaria del JVM | Usar `setObject`/`getObject` con `LocalDateTime` (JDBC 4.2) |
| Ambigüedad de `transactional(Runnable)` vs `transactional(Supplier)` | Lambdas compatibles con ambas sobrecargas | Dejar una única versión basada en `Supplier` |
| El esquema de test duplicaba el DDL | Riesgo de que divergiera de `init.sql` | El esquema de test se genera a partir del DDL de `init.sql` |

## 4. Refactorizaciones realizadas por mí

- _(completa aquí lo que hayas cambiado sobre el código generado)_

## 5. Limitaciones conocidas

- La comprobación de solape de salas no bloquea la fila de la sala: dos altas simultáneas en la misma franja podrían
  colarse. Solución posible: `SELECT … FOR UPDATE` sobre la sala o una restricción de exclusión.
- El stock se calcula globalmente, sin tener en cuenta si dos torneos activos coinciden en el tiempo.
