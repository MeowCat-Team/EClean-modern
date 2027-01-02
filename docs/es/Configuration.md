# Configuración

[Volver al inicio](index.md) · [Comandos y menús](Commands.md)

Esta página trata tres cosas: dónde están los archivos de configuración, qué significa cada campo y cómo confirmar que los cambios surten efecto. Para ver el uso completo de los comandos, consulta [Comandos y menús](Commands.md).

## Qué ocurre por defecto

Con EClean instalado y sin cambiar ninguna configuración, el perfil `normal` tiene el siguiente efecto real:

| Módulo | Valor predeterminado de la plantilla | Efecto real |
| --- | --- | --- |
| `drop` | `enabled: true`, `mode: keep-matching`, `matchers: []` | Elimina todos los objetos caídos no protegidos |
| `living` | `enabled: true`, `mode: remove-matching`, `matchers: []` | No limpia ninguna criatura |
| `chunkDensity` | `enabled: true`, `entityLimits: {}` | No elimina entidades |
| `trashcan` | `enabled: true`, `clearIntervalSeconds: 600` | Recupera los objetos caídos eliminados; las entradas se conservan 600 segundos; el contenido se pierde tras reiniciar |

> **Nota:** `drop.mode: keep-matching` con `matchers: []` no significa «no limpiar nada», sino «no conservar ningún objeto caído sin protección». De forma predeterminada, `protectEnchanted`, `protectLore` y `protectWrittenBook` son `false`, por lo que los objetos encantados, los objetos con lore y los libros escritos también se eliminan (de forma predeterminada entran primero en la papelera). Antes de pasar a producción, ejecuta `/eclean clean --preview`.

## Dónde están los archivos de configuración

Las rutas de la tabla siguiente son relativas al directorio de datos de EClean del servidor:

| Plataforma | Directorio de datos | Archivo de configuración predeterminado |
| --- | --- | --- |
| Paper / Folia / Purpur | `plugins/EClean-Modern/` | `config/normal/config.yml` |
| Fabric / NeoForge | `config/eclean/` | `config/normal/config.yml` |
| Proxy Velocity | `plugins/eclean/config-sync/` | Consulta [Configuración centralizada de Velocity](Velocity.md) |

El `config.yml` de la raíz del directorio de datos solo sirve para elegir el perfil:

```yaml
profile: normal
```

- `normal` (predeterminado): un solo archivo, `config/normal/config.yml`, adecuado para la mayoría de servidores. También puedes incluir en él un nodo `advanced` opcional.
- `dev`: se divide en varios archivos por función, para administradores que quieren ver todos los campos. No es un modo de desarrollo o pruebas y no relaja ninguna protección de limpieza.

Correspondencia de archivos de `dev`:

| Archivo | Contenido |
| --- | --- |
| `config/dev/config.yml` | `global` |
| `config/dev/cleanup.yml` | `cleanup` |
| `config/dev/drop.yml` | `drop` |
| `config/dev/living.yml` | `living` |
| `config/dev/chunk-density.yml` | `chunkDensity` |
| `config/dev/trashcan.yml` | `trashcan` |
| `config/dev/per-world.yml` | `perWorld` |
| `config/dev/advanced.yml` | `advanced` |

Ambos perfiles admiten el mismo conjunto completo de campos y no se heredan entre sí. Cambiar de perfil reemplaza todo el conjunto de reglas de limpieza.

Cómo cambiar:

- Edita `profile: normal|dev` en el `config.yml` de la raíz y reinicia; o
- Ejecuta `/eclean config profile normal|dev` para cambiar de inmediato y recargar en caliente.

Comandos de comprobación habituales:

| Comando | Función |
| --- | --- |
| `/eclean config show` | Muestra el perfil actual y las rutas de los archivos de configuración |
| `/eclean config validate` | Valida en modo de solo lectura el perfil actual y los archivos de idioma en disco; no migra, no crea archivos ni activa servicios |
| `/eclean config diff` | Compara la configuración en ejecución con la configuración candidata en disco y muestra los cambios con los valores antiguos y nuevos, sin recargar |
| `/eclean config effective [nombre-del-mundo]` | Muestra las reglas en ejecución; si indicas un mundo, lista los interruptores, la distancia y los intervalos sobrescritos de ese mundo y su origen |
| `/eclean reload` | Valida y aplica la configuración y los archivos de idioma |

