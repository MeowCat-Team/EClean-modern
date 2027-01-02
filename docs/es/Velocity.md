# Configuración centralizada de Velocity

[Volver al inicio](index.md) · [Configuración](Configuration.md)

El plugin de Velocity solo revisa, publica y distribuye la configuración. **La limpieza la siguen ejecutando los subservidores**; el proxy no escanea entidades ni ejecuta comandos de forma remota. Usa Velocity 4.4.2 y Java 25. Esta función está actualmente en Beta; se recomienda probarla primero con uno o dos subservidores no críticos en la lista de permitidos.

## Cuándo necesitas consultar esta página

- Si solo tienes un subservidor, o cada subservidor gestiona sus propias reglas: no necesitas la configuración centralizada; configura cada subservidor localmente según [Configuración](Configuration.md).
- Si tienes varios subservidores y quieres unificar reglas, probarlas primero en una parte de los subservidores y revertirlas de forma unificada si hay problemas: sigue leyendo.

Aunque la configuración centralizada esté habilitada, la limpieza sigue ocurriendo en los subservidores; si el proxy se desconecta, los subservidores seguirán usando la última configuración gestionada que se haya aplicado hasta que devuelvas explícitamente la gestión local.

## Términos clave

| Término | Significado |
| --- | --- |
| Borrador | Configuración que está en `config-sync/draft/` del proxy; guardar un borrador no lo publica automáticamente |
| Vista previa | Valida el borrador, enumera los subservidores objetivo, las exclusiones y los cambios, y devuelve un código de confirmación; no aplica nada |
| Publicación | Publica las reglas previsualizadas como una nueva versión mediante el código de confirmación |
| Versión | Número de versión que aumenta con cada publicación; los subservidores se descargan según la versión |
| Despliegue gradual / piloto | Envía primero las reglas nuevas a una parte de los subservidores para probarlas y, tras confirmarlo, las extiende al resto |
| Instantánea gestionada | Última configuración del proxy aplicada correctamente por un subservidor; sigue disponible si el proxy se desconecta o se reinicia |
| Volver a la gestión local | Hace que un subservidor deje de usar la instantánea gestionada y vuelva a usar su propia configuración local |

## Instalación y directorios

1. Coloca el JAR universal de EClean en `plugins/` de Velocity; el directorio `plugins/` de los subservidores Paper, Folia y Purpur usa el mismo JAR. Los subservidores Fabric y NeoForge instalan el JAR del mod de la misma versión que coincida con su cargador y su versión de juego. Elimina los JAR antiguos de EClean antes de reiniciar.
2. Al iniciar Velocity se generan las plantillas en `plugins/eclean/config-sync/`. El directorio tiene aproximadamente este aspecto:

```text
plugins/eclean/config-sync/
├── settings.yml          # Escucha del proxy y registro de subservidores
├── draft/
│   ├── default.yml       # Reglas base de toda la red
│   ├── scope.yml         # Subservidores que recibirán las actualizaciones
│   ├── groups/           # Opcional: sobrescrituras por grupo
│   └── servers/          # Opcional: sobrescrituras por servidor
└── state.json            # Se genera al ejecutarse: historial de publicaciones y estado
```

3. Cada subservidor que necesite sincronizarse usa un **token aleatorio distinto** (al menos 32 caracteres seguros para URL), que se inyecta en Velocity y en el subservidor correspondiente mediante variables de entorno del proceso. No escribas nunca los valores de los tokens en la configuración, los comandos, los registros ni el control de versiones.

Dos formas de generar un token:

```bash
# Linux / macOS
openssl rand -hex 32
```

```powershell
# PowerShell 7 / .NET
[Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32)).ToLowerInvariant()
```

### Configurar las variables de entorno

El proceso del proxy debe ver todas las variables de token de subservidores que se enumeran en `settings.yml`; cada proceso de subservidor debe ver la variable indicada por `token-env` en su propio `sync.yml`. Los nombres de las variables pueden ser arbitrarios, pero deben cumplir `[A-Za-z_][A-Za-z0-9_]{0,127}`; en los archivos de configuración se escribe el nombre de la variable, no el valor del token.

Ejemplo para Linux (systemd):

```text
# /etc/eclean-sync.env, permisos 600
ECLEAN_SYNC_SURVIVAL_TOKEN=<cadena aleatoria larga generada>
ECLEAN_SYNC_LOBBY_TOKEN=<otra cadena aleatoria larga distinta>
```

