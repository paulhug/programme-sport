# Convergence fonctionnelle Experience 2027 — preuves du 11 octobre 2026

Base GitHub Work `e52f2f04e4fcaba580fae7b1dd99b7cc09986159`, sources Claude
`ab2b029` (CW-TRAINING-005), `50e9d71` (CW-SEARCH-001), `e9d3f7e`
(CW-TODAY-002). Intégration sélective sur Work uniquement. Le checkout de vérification
`de54366` a un graphe et une sélection de fichiers distincts de l’arbre distant complet :
publication différentielle avec parent distant et lease, jamais remplacement de cet arbre.

## Raccords éprouvés sur hôte

Les XML conservés contiennent **95 cas JUnit distincts réussis**, sans échec ni ignoré.
Un cas rejoué après correction compte une seule fois. Il s’agit de tests ciblés, pas d’une
campagne complète du dépôt. Les huit cas de la réserve vérifient sa compatibilité après
convergence ; ils ne constituent pas huit nouvelles fonctionnalités.
Les espaces de fin de ligne du stderr de `FeatureDiscoveryJourneyTest` sont normalisés ;
les résultats et le contenu des avertissements sont conservés.

| Parcours / contrôle | Preuve conservée | Ce que cette preuve établit |
| --- | --- | --- |
| Séance → réduction → Today/Progrès/Santé/Outdoor → reprise → fin | `LiveSessionNavigationStateTest` ; `Training2027JourneyTest`, `LivePresenceTest` | Vrai `SportApp`/AppModel/Room et runtime Work sur Robolectric API34. Brouillon de répétitions gardé ; réduction/navigation sans écriture ; série enregistrée une seule fois ; activité seulement après fin volontaire. Une deuxième séance n’hérite ni du brouillon ni du retour carte de la première. |
| Édition et durée autoritaire | `LiveEditJourneyTest` (quatre méthodes), `ActiveSessionRuntimeTest` (23), `Wave2SavedStateJourneyTest` (deux) | Remplacement/annulation/correction, ordre, adaptation, doses et horloge ; conservation par état sauvegardé. La méthode ActivityScenario de `LiveEditJourneyTest` n’est pas incluse. Cela ne qualifie ni rotation physique ni mort OS. |
| Recherche → fiche réelle → retour au contexte | `GlobalSearch2027JourneyTest`, `GlobalSearchIntegrationJourneyTest`, `AppObjectSearchTest`, `FeatureFinderRecipeTest`, `FeatureDiscoveryJourneyTest`, `ObjectSearchTest`, `GlobalSearchTest` | Catalogue et fonctions réels ; données personnelles uniquement après activation ; exclusions Santé/Assistant/notes ; type/ID courant, suppression et révocation sans substitution. Révision d’un parcours observée même hors dashboard. |
| Journal synthétique de 10 000 activités | `GlobalSearchVolumeTest` | Compte exact, classement Claude, cinq résultats visibles / cent après expansion, annulation sans scène partielle. **39 ms** pour le matcher sur le CPU hôte lors de cette exécution : aucune mesure de lecture SQLCipher, de latence UI ou de performance Galaxy. |
| Today → fiche du Geste / trajectoire du Cap → Today | `TodayFunctionalConvergenceTest`, `TodayComposerTest`, `TodayInteractionTest` | Objets réels, activités terminées seulement, objectifs effectifs du moteur et programmes suspendus/archivés écartés. Haut apprécié conservé ; pas de preuve visuelle physique. |
| Statut d’un programme modifié concurremment | `ProgramStatusCurrentHeadTest`, `Programs2027PlatformJourneyTest` | Tête courante relue sous transaction ; renommage conservé, tombstone non ressuscité. |
| Parcours enregistré → même ID révisé / chargement annulé | `SavedRouteLoadingTest`, `GlobalSearchIntegrationJourneyTest` | Lecture IO, identité/génération, ancien travail incapable de publier sa géométrie ; sélection explicite relit la révision. Aucune preuve GPS, MapLibre/GPU ou praticabilité du terrain. |
| Shell et réserve acquis | `Run52ProductShellTest`, `ProductionReserveTest` | Non-régression ciblée du shell, scénarios explicitement synthétiques, exporter/bridge compatibles avec le matcher unique. |