En la primera actualización desde una versión anterior, EClean valida primero la configuración antigua, migra a `normal` las reglas de protección, los mundos deshabilitados y los interruptores de funciones existentes, y conserva permanentemente los archivos originales en `config-backup-<marca-de-tiempo>/`. Las configuraciones de funciones antiguas que falten no activan automáticamente la limpieza; los campos no reconocidos deben corregirse primero.

## Un ejemplo completo de configuración normal

A continuación se enumeran todos los campos que admite `normal`, con sus valores predeterminados. Puedes copiar todo el bloque y editarlo según tus necesidades; los campos omitidos usan los valores predeterminados integrados.

```yaml
global:
  language: zh_cn
  debug: false
  debugCooldownMillis: 1000

cleanup:
  intervalSeconds: 600
  cron: null
  cleanWhenNoPlayers: true
  broadcastWhenNoPlayers: true
  alertEnabled: false
  alertEntityThreshold: 500
  alertCheckIntervalSeconds: 600

drop:
  enabled: true
  disabledWorlds: []
  mode: keep-matching
  protectEnchanted: false
  protectLore: false
  protectWrittenBook: false
  matchers: []
  maxDistance: null
  typeRules: {}

living:
  enabled: true
  disabledWorlds: []
  mode: remove-matching
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
  protectTamed: true
  protectAllay: true
  matchers: []
  maxDistance: null
  typeRules: {}

chunkDensity:
  enabled: true
  disabledWorlds: []
  protectTamed: true
  protectAllay: true
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
  alertThreshold: 50
  entityLimits: {}

trashcan:
  enabled: true
  collectFromDropCleanup: true
  clearIntervalSeconds: 600
  stacking:
    enabled: true
    sortByCount: true
    showRemainingTimeInLore: true
  despawnRecovery:
    enabled: false
    disabledWorlds: []
    matchers: []

perWorld:
  worlds: {}

advanced:
  menu:
    primaryColor: "<gold>"
    secondaryColor: "<gray>"
    accentColor: "<yellow>"
  scheduler:
    cleanupTickIntervalTicks: 20
    trashcanTickIntervalTicks: 20
    chunkScanBatchSize: 100
    chunkScanIntervalTicks: 10
  papi:
    enabled: true
  bStats:
    enabled: true
  update:
    enabled: true
```

## Referencia rápida de campos

### global

| Campo | Valor predeterminado | Descripción |
| --- | --- | --- |
| `language` | `zh_cn` | Idioma que usan la consola, las fuentes que no son jugadores y los jugadores sin traducción disponible; de forma predeterminada, los jugadores siguen el idioma de su cliente |
| `debug` | `false` | Si se emiten mensajes de depuración; también puedes alternarlos temporalmente con `/eclean debug` |
| `debugCooldownMillis` | `1000` | Ventana de tiempo (milisegundos) para agrupar mensajes de depuración idénticos; debe ser ≥ 0 |
| `updateCheck` | `true` | Interruptor heredado de comprobación de actualizaciones, aún compatible; en las configuraciones nuevas se recomienda `advanced.update.enabled` |

### cleanup

| Campo | Valor predeterminado | Descripción |
| --- | --- | --- |
| `intervalSeconds` | `600` | Intervalo de la limpieza automática en segundos; debe ser ≥ 1; se ignora si `cron` está habilitado |
| `cron` | `null` | Quartz Cron, por ejemplo `0 0 3 * * ?`; `null` o una cadena vacía indica programación por intervalo |
| `cleanWhenNoPlayers` | `true` | Si la limpieza automática se ejecuta igualmente cuando no hay jugadores en línea; si se establece en `false`, solo se restringe la limpieza automática y los administradores aún pueden ejecutarla manualmente |
| `broadcastWhenNoPlayers` | `true` | Si los anuncios de limpieza se transmiten igualmente cuando no hay jugadores en línea |
| `alertEnabled` | `false` | Si se habilitan las alertas de cantidad por mundo y por tipo de entidad |
| `alertEntityThreshold` | `500` | Se avisa cuando la cantidad alcanza este valor; debe ser ≥ 0; se cuenta por separado según «mundo + tipo de entidad» y se activa al alcanzarlo |
| `alertCheckIntervalSeconds` | `600` | Intervalo de comprobación de las alertas de cantidad en segundos; debe ser ≥ 1 |

### drop

