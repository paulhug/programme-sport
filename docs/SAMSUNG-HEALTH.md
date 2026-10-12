# Samsung Health — ce qui passe déjà, ce qui n'y passera jamais, et ce qu'il faudrait demander

**Cycle 0.39.** Samsung Health devient une priorité produit. Ce document répond à trois
questions dans cet ordre : *qu'est-ce qu'une intégration directe apporterait réellement ?*,
*qu'est-ce qui la bloque ?*, et *que peut-on construire sans attendre ?*

> **Provenance de ce document.** Tout ce qui suit vient d'une recherche menée pendant ce cycle
> sur la documentation Samsung et Android. **Rien n'a été vérifié sur un appareil ni contre le
> SDK lui-même** : `developer.samsung.com` et `dl.google.com` sont refusés par la politique
> d'égress de l'environnement de développement (403 au CONNECT du proxy, constaté ce cycle).
> La matrice vit aussi en code (`SamsungHealthMatrix`), où chaque ligne porte
> `verifiedOnDevice = false` tant qu'elle n'a pas été constatée sur le Galaxy. C'est la même
> règle que pour les modèles locaux : une information non vérifiée reste étiquetée comme telle.

---

## 1. La matrice — Samsung Health → Health Connect → Programme Sport

### Déjà lu par l'application, via Health Connect

| Donnée | Catégorie | Finesse réellement obtenue |
| --- | --- | --- |
| Pas quotidiens | `STEPS` | Agrégat journalier côté application ; Health Connect expose des intervalles plus fins |
| Sommeil | `SLEEP` | Durée totale par journée ; **les stades existent et ne sont pas lus** |
| Séances sportives | `EXERCISE` | Séance, sport, durée ; **le tracé GPS n'est pas lu** |
| Fréquence cardiaque au repos | `RESTING_HEART_RATE` | Valeur |
| Variabilité cardiaque (RMSSD) | `HRV` | Valeur |
| Poids | `WEIGHT` | Valeur |

### Accessible via Health Connect, **pas encore lu** — aucune permission Samsung nécessaire

Composition corporelle (masse grasse, eau, masse maigre), température cutanée, SpO2, calories
actives et totales, distance quotidienne, étages, tension artérielle, hydratation, nutrition.

**C'est ici que se trouve le meilleur rapport travail/valeur du sujet Samsung**, et il ne
demande rien à Samsung. En particulier la **composition corporelle** : c'est exactement le
terrain des futures mesures Boditrax, et le pont existe déjà.

### Reste dans Samsung Health — Health Connect ne l'expose pas

| Donnée | Valeur pour Programme Sport |
| --- | --- |
| **Score de stress** | Réelle : récupération, et rien d'équivalent ailleurs |
| **VO2 max estimée** | Réelle : repère d'endurance comparable dans le temps sur le même appareil |
| ECG | Aucune — donnée médicale, hors du rôle de cette application |
| Glycémie continue | Aucune pour ce produit |
| Prédictions de cycle | Aucune pour ce produit |

### Verdict

**Une intégration Samsung directe ne se justifie que par le score de stress et la VO2 max
estimée.** Tout le reste passe déjà, ou peut passer, par Health Connect. C'est une conclusion
importante : elle transforme « il faut intégrer Samsung » en « il faut d'abord lire ce que
Health Connect donne déjà, puis décider si deux données de plus valent un partenariat ».

### Limites de Health Connect à connaître

- Rétention par défaut de **30 jours** côté Health Connect.
- Sans l'autorisation d'historique, une application ne voit que les **30 derniers jours à
  compter de l'octroi** — un historique plus ancien n'apparaîtra jamais rétroactivement.
- La synchronisation Samsung Health → Health Connect est rapportée comme irrégulière par
  plusieurs sources tierces. À constater sur l'appareil plutôt qu'à supposer.

---

## 2. Ce qui bloque une intégration directe — trois choses, une seule dépend de Samsung

### 2.1 La bibliothèque se télécharge à la main

Le **Samsung Health Data SDK** ne se distribue pas par un dépôt Maven : c'est un fichier
`.aar` à récupérer sur `developer.samsung.com` et à poser dans `libs/`
(`implementation(fileTree(...))`), accompagné de Gson. `developer.samsung.com` étant hors de
la politique d'égress de l'environnement de développement, **ce fichier ne peut pas y être
téléchargé**.

Conséquence secondaire à ne pas négliger : un `.aar` versé au dépôt est un binaire sans
empreinte vérifiable en amont, là où le projet épingle l'empreinte de ses 564 dépendances
Maven. Il faudra décider comment le traiter — au minimum, empreinte relevée et consignée.

