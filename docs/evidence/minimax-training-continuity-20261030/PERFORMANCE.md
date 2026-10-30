# Performance et ressources du banc

## Banc

| Ressource | Valeur mesurée |
| --- | --- |
| OS | Debian 12 (bookworm), x86_64 |
| vCPU | **2** |
| RAM | **3 072 Mo** (limite cgroup `3087007744` octets), **pas de swap** (`swapon: Operation not permitted`) |
| Disque | 28 Go libres sur l'overlay ; `/workspace` est un volume **NFS persistant** de 500 Go |
| Virtualisation | **aucune** (`/dev/kvm` absent, 0 drapeau `vmx`/`svm`) |
| JDK | Corretto 17.0.20.1 (build) · Corretto 21.0.12.1 (tests) |
| Gradle | 9.6.0 · SDK `android-37.0` · build-tools 36.0.0 · platform-tools r37.0.1 |

## Reconstruction de la source

8 612 blobs via l'API GitHub, limitation de débit observée à ~5 appels concurrents
(`connector_rate_limited`). Chaîne retenue : énumération par arbre
(`get_repository_tree` avec `path_filter`), puis téléchargement des `download_url` tokenisés par
`curl` (hors quota API), puis vérification SHA-1 blob par blob. Les jetons de téléchargement
expirent : les URL sont réobtenues au moment de l'usage, sinon le fichier récupéré contient
`404: Not Found` — d'où la vérification systématique par empreinte.

## Durées mesurées

| Étape | Durée |
| --- | --- |
| Restauration du banc (6 archives, ~660 Mo, empreintes vérifiées) | ~4 min |
| Qualification hôte (`domain-model`, `engine-core`, `content`, `connectors`, `data-local`, `experience-2027`) — **2 772 tests** | **19 min 18 s** |
| Compilation `app-ui` (Kotlin + Compose + KSP, à froid) | ~14 min |
| Tests `app-ui` (Robolectric) | en cours de qualification au moment de la rédaction |

## Coûts mémoire observés

Le kernel a tué deux fois un JVM pendant la qualification (`oom-kill:constraint=CONSTRAINT_MEMCG`,
`task=java`). Aucun de ces arrêts n'a été pris pour un défaut produit.

| Symptôme | Cause | Réglage |
| --- | --- | --- |
| `OutOfMemoryError: Metaspace` pendant la compilation Kotlin | daemon Kotlin à 320 Mo de métaspace | daemon Kotlin supprimé, compilation **in-process** dans le daemon Gradle (1 500 Mo / 700 Mo de métaspace) |
| `OutOfMemoryError: Java heap space` pendant la compilation Kotlin | daemon Kotlin à 900 Mo de tas | idem : un seul JVM, tas de 1 500 Mo |
| `Gradle build daemon disappeared unexpectedly` pendant les tests `app-ui` | daemon Gradle à 1 500 Mo **et** JVM de test à 1 150 Mo : les deux JVM cumulent > 3 Go | phase de tests : daemon Gradle à **380 Mo**, JVM de test à **1 400 Mo** + 512 Mo de métaspace, `forkEvery = 5` |

`forkEvery` n'est pas un réglage cosmétique : à 0, un seul JVM accumule toutes les classes Robolectric
et meurt en `OutOfMemoryError: Metaspace` ; à 6, chaque redémarrage ré-instrumente le jar Android et
la suite devient inutilement lente. 5 est le compromis qui passe dans 3 Go.

## Ce qui n'est pas mesuré

* **Aucune mesure FPS, aucun pic RAM, aucune cible Galaxy** : rien de physique n'est conclu.
* Les tests instrumentés (`androidTest`) n'ont **pas** été exécutés : sans `/dev/kvm`, l'émulateur
  n'est pas accéléré et n'est pas utilisable dans ce budget. Les résultats Robolectric sont des
  **captures synthétiques**, explicitement étiquetées comme telles.
* Les temps CI amont (2026-10-29 : 1 095 600 points Santé, 38 s → 27 s) restent **historiques** et ne
  qualifient pas le code de cette branche.