| Campo | Valor predeterminado | Descripción |
| --- | --- | --- |
| `enabled` | `true` | Si se habilita la limpieza de objetos caídos; si se establece en `false`, ni la limpieza automática ni la manual de objetos caídos eliminan nada |
| `disabledWorlds` | `[]` | Mundos excluidos de la limpieza de objetos caídos; regex de coincidencia con la cadena completa |
| `mode` | `keep-matching` | `remove-matching` solo limpia las coincidencias; `keep-matching` conserva las coincidencias y limpia el resto |
| `blacklistMode` | `false` | Campo heredado; un `mode` explícito tiene prioridad; no lo uses en configuraciones nuevas |
| `protectEnchanted` | `false` | Protege los objetos encantados |
| `protectLore` | `false` | Protege los objetos con lore |
| `protectWrittenBook` | `false` | Protege los libros escritos firmados y los libros y plumas con contenido; los libros y plumas en blanco siguen tratándose según las demás reglas |
| `matchers` | `[]` | Lista de regex que coinciden con tipos de objeto; coincidencia con la cadena completa |
| `maxDistance` | `null` | Solo limpia objetos caídos a más de esta distancia (en bloques) del jugador más cercano; `null` significa sin límite |
| `typeRules` | `{}` | Sobrescrituras exactas por tipo de objeto; las claves son nombres de tipo exactos y pueden definir `enabled` y `maxDistance` |

Ejemplo de `typeRules`:

```yaml
drop:
  maxDistance: 8
  typeRules:
    DIAMOND:
      enabled: false
    DIRT:
      maxDistance: 4
```

`DIAMOND` no participa en la limpieza de objetos caídos; `DIRT` solo se limpia si está a más de 4 bloques del jugador más cercano; los demás tipos usan el `maxDistance: 8` global. El `maxDistance` de `typeRules` tiene prioridad sobre la distancia global y la de `perWorld`.

### living

| Campo | Valor predeterminado | Descripción |
| --- | --- | --- |
| `enabled` | `true` | Si se habilita la limpieza de criaturas |
| `disabledWorlds` | `[]` | Mundos excluidos de la limpieza de criaturas; regex de coincidencia con la cadena completa |
| `mode` | `remove-matching` | Igual que `drop.mode` |
| `blacklistMode` | `true` | Campo heredado; un `mode` explícito tiene prioridad |
| `settings.cleanNamed` | `false` | Si se limpian las criaturas con nombre personalizado |
| `settings.cleanLeashed` | `false` | Si se limpian las criaturas con correa |
| `settings.cleanMounted` | `false` | Si se limpian las criaturas que van montadas o son montadas |
| `protectTamed` | `true` | Protege las criaturas domesticadas |
| `protectAllay` | `true` | Protege a los allay |
| `matchers` | `[]` | Lista de regex que coinciden con tipos de entidad; coincidencia con la cadena completa |
| `maxDistance` | `null` | Solo limpia criaturas a más de esta distancia del jugador más cercano; `null` significa sin límite |
| `typeRules` | `{}` | Sobrescrituras exactas por tipo de entidad; las claves son nombres de tipo exactos y pueden definir `enabled` y `maxDistance` |

### chunkDensity

| Campo | Valor predeterminado | Descripción |
| --- | --- | --- |
| `enabled` | `true` | Si se habilita la limpieza de chunks densos |
| `disabledWorlds` | `[]` | Mundos excluidos de la limpieza de densidad; regex de coincidencia con la cadena completa |
| `protectTamed` | `true` | Protege las criaturas domesticadas; es un ajuste propio del módulo de densidad y no se sobrescribe con `living` |
| `protectAllay` | `true` | Protege a los allay |
| `settings.cleanNamed` | `false` | Si las reglas de densidad pueden limpiar criaturas con nombre personalizado |
| `settings.cleanLeashed` | `false` | Si las reglas de densidad pueden limpiar criaturas con correa |
| `settings.cleanMounted` | `false` | Si las reglas de densidad pueden limpiar criaturas que van montadas o son montadas |
| `alertThreshold` | `50` | Se avisa cuando la cantidad de un único tipo de entidad en un chunk supera estrictamente este valor; el conteo incluye las entidades protegidas |
| `entityLimits` | `{}` | Límites por chunk y por tipo de entidad; las claves son regex y los valores son enteros no negativos; si está vacío, no se elimina ninguna entidad |

