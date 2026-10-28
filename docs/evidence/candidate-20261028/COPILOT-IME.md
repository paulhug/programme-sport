# Candidate Android — correction du composeur avec clavier

Base reçue : `d573d71a645661e553c64b207223de9f4dc141ce` (PR #209). C0 / PR #226 reste `AWAITING_CLAUDE`, sans import ni activation. Aucun travail C2.

## Défaut démontré et correction

Le reçu natif de la base (`40705661730`) contient `native_weekly_viewport = {ime_visible: true, send_displayed: false, input_displayed: false}` après la longue revue. La recette ne pouvait continuer qu’après fermeture explicite du clavier.

Le composeur consommait seul les insets IME, après plusieurs éléments de hauteur fixe. Ceux-ci pouvaient dépasser la hauteur disponible avant la mesure du fil. Désormais `AssistantConversationLayout` retire l’obstruction IME avant la répartition entre fil et composeur ; les insets de navigation déjà consommés par la coque restent respectés. Les bandeaux, l’entrée revue et le contexte sont consultables en remontant le fil. En petite hauteur, la navigation du Copilote rejoint aussi ce contenu défilant. Le brouillon multiligne défile dans son champ, avec une hauteur adaptée à la place disponible et au texte agrandi.

Aucune réponse ni aucun brouillon n’est abrégé par cette correction. La limite existante de 4 000 caractères saisis reste identique. Les marqueurs de reprise restent des identités de tours ; les nouveaux en-têtes ne deviennent pas des ancres de conversation. Le suivi du dernier message tient compte des changements de hauteur sans ramener au bas une lecture volontaire de l’historique.

## Qualification ciblée

Reçu final, SHA source, résultats hôte et artefact APK à compléter après la campagne terminale. Cette section n’atteste pas encore une exécution native réussie du correctif.

La fixture native existante `weeklyCopilotReviewAdoptionAndGuidedStartKeepOneCanonicalActivity` est étendue : commandes entièrement au-dessus du vrai clavier après longue revue, brouillon multiligne, police Android 200 %, paysage/portrait, recréation, Retour fermant le clavier sans quitter le fil, conservation exacte du tour enregistré et arbre d’accessibilité Android avec champ éditable et envoi nommé. Elle poursuit le vrai parcours de décision : préparer, confirmer, lire/fermer le reçu, ouvrir/démarrer/clôturer la même activité canonique sans performances fabriquées. Le banc KVM existant est réutilisé ; aucun nouveau workflow, aucune nouvelle chaîne de signature.

Les 4 268 contrôles hôte et campagnes natives antérieurs sont conservés avec leurs SHA et limites ; ils ne sont pas présentés comme réexécutés. Le delta de production concerne uniquement l’interface de conversation. Moteur, contenus, stockage, chiffrement et solveurs sont inchangés.

## Galaxy

Voir [RECETTE-PHYSIQUE.md](RECETTE-PHYSIQUE.md), complément clavier. Lecture, preuves, brouillon non envoyé et aperçu fermé n’ajoutent aucun fait sportif. Envoyer sauvegarde une conversation ; P4, démarrage/clôture, import, correction et restauration sont réservés au journal synthétique jetable. Ni Galaxy réel ni service TalkBack physique ne sont attestés par l’émulateur ou l’inspection de son arbre d’accessibilité.
