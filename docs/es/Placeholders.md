# Marcadores de posición de PlaceholderAPI

[Volver al inicio](index.md) · [Configuración](Configuration.md)

Los siguientes marcadores de posición están disponibles en Paper, Folia y Purpur después de instalar PlaceholderAPI y habilitar `advanced.papi.enabled`. `advanced.papi.enabled` es `true` de forma predeterminada, por lo que suelen estar disponibles en cuanto se instala PlaceholderAPI. EClean no registra estos marcadores en Velocity, Fabric ni NeoForge.

## Cómo se usan

Escribe los marcadores en cualquier texto compatible con PlaceholderAPI, por ejemplo, el encabezado y el pie de TAB, el texto de las líneas de un plugin de scoreboard o el texto de un holograma. Los ejemplos siguientes son solo texto; el formato exacto de configuración lo determina el plugin correspondiente:

```text
&6Próxima limpieza: &f%eclean_before_next_formatted%
&7Entidades totales: &f%eclean_total_entities%
&7Chunks cargados: &f%eclean_total_chunks%
&7Objetos en la papelera: &f%eclean_trashcan_total%
&7Última limpieza de objetos caídos: &f%eclean_last_drop%
```

Puedes probarlos con el comando de análisis integrado de PlaceholderAPI, por ejemplo:

```text
/papi parse me %eclean_total_entities%
```

## Lista de marcadores de posición

| Marcador | Significado | Notas |
| --- | --- | --- |
| `%eclean_before_next%` / `%eclean_next_clean%` | Segundos que faltan para la próxima limpieza programada | Ambos nombres son equivalentes; con varios mundos se usa el más próximo |
| `%eclean_before_next_formatted%` / `%eclean_next_clean_formatted%` | Tiempo restante con formato | El formato sigue el idioma del cliente del jugador; sin contexto de jugador se usa el idioma del servidor |
| `%eclean_last_drop%` | Número de entidades que eliminó realmente la última solicitud de limpieza de objetos caídos completada | Las solicitudes de todo el servidor suman todos los mundos; un grupo de objetos caídos cuenta como una entidad; la vista previa no lo actualiza |
| `%eclean_last_living%` | Número de entidades que eliminó realmente la última solicitud de limpieza de criaturas completada | Las solicitudes de todo el servidor suman todos los mundos; la vista previa no lo actualiza |
| `%eclean_last_chunk%` | Número de entidades que eliminó realmente la última solicitud de limpieza de densidad completada o la acción del menú de entidades densas | Las solicitudes de todo el servidor suman todos los mundos; la vista previa no lo actualiza |
| `%eclean_trashcan_countdown%` | Segundos restantes de la entrada que caduca antes | 0 cuando la papelera está vacía o todas las entradas no caducan por tiempo |
| `%eclean_trashcan_countdown_formatted%` | Cuenta atrás de la papelera con formato | El formato sigue el idioma del cliente del jugador |
| `%eclean_trashcan_entries%` | Número de entradas de la papelera | Número de entradas fusionadas, no la cantidad total de objetos |
| `%eclean_trashcan_total%` | Cantidad total de objetos en la papelera | Suma de las cantidades de todos los objetos de las entradas fusionadas |
| `%eclean_total_entities%` | Total de entidades del servidor | Procede de la caché de chunks cargados |
| `%eclean_total_chunks%` | Total de chunks cargados del servidor | Procede de la caché de chunks cargados |
| `%eclean_world_<nombre-del-mundo>_entities%` | Total de entidades de un mundo especificado | Los nombres de mundo distinguen mayúsculas y minúsculas; si ese mundo no tiene caché, no devuelve contenido |
| `%eclean_last_clean_time%` | Hora de finalización de la ejecución más reciente con registro de auditoría | Formato `yyyy-MM-dd HH:mm:ss`; si no hay registro, no devuelve contenido; puede ser un registro con cero eliminaciones o con fallos |
| `%eclean_last_removal_time%` | Hora de la última eliminación real de entidades | Mismo formato; si no hay registro de eliminación, no devuelve contenido |
| `%eclean_total_removed_entities%` | Total acumulado de entidades eliminadas realmente en este proceso | No incluye la cantidad de objetos de vaciar la papelera; se reinicia al reiniciar |
| `%eclean_history_count%` | Número de registros de historial conservados actualmente | Como máximo 100; se reinicia al reiniciar |