`chunkDensity` solo cuenta y limpia criaturas (sin jugadores ni objetos caídos). Primero se aplican los ajustes de protección y después se aplica `entityLimits`: varios tipos de entidad que coinciden con la misma regex comparten ese límite; las reglas superpuestas se ejecutan en el orden de la configuración y los objetos que ya eliminó una regla anterior no vuelven a contarse en las siguientes. El conteo de `alertThreshold` se realiza antes del filtro de protección, por lo que las entidades protegidas también cuentan para la alerta.

### trashcan

| Campo | Valor predeterminado | Descripción |
| --- | --- | --- |
| `enabled` | `true` | Si se habilita la papelera compartida; si se desactiva, la limpieza de objetos caídos los elimina directamente sin recuperarlos |
| `collectFromDropCleanup` | `true` | Si la limpieza de objetos caídos los guarda en la papelera; también requiere que `trashcan.enabled` sea `true` |
| `clearIntervalSeconds` | `600` | Tiempo de vida en segundos de cada entrada agrupada; debe ser ≥ 1; `null` indica que no caducan por tiempo dentro de este proceso |
| `stacking.enabled` | `true` | Si los objetos idénticos se fusionan automáticamente en una sola entrada |
| `stacking.sortByCount` | `true` | Si las entradas se ordenan por cantidad de forma descendente |
| `stacking.showRemainingTimeInLore` | `true` | Si se muestra el tiempo de vida restante en la descripción (lore) de la entrada |
| `despawnRecovery.enabled` | `false` | Si se recuperan los objetos caídos que desaparecen de forma natural; requiere `trashcan.enabled` |
| `despawnRecovery.disabledWorlds` | `[]` | Mundos excluidos de la recuperación de desapariciones naturales; regex de coincidencia con la cadena completa |
| `despawnRecovery.matchers` | `[]` | Regex de tipos de objeto que se recuperan; coincidencia con la cadena completa; si está vacío, no se recupera ningún objeto |

La papelera se almacena en memoria: el contenido, las fechas de caducidad, el historial y los contadores acumulados de eliminaciones no se conservan tras reiniciar el servidor. Fusionar objetos nuevos no prolonga la fecha de caducidad de las entradas existentes.

### perWorld

| Campo | Valor predeterminado | Descripción |
| --- | --- | --- |
| `worlds.<mundo>.enabled` | Sin definir | Si se establece en `false`, los objetos caídos, las criaturas y la limpieza de densidad de ese mundo quedan excluidos de la limpieza automática y manual, así como de la programación automática |
| `worlds.<mundo>.intervalSeconds` | Sin definir | Sobrescribe el intervalo de limpieza automática de ese mundo (segundos); debe ser ≥ 1; no se puede usar junto con `cleanup.cron` |
| `worlds.<mundo>.dropMaxDistance` | Sin definir | Sobrescribe `drop.maxDistance` para ese mundo |
| `worlds.<mundo>.livingMaxDistance` | Sin definir | Sobrescribe `living.maxDistance` para ese mundo |

Las claves de `perWorld.worlds` son nombres de mundo exactos, no regex. Paper / Folia / Purpur usan el nombre de la carpeta del mundo, por ejemplo `world` o `world_nether`; Fabric / NeoForge usan el ID de dimensión, por ejemplo `minecraft:overworld` o `minecraft:the_nether`. Las claves que contienen dos puntos deben ir entre comillas en YAML.

### advanced

| Campo | Valor predeterminado | Descripción |
| --- | --- | --- |
| `menu.primaryColor` | `<gold>` | Color del título del menú; debe ser una única etiqueta de color de MiniMessage |
| `menu.secondaryColor` | `<gray>` | Color del texto descriptivo |
| `menu.accentColor` | `<yellow>` | Color de las indicaciones de acción |
| `scheduler.cleanupTickIntervalTicks` | `20` | Intervalo de comprobación del temporizador de limpieza (ticks), 1–1200; no cambia los segundos reales de `intervalSeconds` |
| `scheduler.trashcanTickIntervalTicks` | `20` | Intervalo de comprobación de caducidad de la papelera (ticks), 1–1200; no cambia la caducidad real de las entradas |
| `scheduler.chunkScanBatchSize` | `100` | Número máximo de chunks que se envían por lote en cada escaneo, 1–1000 |
| `scheduler.chunkScanIntervalTicks` | `10` | Ticks de espera desde que termina el lote anterior hasta que se envía el siguiente, 1–1200 |
| `papi.enabled` | `true` | Si se registra la extensión de PlaceholderAPI; solo en Paper / Folia / Purpur y requiere PlaceholderAPI instalado |
| `bStats.enabled` | `true` | Si se habilita el envío de estadísticas a bStats |
| `update.enabled` | `true` | Si se comprueban las actualizaciones; el antiguo `global.updateCheck: false` también las desactiva |

