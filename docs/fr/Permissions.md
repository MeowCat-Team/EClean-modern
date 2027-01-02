# Permissions

[Retour à l'accueil](index.md) · [Commandes et menus](Commands.md)

EClean enregistre une permission distincte pour chaque commande et chaque action, toutes accordées aux OP par défaut. `eclean.admin` est une permission d'administration globale compatible avec les anciennes versions, qui accorde toutes les capacités ; `eclean.trash` équivaut à l'ouverture de la corbeille.

## Deux pièges courants

**1. Impossible d'accorder « aperçu » sans « exécution »**

`--preview` nécessite deux permissions : celle de la cible de nettoyage, plus `eclean.command.clean.preview`. Or, la même permission de cible autorise aussi l'exécution directe d'un nettoyage réel. Par exemple, accorder à la fois `eclean.command.clean.all` et `eclean.command.clean.preview` permet de prévisualiser, mais aussi de lancer directement `/eclean clean`.

Si vous ne voulez pas qu'une personne exécute un nettoyage, ne lui accordez pas la permission de la cible de nettoyage ; elle ne pourra alors pas non plus utiliser `--preview`.

**2. Une permission parente n'inclut pas nécessairement toutes les permissions enfants**

| Permission parente | Accorde | N'accorde pas |
| --- | --- | --- |
| `eclean.command.clean` | `clean.all`, `clean.entity`, `clean.drop`, `clean.chunk` | `clean.preview`, `clean.trash` |
| `eclean.command.stats` | `stats.self`, `stats.world`, `stats.gui` | — |
| `eclean.command.status` | `status.world`, `status.all` | — |
| `eclean.command.entity` | `entity.self`, `entity.world`, `entity.chunk` | — |
| `eclean.command.top` | `top.entity`, `top.chunk` | — |
| `eclean.command.trash` | `trash.open`, `trash.stats` | — |
| `eclean.command.show` | Ouvre le menu des entités en densité | `show.teleport`, `show.clean` |

`stats gui <nom-du-monde>` exige à la fois `stats.gui` et `stats.world` pour consulter un autre monde.

## Attribuer des permissions aux joueurs non-OP (exemple LuckPerms)

Les commandes ci-dessous utilisent LuckPerms comme exemple ; les autres plugins de permissions utilisent les mêmes nœuds de permission, avec une syntaxe de commande différente. Remplacez les noms de groupe par les vôtres.

### Groupe inspecteur en lecture seule

Peut consulter les statistiques, l'état, les classements, la répartition des entités, l'historique des nettoyages et le menu des entités en densité, mais ne peut ni nettoyer, ni se téléporter, ni supprimer :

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

`show` autorise uniquement l'ouverture du menu des entités en densité ; les actions de téléportation et de suppression du menu nécessitent respectivement `show.teleport` et `show.clean`, qui ne sont pas accordées ici.

### Groupe des modérateurs en service

Peut prévisualiser et exécuter le nettoyage, et consulter l'historique et les statistiques :

```text
/lp group moderator permission set eclean.command.clean.all true
/lp group moderator permission set eclean.command.clean.preview true
/lp group moderator permission set eclean.command.history true
/lp group moderator permission set eclean.command.stats.self true
/lp group moderator permission set eclean.command.stats.world true
/lp group moderator permission set eclean.command.stats.gui true
```

Remarque : ce groupe peut réellement exécuter `/eclean clean`, et pas seulement prévisualiser. Pour n'autoriser qu'un seul type de nettoyage, remplacez `clean.all` par `clean.drop`, `clean.entity` ou `clean.chunk` selon le cas.

### Groupe assistant corbeille

```text
/lp group helper permission set eclean.command.trash.open true
/lp group helper permission set eclean.command.trash.stats true
/lp group helper permission set eclean.alerts true
```

Pour autoriser la vidange de la corbeille, accordez aussi `eclean.command.clean.trash` séparément.

### Groupe administrateur

```text
/lp group admin permission set eclean.admin true
```

Vous pouvez aussi utiliser directement le statut OP. `eclean.admin` accorde toutes les capacités d'EClean.

Après l'attribution des permissions, demandez au joueur de saisir `/eclean` ; la liste de complétion n'affiche que les commandes qu'il est autorisé à utiliser. Vous pouvez aussi utiliser la commande de vérification de votre plugin de permissions pour confirmer que les nœuds sont actifs.

## Référence des nœuds de permission

### Nettoyage

| Nœud de permission | Actions autorisées |
| --- | --- |
| `eclean.command.clean` | Permission parente : accorde l'exécution de `all`, `entity`, `drop` et `chunk` ; n'inclut pas `preview` ni `clean.trash` |
| `eclean.command.clean.all` | Exécute un nettoyage complet, y compris `/eclean clean` et `/eclean clean all ...` |
| `eclean.command.clean.entity` | Exécute le nettoyage des entités vivantes |
| `eclean.command.clean.drop` | Exécute le nettoyage des objets au sol |
| `eclean.command.clean.chunk` | Exécute le nettoyage des entités en densité |
| `eclean.command.clean.preview` | Utilise `--preview` ; nécessite aussi la permission de la cible de nettoyage |
| `eclean.command.clean.trash` | Vide la corbeille partagée |

### Configuration et maintenance

| Nœud de permission | Actions autorisées |
| --- | --- |
| `eclean.command.config` | Affiche, valide et compare la configuration, et change de préréglage |
| `eclean.command.reload` | Recharge la configuration et les fichiers de langue |
| `eclean.command.debug` | Active ou désactive les messages de débogage |

### Statistiques et requêtes

| Nœud de permission | Actions autorisées |
| --- | --- |
| `eclean.command.stats` | Permission parente : accorde `stats.self`, `stats.world` et `stats.gui` |
| `eclean.command.stats.self` | Affiche les statistiques du monde actuel |
| `eclean.command.stats.world` | Affiche les statistiques d'un monde donné ; également nécessaire pour `stats gui <nom-du-monde>` lors de la consultation d'un autre monde |
| `eclean.command.stats.gui` | Ouvre le menu de statistiques |
| `eclean.command.status.world` | Affiche l'état d'un monde donné |
| `eclean.command.status.all` | Affiche l'état de tous les mondes du serveur |
| `eclean.command.entity.self` | Interroge la répartition des entités dans le monde actuel |
| `eclean.command.entity.world` | Interroge la répartition des entités dans un monde donné |
| `eclean.command.entity.chunk` | Interroge les détails des entités dans un chunk donné |
| `eclean.command.players` | Affiche les coordonnées des joueurs en ligne |
| `eclean.command.top.entity` | Affiche le classement des types d'entités |
| `eclean.command.top.chunk` | Affiche le classement des chunks |
| `eclean.command.history` | Affiche l'historique des nettoyages |

### Menus, téléportation et corbeille

| Nœud de permission | Actions autorisées |
| --- | --- |
| `eclean.command.show` | Ouvre le menu de statistiques des entités en densité |
| `eclean.command.show.teleport` | Se téléporter depuis le menu des entités en densité |
| `eclean.command.show.clean` | Supprime des entités depuis le menu des entités en densité |
| `eclean.command.teleport` | Se téléporter avec `/eclean tp` |
| `eclean.command.trash` | Permission parente : accorde `trash.open` et `trash.stats` |
| `eclean.command.trash.open` | Ouvre la corbeille partagée ; ancien alias `eclean.trash` |
| `eclean.command.trash.stats` | Affiche les statistiques de la corbeille |
| `eclean.trash` | Permission de compatibilité avec les anciennes versions, équivalente à `eclean.command.trash.open` |
| `eclean.alerts` | Reçoit les notifications automatiques du plugin (alertes de quantité d'entités et alertes de densité) |

### Autres

| Nœud de permission | Actions autorisées |
| --- | --- |
| `eclean.admin` | Permission d'administration globale compatible avec les anciennes versions, qui accorde toutes les capacités |
| `eclean.network.config` | Utilise les commandes de configuration du proxy Velocity ; la console du proxy y a toujours accès |

Les anciens alias restent pris en charge, par exemple `eclean.clean.*`, `eclean.stats` et `eclean.history` ; pour les nouvelles configurations, utilisez uniquement les nœuds canoniques du tableau ci-dessus.

## Différences entre plateformes

- **Paper / Folia** : Utilisent les permissions Bukkit standard. Lorsqu'un plugin de permissions révoque explicitement une capacité (y compris sa permission parente ou un alias de compatibilité), le refus prime sur les attributions d'autres alias, des permissions parentes ou de `eclean.admin` ; le refus par défaut pour les joueurs non-OP non autorisés n'empêche pas d'accorder individuellement une permission feuille.
- **Fabric** : Exige le niveau OP 2 par défaut ; les identifiants de permission natifs remplacent le premier point par deux-points, par exemple `eclean:command.clean.all` et `eclean:admin`, et les alias de compatibilité sont convertis de la même façon.
- **NeoForge** : Enregistre les nœuds de permission séparés par des points auprès de l'API PermissionAPI native. Le gestionnaire par défaut prend en charge le niveau OP 2, ainsi que les attributions par les nœuds parents, les alias de compatibilité et `eclean.admin`. Pour les gestionnaires de permissions personnalisés, le booléen renvoyé pour la capacité en cours est définitif ; EClean ne contourne pas un `false` par son propre repli. Sur 26.3 / 26.4, définissez `permissionHandler` dans `config/neoforge-synced.toml` ; sur 26.1.2 / 26.2, définissez-le dans `<répertoire-du-monde>/serverconfig/neoforge-server.toml`.
- **Velocity** : `eclean.network.config` autorise l'utilisation des commandes de configuration du proxy ; les permissions des serveurs backend n'accordent pas les permissions du proxy.

## Dépannage des permissions qui ne prennent pas effet

1. Confirmez la syntaxe du nœud de permission sur la plateforme : Paper / NeoForge utilisent des nœuds séparés par des points, Fabric utilise la forme avec deux-points et Velocity utilise les permissions du proxy.
2. Confirmez que la permission n'est pas explicitement révoquée (sur Paper / Fabric, le refus prime sur les autres attributions).
3. Vérifiez si des permissions supplémentaires sont manquantes : `--preview` nécessite `clean.preview` ; un menu de statistiques inter-mondes nécessite `stats.gui` + `stats.world` ; la téléportation et la suppression dans le menu nécessitent `show.teleport` / `show.clean`.
4. Si vous avez accordé une permission parente, confirmez qu'elle inclut bien la permission enfant visée ; par exemple, `eclean.command.clean` n'inclut pas `clean.preview`.
5. Après avoir modifié les permissions dans votre plugin, confirmez que les changements sont enregistrés et demandez au joueur de vérifier à nouveau ; utilisez la liste de complétion de `/eclean` ou la commande de vérification de votre plugin de permissions pour confirmer le résultat.
6. Si vous utilisez un gestionnaire de permissions personnalisé sur NeoForge, confirmez qu'il renvoie `true` pour la capacité, et pas seulement le résultat du nœud parent.

## Étapes suivantes

- Commandes et arguments : [Commandes et menus](Commands.md)
- Champs de configuration et exemples : [Configuration](Configuration.md)
- Placeholders : [Placeholders PlaceholderAPI](Placeholders.md)
