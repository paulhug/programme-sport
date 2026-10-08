# Audit de portée FLAG_SECURE — Work 2027

But : protection effective des surfaces sensibles, application ordinaire praticable. Ni retrait aveugle, ni confidentialité proclamée pour du texte arbitraire. Chiffrement/consentement/provenance ne sont pas remplacés par un flag de fenêtre. [Contrats](contracts/WORK-PLATFORM-2027.md), [preuves locales](PLATFORM-2027-VALIDATION.md).

## Menace et propriétaires

Le flag protège la capture/composition de la fenêtre et son aperçu multitâche selon Android ; ce n’est ni le chiffrement, ni une protection contre caméra externe/root, ni un contrôle d’accès aux données du modèle. Une capture réelle et les transitions OEM doivent être testées sur Galaxy. Un test des bits de Window est une preuve du raccord, pas de l’écran physique.

`HealthWindowPrivacy` maintient deux propriétaires : verrou global et compteur de surfaces Santé. Acquire/release idempotents ; la sortie d’une surface ne retire pas la protection d’une autre. Le shell garde l’état du verrou et la protection initiale. **Aucun changement de clé, chiffrement, politique de consentement, backup ou permission.**

| Surface / état | Décision et justification | Garantie / contrôle |
| --- | --- | --- |
| Verrou actif et transition de lancement | Global secure conservé ; choix de confidentialité du propriétaire | Aucun écran/Dialogue ne libère le verrou ; tests AppLock/Security, capture réelle à vérifier |
| Santé, archive, couverture, timeline, sauvegarde/import/diagnostics Santé | Secure pendant composition ; mesures et provenance personnelles affichées | Propriétaire par surface, nested/back/recréation ; brut jamais loggué |
| Capacités avec repères personnels Santé | Protection existante conservée ; séparer la future présentation générale et personnelle si Claude le prévoit | Pas de suppression globale justifiée par un titre d’écran |
| Today affichant des signaux Santé | Protection du composant existant, uniquement lorsqu’il affiche ces signaux | Absence ne crée pas une donnée ni un accès à la base |
| Assistant : conversation générale | Capturable si aucun verrou/autre propriétaire et aucune donnée Santé affichée | Question générale sur le sommeil ≠ automatiquement « mon sommeil » |
| Assistant : contexte `health_metric` joint/entrant | Secure dès le contexte connu, incluant pending/retry | Consentement de contexte inchangé ; pas base entière envoyée au modèle |
| Assistant : brouillon/question personnelle Santé, attente ou échec | Secure au texte connu avant envoi et pendant retry | Heuristique explicitée ci-dessous ; ne pas attendre seulement la réponse |
| Assistant : ancien tour Santé visible | Acquisition avant peinture de la ligne, plus l’analyse des IDs visibles | Hors-écran seul ne doit pas condamner définitivement tout le fil général ; composition/préchargement peut rester conservateur |
| Assistant : Voir pourquoi/diagnostic/revue d’un tour Santé | Secure pendant dialogue, même si sa ligne n’est plus visible | Release sans enlever un autre propriétaire ; texte/contextes/source/faits associés |
| Dialogue de mot de passe de sauvegarde | `SecureFlagPolicy.SecureOn` conservé | Son propriétaire ne dépend pas d’une conversation générale |
| Écran ordinaire après retour et verrou désactivé | Secure libéré seulement lorsqu’aucun propriétaire sensible ne subsiste | Multitâche, capture, navigation rapide, IME, stop/resume et process death réel : recette ouverte |

## Classification et limites

`AssistantPrivacyPolicy` considère contexte Santé typé, faits d’analyse Santé et question personnelle Santé. Le texte libre utilise des marqueurs personnels et lexique/safety/parser existants ; cette heuristique française **ne reconnaît pas toutes les paraphrases, langues ni toute réponse spontanée contenant une donnée sensible**. Ne pas annoncer une confidentialité universelle sur cette base. Le verrou global reste la protection volontaire de toutes conversations ; le moteur doit continuer à limiter l’accès et les facts aux contextes autorisés.

Le titre d’un écran ou la seule présence d’un ancien tour chargé ne justifie plus automatiquement un flag global permanent. Les propriétaires avant peinture évitent qu’un calcul différé de visibilité laisse une frame Santé capturable. Aucune protection sensible existante supprimée pour simplifier les tests.

## Preuves et suite

Tests locaux : ledger verrou/nesting/release, ligne Santé avant affichage et maintien d’un second propriétaire, classification générale/personnelle/visibilité, intégration Security existante. Les contrôles Android sont exécutés sous Robolectric. **Non prouvés** : capture réelle Samsung, vignette Recents, simultanéité de transitions/IME/dialogue GPU, restauration OEM après kill. Maintenir P46-07 ouvert jusqu’à ces constats sur une candidate consolidée.

## Contre-épreuves du lot 2

`PrivacySurfaceLifecycleTest` compose les vraies surfaces Santé et Assistant : entrée/sortie,
contexte typé, retrait, SavedState, troisième propriétaire et verrou global. Un propriétaire
retiré deux fois ne libère ni le contexte d’un autre ni le verrou. La conversation générale
redevient capturable après le dernier propriétaire, selon cette politique.

`AssistantActivityRecreationTest` recrée réellement une Activity **sous Robolectric** :
protection des lignes personnelles réacquise sur la nouvelle Window, ancienne fenêtre libérée,
verrou nouveau conservé après disparition des lignes. Ceci ne teste ni capture Samsung ni
Recents ni vraie mort de processus. Les préférences contiennent des métadonnées d’ancrage,
pas les questions/réponses synthétiques. Le chemin de production du transcript reste le
journal Room via `EncryptedDatabase.factory` SQLCipher ; le banc Room de test est distinct.
Aucune clé/politique de stockage privée changée. [Preuves lot 2](PLATFORM-2027-LOT2-VALIDATION.md).