## Modos y reglas de coincidencia

### Los dos modos de limpieza

| `mode` | `matchers` vacío | `matchers` no vacío |
| --- | --- | --- |
| `remove-matching` | No limpia ningún objeto | Solo limpia los objetos que coinciden |
| `keep-matching` | Limpia todos los objetos no protegidos | Conserva los objetos que coinciden y limpia el resto de objetos no protegidos |

En este contexto, «protección» incluye los ajustes de protección del propio módulo: `protectEnchanted`, `protectLore`, `protectWrittenBook`, `protectTamed`, `protectAllay`, `settings.*` y los tipos con `enabled: false` en `typeRules`.

### Cómo escribir las regex

Las claves de `matchers`, `disabledWorlds` y `entityLimits` son regex de Java y se comparan con la **cadena completa**, no como «contiene». Patrones habituales:

| Patrón | Qué coincide |
| --- | --- |
| `DIAMOND` | Solo `DIAMOND`; no coincide con `DIAMOND_BLOCK` ni `DIAMOND_ORE` |
| `DIAMOND.*` | `DIAMOND`, `DIAMOND_BLOCK`, `DIAMOND_ORE`, etc. |
| `ZOMBIE` | Solo `ZOMBIE`; no coincide con `ZOMBIE_VILLAGER` |
| `ZOMBIE.*` | `ZOMBIE`, `ZOMBIE_VILLAGER`, etc. |
| `.*` | Todo |
| `EXAMPLE:.*` | Todos los tipos de mod del espacio de nombres `EXAMPLE` |
| `world.*` | Nombres de mundo como `world`, `world_nether` y `world_the_end` |

- Los tipos de vanilla no llevan espacio de nombres, por ejemplo `DIAMOND` o `ZOMBIE`.
- Los tipos de mod son `espacio-de-nombres:ruta` en mayúsculas, por ejemplo `EXAMPLE:CUSTOM_MOB`.
- Las claves de `typeRules` y `perWorld.worlds` son cadenas exactas, no regex.
- En YAML se recomienda entrecomillar las claves de regex, sobre todo si contienen caracteres como `*`, `?` o `[`, por ejemplo `"ZOMBIE.*": 30`.

### Límites de distancia

`drop.maxDistance` y `living.maxDistance` indican que solo se limpian los objetos que están **más lejos** que ese valor del jugador más cercano. `null` significa sin límite. Cuando no hay jugadores en línea, se considera que están «más lejos», por lo que se limpian. El `maxDistance` de `typeRules` tiene prioridad sobre el valor global y sobre las sobrescrituras de `perWorld`.

## Escenarios comunes

### Limpiar solo objetos caídos de piedra y tierra

```yaml
drop:
  enabled: true
  mode: remove-matching
  matchers: ["STONE", "DIRT"]
living:
  enabled: false
chunkDensity:
  enabled: false
```

`STONE` no coincide con `STONE_SLAB`; para limpiar también las variantes, usa `STONE.*`.

### Limpiar solo zombis (incluidos aldeanos zombi, etc.)

```yaml
drop:
  enabled: false
chunkDensity:
  enabled: false
living:
  enabled: true
  mode: remove-matching
  matchers: ["ZOMBIE.*"]
```

Si solo quieres limpiar zombis normales, usa `ZOMBIE`.

### Excluir por completo un mundo de la limpieza

```yaml
perWorld:
  worlds:
    world_nether:
      enabled: false
```

Fabric / NeoForge:

```yaml
perWorld:
  worlds:
    "minecraft:the_nether":
      enabled: false
```

También puedes excluir un mundo por separado en `disabledWorlds` de cada módulo, por ejemplo `drop.disabledWorlds: ["world_nether"]`; sin embargo, `perWorld.worlds.<mundo>.enabled: false` desactiva a la vez la limpieza de objetos caídos, criaturas y densidad de ese mundo.

### Cambiar el intervalo de limpieza automática

```yaml
cleanup:
  intervalSeconds: 1800
  cron: null
```

