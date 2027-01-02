# Placeholders PlaceholderAPI

[Retour à l'accueil](index.md) · [Configuration](Configuration.md)

Les placeholders suivants sont disponibles sur Paper, Folia et Purpur après l'installation de PlaceholderAPI et l'activation de `advanced.papi.enabled`. La valeur par défaut de `advanced.papi.enabled` est `true` ; ils sont donc généralement disponibles dès que PlaceholderAPI est installé. EClean n'enregistre pas ces placeholders sur Velocity, Fabric ou NeoForge.

## Utilisation

Insérez les placeholders dans tout texte pris en charge par PlaceholderAPI, par exemple l'en-tête et le pied de page de TAB, le texte des lignes d'un plugin de scoreboard ou le texte d'un hologramme. Les exemples ci-dessous sont de simples textes ; le format de configuration exact dépend du plugin concerné :

```text
&6Prochain nettoyage : &f%eclean_before_next_formatted%
&7Entités du serveur : &f%eclean_total_entities%
&7Chunks chargés du serveur : &f%eclean_total_chunks%
&7Objets dans la corbeille : &f%eclean_trashcan_total%
&7Dernier nettoyage des objets au sol : &f%eclean_last_drop%
```

Vous pouvez tester avec la commande d'analyse intégrée de PlaceholderAPI, par exemple :

```text
/papi parse me %eclean_total_entities%
```

## Liste des placeholders

| Placeholder | Signification | Remarques |
| --- | --- | --- |
| `%eclean_before_next%` / `%eclean_next_clean%` | Secondes avant le prochain nettoyage planifié | Les deux noms sont équivalents ; avec plusieurs mondes, le plus proche est utilisé |
| `%eclean_before_next_formatted%` / `%eclean_next_clean_formatted%` | Temps restant formaté | Le format suit la langue du client du joueur ; sans contexte joueur, la langue du serveur est utilisée |
| `%eclean_last_drop%` | Nombre d'entités réellement supprimées par la dernière requête de nettoyage des objets au sol terminée | Les requêtes sur tout le serveur additionnent les mondes ; une pile d'objets au sol compte pour une entité ; les aperçus ne la mettent pas à jour |
| `%eclean_last_living%` | Nombre d'entités réellement supprimées par la dernière requête de nettoyage des entités vivantes terminée | Les requêtes sur tout le serveur additionnent les mondes ; les aperçus ne la mettent pas à jour |
| `%eclean_last_chunk%` | Nombre d'entités réellement supprimées par la dernière requête de nettoyage de densité ou action du menu des entités en densité terminée | Les requêtes sur tout le serveur additionnent les mondes ; les aperçus ne la mettent pas à jour |
| `%eclean_trashcan_countdown%` | Secondes restantes avant l'expiration de l'entrée qui expire le plus tôt | 0 lorsque la corbeille est vide ou que toutes les entrées sont sans expiration par le temps |
| `%eclean_trashcan_countdown_formatted%` | Compte à rebours de la corbeille formaté | Le format suit la langue du client du joueur |
| `%eclean_trashcan_entries%` | Nombre d'entrées de la corbeille | Nombre d'entrées fusionnées, pas le nombre total d'objets |
| `%eclean_trashcan_total%` | Nombre total d'objets dans la corbeille | Somme de toutes les quantités d'objets des entrées fusionnées |
| `%eclean_total_entities%` | Nombre total d'entités sur le serveur | Provenant du cache des chunks chargés |
| `%eclean_total_chunks%` | Nombre total de chunks chargés sur le serveur | Provenant du cache des chunks chargés |
| `%eclean_world_<nom-du-monde>_entities%` | Nombre total d'entités dans le monde indiqué | Le nom du monde est sensible à la casse ; ne renvoie rien lorsque ce monde n'a pas de cache |
| `%eclean_last_clean_time%` | Heure de fin de la dernière exécution disposant d'un enregistrement d'audit | Format `yyyy-MM-dd HH:mm:ss` ; ne renvoie rien en l'absence d'enregistrement ; peut correspondre à une exécution sans suppression ou échouée |
| `%eclean_last_removal_time%` | Heure de la dernière suppression réelle d'entités | Même format ; ne renvoie rien en l'absence d'enregistrement de suppression |
| `%eclean_total_removed_entities%` | Nombre cumulé d'entités réellement supprimées dans ce processus | N'inclut pas les quantités d'objets issues de la vidange de la corbeille ; réinitialisé au redémarrage |
| `%eclean_history_count%` | Nombre d'enregistrements d'historique actuellement conservés | 100 au maximum ; réinitialisé au redémarrage |

## Règles de comptage et actualisation

- `total_entities`, `total_chunks` et `world_*_entities` proviennent du cache statistique des chunks chargés et sont actualisés toutes les 10 secondes ; les totaux valent 0 tant que la première analyse n'est pas terminée. Les requêtes de placeholder ne déclenchent ni analyse de monde ni chargement de chunks.
- Les noms de monde conservent leur casse ; le nom du monde dans `%eclean_world_<nom-du-monde>_entities%` doit correspondre à celui du serveur.
- Lorsque les statistiques rencontrent un chunk déchargé ou l'échec d'une tâche, un échec de collecte est signalé et le dernier cache complet est conservé.
- `last_drop`, `last_living` et `last_chunk` sont mis à jour une fois le nettoyage réel terminé ; les aperçus ne les mettent pas à jour. Les valeurs des requêtes de nettoyage sur tout le serveur sont la somme des mondes.
- Le nombre d'entrées de la corbeille, le total d'objets et le compte à rebours proviennent de la corbeille actuellement en mémoire ; l'ajout de nouveaux objets ne prolonge pas la date d'expiration des entrées existantes.
- L'historique et les compteurs cumulés de suppressions sont réinitialisés au redémarrage ; au maximum 100 enregistrements d'historique sont conservés.
- `last_clean_time` et `last_removal_time` utilisent le fuseau horaire local du serveur, au format fixe `yyyy-MM-dd HH:mm:ss`.

## Temps et langue

Les durées formatées (`*_formatted` et le compte à rebours de la corbeille) privilégient la langue du client du joueur en ligne auquel le placeholder appartient ; sans contexte joueur ou sans langue correspondante, la langue configurée sur le serveur est utilisée. L'expiration de la corbeille est calculée par entrée ; l'ajout de nouveaux objets ne prolonge pas la date d'expiration des entrées existantes.

Le contenu de la corbeille, l'historique et les compteurs cumulés de suppressions sont réinitialisés après un redémarrage du serveur. `last_clean_time` et `last_removal_time` proviennent également de l'historique en mémoire et sont vides après un redémarrage.

## Que faire si la valeur est absente ou reste à 0

1. Confirmez que la plateforme est Paper, Folia ou Purpur ; Velocity, Fabric et NeoForge n'enregistrent pas ces placeholders.
2. Confirmez que PlaceholderAPI est installé et activé sur le serveur, et que l'extension d'EClean est enregistrée.
3. Vérifiez que `advanced.papi.enabled` vaut `true` dans la configuration ; s'il a été modifié manuellement à `false`, remettez-le à `true` puis exécutez `/eclean reload`.
4. Vérifiez l'orthographe du placeholder, en particulier le préfixe `%eclean_` et le `%` final. Testez-en un isolément avec `/papi parse me <placeholder>`.
5. `total_entities` et `total_chunks` valent 0 tant que la première analyse n'est pas terminée ; patientez un peu après le démarrage avant de vérifier.
6. `world_<nom-du-monde>_entities` ne renvoie rien lorsque le monde correspondant est introuvable ; vérifiez que la casse du nom du monde est correcte.
7. Après un redémarrage, un historique, des compteurs cumulés de suppressions et des heures récentes vides ou à 0 sont normaux ; le contenu de la corbeille n'est pas non plus conservé au redémarrage.
8. Si `last_drop`, `last_living` ou `last_chunk` vaut 0, vérifiez d'abord que le module correspondant est activé, que le monde n'est pas exclu et qu'un nettoyage réel a bien été exécuté, et non un `--preview`.

## Étapes suivantes

- Commandes et menus : [Commandes et menus](Commands.md)
- Champs de configuration et exemples complets : [Configuration](Configuration.md)
- Nœuds de permission : [Permissions](Permissions.md)
