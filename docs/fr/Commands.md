# Commandes et menus

[Retour à l'accueil](index.md) · [Configuration](Configuration.md)

La commande principale sur les serveurs backend est `/eclean`, avec `/ecl` comme alias. Si `/ecl` entre en conflit avec un autre plugin, utilisez `/eclean`. Toutes les commandes nécessitent la permission OP par défaut ; pour la liste complète des nœuds de permission, voir [Permissions](Permissions.md).

## Commencez par ces trois commandes

| Commande | Quand l'utiliser | Description |
| --- | --- | --- |
| `/eclean clean --preview` | Après modification des règles, avant la mise en production | Compte uniquement les objets qui seraient nettoyés ; ne supprime aucune entité, n'écrit pas dans l'historique et ne modifie pas les comptes à rebours |
| `/eclean clean` | Immédiatement après avoir confirmé les règles | Lance le nettoyage directement, sans message préalable ; reste soumis aux interrupteurs des modules et aux restrictions de monde |
| `/eclean reload` | Après modification de la configuration | Valide et applique la configuration et les fichiers de langue ; en cas d'échec, conserve la dernière configuration valide, et le nettoyage planifié redémarre son minuteur |

## Vérifier la configuration après modification

| Commande | Rôle |
| --- | --- |
| `/eclean config show` | Affiche le préréglage actuel et les chemins des fichiers de configuration |
| `/eclean config validate` | Vérifie uniquement le préréglage actuel et les fichiers de langue sur le disque, sans appliquer les modifications |
| `/eclean config diff` | Affiche les différences entre les fichiers de configuration et la configuration effective actuelle, sans recharger |
| `/eclean config effective [nom-du-monde]` | Affiche les règles actives, les surcharges par monde et leur origine |
| `/eclean config profile <normal\|dev>` | Change de préréglage et recharge immédiatement |
| `/eclean reload` | Recharge la configuration et les fichiers de langue |

`/eclean config` sans sous-commande équivaut à `show`. `validate` ne migre pas, ne crée pas de fichiers et n'active pas de services ; `diff` affiche uniquement les différences et n'applique pas les modifications. Changer de préréglage remplace l'ensemble des règles de nettoyage ; les deux préréglages n'héritent pas l'un de l'autre.

## Vérifier l'état actuel du serveur

| Commande | Rôle |
| --- | --- |
| `/eclean stats` | Affiche les statistiques d'entités et de chunks du monde actuel (joueurs uniquement) |
| `/eclean stats <nom-du-monde>` | Affiche les statistiques du monde indiqué (également disponible depuis la console) |
| `/eclean stats gui [nom-du-monde]` | Ouvre le menu de statistiques (joueurs uniquement) |
| `/eclean status all` | Affiche l'état de tous les mondes du serveur |
| `/eclean status <nom-du-monde>` | Affiche l'état d'un seul monde |
| `/eclean top entity [nombre] [nom-du-monde]` | Affiche les types d'entités les plus nombreux |
| `/eclean top chunk [nombre] [nom-du-monde]` | Affiche les chunks contenant le plus d'entités |
| `/eclean entity <type-entité> [nom-du-monde] [minimum]` | Affiche la répartition de ce type dans les chunks ; seuls les chunks dont la quantité est strictement supérieure au minimum sont affichés ; le minimum vaut 0 par défaut |
| `/eclean entity <type-entité> <nom-du-monde> <chunkX> <chunkZ>` | Affiche les coordonnées des entités de ce type dans le chunk indiqué |
| `/eclean players` | Affiche les joueurs en ligne et leurs coordonnées |
| `/eclean show` | Ouvre le menu de statistiques des entités en densité (joueurs uniquement) |
| `/eclean history [nombre]` | Affiche les nettoyages récents ; 10 par défaut, 100 au maximum |
| `/eclean debug` | Active ou désactive les messages de débogage |
| `/eclean tp <nom-du-monde> <x> <y> <z>` | Se téléporte aux coordonnées indiquées (joueurs uniquement) |

Quelques exemples :

```text
/eclean stats world_nether
/eclean top entity 10 world
/eclean entity ZOMBIE world 20
/eclean entity ZOMBIE world 0 0
/eclean history 20
```

- Les arguments de `top` ont un ordre fixe : type, quantité, puis monde. Pour indiquer un monde, il faut d'abord écrire la quantité ; la quantité va de 1 à 100 et vaut 10 par défaut. Un monde inconnu produit une erreur explicite.
- Pour `entity`, écrivez les types vanilla sous forme de noms tels que `ZOMBIE`, et les types de mod en majuscules `espace-de-noms:chemin`, par exemple `EXAMPLE:CUSTOM_MOB`. Les types d'entités et les noms de monde prennent en charge la complétion avec Tab.
- `stats gui <nom-du-monde>` exige `eclean.command.stats.world` en plus de `eclean.command.stats.gui` pour consulter un autre monde.

## Aperçu et exécution du nettoyage

| Commande | Périmètre du nettoyage |
| --- | --- |
| `/eclean clean` ou `/eclean clean all` | Tous les mondes, tous les modules de nettoyage (objets au sol, entités vivantes, entités en densité) ; **ne vide pas** la corbeille |
| `/eclean clean all <nom-du-monde> [--preview]` | Tous les modules de nettoyage du monde indiqué |
| `/eclean clean drop [nom-du-monde] [--preview]` | Uniquement les objets au sol |
| `/eclean clean entity [nom-du-monde] [--preview]` | Uniquement les entités vivantes |
| `/eclean clean chunk [nom-du-monde] [--preview]` | Uniquement les entités en densité |
| `/eclean clean trash [--preview]` | Vide la corbeille partagée ; avec `--preview`, affiche uniquement la quantité d'objets qui seraient supprimés |

- `--preview` peut être placé n'importe où après `clean` et n'est pas sensible à la casse ; tout `--preview` nécessite `eclean.command.clean.preview` ainsi que la permission de la cible de nettoyage correspondante.
- Les sous-commandes acceptent une abréviation par leur première lettre : `all`=`a`, `entity`=`e`, `drop`=`d`, `chunk`=`c`, `trash`=`t`. Par exemple, `/eclean clean d --preview`.
- Pour indiquer un monde, utilisez la forme `clean all <nom-du-monde>` ou `clean drop <nom-du-monde>` ; `all`/`drop`/`entity`/`chunk` ne peuvent pas être omis.
- Le nettoyage automatique et toutes les commandes `/eclean clean ...` (y compris avec un monde précis et `--preview`) respectent les réglages `enabled`, `disabledWorlds` et `perWorld.worlds.<monde>.enabled` du module concerné. Indiquer un monde ne contourne pas ces restrictions ; lorsqu'un module est désactivé, le nettoyage manuel ne supprime pas non plus les objets correspondants.
- `--preview` compte les objets sélectionnés par les règles réelles et ne met à jour ni les compteurs du dernier nettoyage, ni l'historique, ni les comptes à rebours ; il ne diffuse pas non plus les messages de fin de nettoyage ni les alertes de densité.
- `cleanup.cleanWhenNoPlayers: false` ne limite que le nettoyage automatique lorsqu'aucun joueur n'est en ligne ; les administrateurs peuvent toujours lancer le nettoyage manuellement avec les commandes.
- `/eclean clean` et `/eclean clean entity|drop|chunk` s'exécutent immédiatement, sans attendre de message préalable ni de compte à rebours.

## Corbeille

| Commande | Rôle |
| --- | --- |
| `/eclean trash` ou `/eclean trash open` | Ouvre la corbeille partagée (joueurs uniquement ; la corbeille doit être activée) |
| `/eclean trash stats` | Affiche le type, la quantité et le temps restant de chaque entrée agrégée |
| `/eclean clean trash [--preview]` | Vide la corbeille partagée ; l'aperçu affiche uniquement la quantité à supprimer |

Le nettoyage des objets au sol ne les place dans la corbeille que si `trashcan.enabled` et `trashcan.collectFromDropCleanup` sont tous deux activés ; désactiver l'un des deux entraîne leur suppression directe. La récupération conserve la quantité complète de la pile et les métadonnées des objets ; en cas d'échec de la récupération, l'entité d'origine est conservée. La corbeille est un stockage en mémoire et son contenu n'est pas conservé au redémarrage.

Commandes du menu de la corbeille :

- Les cinq premières rangées contiennent les objets, la sixième les commandes de pagination, de catégorie, de tri et de recherche.
- Le glisser-déposer depuis l'inventaire supérieur, les échanges depuis la barre d'action et la collecte par double-clic ne transfèrent pas les objets affichés.
- Dans votre propre inventaire ci-dessous : clic gauche pour déposer un objet, clic droit pour déposer la moitié d'une pile, Maj+clic gauche pour déposer la pile entière.
- Cliquez sur la boussole pour ouvrir un champ de recherche privé et saisir un nom d'objet vanilla dans la langue du jeu (par exemple `diamant`), un nom anglais ou un ID (par exemple `minecraft:diamond`). La recherche porte sur les types d'objets actuellement dans la corbeille.
- Lorsqu'il y a plusieurs correspondances, vous pouvez cliquer pour en choisir une ; lorsqu'il n'y en a aucune, des orthographes proches sont suggérées et aucune correction n'est appliquée automatiquement. Appuyez sur Échap ou cliquez sur « Retour à la corbeille » pour quitter ; le filtre actuel reste inchangé. Lorsqu'un filtre est actif, un clic gauche sur la boussole l'efface, un clic droit permet de le modifier à nouveau.
- Paper 1.21.5–1.21.6 ne dispose pas de l'API Paper Dialog et utilise une enclume privée pour la saisie et un menu de coffre pour les suggestions ; cliquez sur la case de sortie de l'enclume pour valider.
- La recherche ne lit ni n'envoie de messages de chat et ne nécessite aucun pack de ressources.

L'absence d'expiration par le temps ne s'applique qu'au processus serveur actuel et n'est pas garantie après un redémarrage ; l'ajout de nouveaux objets à une entrée existante ne prolonge pas sa date d'expiration.

## Menus et récupération

### Menu des entités en densité

`/eclean show` ouvre le menu de statistiques des entités en densité. Un clic droit affiche d'abord un aperçu avec le chunk, le type d'entité, ainsi que les quantités prévues de suppression et de conservation ; le nettoyage n'est exécuté qu'après confirmation dans les 30 secondes.

- Il partage les règles et les interrupteurs de monde avec le nettoyage automatique de densité ; les entités protégées et celles situées dans les limites sont conservées.
- Si la configuration change avant la confirmation, un nouvel aperçu est nécessaire ; les entités apparues par la suite ne sont pas ajoutées au périmètre de suppression en cours.
- Les actions de téléportation et de suppression du menu vérifient respectivement `eclean.command.show.teleport` et `eclean.command.show.clean`.

### Menu de statistiques et clics dans le chat

- Le menu de statistiques prend en charge la pagination.
- Les types d'entités dans `/eclean stats` sont cliquables pour afficher la répartition de ce type dans les chunks.
- Les lignes de chunk dans `/eclean entity` sont cliquables pour afficher toutes les entités de ce type dans ce chunk.
- Les coordonnées des entités sont cliquables et déclenchent une téléportation directe, sous réserve de la vérification de la permission correspondante.
- Un menu de statistiques inter-mondes nécessite à la fois `eclean.command.stats.gui` et `eclean.command.stats.world` ; la répartition des entités, les détails de chunk et les actions de téléportation du menu vérifient chacun leurs propres permissions.
- Les téléportations normales et celles du menu attendent le résultat réel de la plateforme ; un échec n'est jamais signalé comme un succès. L'option de téléportation temporaire reste active pendant la session de menu en cours et revient désactivée par défaut après la fermeture et la réouverture du menu.
- Folia ne prend pas en charge le déchargement à chaud des plugins ; arrêtez le serveur avant de remplacer le plugin. La téléportation temporaire démarre son compte à rebours après une téléportation réussie ; après votre départ, la prochaine connexion dans ce processus serveur tente de vous ramener. La position de retour n'est pas conservée après un redémarrage du serveur.

## Historique des nettoyages

`/eclean history [nombre]` affiche les enregistrements récents ; 10 par défaut, avec une quantité de 1 à 100.

L'historique enregistre chaque monde et chaque module réellement exécutés, avec la source, l'opérateur, le périmètre, la version de la configuration, la durée, les suppressions réelles, les suppressions échouées, les chunks ignorés et un indicateur d'interruption. Les points d'entrée automatiques, par commande et par menu partagent les mêmes enregistrements ; les requêtes concurrentes fusionnées n'enregistrent qu'une seule exécution réelle ; les aperçus n'écrivent pas dans l'historique.

Toutes les quantités de nettoyage d'entités sont comptées en entités (une pile d'objets au sol compte pour une entité), tandis que les quantités de la corbeille sont comptées en objets. L'historique conserve au maximum 100 enregistrements, et les enregistrements d'historique ainsi que les compteurs cumulés sont réinitialisés au redémarrage.

