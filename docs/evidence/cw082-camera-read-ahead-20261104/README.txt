CW082 — anticipation sûre de lecture caméra, réception partielle

Base copiée : 980fd149f591acd345a5bdc1fe7d1f59c6942fea. Aucun fichier central modifié.
SHA et sources exactes dans manifest.json. combined.patch : cinq fichiers production, deux classes de tests nouvelles.

Comportement
MainActivity utilise le même AppModel/ViewModelStore que Compose. Après admission unlocked, avant setContent, elle appelle prepare(route-planner), qui ne fait que lancer une coroutine IO. L'effet de déverrouillage réutilise le même owner. Un contexte ne s'anticipe qu'une fois ; si la composition ouvre d'abord le contexte, l'effet tardif ne crée pas une deuxième lease. Aucune MapView, requête réseau ni écriture n'est préparée.

La préparation lit seulement le document caméra authentifié : document visible prioritaire, sinon stage seul, sinon absence. Elle ne publie ni ne supprime de stage et ne récupère pas les autres documents Outdoor. Le lecteur chiffré est distinct du writer, dans le même noBackupFilesDir/outdoor-universe avec le même alias existant programme-sport-outdoor-journal-v1. Son fournisseur getKey exige une clé existante ; il n'appelle jamais KeyGenerator. Si le document existe mais la clé manque ou l'authentification échoue, l'erreur remonte et n'est pas transformée en caméra publique/absente. Un profil vide n'appelle aucun déchiffrement ni fournisseur de clé.

L'ouverture explicite openCamera conserve sa récupération historique. Une anticipation consommée valide n'y repasse pas et ne redéchiffre pas la caméra. Le store invalide ses leases à chaque nouveau propriétaire ou purge. Le consommateur vérifie la lease préparée avant usage, puis relit si elle est devenue caduque. Les écritures passent toujours par saveCamera et ses contrôles existants de lease et séquence. Aucune coordonnée ni classification n'est ajoutée à Preferences, SavedState, fichiers clairs, logs ou sauvegarde portable.

L'attente d'une composition annulée ne consomme/annule pas le Deferred appartenant au ViewModel. La fermeture de ce dernier annule la préparation et interdit de nouvelles lectures ; une IO Java déjà engagée reste non interruptible jusqu'à retour, sans écriture de préparation. Les erreurs restent présentées par le mécanisme de retry existant RoutePlanner. Une caméra privée ne devient pas implicitement publique.

Banc D20
BuildConfig.D20_ISOLATED_FIXTURE désactive explicitement cette anticipation en MainActivity ET dans son effet unlock. Les variantes normales gardent false. Le banc conserve sa propre lecture isolée dans son horloge, ses caméras publiques synthétiques, sa première vraie MapView et ses seuils inchangés. Il ne qualifie donc pas ce preload AppModel. Aucun déplacement de t0, chauffage de clé, nouvelle mesure physique ou replay C18 acquis.

Preuves
cli-receipt.json : compilation réelle des deux sources store/owner modifiées + tests, code0 ; JUnit code0, 20 PASS = storeReadAhead3 + ownerReadAhead6 + store existant8 + atomic existant2 + owner existant1. Les tests contrôlent un vrai store avec persistence injectée : zéro mutation pendant préparation, priorité visible/stage, refus authentification, lecture partagée non bloquante, annulation de waiter, course ouverture UI/effet unlock, remplacement de propriétaire, purge canonique et owner fermé. Les délais de sécurité de test ne sont pas des seuils de performance produit. Aucun RED produit n'est revendiqué.
Le helper chiffré est compilé séparément avec la vraie source data-local et l'ancien test de stockage AES/GCM à clé synthétique injectée ; voir cipher-cli-receipt.json lorsqu'il est présent. Ce test ne prouve pas AndroidKeyStore physique.
AppModel et MainActivity ne sont pas compilés par ces commandes CLI ; la compilation Android/typecheck, les tests Journey existants et Lint restent au root. Aucun Gradle ni ADB dans ce lot.

Limite CW082 encore ouverte
L'anticipation recouvre une partie de la préparation du host mais ne borne pas une IO encore pendante lors de l'entrée carte. RoutePlanner conserve volontairement son gate : tant que le flag privé chiffré n'est pas connu, aucun fond réseau ne peut être autorisé par un faux booléen public. Cette amélioration ne clôt pas « ne jamais retarder la première image » et ne mesure aucun gain ni ne réattribue l'ancien délai1088ms aux18ms de lecture.
Une transition tardive complète exigerait une source de position déjà autorisée et un protocole explicite : réseau fermé pendant privacy inconnue, image initiale distincte de la caméra restaurée authentifiée, recalage sans saut et admission pixels/5tuple restauré seulement après vraie confirmation. L'ancien contrat de première caméra exacte ne doit pas être revendiqué pour un fallback différent. Aucun fallback public arbitraire ou changement de contrat de mesure n'est introduit ici.
