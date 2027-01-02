# Comandos y menús

[Volver al inicio](index.md) · [Configuración](Configuration.md)

El comando principal de los subservidores es `/eclean`, con el alias `/ecl`. Si `/ecl` entra en conflicto con otro plugin, usa `/eclean`. De forma predeterminada, todos los comandos requieren permisos de OP; consulta los nodos de permisos completos en [Permisos](Permissions.md).

## Empieza por estos tres

| Comando | Cuándo usarlo | Descripción |
| --- | --- | --- |
| `/eclean clean --preview` | Después de cambiar reglas y antes de pasar a producción | Solo cuenta los objetos que se limpiarían; no elimina entidades, no escribe en el historial ni modifica la cuenta atrás |
| `/eclean clean` | Cuando las reglas estén confirmadas y quieras ejecutar de inmediato | No muestra un aviso previo y limpia directamente; sigue sujeto a los interruptores de módulo y a las restricciones de mundo |
| `/eclean reload` | Después de cambiar la configuración | Valida y aplica la configuración y los archivos de idioma; si falla, conserva la última configuración válida y la limpieza programada vuelve a contar el tiempo |

## Comprueba la configuración después de cambiarla

| Comando | Función |
| --- | --- |
| `/eclean config show` | Muestra el perfil actual y las rutas de los archivos de configuración |
| `/eclean config validate` | Solo comprueba el perfil actual y los archivos de idioma en disco; no aplica cambios |
| `/eclean config diff` | Muestra las diferencias entre el archivo de configuración y la configuración vigente, sin recargar |
| `/eclean config effective [nombre-del-mundo]` | Muestra las reglas vigentes, las sobrescrituras por mundo y su origen |
| `/eclean config profile <normal\|dev>` | Cambia de perfil y recarga de inmediato |
| `/eclean reload` | Recarga la configuración y los archivos de idioma |

`/eclean config` sin subcomando equivale a `show`. `validate` no migra, no crea archivos ni activa servicios; `diff` solo muestra las diferencias y no aplica los cambios. Cambiar de perfil reemplaza todo el conjunto de reglas de limpieza y los perfiles no se heredan entre sí.

## Consulta el estado actual del servidor

| Comando | Función |
| --- | --- |
| `/eclean stats` | Muestra las estadísticas de entidades y chunks del mundo actual (solo jugadores) |
| `/eclean stats <nombre-del-mundo>` | Muestra las estadísticas del mundo indicado (también disponible en consola) |
| `/eclean stats gui [nombre-del-mundo]` | Abre el menú de estadísticas (solo jugadores) |
| `/eclean status all` | Muestra el estado de todos los mundos del servidor |
| `/eclean status <nombre-del-mundo>` | Muestra el estado de un solo mundo |
| `/eclean top entity [cantidad] [nombre-del-mundo]` | Muestra los tipos de entidad con mayor cantidad |
| `/eclean top chunk [cantidad] [nombre-del-mundo]` | Muestra los chunks con mayor cantidad de entidades |
| `/eclean entity <tipo-de-entidad> [nombre-del-mundo] [cantidad mínima]` | Muestra la distribución de ese tipo por chunk y solo enseña los chunks con una cantidad estrictamente mayor que la cantidad mínima; el mínimo es 0 de forma predeterminada |
| `/eclean entity <tipo-de-entidad> <nombre-del-mundo> <chunkX> <chunkZ>` | Muestra las coordenadas de las entidades de ese tipo dentro del chunk indicado |
| `/eclean players` | Muestra los jugadores en línea y sus coordenadas |
| `/eclean show` | Abre el menú de estadísticas de entidades densas (solo jugadores) |
| `/eclean history [cantidad]` | Muestra los registros de limpieza recientes; 10 de forma predeterminada y 100 como máximo |
| `/eclean debug` | Alterna los mensajes de depuración |
| `/eclean tp <nombre-del-mundo> <x> <y> <z>` | Teletransporta a las coordenadas indicadas (solo jugadores) |

