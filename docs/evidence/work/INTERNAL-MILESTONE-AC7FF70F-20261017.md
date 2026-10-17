# Jalon technique interne ac7ff70f — statut rectifié

Décision explicite du propriétaire du 17 octobre 2026 : le Run92 et son APK signé sont un jalon technique interne, **pas la prochaine bêta à installer sur Galaxy**, ni une livraison utilisateur acceptée. L’ancien titre de livraison ci-dessous est historique et supersédé. Aucune nouvelle APK, signature ou campagne complète ne doit être lancée pour ce seul changement de calendrier ; une véritable bêta demande une nouvelle autorisation explicite après développement substantiel.

# Work — Preview 0.48 livrée pour recette Galaxy, 17 octobre 2026

Work porte exclusivement la convergence finale Android, sa qualification et les APK Preview, selon la décision du propriétaire du 17 octobre. Cursor reste développeur Android spécialisé ; Claude porte l’Experience, Mistral le moteur Sport, Grok les calculs Outdoor.

**APK Preview signée réellement produite : 0.48.0 / code 58. Installation Galaxy et acceptation utilisateur restent à effectuer.**

## Livraison vérifiée

- Source Samsung et workflow : `ac7ff70f8324823bb68102bea11d1cde6ddaf027`, arbre `27d54c871b01cdfbcb507d6da81fe38014772490`. Samsung reste sur cette source construite.
- [Run #92 réussi](https://github.com/paulhug/programme-sport/actions/runs/39054590000), tentative 1, tous les jobs obligatoires réussis. La matrice diagnostic non demandée est ignorée ; aucun test JUnit ne l’est.
- [Artefact privé exact](https://github.com/paulhug/programme-sport/actions/runs/39054590000/artifacts/12110052228), rétention Actions jusqu’au 20 octobre 2026 à 18:17 UTC. Aucune Release ni aucun tag publié.
- Un seul APK : `Programme-Sport-0.48.0-Samsung-recette.apk`, 154270078 octets. SHA256 : `97f1cfbba3eb6f05629f539bd472e49eaf12e22fcd82ae9562806e9c35ed2f5a`.
- ZIP artefact : 62204954 octets, SHA256 `9bc2eb96b6f8b9729d83cb491404fd2b6c16fe9a042cc2881f6bd9e152294a38`. CRC et empreinte vérifiés après téléchargement.
- Package effectif `com.programmesport.adaptive.preview` ; applicationId de base `com.programmesport.adaptive` conservé. `aapt` indépendant confirme 0.48.0/58.
- `apksigner verify --verbose --print-certs` indépendant : signature v3 valide, un signataire, certificat historique SHA256 `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`, RSA 3072. Aucune nouvelle clé ni modification de secret.
- Les huit empreintes des reçus liées dans `provenance.json` sont vérifiées. Commit, arbre, version, BuildConfig et SHA256 APK concordent. Le reçu de provenance est un JSON lié par empreintes, **pas une attestation cryptographique signée**.

## Qualification et niveau de preuve

Campagne CI complète : **3144 tests JVM/Robolectric, zéro échec, zéro erreur, zéro ignoré**, neuf modules, sourceDirty=false. Lint Preview : **0 erreur, 49 avertissements, 3 hints**. Assemblage Preview avec SDK Samsung officiel réussi, audits APK sécurité et packaging Samsung/MapLibre réussis. Les reçus exacts sont conservés dans `docs/evidence/work/RUN92-*` et le [reçu consolidé](docs/evidence/work/PREVIEW-048-DELIVERY-20261017.json).

Les tests hôte/Robolectric utilisent des fixtures synthétiques. Aucun test instrumenté nouveau ni validation physique Galaxy n’est revendiqué : rendu GPU MapLibre, accès réel aux fournisseurs Santé, SQLCipher/Keystore et inférence Gemma réelle restent des preuves appareil distinctes. Signature acquise ; installation Galaxy et acceptation non acquises.

## Périmètre produit figé

Base #88 conservant #84/#87 et pagination Santé ; raccord final Work #86 sans réappliquer #84 ; Sport47B sélectif et moteur unique ; types de séance distincts, matériel session `dumbbells`, durée honnête et charges inconnues sans référence applicable ; Assistant vers vraie séance sans mot « séance » obligatoire. Illustrations L-CL-22/registre 201, retraits et données graphiques conservés. Outdoor dans le véritable hôte MapLibre plein écran avec commandes et consentements conservés, portage limité aux adaptateurs qualifiés. Santé multi-années présente les archives importées, sans promettre un rattrapage automatique hors fenêtre existante de 28 jours. Annulation, arrêt partiel, suppression ciblée, performances réelles et choix d’objectif conservés.

Exclus : Sport48, Santé #91, lots Outdoor G47/G48 supplémentaires, osm-topology-lab/enregistrement non produit, L-CL-23. Aucun de ces lots ne doit être annoncé comme disponible.

## Échecs traités sans affaiblir les gardes

#90 produit fusionné `77b2b75c334a19b993f9d838819180304e34ccb6`, #92 contrat réel des captures `67eccc05e3059a61a009c160cc46cee3b686abc9`. Run90 a démontré un dispatch test Compose v1 hors thread propriétaire : #93 passe la règle au dispatcher v2 déjà utilisé par les tests voisins, sans modifier les huit scénarios ni le produit ; fusion `a4040310377873916daa0ef58e6f7afc9ba2d642`. Run91 a démontré que le signal d’entrée du nettoyage natif ne prouvait pas sa fin : #94 attend la barrière FIFO du propriétaire et renforce le refus pendant nettoyage, produit natif inchangé ; fusion `ac7ff70f`. [Diagnostic Run90](docs/evidence/work/RUN90-OWNER-THREAD-20261017.md), [diagnostic Run91](docs/evidence/work/RUN91-NATIVE-OWNER-20261017.md). Run92 qualifie ensuite l’ensemble complet ; aucun APK intermédiaire des runs échoués.

L’audit historique obligatoire passe avec zéro finding ; il conserve l’exception historique documentée de l’archive de références graphiques tronquée `docs/design-v2/samsung-health-reference-originals.zip`. Aucun garde, test, consentement ou donnée graphique validée n’a été neutralisé.

## Recette courte Galaxy

1. Installer la Preview comme mise à jour, **sans désinstaller ni effacer les données** ; vérifier 0.48.0/58, objectifs, séances et archives existantes.
2. Préparer Haut du corps / Haltères / 23 minutes sans inventaire confirmé : exercices équipés si disponibles, kg inconnus sans preuve. Réaliser uniquement les séries réelles, arrêter partiellement, rouvrir et vérifier leur conservation ; annuler puis supprimer un essai ciblé sans toucher aux autres performances.
3. Première évaluation de tractions et choix de cet objectif avec un objectif 21 km existant ; vérifier protocole et persistance.
4. Santé : archives sur plusieurs années, dates/source, absences et exclusion persistante. Outdoor : vraie carte plein écran, consentement fond explicite, recherche, départ, itinéraire, zoom/boussole/crédits et retour.
5. Assistant : « Je veux travailler le haut du corps avec des haltères pendant 45 minutes » puis même demande 23 minutes ; ouvrir et démarrer la proposition du moteur avec contexte conservé.

[Recette détaillée et limites](docs/evidence/work/RECETTE-CONVERGENCE-PREVIEW.md). [Périmètre technique et preuves antérieures](docs/evidence/work/CONVERGENCE-PREVIEW-20261017.md). Les mentions « encore à signer » des checkpoints antérieurs sont historiques ; cette passation et le reçu Run92 constituent l’état courant.