```ini
# En la unidad de servicio de systemd
EnvironmentFile=/etc/eclean-sync.env
```

Ejemplo para Windows:

```powershell
setx ECLEAN_SYNC_SURVIVAL_TOKEN "<cadena aleatoria larga generada>"
```

`setx` solo afecta a los procesos que se inicien después; tras configurarlo, vuelve a abrir la terminal y reinicia Velocity y los subservidores. Si usas un servidor con panel, añade una variable con el mismo nombre en la sección de variables de entorno de la configuración de inicio y reinicia el proceso.

## Flujo mínimo de integración: conectar primero un subservidor

En el ejemplo siguiente se usan el nombre de subservidor `survival` y el nombre de variable de token `ECLEAN_SYNC_SURVIVAL_TOKEN`.

### 1. Configurar la escucha del proxy

Edita `plugins/eclean/config-sync/settings.yml` de Velocity:

```yaml
enabled: true
bind: 127.0.0.1
port: 8798
backends:
  survival: ECLEAN_SYNC_SURVIVAL_TOKEN
```

- Las claves de `backends` deben coincidir exactamente con los nombres de subservidor registrados en Velocity. Los nombres de subservidor solo pueden contener letras minúsculas, dígitos, puntos, guiones bajos o guiones, y deben empezar por una letra o un dígito.
- Un subservidor solo puede usar su propio token; subservidores distintos no pueden compartir el mismo token.
- De forma predeterminada, `enabled: false` y no se escucha nada. `bind: 127.0.0.1` solo acepta conexiones locales de bucle invertido; para conexiones entre máquinas, consulta «Varias máquinas y HTTPS» más abajo.

### 2. Configurar la sincronización del subservidor

En el directorio de datos de EClean de cada subservidor que necesite sincronizarse (`plugins/EClean-Modern/` en Paper / Folia / Purpur, `config/eclean/` en Fabric / NeoForge), crea `sync.yml`:

```yaml
enabled: true
endpoint: http://127.0.0.1:8798
server-id: survival
token-env: ECLEAN_SYNC_SURVIVAL_TOKEN
poll-seconds: 30
use-local-on-start: false
```

- `server-id` debe coincidir con una clave de `backends` del proxy.
- `token-env` es el nombre de la variable de entorno del proceso de ese subservidor.
- `endpoint` solo contiene el esquema, el host y un puerto opcional; la ruta solo puede estar vacía o ser `/`, y no puede incluir consultas, fragmentos ni información de usuario. HTTP solo se permite para `localhost`, `127.0.0.1` o `[::1]`.
- `poll-seconds` se puede establecer entre 5 y 3600 segundos.
- `use-local-on-start: true` no se puede usar junto con `enabled: true`.

### 3. Escribir un borrador y elegir el alcance

El archivo `config-sync/draft/default.yml` del proxy contiene las reglas base de toda la red; debes definir explícitamente estos cuatro interruptores. En la plantilla, todos son `false`:

```yaml
drop:
  enabled: true
  mode: remove-matching
  matchers: ["STONE"]
living:
  enabled: false
chunkDensity:
  enabled: false
trashcan:
  enabled: true
```

El ejemplo anterior solo limpia objetos caídos de piedra y conserva la papelera. Puedes escribir reglas más completas con los campos de [Configuración](Configuration.md).

Solo se pueden sincronizar estas secciones: `cleanup`, `drop`, `living`, `chunkDensity`, `trashcan` y `perWorld`. El idioma, los permisos, la capacidad de programación, la comprobación de actualizaciones y las credenciales de conexión se siguen gestionando localmente en cada subservidor.

`config-sync/draft/scope.yml` decide a quién se distribuye:

```yaml
mode: allowlist
servers: [survival]
```

- `allowlist` es el modo predeterminado de la plantilla; una lista vacía indica que no se distribuye a nadie.
- `denylist` se distribuye a todos los subservidores registrados para sincronización que no estén excluidos.
- Los subservidores que no están registrados para sincronización nunca reciben configuraciones.
- Aquí se usan los nombres de subservidor de Velocity, no nombres de mundo, y no se admiten comodines.

### 4. Vista previa, publicación y confirmación

Ejecuta estos comandos en la **consola de Velocity**:

```text
/eclnetwork config preview
/eclnetwork config publish <código de confirmación>
/eclnetwork config status
```