Algunos ejemplos:

```text
/eclean stats world_nether
/eclean top entity 10 world
/eclean entity ZOMBIE world 20
/eclean entity ZOMBIE world 0 0
/eclean history 20
```

- La posición de los argumentos de `top` es fija: «tipo → cantidad → mundo». Si indicas un mundo, primero debes escribir la cantidad; el rango de cantidad es 1–100 y el valor predeterminado es 10. Un mundo desconocido produce un error explícito.
- Para `entity`, los tipos de vanilla se escriben como `ZOMBIE`; los tipos de mod se escriben en mayúsculas con el formato `espacio-de-nombres:ruta`, por ejemplo `EXAMPLE:CUSTOM_MOB`. Tanto el tipo de entidad como el nombre del mundo admiten autocompletado con Tab.
- `stats gui <nombre-del-mundo>` para consultar otro mundo requiere `eclean.command.stats.world` además de `eclean.command.stats.gui`.

## Vista previa y ejecución de la limpieza

| Comando | Alcance de la limpieza |
| --- | --- |
| `/eclean clean` o `/eclean clean all` | Todos los mundos y todos los módulos de limpieza (objetos caídos, criaturas y entidades densas); **no** vacía la papelera |
| `/eclean clean all <nombre-del-mundo> [--preview]` | Todos los módulos de limpieza del mundo indicado |
| `/eclean clean drop [nombre-del-mundo] [--preview]` | Solo objetos caídos |
| `/eclean clean entity [nombre-del-mundo] [--preview]` | Solo criaturas |
| `/eclean clean chunk [nombre-del-mundo] [--preview]` | Solo entidades densas |
| `/eclean clean trash [--preview]` | Vacía la papelera compartida; con `--preview` solo muestra la cantidad de objetos que se eliminarían |

- `--preview` puede colocarse en cualquier posición después de `clean` y no distingue mayúsculas de minúsculas; cualquier `--preview` requiere `eclean.command.clean.preview` y además el permiso del objetivo de limpieza correspondiente.
- Los subcomandos admiten la abreviatura de su primera letra: `all`=`a`, `entity`=`e`, `drop`=`d`, `chunk`=`c`, `trash`=`t`. Por ejemplo, `/eclean clean d --preview`.
- Al indicar un mundo, debes escribir la forma `clean all <nombre-del-mundo>`, `clean drop <nombre-del-mundo>`, etc.; no se puede omitir `all`/`drop`/`entity`/`chunk`.
- La limpieza automática y todos los `/eclean clean ...` (incluidos los que indican un mundo y `--preview`) respetan `enabled`, `disabledWorlds` y `perWorld.worlds.<mundo>.enabled` del módulo correspondiente. Indicar un mundo no omite estas restricciones; si un módulo está desactivado, la limpieza manual tampoco elimina los objetos correspondientes.
- `--preview` cuenta los objetos que seleccionan realmente las reglas, sin actualizar el contador de la última limpieza, el historial ni la cuenta atrás, y tampoco anuncia la finalización de la limpieza ni las alertas de zonas densas.
- `cleanup.cleanWhenNoPlayers: false` solo restringe la limpieza automática cuando no hay jugadores en línea; los administradores aún pueden ejecutar la limpieza manualmente mediante comandos.
- `/eclean clean` y `/eclean clean entity|drop|chunk` se ejecutan de inmediato, sin esperar un aviso previo ni una cuenta atrás.

## Papelera

| Comando | Función |
| --- | --- |
| `/eclean trash` o `/eclean trash open` | Abre la papelera compartida (solo jugadores; requiere que la papelera esté activada) |
| `/eclean trash stats` | Muestra el tipo, la cantidad y el tiempo restante de cada entrada agrupada |
| `/eclean clean trash [--preview]` | Vacía la papelera compartida; la vista previa solo muestra la cantidad que se eliminaría |