Si antes había un `cron` configurado, cámbialo primero a `null`. Si `perWorld` tiene un `intervalSeconds` para algún mundo, no se puede habilitar `cleanup.cron` al mismo tiempo.

### Limpiar a las 3 de la madrugada todos los días

```yaml
cleanup:
  cron: "0 0 3 * * ?"
  intervalSeconds: 600
```

Cuando `cron` está habilitado, `intervalSeconds` ya no determina el horario de la limpieza automática. `cron` usa el formato de Quartz, no el formato de cinco campos de crontab de Linux. Tampoco se puede escribir `intervalSeconds` en `perWorld`; de lo contrario, la validación fallará.

### Proteger criaturas con nombre, domesticadas, con correa o montadas

```yaml
living:
  protectTamed: true
  protectAllay: true
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
chunkDensity:
  protectTamed: true
  protectAllay: true
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
```

`living` y `chunkDensity` tienen cada uno su propio conjunto de ajustes de protección y no se heredan entre sí. Cambiar uno de los módulos no afecta al otro.

### Limpiar solo objetos caídos lejos de los jugadores

```yaml
drop:
  maxDistance: 8
```

Los objetos caídos a no más de 8 bloques del jugador más cercano no se limpian; solo se limpian los que están a más de 8 bloques. Cuando no hay jugadores en línea, todos los objetos caídos se consideran más allá del límite.

### Desactivar la comprobación de actualizaciones y bStats

```yaml
advanced:
  update:
    enabled: false
  bStats:
    enabled: false
```

El antiguo `global.updateCheck: false` sigue desactivando la comprobación de actualizaciones; en las configuraciones nuevas se recomienda usar `advanced.update.enabled`.

### Eliminar directamente los objetos caídos sin recuperarlos

```yaml
trashcan:
  enabled: false
```

O bien conserva la papelera pero desactiva la recuperación de objetos caídos:

```yaml
trashcan:
  enabled: true
  collectFromDropCleanup: false
```

Si se desactiva cualquiera de los dos, la limpieza de objetos caídos los elimina directamente sin enviarlos a la papelera.

### Papelera sin caducidad por tiempo

```yaml
trashcan:
  clearIntervalSeconds: null
```

Las entradas no caducan por tiempo únicamente dentro del proceso actual del servidor; tras reiniciar se pierden todas igualmente.

### Recuperar objetos caídos que desaparecen de forma natural

```yaml
trashcan:
  enabled: true
  despawnRecovery:
    enabled: true
    disabledWorlds: []
    matchers: ["DIAMOND", "DIAMOND.*"]
```

Solo se recuperan los tipos de objeto que coinciden; si `matchers` está vacío, no se recupera ningún objeto. Solo se gestionan las desapariciones naturales, no los objetos caídos que recogen los jugadores ni los que elimina la limpieza.

### Activar alertas de cantidad de entidades

```yaml
cleanup:
  alertEnabled: true
  alertEntityThreshold: 500
  alertCheckIntervalSeconds: 600
```

Las cantidades se cuentan por mundo y por tipo de entidad, y se avisa a los jugadores en línea con el permiso `eclean.alerts` cuando la cantidad alcanza el umbral. No es lo mismo que `chunkDensity.alertThreshold`: este último cuenta un único tipo de entidad por chunk y solo se indica en los resultados de la limpieza de densidad.

### Desactivar temporalmente toda la limpieza

```yaml
drop:
  enabled: false
living:
  enabled: false
chunkDensity:
  enabled: false
```

Desactivar un módulo también impide que los comandos manuales `/eclean clean ...` eliminen objetos de ese módulo. Actualmente no existe un interruptor independiente para desactivar solo la limpieza automática; si necesitas conservar la limpieza manual, no desactives los módulos y ten en cuenta que la limpieza automática seguirá ejecutándose según el intervalo o Cron.

## Cómo verificar los cambios y qué hacer si algo sale mal

Orden recomendado:

1. `/eclean config validate`: solo comprueba el perfil actual y los archivos de idioma en disco; no aplica cambios.
2. `/eclean config diff`: muestra qué campos difieren de la configuración en ejecución; no recarga.
3. `/eclean reload`: valida y aplica la configuración y los archivos de idioma; si falla, se sigue usando la última configuración válida.
4. `/eclean config effective [nombre-del-mundo]`: confirma las reglas en ejecución, las sobrescrituras por mundo y su origen.
5. `/eclean clean --preview`: muestra una vista previa de los objetos que se limpiarían realmente, sin eliminarlos, sin escribir en el historial y sin modificar las cuentas atrás.

