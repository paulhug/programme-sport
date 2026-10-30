# Pilote natif : contre-épreuves et réception

Les échecs ci-dessous sont conservés ; ils ne deviennent ni des réussites Android ni une preuve de défaut GPS physique.

| Run | Source | Résultat observé |
|---|---|---|
| 41051030653 | 9e18b517 | build strict et prévol réussis ; KVM inaccessible avant instrumentation, zéro cas exécuté |
| 41054029880 | 175632e5 | fond neutre puis pixels rouges atteints ; attente d'un nouveau transfert après reprise, puis instrumentations incomplètes |
| 41059532871 | 6105d0f0 | premier cas échoué à RASTER_NETWORK_REENABLED ; cas suivants bloqués dans les attentes Android, piles techniques conservées |
| 41065819590 | ca3389ce | deux nouveaux cas expirés avant leur première preuve de rendu ; thread principal inactif pendant ces attentes ; deux anciens cas expirés au lancement de l'Activity, piles de dessin/attente conservées |
| 41073355425 | 4199a97f | trois parcours reçus : pixels/no-store, annulation/reprise raster, injection Android→marqueur ; caméra interrompue sans fichier de résultat complet |
| 41079290026 | 5781ab38 | pixels/no-store, caméra libre et injection Android reçus ; ancien cas raster expiré avant destruction de la vue sœur ; son attente peut dépendre de la saturation volontaire du budget IGN |
| 41084379388 | 2b344aca | **quatre parcours réussis sur la même source**, zéro échec/incomplet ; API34/KVM/GPU logiciel, métriques dans native-tenth |

Les runs 41063103409, 41064295446 et 41065236803 sont remplacés avant instrumentation ; détails dans `native-cancelled.json`. Aucun n'est compté comme un test réussi. Le filtre de PR était cumulatif : publier le reçu relançait inutilement les fixtures. Le contrôle de portée compare maintenant les deux révisions du push, avec frontières NUL pour les noms de fichiers. Toute histoire absente ou illisible exige encore le natif. Les gardes CI restent exécutées ; aucun marqueur de saut de CI n'est employé.

## Corrections du pilote

1. Attendre la composition effective de « réseau coupé », puis de « réseau autorisé » : deux écritures autour d'une Activity arrêtée peuvent être fusionnées par Compose.
2. Vérifier no-store lors d'une **nouvelle demande**, après destruction/reconstruction réelle de MapView. Une image déjà possédée par une source active peut rester visible sans nouvelle requête. Les deux vues demandent les mêmes tuiles au transport de production ; une ancienne copie du cache de session ferait échouer le changement rouge→bleu.
3. Sérialiser les snapshots et reprendre le témoin `NativeRenderWitness` existant, branché dès la factory, pour ne pas manquer une première frame avant l'installation d'un observateur tardif. Les pixels demeurent une assertion séparée des callbacks SDK.
4. Activer la règle Compose pour les deux anciens cas sélectionnés (elle ne s'appliquait auparavant qu'à un autre cas). Faire progresser son horloge pendant les attentes Android et les sondages. `NativeMapScene` appelle les vraies méthodes `ActivityScenario` depuis un worker possédé, avec arrêt/nettoyage bornés ; l'horloge Compose est conduite depuis le pilote. Les frames JNI, positions Android injectées et temps `SystemClock` restent réels.

Les noms des quatre cas sélectionnés, leurs assertions de position/caméra/pixels, les tolérances et le transport borné sont conservés. Le démarrage et l'attente des deux cas historiques sont adaptés ; leurs autres fonctions ne sont pas réécrites, hors distinction explicite des fournisseurs décrite ci-dessous. Aucun changement de production depuis `175632e5`, aucun moteur MapLibre substitué et aucune fonction utilisateur désactivée.

Les durées synthétiques natives dépendent de ce pilotage de l'horloge Compose ; elles ne décrivent pas une utilisation sans instrumentation et ne sont pas comparées aux échecs des pilotes précédents comme un gain de performance. Aucune qualification de GPU ou GNSS Galaxy n'en découle.

Après le run 8, le cas caméra attend aussi un snapshot réellement terminé et la présence du style/source avant d'interroger FeatureIndex. Le collecteur publie désormais le diagnostic de terminaison déjà filtré, même si le processus sort sans résultat complet. Le run 8 reste incomplet pour cette caméra : son interruption n'est pas réécrite comme une assertion passée.

Le run 9 reçoit le cas caméra : attente d’un snapshot terminé et d’une couche existante avant interrogation du FeatureIndex. Son ancien cas raster expire à l’attente de la vue sœur. La lecture du pilote établit une attente non déterministe : toutes les requêtes IGN étant retenues, les six permis peuvent être occupés par la première vue. Une deuxième vue IGN peut alors attendre légitimement sans entrer dans le transport. Le compteur précis de permis au moment de cet échec n’a pas été exporté ; on ne déduit pas de cet échec un défaut du transport de production. La vue sœur du test utilise désormais OSM, budget indépendant de deux permis, et attend explicitement une entrée de ce fournisseur avant sa destruction. Le transport est toujours simulé et bloqué ; aucun appel fournisseur réel n’est ajouté. Les limites de production restent IGN/autres six, OSM deux. Le maintien des requêtes de la première vue, la caméra sous réseau retenu, l’annulation et la reprise restent exigés.

Réception finale : le run 10 reçoit les quatre cas sans modification supplémentaire. Les résultats des runs 8 et 9 restent des observations distinctes ; ils ne sont pas nécessaires au décompte final de quatre réussites. Le marqueur en mode libre reste interrogé dans le vrai renderer, et la suppression de la vue sœur suit une requête OSM réellement engagée.