La limpieza de objetos caídos solo recupera objetos en la papelera cuando `trashcan.enabled` y `trashcan.collectFromDropCleanup` están activados; desactivar cualquiera de los dos implica eliminarlos directamente. La recuperación conserva la cantidad completa y los metadatos de los objetos; si falla, se conserva la entidad original. La papelera se almacena en memoria y su contenido no se conserva tras reiniciar.

Operaciones del menú de la papelera:

- Las cinco primeras filas son objetos y la sexta contiene los controles de paginación, clasificación, ordenación y búsqueda.
- Arrastrar desde la parte superior, cambiar objetos con las teclas numéricas y hacer doble clic para recoger no transfieren los objetos mostrados.
- En tu propio inventario de la parte inferior: clic izquierdo guarda uno, clic derecho guarda la mitad y Shift+clic izquierdo guarda la pila completa.
- Haz clic en la brújula para abrir un cuadro de búsqueda privado y escribe el nombre de vanilla del objeto en el idioma del juego (por ejemplo, `diamante`), su nombre en inglés o su ID (por ejemplo, `minecraft:diamond`). La búsqueda se limita a los tipos de objeto que hay actualmente en la papelera.
- Si hay varias coincidencias, puedes hacer clic para elegir una; si no hay coincidencias, se sugieren grafías parecidas y no se aplica ninguna corrección automáticamente. Pulsa Esc o haz clic en «Volver a la papelera» para salir; el filtro original se mantiene. Si ya hay un filtro aplicado, un clic izquierdo en la brújula lo borra y un clic derecho permite volver a editarlo.
- Paper 1.21.5–1.21.6 no dispone de Paper Dialog API, por lo que se usa una entrada de yunque privada y un menú de candidatos en cofre; en el yunque, haz clic en la ranura de salida para enviar.
- La búsqueda no lee ni envía mensajes de chat y no requiere paquetes de recursos.

«Sin caducidad programada» solo se aplica al proceso actual del servidor y no garantiza que se conserve tras reiniciar; añadir objetos nuevos a una entrada antigua no prolonga su caducidad.

## Menús y recuperación

### Menú de entidades densas

`/eclean show` abre el menú de estadísticas de entidades densas. El clic derecho muestra primero una vista previa con el chunk, el tipo de entidad y las cantidades previstas de eliminación y conservación; la limpieza solo se ejecuta tras confirmar en un plazo de 30 segundos.

- Comparte las reglas y los interruptores por mundo de la limpieza automática por densidad; los objetos protegidos y los que están dentro del límite se conservan.
- Si la configuración cambia antes de confirmar, hay que volver a previsualizar; las entidades que aparezcan después no se añadirán al alcance de esta eliminación.
- Las operaciones de teletransporte y eliminación del menú comprueban respectivamente `eclean.command.show.teleport` y `eclean.command.show.clean`.

### Menús de estadísticas y clics en el chat

- El menú de estadísticas admite paginación.
- Los tipos de entidad de `/eclean stats` se pueden pulsar para ver su distribución por chunk.
- Las filas de chunk de `/eclean entity` se pueden pulsar para ver todas las entidades de ese tipo en el chunk.
- Las coordenadas de las entidades se pueden pulsar para teletransportarse directamente, sujeto a la comprobación del permiso correspondiente.
- El menú de estadísticas de otros mundos requiere a la vez `eclean.command.stats.gui` y `eclean.command.stats.world`; la distribución de entidades, el detalle de chunk y el teletransporte del menú comprueban cada uno su permiso correspondiente.
- El teletransporte normal y el del menú esperan el resultado real de la plataforma; si falla, no se informa de un éxito. El interruptor de teletransporte temporal permanece activo durante la sesión actual del menú; al cerrarlo y volver a abrirlo, vuelve a estar desactivado de forma predeterminada.
- Folia no admite la descarga en caliente de plugins; detén el servidor antes de sustituir el plugin. El teletransporte temporal inicia la cuenta atrás cuando el teletransporte se completa; si el jugador se va, se intentará devolverlo en el siguiente inicio de sesión dentro de este mismo proceso del servidor; la posición de regreso no se conserva tras reiniciar el servidor.