## Dépannage

**Le serveur indique que vous n'avez pas la permission d'utiliser cette commande**

Vérifiez d'abord le nœud de permission correspondant ; par défaut, seuls les OP ont la permission. En plus de la permission de la cible de nettoyage, `--preview` nécessite `eclean.command.clean.preview`. `eclean.admin` accorde toutes les capacités. Voir [Permissions](Permissions.md) pour plus de détails.

**Le serveur indique qu'aucun monde nommé xxx n'existe**

Paper / Folia / Purpur utilisent les noms de dossier des mondes ; Fabric / NeoForge utilisent les ID de dimension, par exemple `minecraft:overworld`. Les noms de monde sont sensibles à la casse ; la complétion avec Tab est recommandée. Pour indiquer un monde avec `top`, écrivez d'abord la quantité, par exemple `/eclean top entity 10 world`.

**`--preview` renvoie 0**

Le module est peut-être désactivé, le monde est peut-être exclu par `disabledWorlds` ou `perWorld.worlds.<monde>.enabled: false`, les `matchers` sont peut-être vides pour `remove-matching`, ou aucune entité chargée ne correspond. Utilisez d'abord `/eclean config effective <nom-du-monde>` pour confirmer les règles effectives.

**`clean` a été exécuté mais rien n'a été supprimé**

