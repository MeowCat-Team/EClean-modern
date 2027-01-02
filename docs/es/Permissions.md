# Permisos

[Volver al inicio](index.md) · [Comandos y menús](Commands.md)

EClean registra un permiso independiente para cada comando y acción, y de forma predeterminada todos se conceden a los OP. `eclean.admin` es un permiso administrativo integral compatible con versiones anteriores que concede todas las capacidades; `eclean.trash` equivale a abrir la papelera.

## Dos puntos que suelen causar problemas

**1. No se puede conceder «vista previa» sin «ejecución»**

`--preview` requiere dos permisos: el permiso del objetivo de limpieza correspondiente y `eclean.command.clean.preview`. Sin embargo, ese mismo permiso de objetivo también permite ejecutar una limpieza real directamente. Por ejemplo, si se conceden a la vez `eclean.command.clean.all` y `eclean.command.clean.preview`, esa persona puede ver la vista previa y también ejecutar `/eclean clean` directamente.

Si no quieres que alguien ejecute limpiezas, no le concedas el permiso del objetivo de limpieza; así tampoco podrá usar `--preview`.

**2. Un permiso padre no necesariamente incluye todos los permisos hijos**

| Permiso padre | Concede | No concede |
| --- | --- | --- |
| `eclean.command.clean` | `clean.all`, `clean.entity`, `clean.drop`, `clean.chunk` | `clean.preview`, `clean.trash` |
| `eclean.command.stats` | `stats.self`, `stats.world`, `stats.gui` | — |
| `eclean.command.status` | `status.world`, `status.all` | — |
| `eclean.command.entity` | `entity.self`, `entity.world`, `entity.chunk` | — |
| `eclean.command.top` | `top.entity`, `top.chunk` | — |
| `eclean.command.trash` | `trash.open`, `trash.stats` | — |
| `eclean.command.show` | Abrir el menú de entidades densas | `show.teleport`, `show.clean` |

`stats gui <nombre-del-mundo>` requiere a la vez `stats.gui` y `stats.world` cuando se consulta otro mundo.

## Conceder permisos a jugadores que no son OP (ejemplo con LuckPerms)

Los comandos siguientes usan LuckPerms como ejemplo; otros plugins de permisos usan los mismos nodos, solo cambia la sintaxis de los comandos. Sustituye los nombres de grupo por los tuyos.

### Grupo de inspección de solo lectura

Puede ver estadísticas, estado, clasificaciones, distribución de entidades, historial de limpieza y el menú de entidades densas, pero no puede ejecutar limpiezas, teletransportarse ni eliminar:

```text
/lp group inspector permission set eclean.command.stats.self true
/lp group inspector permission set eclean.command.stats.world true
/lp group inspector permission set eclean.command.stats.gui true
/lp group inspector permission set eclean.command.status.world true
/lp group inspector permission set eclean.command.status.all true
/lp group inspector permission set eclean.command.entity.self true
/lp group inspector permission set eclean.command.entity.world true
/lp group inspector permission set eclean.command.entity.chunk true
/lp group inspector permission set eclean.command.top.entity true
/lp group inspector permission set eclean.command.top.chunk true
/lp group inspector permission set eclean.command.show true
/lp group inspector permission set eclean.command.history true
```

`show` solo permite abrir el menú de entidades densas; el teletransporte y la eliminación del menú requieren por separado `show.teleport` y `show.clean`, que aquí no se conceden.

### Grupo de moderadores de guardia

Puede ver la vista previa y ejecutar limpiezas, además de ver el historial y las estadísticas:

```text
/lp group moderator permission set eclean.command.clean.all true
/lp group moderator permission set eclean.command.clean.preview true
/lp group moderator permission set eclean.command.history true
/lp group moderator permission set eclean.command.stats.self true
/lp group moderator permission set eclean.command.stats.world true
/lp group moderator permission set eclean.command.stats.gui true
```