- Guardar el borrador no lo publica automáticamente.
- `preview` valida el borrador, enumera los destinos, los servidores excluidos y los cambios por servidor, y devuelve un código de confirmación; no aplica nada.
- `publish` publica las reglas que se previsualizaron. Después de cambiar el borrador hay que volver a previsualizar; el código de confirmación tiene una validez breve.
- `status` muestra la versión objetivo, la última consulta, la versión aplicada realmente y los códigos de motivo por los que los subservidores rechazan la configuración. Que no haya informes no significa que se haya aplicado.
- Ejecutarlos dentro del juego requiere el permiso `eclean.network.config` del proxy; la consola del proxy siempre está disponible.

La integración solo se considera correcta cuando `status` muestra que el subservidor ha aplicado la versión objetivo. Si muestra un rechazo, revisa primero el código de motivo y después el token, el nombre del subservidor, el alcance y el contenido de la configuración.

## Borradores, sobrescrituras y fusión

Archivos que hay en `draft/`:

- `default.yml`: reglas base de toda la red.
- `scope.yml`: selecciona los subservidores objetivo y los grupos.
- `groups/<id-del-grupo>.yml`: opcional, sobrescrituras por grupo.
- `servers/<nombre-del-subservidor>.yml`: opcional, sobrescrituras por servidor.

El orden de aplicación es: primero `default.yml`, después los grupos coincidentes en el orden indicado en `scope.yml` (los últimos tienen prioridad) y, por último, las sobrescrituras por servidor. Los mapas se fusionan clave por clave; las listas y los escalares se reemplazan por completo. Puedes usar `{}` para vaciar un mapa anidado y `[]` para vaciar una lista. Para las reglas sensibles al orden, se recomienda vaciarlas primero en la sobrescritura y reescribirlas en el orden deseado.

Ejemplo:

```yaml
# scope.yml
mode: allowlist
servers: [survival, lobby]
groups:
  - id: gameplay
    servers: [survival]
```

```yaml
# groups/gameplay.yml
drop:
  matchers: ["STONE", "DIRT"]
```

```yaml
# servers/survival.yml
cleanup:
  intervalSeconds: 1200
```

Los `matchers` del grupo `gameplay` **reemplazan por completo** a los `matchers` predeterminados y no se añaden al final; el `intervalSeconds` de `survival` solo sobrescribe el de ese subservidor.

## Publicación normal, reversión e historial

| Comando | Comportamiento |
| --- | --- |
| `/eclnetwork config preview` | Valida el borrador, enumera los destinos, los servidores excluidos y los cambios por servidor, y devuelve un código de confirmación; no aplica nada |
| `/eclnetwork config publish <código de confirmación>` | Publica las reglas previsualizadas |
| `/eclnetwork config status` | Muestra la versión objetivo, la última consulta, la versión aplicada realmente y los motivos de rechazo |
| `/eclnetwork config history [versión]` | Muestra las versiones publicadas guardadas o abre el detalle de auditoría de una versión especificada |
| `/eclnetwork config rollback <versión>` | Previsualiza una reversión |
| `/eclnetwork config rollback <versión> <código de confirmación>` | Publica esta reversión como una versión superior |

La reversión de una versión normal solo restaura las reglas de los subservidores que **actualmente pueden sincronizarse y también estaban incluidos en la versión anterior**; no vuelve a incluir a los servidores excluidos ni modifica los destinos actuales que la versión anterior no registraba. La reversión genera una versión superior, de modo que los subservidores afectados que estén temporalmente sin conexión también pueden descargarla cuando vuelvan. La reversión **no puede recuperar entidades u objetos que ya se hayan eliminado**.

Antes de actualizar el plugin de Velocity, haz una copia de seguridad de `plugins/eclean/config-sync/state.json`. Las versiones nuevas pueden leer los archivos existentes de la Beta y no restablecen la identidad del publicador; las versiones antiguas del plugin no pueden leer los archivos escritos por versiones nuevas. No sustituyas directamente un archivo nuevo por una copia de seguridad antigua, porque los subservidores no aceptarán una versión inferior.

## Despliegue gradual

Cuando haya dos o más subservidores gestionados a los que haya que cambiar las reglas, puedes probar primero con una parte de ellos.