Vérifiez d'abord que le réglage `enabled` du module, les interrupteurs de monde et `perWorld` n'excluent pas le monde ; vérifiez ensuite que vous avez exécuté `/eclean reload` après avoir modifié la configuration. Utilisez `/eclean clean --preview` pour voir combien d'objets les règles sélectionnent réellement.

**`/ecl` ne fonctionne pas**

Il peut entrer en conflit avec un autre plugin ; utilisez `/eclean` à la place.

**Le compte à rebours a changé après le rechargement**

`/eclean reload` redémarre le minuteur du nettoyage planifié ; c'est le comportement attendu.

**La corbeille ou l'historique a disparu après un redémarrage**

La corbeille et l'historique sont tous deux stockés en mémoire et ne sont pas conservés après un redémarrage du serveur ; il s'agit du comportement actuel, pas d'une erreur de configuration.

**La console ne peut pas exécuter certaines commandes**

`/eclean stats` (sans nom de monde), `/eclean stats gui`, `/eclean trash open`, `/eclean show` et `/eclean tp` ne peuvent être exécutés que par des joueurs. La console peut utiliser d'autres commandes comportant un argument de monde, comme `/eclean stats <nom-du-monde>`.

## Étapes suivantes

- Champs, valeurs par défaut et exemples complets : [Configuration](Configuration.md)
- Nœuds de permission et modèles de rôles : [Permissions](Permissions.md)
- Liste des placeholders : [Placeholders PlaceholderAPI](Placeholders.md)
- Configuration centralisée du proxy : [Configuration centralisée Velocity](Velocity.md)
