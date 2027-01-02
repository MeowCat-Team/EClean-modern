---
layout: docs-home
pageClass: docs-home-page
sidebar: false
intro:
  name: EClean Modern
  tagline: Configurez le nettoyage planifié, les règles de protection et la corbeille partagée de votre serveur Minecraft.
  index: Documentation
  preview: Aperçu du nettoyage
  previewDetails: Vérifiez ce que les règles actuelles nettoieraient sans supprimer d’entités.
  copy: Copier la commande
  copied: Commande copiée.
  copyError: Presse-papiers inaccessible. Copiez la commande manuellement.
resources:
  - title: Configuration
    details: Champs, valeurs par défaut, exemple de configuration complet et cas courants.
    link: /fr/Configuration
  - title: Commandes et menus
    details: Aperçu, nettoyage, corbeille, menus et historique des nettoyages.
    link: /fr/Commands
  - title: Permissions
    details: Nœuds de permission, modèles de rôles LuckPerms et différences entre plateformes.
    link: /fr/Permissions
  - title: Placeholders
    details: Variables statistiques utilisables dans TAB, les scoreboards et les hologrammes.
    link: /fr/Placeholders
  - title: Configuration centralisée Velocity
    details: Rattachement d'un serveur, déploiement progressif, retour arrière et retour à la gestion locale.
    link: /fr/Velocity
  - title: GitHub
    details: Code source, versions publiées et signalement de problèmes.
    link: https://github.com/MeowCat-Team/EClean-modern
---

## Prise en main en 5 minutes

<QuickPreview />

1. Installez le plugin ou le mod (Java 25 est requis sur toutes les plateformes), démarrez le serveur une fois pour qu'EClean génère les fichiers de configuration.
   - Paper / Folia / Purpur : `plugins/EClean-Modern/config/normal/config.yml`
   - Fabric / NeoForge : `config/eclean/config/normal/config.yml`
2. Ne modifiez pas encore les règles : exécutez `/eclean clean --preview` pour vérifier ce que la configuration par défaut nettoiera.
3. Si des ajustements sont nécessaires, modifiez `normal/config.yml`, puis exécutez successivement `/eclean config validate` et `/eclean reload`.
4. Exécutez de nouveau `/eclean clean --preview` pour confirmer le périmètre de nettoyage ; une fois le résultat validé, laissez le nettoyage automatique s'exécuter.

> **Remarque :** la configuration par défaut nettoie périodiquement les objets au sol. La corbeille est activée par défaut : les objets y sont d'abord déposés et conservés 600 secondes ; leur contenu n'est pas conservé après un redémarrage du serveur. Pour plus de détails, voir [Configuration](Configuration.md).

## Commandes courantes

| Commande | Rôle | Quand l'utiliser |
| --- | --- | --- |
| `/eclean clean --preview` | Affiche le périmètre de nettoyage sans supprimer d'entités | Après modification des règles, avant la mise en production |
| `/eclean clean` | Exécute immédiatement un nettoyage | Après avoir validé les règles |
| `/eclean reload` | Recharge la configuration et les langues | Après modification de la configuration |
| `/eclean trash` | Ouvre la corbeille partagée | Lorsqu'un joueur doit récupérer des objets |
| `/eclean history` | Affiche les nettoyages récents | Pour vérifier le résultat d'un nettoyage |
| `/eclean config effective` | Affiche les règles actives et leur origine | Lorsque les règles ne s'appliquent pas comme prévu |

Pour la liste complète des commandes, des arguments et des opérations de menu, consultez [Commandes et menus](Commands.md).