Nota: este grupo puede ejecutar realmente `/eclean clean`, no solo previsualizar. Si solo quieres permitir un tipo de limpieza, sustituye `clean.all` por el `clean.drop`, `clean.entity` o `clean.chunk` correspondiente.

### Grupo de ayuda de la papelera

```text
/lp group helper permission set eclean.command.trash.open true
/lp group helper permission set eclean.command.trash.stats true
/lp group helper permission set eclean.alerts true
```

Si quieres permitir vaciar la papelera, concede además `eclean.command.clean.trash` por separado.

### Grupo de administradores

```text
/lp group admin permission set eclean.admin true
```

También puedes usar directamente OP. `eclean.admin` concede todas las capacidades de EClean.

Después de conceder los permisos, puedes pedir al jugador que escriba `/eclean`; la lista de autocompletado solo muestra los comandos que tiene permiso para usar. También puedes usar el comando de comprobación de tu plugin de permisos para confirmar que los nodos están en efecto.

## Tabla general de nodos de permisos

### Limpieza

| Nodo de permiso | Operaciones permitidas |
| --- | --- |
| `eclean.command.clean` | Permiso padre: concede la ejecución de `all`, `entity`, `drop` y `chunk`; no incluye `preview` ni `clean.trash` |
| `eclean.command.clean.all` | Ejecutar una limpieza completa, incluidos `/eclean clean` y `/eclean clean all ...` |
| `eclean.command.clean.entity` | Ejecutar la limpieza de criaturas |
| `eclean.command.clean.drop` | Ejecutar la limpieza de objetos caídos |
| `eclean.command.clean.chunk` | Ejecutar la limpieza de entidades densas |
| `eclean.command.clean.preview` | Usar `--preview`; también requiere el permiso del objetivo de limpieza correspondiente |
| `eclean.command.clean.trash` | Vaciar la papelera compartida |

### Configuración y mantenimiento

| Nodo de permiso | Operaciones permitidas |
| --- | --- |
| `eclean.command.config` | Ver, validar y comparar la configuración, y cambiar de perfil |
| `eclean.command.reload` | Recargar la configuración y los archivos de idioma |
| `eclean.command.debug` | Alternar los mensajes de depuración |

### Estadísticas y consultas

| Nodo de permiso | Operaciones permitidas |
| --- | --- |
| `eclean.command.stats` | Permiso padre: concede `stats.self`, `stats.world` y `stats.gui` |
| `eclean.command.stats.self` | Ver las estadísticas del mundo actual |
| `eclean.command.stats.world` | Ver las estadísticas de un mundo especificado; también se requiere para `stats gui <nombre-del-mundo>` al consultar otro mundo |
| `eclean.command.stats.gui` | Abrir el menú de estadísticas |
| `eclean.command.status.world` | Ver el estado de un mundo especificado |
| `eclean.command.status.all` | Ver el estado de todo el servidor |
| `eclean.command.entity.self` | Consultar la distribución de entidades del mundo actual |
| `eclean.command.entity.world` | Consultar la distribución de entidades de un mundo especificado |
| `eclean.command.entity.chunk` | Consultar los detalles de entidades de un chunk especificado |
| `eclean.command.players` | Ver las coordenadas de los jugadores en línea |
| `eclean.command.top.entity` | Ver la clasificación de tipos de entidad |
| `eclean.command.top.chunk` | Ver la clasificación de chunks |
| `eclean.command.history` | Ver el historial de limpieza |

### Menús, teletransporte y papelera

