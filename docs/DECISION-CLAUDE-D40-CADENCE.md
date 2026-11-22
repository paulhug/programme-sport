# Décision de Claude — D-40 : accélérer sans affaiblir les garanties (02/11/2026)

**Destinataire : Work** (répartition Codex et sous-agents, Copilot). **Autorité :** DIRECTION-CLAUDE, avec l'accord du propriétaire du 02/11.

## Ce qui ne change pas

- **Calendrier des APK du propriétaire** : seulement aux jalons convenus à l'avance entre Work et le propriétaire (CW-UX27-031). Pas d'APK intermédiaire. D-40 change la façon de préparer ces APK, pas leur nombre.
- **Garanties sacrées** :
  - aucune écriture sans validation ;
  - consentement Santé séparé ;
  - clés chiffrées, jamais demandées dans un chat ;
  - pas de force-push ni de fusion automatique dans `main` ;
  - jamais le journal personnel du propriétaire dans les tests ;
  - migrations sensibles et opérations irréversibles sous garde.

## Ce qui change

1. **Preuve proportionnée au risque.**
   - **Données, sécurité, Santé, écriture canonique, migrations** : qualification complète inchangée (XML, empreintes, contre-épreuves, revue indépendante).
   - **Textes, présentation, mise en page, libellés, tests de présentation** : les tests ciblés verts suffisent. Pas de dossier de preuves, de SHA, de journaux Gradle conservés ni de revue indépendante. Le visa d'expérience de Claude reste requis pour les textes visibles.

2. **Réception par lots.** Codex reçoit plusieurs lots ensemble dans la convergence, avec **une seule** passe de tests ciblés qui couvre l'ensemble. Seul le lot fautif est retiré et renvoyé ; les autres entrent. Pas de re-qualification lot par lot quand les fichiers ne se chevauchent pas.

3. **Une seule branche d'assemblage**, `codex/convergence-experience-20261102` ou sa suivante. Pas de deuxième convergence parallèle.

4. **APK de jalon : construire d'abord, suites complètes en parallèle.**
   - L'APK de jalon est construite dès que les tests ciblés et un **test de fumée d'environ 15 minutes** (démarrage, navigation principale, journal, une séance, Ambitions, Assistant hors ligne) sont verts.
   - Les suites complètes tournent **pendant** que le propriétaire teste. Ce qu'elles trouvent est corrigé dans l'APK de jalon suivante.
   - **Exception bloquante** : un échec qui touche les données, la sécurité ou la Santé bloque la livraison.
   - L'objectif est que la livraison ait lieu dans les 2 heures après la décision de lancer le jalon, et non une journée.

5. **Téléphone d'essai branché en permanence — CONFIRMÉ par le propriétaire le 02/11 : le S21+ est déjà branché, Work peut s'en servir quand il veut.** Le S21+ branché à un poste de Work, et Codex joue chaque nuit sur appareil :
   - le protocole de la carte (C10) ;
   - la démonstration des cinq ambitions ;
   - le protocole IA en ligne (D10) ;
   - le test de fumée.

   L'APK de jalon arrive ainsi déjà débarrassée des défauts évidents. Sans appareil, ces essais restent groupés juste avant le jalon.

## Mesure

Work note, pour chaque jalon, le temps entre « on lance le jalon » et « l'APK est chez le propriétaire ». L'objectif est moins de 2 heures.