## Criterios de conteo y actualización

- `total_entities`, `total_chunks` y `world_*_entities` proceden de la caché de estadísticas de los chunks cargados y se actualizan cada 10 segundos; el total es 0 hasta que termina el primer escaneo. Las solicitudes de marcadores no activan escaneos de mundo ni cargan chunks.
- Los nombres de mundo conservan mayúsculas y minúsculas; el nombre de mundo de `%eclean_world_<nombre-del-mundo>_entities%` debe coincidir con el nombre del mundo en el servidor.
- Si las estadísticas encuentran un chunk descargado o un fallo de tarea, informan de un fallo de recopilación y conservan la última caché completa.
- `last_drop`, `last_living` y `last_chunk` se actualizan cuando termina una limpieza real; la vista previa no los actualiza. Los valores de las solicitudes de limpieza de todo el servidor son la suma de todos los mundos.
- El número de entradas de la papelera, la cantidad total de objetos y la cuenta atrás proceden de la papelera que está en memoria; fusionar objetos nuevos no prolonga la fecha de caducidad de las entradas existentes.
- El historial y los contadores acumulados de eliminaciones se reinician tras reiniciar; se conservan como máximo 100 registros de historial.
- `last_clean_time` y `last_removal_time` usan la zona horaria local del servidor, con el formato fijo `yyyy-MM-dd HH:mm:ss`.

## Tiempo e idioma

Las duraciones con formato (`*_formatted` y la cuenta atrás de la papelera) usan preferentemente el idioma del cliente del jugador en línea al que pertenece el marcador; si no hay contexto de jugador o no existe el idioma correspondiente, se usa el idioma configurado en el servidor. La caducidad de la papelera se calcula por entrada; fusionar objetos nuevos no prolonga la fecha de caducidad de las entradas existentes.

El contenido de la papelera, el historial y los contadores acumulados de eliminaciones se reinician tras reiniciar el servidor. `last_clean_time` y `last_removal_time` también proceden del historial en memoria y quedan vacíos tras reiniciar.

## Cómo investigar si no se muestra o siempre vale 0

1. Confirma que la plataforma sea Paper, Folia o Purpur; Velocity, Fabric y NeoForge no registran estos marcadores.
2. Confirma que el servidor tenga PlaceholderAPI instalado y habilitado, y que la extensión de EClean esté registrada.
3. Comprueba si `advanced.papi.enabled` es `true` en la configuración; si se cambió manualmente a `false`, vuelve a ponerlo en `true` y ejecuta `/eclean reload`.
4. Revisa la ortografía del marcador, incluido el prefijo `%eclean_` y el `%` final. Prueba uno individualmente con `/papi parse me <marcador>`.
5. `total_entities` y `total_chunks` valen 0 hasta que termina el primer escaneo; espera un poco tras iniciar el servidor antes de consultarlos.
6. `world_<nombre-del-mundo>_entities` no devuelve contenido cuando no se encuentra el mundo correspondiente; confirma que las mayúsculas y minúsculas del nombre sean correctas.
7. Tras reiniciar, es normal que el historial, los contadores acumulados de eliminaciones y las horas recientes estén vacíos o valgan 0; el contenido de la papelera tampoco se conserva tras reiniciar.
8. Si `last_drop`, `last_living` o `last_chunk` valen 0, confirma primero que el módulo correspondiente esté habilitado, que el mundo no esté excluido y que se haya ejecutado una limpieza real y no `--preview`.

## Siguientes pasos

- Comandos y menús: [Comandos y menús](Commands.md)
- Campos de configuración y ejemplo completo: [Configuración](Configuration.md)
- Nodos de permisos: [Permisos](Permissions.md)