Si la primera carga al iniciar falla, la limpieza automática y manual y la recuperación se pausan; corrige los archivos y ejecuta `/eclean reload` para reanudarlas. Si se elimina un archivo de configuración existente, también se produce un error y no se regeneran reglas predeterminadas que podrían ampliar el alcance de las eliminaciones.

Antes de modificar reglas de alcance amplio, se recomienda copiar el directorio de datos o, al menos, el directorio `config/`. El directorio `config-backup-<marca-de-tiempo>/` que genera la actualización desde una versión anterior se conserva permanentemente; no lo sigas editando como si fuera la configuración en uso.

## Idioma y interfaz

- Los subservidores muestran las respuestas de comandos, los menús, los anuncios de limpieza y las alertas en el idioma del cliente de Minecraft de cada jugador; no se necesita ningún mod en el cliente. Después de cambiar el idioma, los menús que estén abiertos se pueden cerrar y volver a abrir.
- La consola, las fuentes de comandos que no son jugadores y los jugadores sin traducción disponible usan `global.language`, que de forma predeterminada es `zh_cn`.
- Idiomas integrados: `zh_cn`, `zh_tw`, `en_us`, `ja_jp`, `ko_kr`, `de_de`, `fr_fr`, `es_es`, `pt_br`, `ru_ru`. Otras variantes regionales del mismo idioma usan la traducción correspondiente; por ejemplo, `zh_hk` usa chino tradicional, `es_mx` usa español y `en_gb` usa inglés.
- Puedes sobrescribir parte de los textos o añadir un idioma nuevo en `lang/<código-de-idioma>.yml` del directorio de datos, por ejemplo `lang/fr_ca.yml`. Conserva los marcadores como `{world}` y las etiquetas de MiniMessage; guarda y ejecuta `/eclean reload`. Las entradas que falten o sean incompatibles vuelven al idioma integrado o al del servidor; los archivos de idioma adicionales con formato incorrecto registran una advertencia y se omiten, y los archivos de traducción existentes no se sobrescriben.
- Los nombres de entidades y objetos usan las traducciones de Minecraft; los ID de juego y las claves de configuración no se traducen. La búsqueda de la papelera admite nombres de vanilla en el idioma del cliente, nombres en inglés e ID de objetos; los nombres personalizados de paquetes de recursos del cliente o de mods no están incluidos en el índice de búsqueda de vanilla.
- Los colores del menú se controlan con las tres etiquetas de color de `advanced.menu` y no modifican los metadatos de los objetos.

## Programación, escaneo y otros comportamientos

- La limpieza y las estadísticas escanean los chunks por lotes; de forma predeterminada, cada lote contiene como máximo 100 chunks y, tras completarse un lote, se esperan 10 ticks antes de enviar el siguiente. La limpieza omite los chunks descargados y los cuenta en el resultado; si las estadísticas encuentran un chunk descargado o un fallo de tarea, informan de un fallo de recopilación y conservan la última caché completa.
- En Fabric y NeoForge, cuando un módulo de limpieza está habilitado y se establece `cleanup.cleanWhenNoPlayers: true`, el servidor vacío sigue ejecutándose para realizar la limpieza programada; de lo contrario, se aplica el ajuste de pausa `pause-when-empty-seconds`. La limpieza manual que esté en curso termina primero.
- La comprobación de actualizaciones se ejecuta por primera vez unos 20 segundos después de iniciar o habilitar el plugin, y luego cada 6 horas. Las versiones se comparan con SemVer y se admite el prefijo `v`; las versiones estables solo sugieren versiones estables más nuevas y las instalaciones preliminares pueden recibir sugerencias de versiones preliminares más nuevas. Los fallos de comprobación se notifican con limitación de frecuencia y nunca se descargan ni instalan actualizaciones automáticamente.

## Siguientes pasos

- Comandos, argumentos y operaciones de menú: [Comandos y menús](Commands.md)
- Nodos de permisos y ejemplos de concesión: [Permisos](Permissions.md)
- Mostrar estadísticas en TAB y scoreboards: [Marcadores de posición de PlaceholderAPI](Placeholders.md)
- Reglas unificadas para varios subservidores: [Configuración centralizada de Velocity](Velocity.md)