## Historial de limpieza

`/eclean history [cantidad]` muestra los registros recientes; 10 de forma predeterminada y un rango de 1–100.

El historial se registra según los «mundos y módulos realmente ejecutados» e incluye el origen, el operador, el alcance, la versión de la configuración, el tiempo empleado, la cantidad eliminada real, la cantidad de eliminaciones fallidas, los chunks omitidos y la marca de interrupción de la ejecución. Las entradas automáticas, de comando y de menú comparten el registro; las solicitudes simultáneas combinadas solo registran una ejecución real; la vista previa no se registra.

Todas las cantidades de limpieza de entidades se cuentan por entidad (un grupo de objetos caídos cuenta como una entidad); la cantidad de la papelera se cuenta por unidades de objeto. El historial conserva como máximo 100 registros; los registros y los contadores acumulados se reinician tras reiniciar.

## Preguntas frecuentes

**Aparece «No tienes permiso para usar este comando»**

Comprueba primero el nodo de permiso correspondiente; de forma predeterminada, solo los OP tienen permisos. `--preview` requiere `eclean.command.clean.preview` además del permiso de limpieza del objetivo. `eclean.admin` concede todas las capacidades. Consulta [Permisos](Permissions.md).

**Aparece «No existe ningún mundo llamado xxx»**

Paper / Folia / Purpur usan el nombre de la carpeta del mundo; Fabric / NeoForge usan el ID de dimensión, por ejemplo `minecraft:overworld`. Los nombres de mundo distinguen mayúsculas y minúsculas; se recomienda usar Tab para autocompletar. Si indicas un mundo en `top`, primero debes escribir la cantidad, por ejemplo `/eclean top entity 10 world`.

**La cantidad de `--preview` es 0**

Puede que el módulo no esté activado, que el mundo esté excluido por `disabledWorlds` o `perWorld.worlds.<mundo>.enabled: false`, que `matchers` esté vacío con `remove-matching`, o que no haya entidades cargadas que cumplan las condiciones. Usa primero `/eclean config effective <nombre-del-mundo>` para confirmar las reglas vigentes.

**Ejecuté `clean` y no se eliminó nada**

Confirma primero que `enabled` del módulo, el interruptor del mundo y `perWorld` no excluyan ese mundo; después comprueba que hayas ejecutado `/eclean reload` tras cambiar la configuración. Usa `/eclean clean --preview` para ver cuántos objetos seleccionan realmente las reglas.

**`/ecl` no funciona**

Puede entrar en conflicto con otro plugin; usa `/eclean`.

**La cuenta atrás cambió después de recargar**

`/eclean reload` reinicia la cuenta atrás de la limpieza programada; es el comportamiento esperado.

**La papelera o el historial desaparecieron tras reiniciar**

La papelera y el historial se almacenan en memoria y no se conservan tras reiniciar el servidor; es el comportamiento actual, no un error de configuración.

**Algunos comandos no se pueden ejecutar desde la consola**

`/eclean stats` (sin nombre de mundo), `/eclean stats gui`, `/eclean trash open`, `/eclean show` y `/eclean tp` solo pueden ejecutarlos jugadores. La consola puede usar `/eclean stats <nombre-del-mundo>` y otros comandos que incluyan el parámetro de mundo.

## Siguientes pasos

- Campos, valores predeterminados y ejemplo completo: [Configuración](Configuration.md)
- Nodos de permisos y plantillas de roles: [Permisos](Permissions.md)
- Lista de marcadores: [Marcadores de posición de PlaceholderAPI](Placeholders.md)
- Configuración centralizada del proxy: [Configuración centralizada de Velocity](Velocity.md)