- En la primera integración, establece primero una línea base con una publicación normal (`publish`).
- El despliegue gradual no cambia el alcance de subservidores ya publicado; los pilotos solo pueden elegirse entre los subservidores cuyas reglas cambian realmente y debe quedar al menos uno para extender después.
- Si necesitas añadir o quitar subservidores gestionados, realiza una publicación normal por separado.
- Editar el borrador una vez iniciado el despliegue gradual no cambia las reglas ya congeladas.

| Comando | Comportamiento |
| --- | --- |
| `/eclnetwork config rollout preview <subservidor1,subservidor2>` | Previsualiza las diferencias de reglas, los subservidores piloto y los subservidores a los que todavía no se distribuirá |
| `/eclnetwork config rollout start <subservidor1,subservidor2> <código de confirmación>` | Congela las reglas revisadas y las envía solo a los pilotos; las reglas y la versión objetivo de los demás subservidores no cambian |
| `/eclnetwork config rollout status` | Muestra la fase del despliegue gradual y el estado de aplicado, rechazado o sin informar de cada piloto |
| `/eclnetwork config rollout promote [código de confirmación]` | Sin código de confirmación, previsualiza primero; solo se puede extender cuando todos los pilotos confirman que aplicaron la misma fase de la configuración |
| `/eclnetwork config rollout rollback [código de confirmación]` | Sin código de confirmación, previsualiza primero; antes de extender solo restaura a los subservidores piloto y después de extender solo restaura a los subservidores modificados en esta operación |

Ejemplo de cronología completa:

1. Establece una línea base con una publicación normal (`publish`) y confirma que todos los subservidores gestionados la han aplicado.
2. Edita el borrador, ejecuta `rollout preview survival-1,survival-2` y después `rollout start survival-1,survival-2 <código de confirmación>`.
3. Usa `rollout status` o `config status` para esperar hasta que los subservidores piloto informen de que la han aplicado.
4. Si los pilotos funcionan bien: ejecuta primero `rollout promote` para previsualizar y después `rollout promote <código de confirmación>` para extenderla al resto.
5. Si los pilotos tienen problemas: ejecuta primero `rollout rollback` para previsualizar y después `rollout rollback <código de confirmación>`. La reversión no puede recuperar entidades u objetos que ya se hayan eliminado.

No se puede extender si algún piloto rechaza la versión de esta fase o no la ha comunicado, y el proxy tampoco amplía el alcance automáticamente. Al reiniciar el proxy se conserva el plan, pero los pilotos deben volver a informar. Solo se puede realizar una publicación normal cuando la fase de despliegue gradual ha terminado o se ha cancelado; si hay una publicación más reciente, el despliegue gradual anterior ya no puede usar la reversión parcial. Usa `config history <versión>` para ver el operador, los destinos y los campos modificados de una fase.

## Desconexión, exclusión y vuelta a la gestión local

- Un subservidor solo informa de que una versión está aplicada después de que la validación se complete correctamente y se guarde la instantánea. Si fallan la validación, la escritura o la activación, se conservan las últimas reglas válidas.
- Si el proxy se desconecta, si se quita un subservidor de la lista o si se establece `enabled: false` en el `sync.yml` del subservidor, **solo se detienen las actualizaciones posteriores**; no se vuelve a la configuración local y la instantánea válida sigue disponible tras reiniciar.
- Antes de la primera sincronización, el subservidor sigue usando su configuración local válida.
- Los informes de estado se vuelven a recopilar gradualmente tras reiniciar el proxy; las publicaciones y el historial se guardan en el directorio de datos del proxy. No vacíes manualmente el estado de publicación para «revertir».

Si quieres devolver explícitamente la gestión local:

1. Revisa primero la configuración local del subservidor y confirma que las reglas son correctas.
2. Establece a la vez lo siguiente en el `sync.yml` del subservidor:

   ```yaml
   enabled: false
   use-local-on-start: true
   ```

3. Reinicia el subservidor. La instantánea gestionada solo se elimina después de que la configuración local supere la validación y se habilite.

La instantánea gestionada está vinculada a la vez a la dirección del proxy, al ID del subservidor y a la identidad persistente del historial de publicaciones del proxy. Aunque se vuelva a montar un proxy en la misma dirección, el nuevo publicador no podrá sobrescribir la instantánea antigua. Al migrar, haz una copia de seguridad y conserva el historial de publicaciones del proxy; si realmente necesitas cambiar el origen, vuelve primero a la gestión local según el procedimiento anterior y después habilita la sincronización.

