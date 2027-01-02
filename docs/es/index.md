---
layout: docs-home
pageClass: docs-home-page
sidebar: false
intro:
  name: EClean Modern
  tagline: Configura la limpieza programada, las reglas de protección y una papelera compartida para tu servidor de Minecraft.
  index: Documentación
  preview: Vista previa de la limpieza
  previewDetails: Comprueba qué limpiarían las reglas actuales sin eliminar entidades.
  copy: Copiar comando
  copied: Comando copiado.
  copyError: No se puede acceder al portapapeles. Copia el comando manualmente.
resources:
  - title: Configuración
    details: Campos, valores predeterminados, ejemplo completo de configuración y escenarios comunes.
    link: /es/Configuration
  - title: Comandos y menús
    details: Vista previa, limpieza, papelera, menús e historial de limpieza.
    link: /es/Commands
  - title: Permisos
    details: Nodos de permisos, plantillas de roles de LuckPerms y diferencias entre plataformas.
    link: /es/Permissions
  - title: Marcadores de posición
    details: Variables de estadísticas para TAB, scoreboards y hologramas.
    link: /es/Placeholders
  - title: Configuración centralizada de Velocity
    details: Conexión de un solo servidor, despliegue gradual, reversión y devolución de la gestión local.
    link: /es/Velocity
  - title: GitHub
    details: Código fuente, versiones y reporte de problemas.
    link: https://github.com/MeowCat-Team/EClean-modern
---

## Primeros pasos en 5 minutos

<QuickPreview />

1. Instala el plugin o el mod (todas las plataformas requieren Java 25) e inicia el servidor una vez para que EClean genere el archivo de configuración.
   - Paper / Folia / Purpur: `plugins/EClean-Modern/config/normal/config.yml`
   - Fabric / NeoForge: `config/eclean/config/normal/config.yml`
2. No cambies las reglas todavía: ejecuta `/eclean clean --preview` para comprobar qué limpiará la configuración predeterminada.
3. Si necesitas ajustar algo, edita `normal/config.yml` y luego ejecuta `/eclean config validate` y `/eclean reload` en ese orden.
4. Vuelve a ejecutar `/eclean clean --preview` para confirmar el alcance de la limpieza; cuando esté todo correcto, deja que se ejecute la limpieza automática.

> **Nota:** La configuración predeterminada elimina objetos caídos de forma programada. La papelera está activada de forma predeterminada: los objetos entran primero en ella y se conservan 600 segundos; su contenido no se conserva tras reiniciar el servidor. Para ver la explicación completa, consulta [Configuración](Configuration.md).

## Comandos frecuentes

| Comando | Función | Cuándo usarlo |
| --- | --- | --- |
| `/eclean clean --preview` | Muestra una vista previa del alcance sin eliminar entidades | Después de cambiar reglas y antes de pasar a producción |
| `/eclean clean` | Ejecuta una limpieza inmediata | Cuando las reglas estén confirmadas |
| `/eclean reload` | Recarga la configuración y el idioma | Después de cambiar la configuración |
| `/eclean trash` | Abre la papelera compartida | Cuando los jugadores necesiten recuperar objetos |
| `/eclean history` | Muestra los registros de limpieza recientes | Al revisar el resultado de una limpieza |
| `/eclean config effective` | Muestra las reglas vigentes y su origen | Cuando las reglas no se aplican como se espera |

Para ver todos los comandos, argumentos y operaciones de menú, consulta [Comandos y menús](Commands.md).