| Nodo de permiso | Operaciones permitidas |
| --- | --- |
| `eclean.command.show` | Abrir el menú de estadísticas de entidades densas |
| `eclean.command.show.teleport` | Teletransportarse desde el menú de entidades densas |
| `eclean.command.show.clean` | Eliminar entidades desde el menú de entidades densas |
| `eclean.command.teleport` | Teletransportarse con `/eclean tp` |
| `eclean.command.trash` | Permiso padre: concede `trash.open` y `trash.stats` |
| `eclean.command.trash.open` | Abrir la papelera compartida; alias heredado `eclean.trash` |
| `eclean.command.trash.stats` | Ver las estadísticas de la papelera |
| `eclean.trash` | Permiso de compatibilidad heredado, equivalente a `eclean.command.trash.open` |
| `eclean.alerts` | Recibir avisos automáticos del plugin (alertas de cantidad de entidades y alertas de zonas densas) |

### Otros

| Nodo de permiso | Operaciones permitidas |
| --- | --- |
| `eclean.admin` | Permiso administrativo integral compatible con versiones anteriores que concede todas las capacidades |
| `eclean.network.config` | Usar los comandos de configuración del proxy Velocity; la consola del proxy siempre puede usarlos |

Los alias heredados siguen siendo compatibles, por ejemplo `eclean.clean.*`, `eclean.stats` y `eclean.history`; en las configuraciones nuevas se recomienda usar solo los nodos canónicos de la tabla anterior.

## Diferencias entre plataformas

- **Paper / Folia**: usa los permisos estándar de Bukkit. Cuando un plugin de permisos revoca explícitamente una capacidad (incluidos su permiso padre o un alias de compatibilidad), la denegación tiene prioridad sobre las concesiones de otros alias, permisos padre o `eclean.admin`; la denegación predeterminada para jugadores no OP sin autorización no impide conceder un permiso hoja de forma individual.
- **Fabric**: de forma predeterminada requiere nivel de OP 2; los identificadores nativos de permisos convierten el primer punto en dos puntos, por ejemplo `eclean:command.clean.all` y `eclean:admin`, y los alias de compatibilidad se convierten del mismo modo.
- **NeoForge**: registra los nodos de permisos separados por puntos en la PermissionAPI nativa. El controlador predeterminado admite el nivel de OP 2, así como las concesiones de nodos padre, alias de compatibilidad y `eclean.admin`. En los controladores de permisos personalizados, el valor booleano que se devuelve para la capacidad actual es definitivo; EClean no elude un `false` mediante su propio mecanismo de reserva. En 26.3 / 26.4, establece `permissionHandler` en `config/neoforge-synced.toml`; en 26.1.2 / 26.2, establécelo en `<directorio-del-mundo>/serverconfig/neoforge-server.toml`.
- **Velocity**: `eclean.network.config` permite usar los comandos de configuración del proxy; los permisos de los subservidores no conceden permisos del proxy.

## Cómo investigar permisos que no surten efecto

1. Confirma la sintaxis del nodo de permiso según la plataforma: Paper / NeoForge usan nodos separados por puntos, Fabric usa la forma con dos puntos y Velocity usa permisos del proxy.
2. Confirma que el permiso no esté revocado explícitamente (en Paper / Fabric, la denegación tiene prioridad sobre otras concesiones).
3. Comprueba si faltan permisos adicionales: `--preview` requiere `clean.preview`; el menú de estadísticas de otros mundos requiere `stats.gui` + `stats.world`; el teletransporte y la eliminación del menú requieren `show.teleport` / `show.clean`.
4. Si concediste un permiso padre, confirma que realmente incluye el permiso hijo deseado; por ejemplo, `eclean.command.clean` no incluye `clean.preview`.
5. Después de modificar los permisos en tu plugin, confirma que se han guardado y pide al jugador que lo compruebe de nuevo; verifica el resultado con la lista de autocompletado de `/eclean` o con el comando de comprobación de tu plugin de permisos.
6. Si usas un controlador de permisos personalizado en NeoForge, confirma que devuelve `true` para la capacidad y no solo el resultado del nodo padre.

## Siguientes pasos

- Comandos y argumentos: [Comandos y menús](Commands.md)
- Campos de configuración y ejemplos: [Configuración](Configuration.md)
- Marcadores de posición: [Marcadores de posición de PlaceholderAPI](Placeholders.md)