Environnement : JVM, Compose/Robolectric **API34**, SQLite hôte et Skia hôte ; Gradle 9.6,
JDK21 de build / JDK17 de tests, vérification stricte des dépendances. Samsung Health Data
SDK 1.1.0 officiel fourni extérieurement au dépôt. Le transport temporaire utilise les
dépendances en cache ; il ne modifie ni build ni vérification du dépôt.

`source-sha256.json` couvre les sources principales présentes dans le checkout sélectionné,
pas tous les fichiers GitHub ni une attestation de provenance des binaires natifs. Les preuves
sont incrémentales : les dernières corrections de conservation du brouillon et de séparation
des séances ont été recompilées et éprouvées par le parcours complet, sans rejouer toutes
les suites antérieures inchangées.

## Instrumentation Android : préparée, aucun succès qualifié

`NativeFunctionalConvergenceTest` comprend deux parcours sur la vraie application : séance
restée ouverte / notification / recréation / édition / fin, et clavier / recherche / fiche /
retour / recréation. Compilation de l’application debug et des tests Android réussie ; ces
assemblages internes ne sont pas des APK utilisateur.

Le banc disposable existant a réellement lancé ART sur un émulateur **API34 x86, TCG sans
KVM, SwiftShader, 2 cœurs / 2 Go**, sans utiliser le Galaxy. Boot observé : 249 s. Trois essais
bornés sont conservés dans `native/` et **aucun n’est vert** :

- `full-suite/` : instrumentation démarrée ; fermeture ActivityScenario échouée
  (`DESTROYED` attendu, `PAUSED` observé), puis délai 420 s. Le corps n’a pas de résultat
  qualifié ; la fermeture peut masquer son erreur.
- `session-awake/` : nouvel essai unique avec affichage réveillé/keyguard écarté dans la
  fixture jetable, arrêté au délai 240 s ; aucune conclusion sur le parcours.
- `search-only/` : test unique et témoin du corps avant fermeture, arrêté au délai 180 s ;
  début de test sans témoin exploitable du corps. Les états du témoin lifecycle ne sont pas
  associés à un composant : ils ne prouvent pas la cause du blocage.

Les timeouts ont arrêté seulement l’application debug de la fixture explicitement jetable.
Cela **n’est pas** une validation de récupération après mort du processus. La cause
lancement/règle Compose/idle reste à isoler sur un runner accéléré avant un nouvel essai ;
ne pas répéter les mêmes campagnes TCG. `native/context.json` indique les empreintes et
leurs limites : essais antérieurs au dernier correctif de brouillon, empreinte du premier
test APK non capturée. Aucun succès natif, SQLCipher/Keystore fonctionnel, GPS ou Galaxy
n’est déduit de ces essais.

`NavigationRoutesTest` demande SDK36, absent du cache de ce banc : la sélection a été
filtrée, **aucun de ses 19 cas n’est compté**. Le contrôle statique des 19 destinations
déclarées/routées est vert, ce qui est une preuve différente. Quelques essais Robolectric
ActivityScenario de séance ancienne ont également été interrompus avant résultat ; ils ne
figurent pas parmi les 95 cas verts.

## Outillage et reprise

Exporter réel de la réserve exécuté ; manifeste/reçu et trois paquets pédagogiques
régénérés depuis les sources. Huit contre-tests Python de la réserve et quinze du banc
natif réussis, comptés séparément des cas JUnit. Contrôle des destinations et scan de
l’index disponibles ici ; le scan couvre l’index du checkout sélectionné, pas tout
l’historique distant. [Commandes](commands.txt).

Restent ouverts : Galaxy (GPS/tuiles, clavier, TalkBack/grands caractères, rotation et vraie
mort OS), Gemma avec poids réels, coût de la grande archive SQLCipher, présentations Santé
multi-familles à adopter par Claude, médias/3D/pédagogie Claude et décision propriétaire
SEC-O2. Aucun effacement, changement de schéma/clé/version, Editorial ni bêta dans ce cycle.

Point de reprise produit : [HANDOFF](../../../HANDOFF.md),
[réponse aux relais](../../GALAXY-0460-CLAUDE-HANDOFF.md).
