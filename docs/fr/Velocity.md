# Configuration centralisée Velocity

[Retour à l'accueil](index.md) · [Configuration](Configuration.md)

Le plugin Velocity se contente de vérifier, publier et distribuer la configuration. **Le nettoyage reste exécuté par chaque serveur backend** ; le proxy ne scanne pas les entités et n'exécute pas de commandes à distance. Utilisez Velocity 4.4.2 et Java 25. Cette fonctionnalité est actuellement en bêta ; il est conseillé de commencer par un ou deux serveurs backend non critiques dans la liste d'autorisation.

## Quand consulter cette page

- Si vous n'avez qu'un seul serveur backend, ou si chaque serveur backend gère ses propres règles : la configuration centralisée n'est pas nécessaire ; configurez localement sur chaque serveur backend comme indiqué dans [Configuration](Configuration.md).
- Si vous avez plusieurs serveurs backend et souhaitez unifier les règles, les tester d'abord sur une partie d'entre eux et les annuler uniformément en cas de problème : poursuivez la lecture.

Même avec la configuration centralisée activée, le nettoyage se produit toujours sur les serveurs backend ; si le proxy est déconnecté, les serveurs backend continuent d'utiliser la dernière règle gérée appliquée jusqu'à ce que vous rétablissiez explicitement la gestion locale.

## Quelques termes à connaître

| Terme | Signification |
| --- | --- |
| Brouillon | Configuration dans `config-sync/draft/` du proxy ; enregistrer un brouillon ne le publie pas automatiquement |
| Aperçu | Valide le brouillon, liste les serveurs backend cibles, les exclusions et les changements, et renvoie un jeton de confirmation ; n'applique rien |
| Publication | Publie les règles prévisualisées sous une nouvelle révision à l'aide du jeton de confirmation |
| Révision | Numéro de version qui augmente à chaque publication ; les serveurs backend récupèrent par révision |
| Déploiement progressif / pilotes | Envoie d'abord les nouvelles règles à une partie des serveurs backend, puis les généralise aux autres après confirmation |
| Instantané géré | Dernières règles du proxy appliquées avec succès par un serveur backend ; reste utilisable après une déconnexion ou un redémarrage du proxy |
| Rétablir la gestion locale | Permet à un serveur backend de cesser d'utiliser l'instantané géré et de réutiliser sa propre configuration locale |

## Installation et répertoires

1. Placez le JAR Universal d'EClean dans le répertoire `plugins/` de Velocity ; le répertoire `plugins/` des serveurs backend Paper, Folia et Purpur utilise le même JAR. Les serveurs backend Fabric et NeoForge installent le JAR du mod de la même version publiée qui correspond à leur chargeur et à leur version du jeu. Retirez les anciens JAR d'EClean avant de redémarrer.
2. Le démarrage de Velocity génère des modèles dans `plugins/eclean/config-sync/`. Le répertoire ressemble à ceci :

```text
plugins/eclean/config-sync/
├── settings.yml          # Écoute du proxy et enregistrement des serveurs backend
├── draft/
│   ├── default.yml       # Règles de base pour tout le réseau
│   ├── scope.yml         # Serveurs backend ciblés par la distribution
│   ├── groups/           # Facultatif : surcharges de groupe
│   └── servers/          # Facultatif : surcharges par serveur
└── state.json            # Généré à l'exécution : historique des publications et état
```

3. Chaque serveur backend à synchroniser utilise un **jeton aléatoire différent** (au moins 32 caractères sûrs pour une URL), injecté dans Velocity et dans le serveur backend correspondant via une variable d'environnement du processus. N'écrivez jamais la valeur d'un jeton dans la configuration, les commandes, les journaux ou le contrôle de version.

Deux façons de générer un jeton :

```bash
# Linux / macOS
openssl rand -hex 32
```

```powershell
# PowerShell 7 / .NET
[Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32)).ToLowerInvariant()
```

### Définir les variables d'environnement

Le processus du proxy doit voir toutes les variables de jeton des serveurs backend listées dans `settings.yml` ; chaque processus de serveur backend doit voir la variable indiquée par `token-env` dans son propre `sync.yml`. Les noms de variables sont libres, mais doivent respecter `[A-Za-z_][A-Za-z0-9_]{0,127}` ; les fichiers de configuration contiennent le nom de la variable, pas la valeur du jeton.

Exemple Linux (systemd) :

```text
# /etc/eclean-sync.env, permissions 600
ECLEAN_SYNC_SURVIVAL_TOKEN=<longue-chaîne-aléatoire-générée>
ECLEAN_SYNC_LOBBY_TOKEN=<autre-longue-chaîne-aléatoire-différente>
```

```ini
# Dans l'unité de service systemd
EnvironmentFile=/etc/eclean-sync.env
```

Exemple Windows :

```powershell
setx ECLEAN_SYNC_SURVIVAL_TOKEN "<longue-chaîne-aléatoire-générée>"
```

`setx` n'affecte que les processus démarrés ultérieurement ; après l'avoir défini, rouvrez le terminal et redémarrez Velocity ainsi que les serveurs backend. Sur un serveur hébergé via un panneau de contrôle, ajoutez la même variable dans la section des variables d'environnement des paramètres de démarrage, puis redémarrez le processus.

## Procédure minimale : rattacher d'abord un serveur backend

L'exemple ci-dessous utilise le nom de serveur backend `survival` et le nom de variable de jeton `ECLEAN_SYNC_SURVIVAL_TOKEN`.

### 1. Configurer l'écoute du proxy

Modifiez `plugins/eclean/config-sync/settings.yml` de Velocity :

```yaml
enabled: true
bind: 127.0.0.1
port: 8798
backends:
  survival: ECLEAN_SYNC_SURVIVAL_TOKEN
```

- Les clés de `backends` doivent correspondre exactement aux noms de serveurs backend enregistrés dans Velocity. Un nom de serveur backend ne peut contenir que des lettres minuscules, des chiffres, des points, des traits de soulignement ou des traits d'union, et doit commencer par une lettre ou un chiffre.
- Un serveur backend ne peut utiliser que son propre jeton ; différents serveurs backend ne peuvent pas partager le même jeton.
- Par défaut, `enabled: false` : rien n'est écouté. `bind: 127.0.0.1` n'accepte que les connexions en boucle locale ; pour les connexions entre machines, voir « Entre machines et HTTPS » ci-dessous.

### 2. Configurer la synchronisation du serveur backend

Créez `sync.yml` dans le répertoire de données EClean de chaque serveur backend à synchroniser (`plugins/EClean-Modern/` pour Paper / Folia / Purpur, `config/eclean/` pour Fabric / NeoForge) :

```yaml
enabled: true
endpoint: http://127.0.0.1:8798
server-id: survival
token-env: ECLEAN_SYNC_SURVIVAL_TOKEN
poll-seconds: 30
use-local-on-start: false
```

- `server-id` doit correspondre à une clé de `backends` du proxy.
- `token-env` est le nom de la variable d'environnement dans le processus de ce serveur backend.
- `endpoint` ne contient que le schéma, l'hôte et le port facultatif ; le chemin doit être vide ou `/`, sans paramètres, fragment ni informations d'utilisateur. HTTP n'est autorisé que pour `localhost`, `127.0.0.1` ou `[::1]`.
- `poll-seconds` peut être défini entre 5 et 3600 secondes.
- `use-local-on-start: true` ne peut pas être utilisé en même temps que `enabled: true`.

### 3. Rédiger un brouillon et choisir le périmètre

Le fichier `config-sync/draft/default.yml` du proxy contient les règles de base pour tout le réseau ; vous devez définir explicitement ces quatre interrupteurs, tous à `false` dans le modèle :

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

L'exemple ci-dessus ne nettoie que les objets au sol en pierre et conserve la corbeille. Vous pouvez rédiger des règles plus complètes à l'aide des champs décrits dans [Configuration](Configuration.md).

Seules ces sections peuvent être synchronisées : `cleanup`, `drop`, `living`, `chunkDensity`, `trashcan` et `perWorld`. La langue, les permissions, la capacité du planificateur, la vérification des mises à jour et les identifiants de connexion restent gérés localement par chaque serveur backend.

`config-sync/draft/scope.yml` détermine les destinataires :

```yaml
mode: allowlist
servers: [survival]
```

- `allowlist` est le mode par défaut du modèle ; une liste vide ne cible personne.
- `denylist` envoie à tous les serveurs backend enregistrés pour la synchronisation qui ne sont pas exclus.
- Les serveurs backend non enregistrés pour la synchronisation ne reçoivent jamais de configuration.
- Il s'agit de noms de serveurs backend Velocity, pas de noms de monde, et les caractères génériques ne sont pas pris en charge.

### 4. Aperçu, publication et confirmation

Exécutez ces commandes dans la **console Velocity** :

```text
/eclnetwork config preview
/eclnetwork config publish <jeton de confirmation>
/eclnetwork config status
```

- Enregistrer un brouillon ne le publie pas automatiquement.
- `preview` valide le brouillon, liste les cibles, les serveurs exclus et les changements par serveur, et renvoie un jeton de confirmation ; n'applique rien.
- `publish` publie les règles prévisualisées. Après avoir modifié le brouillon, refaites un aperçu ; les jetons de confirmation ont une durée de validité courte.
- `status` affiche la révision cible, la dernière interrogation, la révision réellement appliquée et les codes de refus des serveurs backend. L'absence de retour ne signifie pas que la configuration est appliquée.
- L'exécution en jeu nécessite la permission `eclean.network.config` du proxy ; la console du proxy est toujours disponible.

Le rattachement n'est considéré comme réussi que lorsque `status` indique que le serveur backend a appliqué la révision cible. En cas de refus, consultez d'abord le code de refus, puis vérifiez le jeton, le nom du serveur backend, le périmètre et le contenu de la configuration.

## Brouillons, surcharges et fusion

Fichiers sous `draft/` :

- `default.yml` : règles de base pour tout le réseau.
- `scope.yml` : sélectionne les serveurs backend cibles et les groupes.
- `groups/<id-du-groupe>.yml` : surcharges de groupe facultatives.
- `servers/<nom-du-serveur>.yml` : surcharges par serveur facultatives.

Ordre d'application : d'abord `default.yml`, puis les groupes correspondants dans l'ordre indiqué par `scope.yml` (les groupes suivants sont prioritaires), et enfin les surcharges par serveur. Les mappings sont fusionnés clé par clé ; les listes et les scalaires sont remplacés en bloc. Utilisez `{}` pour vider un mapping imbriqué et `[]` pour vider une liste. Pour les règles sensibles à l'ordre, il est conseillé de les vider dans la surcharge, puis de les réécrire dans l'ordre souhaité.

Exemple :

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

Le `matchers` du groupe `gameplay` **remplace en bloc** le `matchers` par défaut et ne s'y ajoute pas ; le `intervalSeconds` de `survival` ne remplace que celui de ce serveur backend.

## Publication ordinaire, retour arrière et historique

| Commande | Comportement |
| --- | --- |
| `/eclnetwork config preview` | Valide le brouillon, liste les cibles, les serveurs exclus et les changements par serveur, et renvoie un jeton de confirmation ; n'applique rien |
| `/eclnetwork config publish <jeton de confirmation>` | Publie les règles prévisualisées |
| `/eclnetwork config status` | Affiche la révision cible, la dernière interrogation, la révision réellement appliquée et les motifs de refus |
| `/eclnetwork config history [révision]` | Affiche les révisions publiées enregistrées ou ouvre les détails d'audit d'une révision donnée |
| `/eclnetwork config rollback <révision>` | Prévisualise un retour arrière |
| `/eclnetwork config rollback <révision> <jeton de confirmation>` | Publie ce retour arrière sous une révision plus élevée |

Un retour arrière de révision ordinaire ne restaure que les règles des serveurs backend **actuellement autorisés à se synchroniser et inclus dans l'ancienne révision** ; il ne réintègre pas les serveurs exclus et ne modifie pas les cibles actuelles que l'ancienne révision ne mentionnait pas. Un retour arrière génère une révision plus élevée, afin que les serveurs backend concernés temporairement hors ligne puissent la récupérer à leur retour. Un retour arrière **ne peut pas restaurer les entités ou les objets déjà supprimés**.

Avant de mettre à niveau le plugin Velocity, sauvegardez `plugins/eclean/config-sync/state.json`. Les nouvelles versions peuvent lire les archives bêta existantes et ne réinitialisent pas l'identité de l'éditeur ; les anciennes versions du plugin ne peuvent pas lire les archives écrites par les nouvelles. Ne remplacez pas directement une archive récente par une ancienne sauvegarde, car les serveurs backend n'acceptent pas une révision inférieure.

## Déploiement progressif

Lorsque deux serveurs backend gérés ou plus doivent modifier leurs règles, vous pouvez d'abord en faire essayer une partie.

- Lors du premier rattachement, établissez d'abord une base avec une publication ordinaire (`publish`).
- Un déploiement progressif ne modifie pas le périmètre de serveurs backend publié ; les pilotes ne peuvent être choisis que parmi les serveurs backend dont les règles changent réellement, et au moins un serveur doit rester pour la généralisation.
- Pour ajouter ou retirer des serveurs backend gérés, effectuez une publication ordinaire distincte.
- Modifier le brouillon après le début du déploiement ne change pas les règles figées.

| Commande | Comportement |
| --- | --- |
| `/eclnetwork config rollout preview <serveur1,serveur2>` | Prévisualise les différences de règles, les serveurs pilotes et ceux qui ne recevront pas encore les règles |
| `/eclnetwork config rollout start <serveur1,serveur2> <jeton de confirmation>` | Fige les règles examinées et les envoie uniquement aux pilotes ; les autres serveurs conservent leurs règles et leur révision cible |
| `/eclnetwork config rollout status` | Affiche la phase du déploiement et l'état appliqué, refusé ou sans retour de chaque pilote |
| `/eclnetwork config rollout promote [jeton de confirmation]` | Sans jeton, affiche d'abord un aperçu ; la généralisation exige que tous les pilotes confirment avoir appliqué la même configuration de la phase |
| `/eclnetwork config rollout rollback [jeton de confirmation]` | Sans jeton, affiche d'abord un aperçu ; avant la généralisation, ne restaure que les serveurs pilotes ; après la généralisation, ne restaure que les serveurs modifiés par ce déploiement |

Exemple de chronologie complète :

1. Établissez une base avec un `publish` ordinaire et confirmez que tous les serveurs backend gérés l'ont appliquée.
2. Modifiez le brouillon, exécutez `rollout preview survival-1,survival-2`, puis `rollout start survival-1,survival-2 <jeton de confirmation>`.
3. Utilisez `rollout status` ou `config status` pour attendre que les serveurs pilotes signalent l'application.
4. Si les pilotes sont satisfaisants : exécutez d'abord `rollout promote` pour prévisualiser, puis `rollout promote <jeton de confirmation>` pour généraliser aux autres serveurs.
5. En cas de problème avec les pilotes : exécutez d'abord `rollout rollback` pour prévisualiser, puis `rollout rollback <jeton de confirmation>`. Un retour arrière ne peut pas restaurer les entités ou les objets déjà supprimés.

La généralisation est impossible si un pilote refuse la révision de la phase ou ne l'a pas signalée, et le proxy n'élargit jamais le périmètre automatiquement. Un redémarrage du proxy conserve le plan, mais les pilotes doivent signaler à nouveau. Une publication ordinaire n'est possible qu'une fois la phase de déploiement terminée ou annulée ; après une publication plus récente, le déploiement précédent ne peut plus utiliser de retour arrière partiel. Utilisez `config history <révision>` pour consulter l'opérateur, les cibles et les champs modifiés d'une phase.

## Déconnexion, exclusion et rétablissement de la gestion locale

- Un serveur backend ne signale une révision appliquée qu'après la réussite de la validation et l'enregistrement de l'instantané. En cas d'échec de la validation, de l'écriture ou de l'activation, la dernière règle valide est conservée.
- Une déconnexion du proxy, le retrait d'un serveur backend de la liste ou la définition de `enabled: false` dans le `sync.yml` du serveur backend **ne font qu'arrêter les mises à jour ultérieures** ; ils ne ramènent pas à la configuration locale, et l'instantané valide reste utilisable après un redémarrage.
- Avant la première synchronisation, le serveur backend continue d'utiliser sa configuration locale valide.
- Les rapports de statut sont collectés à nouveau progressivement après un redémarrage du proxy ; les publications et l'historique sont conservés dans le répertoire de données du proxy. Ne videz pas manuellement l'état des publications pour « revenir en arrière ».

Pour rétablir explicitement la gestion locale :

1. Vérifiez d'abord la configuration locale du serveur backend et confirmez que les règles sont correctes.
2. Définissez les deux paramètres suivants dans le `sync.yml` du serveur backend :

   ```yaml
   enabled: false
   use-local-on-start: true
   ```

3. Redémarrez le serveur backend. L'instantané géré n'est supprimé qu'après la validation et l'activation de la configuration locale.

Un instantané géré est lié à l'adresse du proxy, à l'ID du serveur backend et à l'identité persistante de l'historique des publications du proxy. Même si un proxy est recréé à la même adresse, un nouvel éditeur ne peut pas écraser l'ancien instantané. Lors d'une migration, sauvegardez et conservez l'historique des publications du proxy ; si vous devez réellement changer de source, rétablissez d'abord la gestion locale selon la procédure ci-dessus, puis réactivez la synchronisation.

Pendant la période de gestion, un serveur backend peut recharger sa langue locale et d'autres champs locaux, mais il ne remplace pas les règles distribuées par le proxy.

## Entre machines et HTTPS

Par défaut, l'écoute se fait uniquement sur `127.0.0.1`. Pour les connexions entre machines :

- Limitez l'adresse d'écoute à un réseau dédié aux serveurs backend et n'autorisez que les serveurs backend dans le pare-feu ;
- Configurez TLS sur le proxy :

```yaml
tls:
  key-store: sync.p12
  password-env: ECLEAN_SYNC_TLS_PASSWORD
```

- `key-store` est un fichier PKCS#12, dont le chemin est relatif au répertoire `config-sync/` ; `password-env` est le nom de la variable d'environnement contenant le mot de passe du keystore.
- Le nom d'hôte du certificat doit correspondre au domaine HTTPS utilisé par les serveurs backend, et la chaîne de certificats doit être approuvée par les JVM des serveurs backend ; ne désactivez pas la validation des certificats.
- Remplacez l'`endpoint` de chaque serveur backend par `https://votre-domaine:8798`.
- Vous pouvez générer un certificat PKCS#12 avec `keytool`, en définissant `CN` et `SAN` sur le domaine utilisé par les serveurs backend.

Le proxy doit être configuré avec TLS lorsqu'il écoute sur une adresse non locale ; côté serveur backend, HTTP n'est autorisé que sur les adresses de boucle locale, utilisez donc HTTPS entre machines.

## Dépannage

**Un serveur backend ne récupère pas la configuration**

Vérifiez : si `enabled` vaut `true` dans le `settings.yml` du proxy et si `bind`/`port` sont joignables ; si les clés de `backends` correspondent aux noms de serveurs backend enregistrés dans Velocity ; si le proxy et le serveur backend voient tous deux les variables d'environnement correspondantes ; si chaque jeton est différent ; si `server-id`, `token-env` et `endpoint` du `sync.yml` du serveur backend sont corrects ; si l'`allowlist` de `scope.yml` inclut ce serveur backend ; si `enabled` vaut `true` dans le `sync.yml` du serveur backend.

**`status` affiche un refus ou aucun retour**

`status` affiche le code de refus. L'absence de retour ne signifie pas que la configuration est appliquée ; après un redémarrage du proxy, les rapports de statut sont collectés à nouveau progressivement. Corrigez d'abord la cause indiquée par le code de refus, puis refaites un aperçu et une publication.

**`preview` échoue**

Vérifiez la syntaxe YAML, la présence explicite des quatre interrupteurs `enabled` dans `default.yml`, l'absence de champs non synchronisables, la validité du mode et des noms de serveurs backend dans `scope.yml`, ainsi que la conformité des jetons et de l'`endpoint`. Les messages d'erreur indiquent le problème précis.

**`publish` signale un jeton de confirmation invalide**

Les jetons de confirmation ont une durée de validité courte, et si le brouillon change après l'aperçu, un nouvel aperçu est nécessaire. Exécutez à nouveau `preview`, puis publiez avec le nouveau jeton.

**Les serveurs backend conservent les anciennes règles après la déconnexion du proxy**

C'est le comportement attendu : l'instantané géré reste actif. Pour revenir à la configuration locale, suivez « Rétablir la gestion locale », définissez `enabled: false` et `use-local-on-start: true`, puis redémarrez.

**Les entités ne reviennent pas après un retour arrière**

Un retour arrière ne restaure que les règles ; il ne restaure pas les entités ou les objets déjà supprimés.

**L'ancien état est illisible après une mise à niveau**

Sauvegardez `state.json` avant la mise à niveau ; les anciennes versions du plugin ne peuvent pas lire les archives écrites par les nouvelles versions, ne remplacez donc pas directement une archive récente par une ancienne sauvegarde.

## Permissions des commandes et langue

- Les commandes de configuration du proxy sont `/eclnetwork ...`. La console du proxy est toujours disponible ; l'exécution en jeu nécessite la permission `eclean.network.config` du proxy. Les permissions des serveurs backend n'accordent pas les permissions du proxy.
- Les commandes d'administration du proxy prennent en charge le chinois simplifié et l'anglais ; les joueurs utilisent la langue de leur client, la console la langue de la JVM du proxy, et l'anglais est utilisé en l'absence de correspondance. La prise en charge multilingue existante des serveurs backend n'est pas affectée.

## Étapes suivantes

- Champs de configuration locale et exemples complets : [Configuration](Configuration.md)
- Commandes et menus : [Commandes et menus](Commands.md)
- Nœuds de permission : [Permissions](Permissions.md)
