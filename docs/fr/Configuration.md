# Configuration

[Retour à l'accueil](index.md) · [Commandes et menus](Commands.md)

Cette page couvre trois points : l'emplacement des fichiers de configuration, la signification de chaque champ et la façon de vérifier que les modifications prennent effet. Pour l'utilisation complète des commandes, voir [Commandes et menus](Commands.md).

## Ce qui se passe par défaut

Avec EClean installé et sans aucune modification de configuration, le préréglage `normal` produit les effets suivants :

| Module | Valeur par défaut du modèle | Effet réel |
| --- | --- | --- |
| `drop` | `enabled: true`, `mode: keep-matching`, `matchers: []` | Nettoie tous les objets au sol non protégés |
| `living` | `enabled: true`, `mode: remove-matching`, `matchers: []` | Ne nettoie aucune entité vivante |
| `chunkDensity` | `enabled: true`, `entityLimits: {}` | Ne supprime aucune entité |
| `trashcan` | `enabled: true`, `clearIntervalSeconds: 600` | Récupère les objets au sol nettoyés ; les entrées sont conservées 600 secondes ; le contenu est perdu au redémarrage |

> **Remarque :** `drop.mode: keep-matching` avec `matchers: []` ne signifie pas « ne rien nettoyer », mais « ne conserver aucun objet au sol non protégé ». Par défaut, `protectEnchanted`, `protectLore` et `protectWrittenBook` valent tous `false` : les objets enchantés, les objets avec du lore et les livres signés sont donc aussi nettoyés (ils sont d'abord placés dans la corbeille par défaut). Exécutez `/eclean clean --preview` avant la mise en production.

## Où se trouvent les fichiers de configuration

Les chemins du tableau ci-dessous sont relatifs au répertoire de données EClean du serveur :

| Plateforme | Répertoire de données | Fichier de configuration par défaut |
| --- | --- | --- |
| Paper / Folia / Purpur | `plugins/EClean-Modern/` | `config/normal/config.yml` |
| Fabric / NeoForge | `config/eclean/` | `config/normal/config.yml` |
| Proxy Velocity | `plugins/eclean/config-sync/` | Voir [Configuration centralisée Velocity](Velocity.md) |

Le `config.yml` à la racine du répertoire de données sert uniquement à choisir le préréglage :

```yaml
profile: normal
```

- `normal` (par défaut) : un seul fichier, `config/normal/config.yml`, adapté à la plupart des serveurs. Vous pouvez aussi y ajouter une section facultative `advanced`.
- `dev` : réparti sur plusieurs fichiers par fonction, pour les administrateurs qui veulent voir tous les champs. Ce n'est pas un mode de développement ou de test et il n'assouplit aucune protection de nettoyage.

Correspondance des fichiers de `dev` :

| Fichier | Contenu |
| --- | --- |
| `config/dev/config.yml` | `global` |
| `config/dev/cleanup.yml` | `cleanup` |
| `config/dev/drop.yml` | `drop` |
| `config/dev/living.yml` | `living` |
| `config/dev/chunk-density.yml` | `chunkDensity` |
| `config/dev/trashcan.yml` | `trashcan` |
| `config/dev/per-world.yml` | `perWorld` |
| `config/dev/advanced.yml` | `advanced` |

Les deux préréglages prennent en charge le même ensemble complet de champs et n'héritent pas l'un de l'autre. Changer de préréglage remplace l'ensemble des règles de nettoyage.

Pour changer :

- Modifiez `profile: normal|dev` dans le `config.yml` racine, puis redémarrez ; ou
- exécutez `/eclean config profile normal|dev` pour changer immédiatement et recharger à chaud.

Commandes de vérification courantes :

| Commande | Rôle |
| --- | --- |
| `/eclean config show` | Affiche le préréglage actuel et les chemins des fichiers de configuration |
| `/eclean config validate` | Valide en lecture seule le préréglage actuel et les fichiers de langue sur le disque, sans migrer, créer de fichiers ni activer de services |
| `/eclean config diff` | Compare la configuration en cours d'exécution et la configuration candidate sur le disque, affiche les changements et les anciennes/nouvelles valeurs, sans recharger |
| `/eclean config effective [nom-du-monde]` | Affiche les règles en cours d'application ; avec un monde, liste les interrupteurs, distances et intervalles de ce monde, leurs surcharges et leur origine |
| `/eclean reload` | Valide et applique la configuration et les fichiers de langue |

Lors de la première mise à niveau depuis une ancienne version, EClean valide d'abord l'ancienne configuration, migre vers `normal` les règles de protection existantes, les mondes désactivés et les interrupteurs de fonctionnalités, puis conserve définitivement les fichiers d'origine dans `config-backup-<horodatage>/`. Les anciennes configurations de fonctionnalités manquantes n'activent pas automatiquement le nettoyage ; les champs non reconnus doivent d'abord être corrigés.

## Exemple de configuration `normal` complète

Voici tous les champs pris en charge par `normal`, avec leurs valeurs par défaut. Vous pouvez copier l'ensemble et le modifier selon vos besoins ; les champs omis utilisent les valeurs par défaut intégrées.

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

## Référence des champs

### global

| Champ | Valeur par défaut | Description |
| --- | --- | --- |
| `language` | `zh_cn` | Langue utilisée par la console, les sources non joueur et les joueurs sans traduction disponible ; les joueurs suivent par défaut la langue de leur client |
| `debug` | `false` | Indique s'il faut afficher les messages de débogage ; vous pouvez aussi basculer temporairement avec `/eclean debug` |
| `debugCooldownMillis` | `1000` | Fenêtre (en millisecondes) de regroupement des messages de débogage identiques ; doit être ≥ 0 |
| `updateCheck` | `true` | Ancien interrupteur de vérification des mises à jour, toujours compatible ; les nouvelles configurations doivent utiliser `advanced.update.enabled` |

### cleanup

| Champ | Valeur par défaut | Description |
| --- | --- | --- |
| `intervalSeconds` | `600` | Intervalle du nettoyage automatique en secondes ; doit être ≥ 1 ; ignoré lorsque `cron` est activé |
| `cron` | `null` | Quartz Cron, par exemple `0 0 3 * * ?` ; `null` ou une chaîne vide utilise la planification par intervalle |
| `cleanWhenNoPlayers` | `true` | Indique si le nettoyage automatique s'exécute normalement lorsqu'aucun joueur n'est en ligne ; la valeur `false` ne limite que le nettoyage automatique, les administrateurs peuvent toujours le lancer manuellement |
| `broadcastWhenNoPlayers` | `true` | Indique si les annonces de nettoyage sont diffusées normalement lorsqu'aucun joueur n'est en ligne |
| `alertEnabled` | `false` | Active ou non les alertes de quantité par monde et par type d'entité |
| `alertEntityThreshold` | `500` | Déclenche une alerte lorsque la quantité atteint cette valeur ; doit être ≥ 0 ; comptage distinct par « monde + type d'entité », déclenchement dès le seuil atteint |
| `alertCheckIntervalSeconds` | `600` | Intervalle de vérification des alertes de quantité en secondes ; doit être ≥ 1 |

### drop

| Champ | Valeur par défaut | Description |
| --- | --- | --- |
| `enabled` | `true` | Indique si le nettoyage des objets au sol est activé ; avec `false`, ni le nettoyage automatique ni le nettoyage manuel des objets au sol ne suppriment quoi que ce soit |
| `disabledWorlds` | `[]` | Mondes exclus du nettoyage des objets au sol ; expressions régulières sur la chaîne complète |
| `mode` | `keep-matching` | `remove-matching` ne nettoie que les correspondances ; `keep-matching` conserve les correspondances et nettoie le reste |
| `blacklistMode` | `false` | Champ hérité ; un `mode` explicite est prioritaire, ne l'utilisez plus dans les nouvelles configurations |
| `protectEnchanted` | `false` | Protège les objets enchantés |
| `protectLore` | `false` | Protège les objets avec du lore |
| `protectWrittenBook` | `false` | Protège les livres signés et les livres et plumes contenant déjà du texte ; les livres et plumes vierges restent soumis aux autres règles |
| `matchers` | `[]` | Liste d'expressions régulières correspondant aux types d'objets ; correspondance sur la chaîne complète |
| `maxDistance` | `null` | Ne nettoie que les objets au sol situés au-delà de cette distance (en blocs) du joueur le plus proche ; `null` signifie aucune limite |
| `typeRules` | `{}` | Surcharges exactes par type d'objet ; les clés sont des noms de type exacts et chaque entrée peut définir `enabled` et `maxDistance` |

Exemple de `typeRules` :

```yaml
drop:
  maxDistance: 8
  typeRules:
    DIAMOND:
      enabled: false
    DIRT:
      maxDistance: 4
```

`DIAMOND` ne participe pas au nettoyage des objets au sol ; `DIRT` n'est nettoyé que s'il se trouve à plus de 4 blocs du joueur le plus proche ; les autres types utilisent le `maxDistance: 8` global. Le `maxDistance` de `typeRules` est prioritaire sur la distance globale et sur la distance de `perWorld`.

### living

| Champ | Valeur par défaut | Description |
| --- | --- | --- |
| `enabled` | `true` | Indique si le nettoyage des entités vivantes est activé |
| `disabledWorlds` | `[]` | Mondes exclus du nettoyage des entités vivantes ; expressions régulières sur la chaîne complète |
| `mode` | `remove-matching` | Identique à `drop.mode` |
| `blacklistMode` | `true` | Champ hérité ; un `mode` explicite est prioritaire |
| `settings.cleanNamed` | `false` | Nettoie ou non les entités vivantes portant un nom personnalisé |
| `settings.cleanLeashed` | `false` | Nettoie ou non les entités vivantes attachées avec une laisse |
| `settings.cleanMounted` | `false` | Nettoie ou non les entités vivantes montées ou servant de monture |
| `protectTamed` | `true` | Protège les entités vivantes apprivoisées |
| `protectAllay` | `true` | Protège les Allays |
| `matchers` | `[]` | Liste d'expressions régulières correspondant aux types d'entités ; correspondance sur la chaîne complète |
| `maxDistance` | `null` | Ne nettoie que les entités vivantes situées au-delà de cette distance du joueur le plus proche ; `null` signifie aucune limite |
| `typeRules` | `{}` | Surcharges exactes par type d'entité ; les clés sont des noms de type exacts et chaque entrée peut définir `enabled` et `maxDistance` |

### chunkDensity

| Champ | Valeur par défaut | Description |
| --- | --- | --- |
| `enabled` | `true` | Indique si le nettoyage des chunks denses est activé |
| `disabledWorlds` | `[]` | Mondes exclus du nettoyage des chunks denses ; expressions régulières sur la chaîne complète |
| `protectTamed` | `true` | Protège les entités vivantes apprivoisées ; ce réglage appartient au module de densité et ne remplace pas celui de `living` |
| `protectAllay` | `true` | Protège les Allays |
| `settings.cleanNamed` | `false` | Autorise ou non les règles de densité à nettoyer les entités vivantes portant un nom personnalisé |
| `settings.cleanLeashed` | `false` | Autorise ou non le nettoyage des entités vivantes attachées avec une laisse |
| `settings.cleanMounted` | `false` | Autorise ou non le nettoyage des entités vivantes montées ou servant de monture |
| `alertThreshold` | `50` | Alerte lorsque la quantité d'un même type d'entité dans un chunk dépasse strictement cette valeur ; le comptage inclut les entités protégées |
| `entityLimits` | `{}` | Limites par chunk et par type d'entité ; les clés sont des expressions régulières et les valeurs des entiers non négatifs ; si vide, aucune entité n'est supprimée |

`chunkDensity` compte et nettoie uniquement les entités vivantes (hors joueurs et objets au sol). Les réglages de protection filtrent d'abord, puis `entityLimits` s'appliquent : plusieurs types d'entités correspondant à une même expression régulière partagent cette limite ; les règles qui se chevauchent s'exécutent dans l'ordre de la configuration, et les entités déjà supprimées par une règle précédente ne sont pas recomptées par les suivantes. Le comptage de `alertThreshold` a lieu avant le filtrage de protection : les entités protégées sont donc incluses dans le nombre d'alertes.

### trashcan

| Champ | Valeur par défaut | Description |
| --- | --- | --- |
| `enabled` | `true` | Indique si la corbeille partagée est activée ; une fois désactivée, le nettoyage des objets au sol les supprime directement, sans récupération |
| `collectFromDropCleanup` | `true` | Indique si le nettoyage des objets au sol les récupère dans la corbeille ; nécessite aussi `trashcan.enabled` à `true` |
| `clearIntervalSeconds` | `600` | Durée de vie en secondes de chaque entrée agrégée ; doit être ≥ 1 ; `null` signifie qu'aucune entrée n'expire par le temps dans ce processus |
| `stacking.enabled` | `true` | Indique si les objets identiques sont automatiquement fusionnés en une seule entrée |
| `stacking.sortByCount` | `true` | Indique si les entrées sont triées par quantité décroissante |
| `stacking.showRemainingTimeInLore` | `true` | Indique si la durée de vie restante est affichée dans le lore de l'entrée |
| `despawnRecovery.enabled` | `false` | Indique si les objets au sol disparus naturellement sont récupérés ; nécessite `trashcan.enabled` |
| `despawnRecovery.disabledWorlds` | `[]` | Mondes exclus de la récupération des disparitions naturelles ; expressions régulières sur la chaîne complète |
| `despawnRecovery.matchers` | `[]` | Expressions régulières des types d'objets à récupérer ; correspondance sur la chaîne complète ; si vide, aucun objet n'est récupéré |

La corbeille est un stockage en mémoire : le contenu, les dates d'expiration, l'historique et les compteurs cumulés de suppressions ne sont pas conservés après un redémarrage du serveur. L'ajout de nouveaux objets ne prolonge pas la date d'expiration d'une entrée existante.

### perWorld

| Champ | Valeur par défaut | Description |
| --- | --- | --- |
| `worlds.<monde>.enabled` | Non défini | Avec `false`, les objets au sol, les entités vivantes et le nettoyage des chunks denses de ce monde sont exclus du nettoyage automatique et manuel, ainsi que de la planification automatique |
| `worlds.<monde>.intervalSeconds` | Non défini | Remplace l'intervalle de nettoyage automatique de ce monde (en secondes) ; doit être ≥ 1 ; incompatible avec `cleanup.cron` |
| `worlds.<monde>.dropMaxDistance` | Non défini | Remplace `drop.maxDistance` pour ce monde |
| `worlds.<monde>.livingMaxDistance` | Non défini | Remplace `living.maxDistance` pour ce monde |

Les clés de `perWorld.worlds` sont des noms de monde exacts, pas des expressions régulières. Paper / Folia / Purpur utilisent le nom du dossier du monde, par exemple `world` ou `world_nether` ; Fabric / NeoForge utilisent l'ID de dimension, par exemple `minecraft:overworld` ou `minecraft:the_nether`. Les clés contenant un deux-points doivent être entre guillemets en YAML.

### advanced

| Champ | Valeur par défaut | Description |
| --- | --- | --- |
| `menu.primaryColor` | `<gold>` | Couleur du titre du menu ; doit être une seule balise de couleur MiniMessage |
| `menu.secondaryColor` | `<gray>` | Couleur du texte descriptif |
| `menu.accentColor` | `<yellow>` | Couleur des indications d'action |
| `scheduler.cleanupTickIntervalTicks` | `20` | Intervalle de vérification du minuteur de nettoyage (en ticks), 1–1200 ; ne change pas la durée réelle de `intervalSeconds` |
| `scheduler.trashcanTickIntervalTicks` | `20` | Intervalle de vérification de l'expiration de la corbeille (en ticks), 1–1200 ; ne change pas la date d'expiration réelle des entrées |
| `scheduler.chunkScanBatchSize` | `100` | Nombre maximal de chunks soumis par lot lors d'une analyse, 1–1000 |
| `scheduler.chunkScanIntervalTicks` | `10` | Attente en ticks après la fin du lot précédent avant de soumettre le suivant, 1–1200 |
| `papi.enabled` | `true` | Indique si l'extension PlaceholderAPI est enregistrée ; uniquement sur Paper / Folia / Purpur, et PlaceholderAPI doit être installé |
| `bStats.enabled` | `true` | Active ou non l'envoi des statistiques bStats |
| `update.enabled` | `true` | Indique si les mises à jour sont vérifiées ; l'ancien `global.updateCheck: false` les désactive aussi |

## Modes et règles de correspondance

### Les deux modes de nettoyage

| `mode` | `matchers` vide | `matchers` non vide |
| --- | --- | --- |
| `remove-matching` | Ne nettoie aucun objet | Ne nettoie que les objets correspondants |
| `keep-matching` | Nettoie tous les objets non protégés | Conserve les objets correspondants et nettoie les autres objets non protégés |

La « protection » inclut les réglages de protection du module lui-même : `protectEnchanted`, `protectLore`, `protectWrittenBook`, `protectTamed`, `protectAllay`, `settings.*`, ainsi que les types avec `enabled: false` dans `typeRules`.

### Comment écrire les expressions régulières

Les clés de `matchers`, `disabledWorlds` et `entityLimits` sont des expressions régulières Java et s'appliquent à la **chaîne complète**, et non à une sous-chaîne. Formes courantes :

| Écriture | Correspond à |
| --- | --- |
| `DIAMOND` | Uniquement `DIAMOND`, pas `DIAMOND_BLOCK` ni `DIAMOND_ORE` |
| `DIAMOND.*` | `DIAMOND`, `DIAMOND_BLOCK`, `DIAMOND_ORE`, etc. |
| `ZOMBIE` | Uniquement `ZOMBIE`, pas `ZOMBIE_VILLAGER` |
| `ZOMBIE.*` | `ZOMBIE`, `ZOMBIE_VILLAGER`, etc. |
| `.*` | Tout |
| `EXAMPLE:.*` | Tous les types de mod dont l'espace de noms est `EXAMPLE` |
| `world.*` | Les noms de monde `world`, `world_nether`, `world_the_end`, etc. |

- Les noms de type vanilla n'ont pas d'espace de noms, par exemple `DIAMOND` et `ZOMBIE`.
- Les types de mod s'écrivent en majuscules sous la forme `espace-de-noms:chemin`, par exemple `EXAMPLE:CUSTOM_MOB`.
- Les clés de `typeRules` et de `perWorld.worlds` sont des chaînes exactes, pas des expressions régulières.
- En YAML, il est recommandé de mettre les clés d'expressions régulières entre guillemets, en particulier lorsqu'elles contiennent `*`, `?`, `[` ou des caractères similaires, par exemple `"ZOMBIE.*": 30`.

### Limites de distance

`drop.maxDistance` et `living.maxDistance` signifient que seuls les objets dont la distance au joueur le plus proche est **strictement supérieure** à cette valeur sont nettoyés. `null` signifie aucune limite. Lorsqu'aucun joueur n'est en ligne, les objets sont considérés comme au-delà de la limite et sont donc nettoyés. Le `maxDistance` de `typeRules` est prioritaire sur la valeur globale et sur les surcharges de `perWorld`.

## Cas courants

### Ne nettoyer que les objets au sol en pierre et en terre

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

`STONE` ne correspond pas à `STONE_SLAB` ; pour nettoyer aussi les variantes, utilisez `STONE.*`.

### Ne nettoyer que les zombies (y compris les villageois zombies, etc.)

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

Pour ne nettoyer que les zombies ordinaires, utilisez `ZOMBIE`.

### Exclure entièrement un monde du nettoyage

```yaml
perWorld:
  worlds:
    world_nether:
      enabled: false
```

Fabric / NeoForge :

```yaml
perWorld:
  worlds:
    "minecraft:the_nether":
      enabled: false
```

Vous pouvez aussi exclure un monde séparément dans les `disabledWorlds` de chaque module, par exemple `drop.disabledWorlds: ["world_nether"]` ; toutefois, `perWorld.worlds.<monde>.enabled: false` désactive en même temps le nettoyage des objets au sol, des entités vivantes et des chunks denses pour ce monde.

### Modifier l'intervalle de nettoyage automatique

```yaml
cleanup:
  intervalSeconds: 1800
  cron: null
```

Si `cron` était défini, commencez par le remplacer par `null`. Si `perWorld` définit un `intervalSeconds` pour un monde, `cleanup.cron` ne peut pas être activé en même temps.

### Nettoyer chaque jour à 3 heures du matin

```yaml
cleanup:
  cron: "0 0 3 * * ?"
  intervalSeconds: 600
```

Lorsque `cron` est activé, `intervalSeconds` ne détermine plus l'heure du nettoyage automatique. `cron` utilise le format Quartz, et non le format à cinq champs de la crontab Linux. `intervalSeconds` ne peut plus être défini dans `perWorld`, sinon la validation échoue.

### Protéger les entités vivantes nommées, apprivoisées, en laisse ou montées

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

`living` et `chunkDensity` disposent chacun de leurs propres réglages de protection et n'héritent pas l'un de l'autre. Modifier l'un des modules n'affecte pas l'autre.

### Ne nettoyer que les objets au sol éloignés des joueurs

```yaml
drop:
  maxDistance: 8
```

Les objets au sol situés à 8 blocs ou moins du joueur le plus proche ne sont pas nettoyés ; seuls ceux situés à plus de 8 blocs le sont. Lorsqu'aucun joueur n'est en ligne, tous les objets au sol sont considérés comme au-delà de la limite.

### Désactiver la vérification des mises à jour et bStats

```yaml
advanced:
  update:
    enabled: false
  bStats:
    enabled: false
```

L'ancien `global.updateCheck: false` désactive toujours la vérification des mises à jour ; les nouvelles configurations doivent utiliser `advanced.update.enabled`.

### Supprimer directement les objets au sol sans récupération

```yaml
trashcan:
  enabled: false
```

Ou conservez la corbeille mais désactivez la récupération des objets au sol :

```yaml
trashcan:
  enabled: true
  collectFromDropCleanup: false
```

Si l'un des deux est désactivé, le nettoyage des objets au sol les supprime directement, sans les placer dans la corbeille.

### Entrées de la corbeille sans expiration par le temps

```yaml
trashcan:
  clearIntervalSeconds: null
```

L'absence d'expiration ne vaut que pour le processus serveur actuel ; les entrées sont tout de même toutes perdues au redémarrage.

### Récupérer les objets au sol disparus naturellement

```yaml
trashcan:
  enabled: true
  despawnRecovery:
    enabled: true
    disabledWorlds: []
    matchers: ["DIAMOND", "DIAMOND.*"]
```

Seuls les types d'objets correspondants sont récupérés ; si `matchers` est vide, aucun objet n'est récupéré. Seules les disparitions naturelles sont traitées, pas les objets au sol ramassés par un joueur ni ceux supprimés par le nettoyage.

### Activer les alertes de quantité d'entités

```yaml
cleanup:
  alertEnabled: true
  alertEntityThreshold: 500
  alertCheckIntervalSeconds: 600
```

Le comptage est effectué par monde et par type d'entité ; les joueurs en ligne disposant de la permission `eclean.alerts` sont avertis lorsque la quantité atteint le seuil. Ce mécanisme est distinct de `chunkDensity.alertThreshold` : ce dernier compte un même type d'entité par chunk et ne signale le résultat que lors du nettoyage de densité.

### Désactiver temporairement tout le nettoyage

```yaml
drop:
  enabled: false
living:
  enabled: false
chunkDensity:
  enabled: false
```

Désactiver un module empêche aussi les commandes manuelles `/eclean clean ...` de supprimer les objets de ce module. Il n'existe actuellement aucun interrupteur permettant de désactiver uniquement le nettoyage automatique ; si vous avez besoin du nettoyage manuel, ne désactivez pas les modules et sachez que le nettoyage automatique continue de s'exécuter selon son intervalle ou sa planification Cron.

## Comment vérifier les modifications et corriger les erreurs

Ordre recommandé :

1. `/eclean config validate` : vérifie uniquement le préréglage actuel et les fichiers de langue sur le disque, sans appliquer les modifications.
2. `/eclean config diff` : affiche les champs qui diffèrent de la configuration en cours d'exécution, sans recharger.
3. `/eclean reload` : valide et applique la configuration et les fichiers de langue ; en cas d'échec, la dernière configuration valide reste utilisée.
4. `/eclean config effective [nom-du-monde]` : confirme les règles actives, les surcharges par monde et leur origine.
5. `/eclean clean --preview` : affiche les objets qui seraient réellement nettoyés, sans les supprimer, écrire dans l'historique ni modifier les comptes à rebours.

Si le chargement échoue au premier démarrage, le nettoyage automatique et manuel ainsi que la récupération sont suspendus ; corrigez les fichiers puis exécutez `/eclean reload` pour reprendre. La suppression d'un fichier de configuration existant produit également une erreur, au lieu de régénérer des règles par défaut qui pourraient élargir le périmètre des suppressions.

Avant de modifier des règles de grande portée, il est conseillé de copier le répertoire de données, ou au moins le répertoire `config/`. Le répertoire `config-backup-<horodatage>/` créé lors d'une mise à niveau depuis une ancienne version est conservé définitivement ; ne continuez pas à le modifier comme une configuration active.

## Langue et interface

- Les serveurs backend affichent les réponses aux commandes, les menus, les annonces de nettoyage et les alertes dans la langue du client Minecraft de chaque joueur, sans mod côté client. Après un changement de langue, fermez puis rouvrez les menus déjà ouverts.
- La console, les sources de commandes non joueur et les joueurs sans traduction disponible utilisent `global.language`, dont la valeur par défaut est `zh_cn`.
- Langues intégrées : `zh_cn`, `zh_tw`, `en_us`, `ja_jp`, `ko_kr`, `de_de`, `fr_fr`, `es_es`, `pt_br`, `ru_ru`. Les autres variantes régionales d'une même langue utilisent la traduction correspondante, par exemple `zh_hk` utilise le chinois traditionnel, `es_mx` l'espagnol et `en_gb` l'anglais.
- Vous pouvez remplacer une partie des messages ou ajouter une nouvelle langue dans `lang/<code-langue>.yml` du répertoire de données, par exemple `lang/fr_ca.yml`. Conservez les placeholders tels que `{world}` et les balises MiniMessage, enregistrez, puis exécutez `/eclean reload`. Les entrées manquantes ou incompatibles reviennent à la langue intégrée ou à celle du serveur ; les fichiers de langue supplémentaires mal formés sont signalés par un avertissement et ignorés, et les fichiers de traduction existants ne sont pas écrasés.
- Les noms d'entités et d'objets utilisent les traductions de Minecraft ; les ID de jeu et les clés de configuration ne sont pas traduits. La recherche dans la corbeille prend en charge les noms vanilla dans la langue du client, les noms anglais et les ID d'objets ; les noms personnalisés des packs de ressources ou des mods côté client ne figurent pas dans l'index de recherche vanilla.
- Les couleurs du menu sont contrôlées par les trois balises de couleur de `advanced.menu` ; elles ne modifient pas les métadonnées des objets.

## Planification, analyse et autres comportements

- Le nettoyage et les statistiques analysent les chunks par lots, avec au maximum 100 chunks par lot par défaut ; une fois le lot précédent terminé, le suivant est soumis après une attente de 10 ticks. Le nettoyage ignore les chunks déchargés et les compte dans le résultat ; les statistiques signalent un échec de collecte lorsqu'un chunk est déchargé ou qu'une tâche échoue, en conservant le dernier cache complet.
- Sur Fabric et NeoForge, lorsqu'un module de nettoyage est activé et que `cleanup.cleanWhenNoPlayers: true` est défini, le serveur vide continue de fonctionner pour exécuter le nettoyage planifié ; sinon, le réglage de pause `pause-when-empty-seconds` s'applique. Un nettoyage manuel inachevé s'exécute d'abord jusqu'au bout.
- La vérification des mises à jour s'exécute pour la première fois environ 20 secondes après le démarrage ou l'activation, puis toutes les 6 heures. Les versions sont comparées selon SemVer, avec un préfixe `v` facultatif ; une version stable ne propose que des versions stables plus récentes, tandis qu'une installation de préversion peut se voir proposer des préversions plus récentes. Les échecs de vérification sont signalés avec limitation de fréquence et aucune mise à jour n'est téléchargée ou installée automatiquement.

## Étapes suivantes

- Commandes, arguments et opérations de menu : [Commandes et menus](Commands.md)
- Nœuds de permission et exemples d'attribution : [Permissions](Permissions.md)
- Afficher les statistiques dans TAB et les scoreboards : [Placeholders PlaceholderAPI](Placeholders.md)
- Règles unifiées pour plusieurs serveurs backend : [Configuration centralisée Velocity](Velocity.md)