### 2.2 Développer et tester ne demande **pas** d'accord préalable

Le **mode développeur** de Samsung Health permet de lire les données sans demande de
partenariat. C'est un changement de lecture par rapport à ce que ce dépôt affirmait jusqu'ici
(« l'accès doit être accordé par Samsung ») : la phase de développement et de recette n'est
pas bloquée.

### 2.3 Distribuer l'application, si : partenariat requis

Écrire dans Samsung Health, ou **distribuer** une application qui utilise le SDK, demande un
partenariat Samsung Health Data SDK.

À noter : l'ancien *Samsung Health SDK for Android* est déprécié depuis le 31 juillet 2025 ;
le *Samsung Health Data SDK* le remplace. Toute documentation antérieure à cette date décrit
un SDK qui n'existe plus.

---

## 3. Ce que vous auriez à faire, exactement

Rien de tout cela ne peut être fait depuis l'environnement de développement, et rien n'est
nécessaire tant que les données Health Connect non lues ne sont pas épuisées.

| # | Quoi | Où | Pourquoi | Ce que ça débloque |
| --- | --- | --- | --- | --- |
| 1 | Créer un compte développeur Samsung | `developer.samsung.com` | Prérequis de tout le reste | L'accès au portail |
| 2 | Télécharger le Samsung Health Data SDK (`.aar`) | portail Samsung Health Data | La bibliothèque n'est pas sur Maven | La compilation |
| 3 | Activer le **mode développeur** dans Samsung Health sur le Galaxy | application Samsung Health | Permet la lecture sans partenariat | Développement et recette complets |
| 4 | Demander le **partenariat Samsung Health Data SDK** | portail Samsung | Obligatoire pour distribuer | La publication d'une version utilisant le SDK |

**L'étape 4 n'a de sens qu'après avoir constaté sur appareil que le score de stress et la
VO2 max apportent quelque chose à vos décisions d'entraînement.** Demander un partenariat pour
deux données dont l'utilité n'est pas établie serait prendre le problème à l'envers.

---

## 4. Ce qui est construit dès maintenant, sans rien attendre

- **La matrice en code et testée** (`SamsungHealthMatrix`, `SamsungHealthMatrixTest`) : elle est
  affichable, vérifiable, et un test échoue si une catégorie lue par l'application disparaît de
  l'inventaire — sinon la décision « faut-il Samsung ? » reposerait sur un inventaire faux.
- **L'interface de connecteur existe déjà et convient.** `HealthGateway` (module `connectors`)
  abstrait une source de santé : `access()`, `read(categories, window)`, `changes(...)`,
  `disconnect()`. Une source Samsung serait une seconde implémentation, sans nouvelle
  abstraction à inventer. C'est ce que ce cycle a vérifié en la remplaçant par une source
  scriptée dans les tests (`SyncCrashRegressionTest`) : la substitution fonctionne.
- **La provenance et les conflits sont déjà outillés.** `Source` porte l'origine et le nom,
  `HealthSourcePriority` connaît déjà le paquet Samsung
  (`com.sec.android.app.shealth`) et sait préférer une source à une autre par métrique.
  `SyncCore` porte l'idempotence, la reprise et les conflits sans destruction.
- **Le registre dit désormais la vérité** sur ce qui bloque : `ConnectorRegistry` distingue les
  trois obstacles ci-dessus au lieu de tout imputer à un programme partenaire.

### Ce qui n'est **pas** construit, et pourquoi

Aucune fausse implémentation Samsung, aucun jeu de données simulé présenté comme une lecture.
Un connecteur qui renvoie des mesures inventées est précisément ce que la règle de provenance
du projet interdit, et ce que les recettes précédentes ont reproché à l'application sous le nom
de « faux boutons ».

---

## 5. Prochaine étape recommandée, par ordre de valeur

1. **Lire la composition corporelle via Health Connect** — masse grasse, eau, masse maigre.
   Aucune permission Samsung, terrain direct des mesures Boditrax, et une catégorie de plus
   dans une architecture qui en accepte déjà six.
2. **Lire les stades de sommeil** plutôt que la seule durée. Même chemin, même autorisation.
3. **Constater sur l'appareil** ce que la synchronisation Samsung → Health Connect apporte
   réellement, et à quelle fréquence.
4. **Alors seulement**, décider si le score de stress et la VO2 max valent les étapes 2 et 4
   du tableau ci-dessus.
