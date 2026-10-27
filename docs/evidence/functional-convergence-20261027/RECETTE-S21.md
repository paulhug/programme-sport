# Recette physique réservée — S21+

Source de code à vérifier : `0327e314abf7872b5abd26128cb6a6798ca8692d`. Les preuves hôtes ne valent pas mesure Galaxy. Aucune installation, signature, Release ou commande ADB n'a été exécutée pour cette réception.

## Préparation locale autorisée ultérieurement

1. Vérifier le SHA, l'état propre et les cinq sources de `sources.json`. Construire avec Java 21 / toolchain JVM 17 et `--dependency-verification strict`. Conserver la version du SDK, le log Gradle et les empreintes des artefacts produits. Le lot livré compile `:app-ui:compileDebugSources`, sans APK signé.
2. Utiliser le canal de laboratoire approuvé par le propriétaire ; ne pas improviser une signature ou une installation Preview. Installation seulement après autorisation locale appropriée.
3. Charger un profil synthétique par les mécanismes déjà autorisés. Ne pas remplacer silencieusement les données du propriétaire. Aucun changement de sauvegarde requis.

## Parcours à mesurer sur appareil

| Parcours | Vérification observable |
| --- | --- |
| Corps → Gastrocnémien → Demander → carte → Copilote → revenir | identité inchangée ; séries pondérées distinctes de fatigue ; réponses disponibles sans Gemma ; même lentille au retour |
| Objectif → pause/terminer/prolonger → aperçu → Valider → reçu → Annuler | pas de modification avant Valider ; état exact ; refus d'aperçu périmé ; huit secondes et révisions vérifiées pour l'annulation |
| Planning → Et si → Fil | baseline et hypothèse séparées des faits ; engagements datés, conditionnels sans date, lacune partielle visible ; aucun bouton n'adopte sans P4 |
| Santé pluriannuelle → source/mesure → Assistant → revenir | même métrique, producteur, unité et fenêtre ; révocation immédiate ; correction tardive et jours absents conservés |
| Explorer → parcours importé avec relief → analyse Atlas | marcher/courir/pédaler donnent des lectures distinctes ; pas de puissance inventée ; altitude sans source explicitement insuffisante |
| Séance → exercice → guide officiel → retour | identité et séries inchangées, reprise possible ; farmer/bulgare/step-up restent candidats |
| Fil → bande Santé | sept jours civils ; sources séparées ; valeurs absentes jamais nulles converties en zéro ; Fil sportif utilisable sans accès Santé |

Tester clair/sombre, 360 dp, taille de police 200 %, rotation, retour système, arrêt du processus, réseau coupé et modèle absent. Après arrêt du processus, refaire une revue P4 ; aucun permis ne doit survivre. Refaire le test avec consentement révoqué pendant une lecture/génération.

## Mesures qui restent exclusivement physiques

- TalkBack : ordre, noms, actions personnalisées Demander/Agrandir, sortie des feuilles et retour à la source. Les assertions sémantiques Robolectric ne sont pas une recette TalkBack.
- GPU : temps de trame et saccades sur le Fil, l'orbe, les guides admis ; profils de plusieurs années. Les captures natives hôtes ne qualifient pas le GPU.
- Batterie/température : comparer lecture inactive, séance, carte et inférence, avec durée/conditions consignées.
- Gemma 4 E2B : froid/chaud, première phrase, temps total, garde-fou et raison du secours sur corpus indépendant ; version et identité du modèle exactes. Les calculs déterministes ne doivent pas attendre Gemma. Aucun objectif de 2 s ou de taux <5 % n'est déclaré atteint.

Les captures et XML hôtes sont des points de comparaison, pas des résultats physiques. Toute divergence doit noter SHA, étapes, source des données, consentement, résultat attendu/observé et mesure brute, sans journal de santé personnel dans la PR.