Mientras el subservidor está gestionado, puede recargar el idioma local y otros campos locales, pero no reemplaza las reglas que distribuye el proxy.

## Varias máquinas y HTTPS

De forma predeterminada solo se escucha en `127.0.0.1`. Para conexiones entre máquinas:

- Limita la dirección de escucha a una red dedicada a los subservidores y permite solo el paso de los subservidores en el firewall.
- Configura TLS en el proxy:

```yaml
tls:
  key-store: sync.p12
  password-env: ECLEAN_SYNC_TLS_PASSWORD
```

- `key-store` es un archivo PKCS#12 y su ruta es relativa al directorio `config-sync/`; `password-env` es el nombre de la variable de entorno que contiene la contraseña del keystore.
- El nombre de host del certificado debe coincidir con el dominio HTTPS que usan los subservidores, y la cadena de certificados debe ser de confianza para las JVM de los subservidores; no desactives la validación de certificados.
- Cambia el `endpoint` de los subservidores a `https://tu-dominio:8798`.
- Puedes usar `keytool` para generar un certificado PKCS#12, con `CN` y `SAN` establecidos en el dominio al que acceden los subservidores.

El proxy debe tener TLS configurado cuando escucha en una dirección que no es de bucle invertido; el HTTP del lado del subservidor solo se permite en direcciones de bucle invertido, así que usa HTTPS entre máquinas.

## Solución de problemas

**El subservidor no descarga la configuración**

Comprueba: si `enabled` en `settings.yml` del proxy es `true` y si `bind`/`port` son accesibles; si las claves de `backends` coinciden con los nombres de subservidor registrados en Velocity; si tanto el proxy como el subservidor ven las variables de entorno correspondientes; si cada token es distinto; si `server-id`, `token-env` y `endpoint` del `sync.yml` del subservidor son correctos; si la `allowlist` de `scope.yml` incluye ese subservidor; y si `enabled` en el `sync.yml` del subservidor es `true`.

**`status` muestra un rechazo o ningún informe**

`status` muestra el código de motivo del rechazo. Que no haya informe no significa que se haya aplicado; tras reiniciar el proxy, los informes de estado se vuelven a recopilar gradualmente. Corrige primero la causa indicada por el código de motivo y después vuelve a previsualizar y publicar.

**`preview` falla**

Comprueba la sintaxis de YAML, si `default.yml` define explícitamente los cuatro interruptores `enabled`, si contiene campos que no se pueden sincronizar, si el modo y los nombres de subservidor de `scope.yml` son válidos, y si los tokens y `endpoint` cumplen los requisitos. El mensaje de error indica el problema concreto.

**`publish` indica que el código de confirmación no es válido**

El código de confirmación tiene una validez breve y, si el borrador cambia después de la vista previa, hay que volver a previsualizar. Ejecuta `preview` de nuevo y publica con el nuevo código de confirmación.

**Los subservidores siguen teniendo las reglas antiguas tras desconectarse el proxy**

Es el comportamiento esperado: la instantánea gestionada sigue en vigor. Para volver a la configuración local, sigue «Volver a la gestión local»: establece `enabled: false` y `use-local-on-start: true`, y reinicia.

**Las entidades no vuelven después de una reversión**

La reversión solo restaura las reglas; no restaura las entidades u objetos que ya se hayan eliminado.

**No se puede leer el estado antiguo después de actualizar**

Haz una copia de seguridad de `state.json` antes de actualizar; las versiones antiguas del plugin no pueden leer los archivos escritos por versiones nuevas, así que no sustituyas directamente un archivo nuevo por una copia de seguridad antigua.

## Permisos y idioma de los comandos

- Los comandos de configuración del proxy son `/eclnetwork ...`. La consola del proxy siempre está disponible; ejecutarlos dentro del juego requiere el permiso `eclean.network.config` del proxy. Los permisos de los subservidores no conceden permisos del proxy.
- Los comandos de administración del proxy admiten chino simplificado e inglés; los jugadores usan el idioma de su cliente, la consola usa el idioma de la JVM del proxy y, si no hay coincidencia, se usa el inglés. El soporte multilingüe que ya tienen los subservidores no se ve afectado.

## Siguientes pasos

- Campos de configuración local y ejemplo completo: [Configuración](Configuration.md)
- Comandos y menús: [Comandos y menús](Commands.md)
- Nodos de permisos: [Permisos](Permissions.md)
