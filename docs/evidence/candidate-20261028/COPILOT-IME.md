# Candidate Android — Copilote, clavier et continuité des décisions

Base reçue : d573d71a645661e553c64b207223de9f4dc141ce, PR #209. Source de qualification : **6baeba765b9a4a2193d61cd1f967ad2f74bad3b7**. La production reste celle de **f8d7a23d253baddb9c8d33a92d68c4d464edb9aa** ; les derniers deltas concernent uniquement les fixtures et le banc de qualification.

La longue réponse laissait le champ et Envoyer hors de l’écran avec le clavier ouvert. Le reçu natif de D contient IME=true, saisie=false, envoi=false. Le correctif conserve la réponse entière et un fil défilant ; il ne raccourcit ni réponse ni brouillon.

## Correction de production

- La conversation retire l’obstruction IME avant de mesurer fil et composeur. Sur API 30+, elle transmet les insets du décor à Compose sans redimensionnement système supplémentaire, puis **restaure exactement le softInputMode précédent** et le réglage habituel du décor de MainActivity en quittant le Copilote.
- Les bandeaux et le contexte restent consultables en remontant le fil. En faible hauteur, la navigation du Copilote rejoint ce contenu défilant.
- Pendant la saisie dans le Copilote visible, les outils globaux rendent leur hauteur au fil ; ils reviennent avec le clavier fermé. Les callbacks et le retour Android restent les mêmes.
- En faible hauteur, seules les marges verticales externes du composeur passent de 12 à 4 dp. La police et le contenu ne sont pas réduits. Le champ conserve son brouillon multiligne et défile intérieurement.
- Les ancres de reprise restent des identités de tours, jamais celles des nouveaux en-têtes. Une lecture volontaire de l’historique n’est pas ramenée au bas par l’arrivée de fragments.
- Le défilement automatique attend le placement de la liste avant sa mesure forcée, y compris lorsque le changement de hauteur déplace la navigation. Cela évite de remesurer une liste encore détachée.

La limite préexistante de 4 000 caractères des questions est inchangée. Les programmes, objectifs, prescriptions, stockage et solveurs ne sont pas modifiés : les seize autres modules conservent les arbres Git de D. Aucun changement de permission, schéma, chiffrement ou chaîne de signature ; aucune Release, Preview ou fusion main.

## Qualification hôte ciblée

**33 tests d’interface et 102 contrôles du banc réussis localement**, dépendances vérifiées strictement. La fixture Android complète compile. Le reçu CI est produit automatiquement à partir des six suites et contrôle les 33 cas.

| Suite | Réussis |
| --- | ---: |
| Contexte typé et confidentialité | 4 |
| Géométrie clavier, brouillon complet, accueil, ancre et mode de fenêtre | 7 |
| Reprise et recréation de lecture | 5 |
| Fil, streaming et confidentialité visible | 3 |
| Revue, sources, contexte, retours et correction du journal | 7 |
| P4, consentement, rollback, relecture, annulation et activité canonique | 7 |

Les tests incluent une hauteur restante de 116 dp à 200 %, le texte intégral de la réponse, le brouillon complet, l’envoi, et la restauration du mode de fenêtre avec son état précédent. Le [rapport local](copilot-ime-host.json) lie les 33 cas aux entrées de 53e0318b, identiques à celles de 6baeba76 pour la production et les tests hôte ; le reçu CI correspond au SHA exact 6baeba76. Les 102 contrôles du banc sont liés à leurs empreintes Python. Les XML/logs bruts restent dans /workspace/scratch/copilot-ime/final-host-gate/ (33 cas ensemble).

Les **4 268 contrôles antérieurs et l’exporteur facultatif ignoré** restent des reçus historiques avec leurs SHA, et ne sont pas présentés comme réexécutés. Les 1 666 tests d’interface de B9 ne sont pas réétiquetés comme une nouvelle suite complète au présent HEAD.

## Recette native reçue — 2/2, zéro échec et zéro ignoré

**[Run 40779659170](https://github.com/paulhug/programme-sport/actions/runs/40779659170) : succès**, au SHA exact ci-dessus. [Reçu natif versionné](copilot-ime-native.json) · [33 cas CI par suite et par test](copilot-ime-ci-host.json). Aucun dialogue d’erreur applicative ni autre dialogue d’erreur observé dans les deux passages.

La campagne ciblée reçoit deux instrumentations obligatoires et isolées sur API 34/KVM, chacune avec journal SYNTHETIC jetable : copilotImeRotationRecreationAndDecisionKeepControlsAndJournalCanonical (clavier/P4, en premier) et copilotContextRecreationAndBothBackStepsRestoreReviewedSection (retour contextuel et lecture 200 %). Chaque échec conserve le verdict global rouge. Elles vérifient :

- ouverture de la revue par vrai toucher à 200 % ; longue revue déterministe avec le vrai clavier, saisie et envoi entièrement au-dessus de celui-ci, hauteur défilante conservée ;
- brouillon multiligne, police système 200 %, paysage/portrait et recréation d’activité ;
- Retour Android fermant d’abord le clavier, conservation du fil, du brouillon et du tour enregistré ;
- champ éditable et envoi nommé dans le vrai arbre d’accessibilité Android ;
- contexte et retour vers la revue, diff et reçu P4 à 200 % après recréation ;
- aucune activité avant confirmation, puis relecture/fermeture du reçu, ouverture, démarrage et clôture de la même activité canonique sans performances fabriquées.

Les mesures de géométrie ne contiennent que phase fixe, dimensions, échelle et booléens de visibilité. Aucun texte du journal n’est exporté. Les nouveaux états de fenêtre sont des booléens, deux compteurs bornés et une catégorie APP/IME/OTHER/NONE ; aucun titre ni nom d’application n’est conservé. Le banc conserve aussi un reçu hôte CI par cas. La mesure suit la racine sémantique du champ, et ne suppose plus une racine Compose unique en présence de popups. Le parcours hôte ouvre son bouton visible et activé via l’action sémantique réelle ; le toucher est vérifié séparément en natif à 200 %. Les assertions de contenu, P4 et absence d’écriture sont inchangées. Un échec hôte laisse le job rouge mais ne bloque plus la collecte de la preuve native hebdomadaire sur APK vérifiés.

L’action Android réelle d’accessibilité de l’orbe, inchangée, reste reçue au SHA D et a aussi passé l’entrée de 846. La méthode native complète qui l’exerce reste disponible. La campagne ciblée réutilise ce reçu et ouvre la revue par son bouton ; elle ne prétend pas requalifier cette action. Les anciennes campagnes carte, notification, widget, partage et restauration ne sont pas réattribuées au présent run.

### Mesures avec le vrai clavier

IME visible, saisie et envoi affichés dans les cinq mesures. Le seuil du fil est de 24 dp, sans réduction de police ni de contenu. Les positions sont en pixels dans la fenêtre ; le haut du clavier vaut hauteur du décor moins inset IME.

| Configuration | Fil défilant (dp) | Bas saisie/envoi (px) | Haut clavier (px) |
| --- | ---: | ---: | ---: |
| Portrait 100 % | 238.5 | 1016.0 | 1048 |
| Portrait 200 % | 142.9 | 1016.0 | 1048 |
| Paysage 200 % | 49.5 | 383.0 | 394 |
| Paysage 200 % recréé | 49.5 | 383.0 | 394 |
| Retour portrait 100 % | 238.5 | 1016.0 | 1048 |

Les huit marqueurs du Copilote sont vrais. Le second passage observe l’éditeur focalisé, l’IME réellement affiché, sa fermeture au premier Retour, puis le retour à la revue et à sa section au second Retour. Il reçoit aussi l’ouverture de la revue par vrai toucher à 200 %. Les deux passages sont obligatoires ; aucun ignoré ni assertion supprimée.

## Historique des échecs conservé

| Source | Observation | Reçu |
| --- | --- | --- |
| D | Recette complète réussie ; défaut IME observé : 100 | Reçu historique #209 |
| 846db8bf | Cas IME ordinaire corrigé : 111 ; échec ultérieur de la recette étendue | copilot-ime-846-partial.json |
| 938e0296 | Attente UiAutomation de l’action de l’orbe, avant le parcours modifié | copilot-ime-938-orb-bench.json |
| 364ecc1a | IME ordinaire et portrait 200 % reçus ; timeout dans l’assertion paysage 200 % | copilot-ime-364-landscape.json |
| 6ca5b174 | Le décor consommait encore les insets : contrôles sous le vrai clavier | copilot-ime-6ca-insets.json |
| 9e0b1fa9 | Exception de mesure ; diagnostic initial incomplet | copilot-ime-9e-outer-error.json |
| 68533b29 | Diagnostic complet : défilement automatique avant rattachement de la liste | copilot-ime-685-detached-list.json |
| f8d7a23d | IME ordinaire reçu : 111 ; mesure globale ambiguë à 200 % (plusieurs racines Compose) | copilot-ime-f8-root-ambiguity.json |
| 7cdf26b7 | 32/33 hôte ; revue non ouverte après clic du banc à 200 %, recette native non exécutée | copilot-ime-7cdf-host-gate.json |
| 53e0318b | 33/33 hôte ; Retour contextuel après recréation sans état clavier préétabli, avant la longue réponse | copilot-ime-53-context-back.json |
| 74f6ae08, tentative 1 | Archive officielle de l’image système illisible avant compilation ; seul le job est relancé sur runner neuf | copilot-ime-74-sdk-attempt1.json |
| 74f6ae08, tentative 2 | 33/33 hôte ; prédicat combiné focus de fenêtre/IME non satisfait après recréation | copilot-ime-74-context-focus.json |

Aucun de ces échecs n’est transformé en réussite. Le défaut de paysage a entraîné la correction de la gestion de fenêtre et de l’espace disponible. Les résultats initiaux des assertions hôte restent archivés séparément.

## APK Debug interne qualifiée

[**Télécharger experience-2027-internal-debug-lab**](https://github.com/paulhug/programme-sport/actions/runs/40779659170/artifacts/12858510782). Extraire **debug/app-ui-debug.apk**, identifiant **com.programmesport.adaptive.debug** ; ne pas installer androidTest.

Source : 6baeba765b9a4a2193d61cd1f967ad2f74bad3b7. APK applicative : **184 142 905 octets**. SHA-256 de l’APK, distinct de celui du ZIP :

```
844fc537d5747fede4a818c8d15981d5143d4d6e2a9d32df6466f73e7cedb0aa
```

[Preuves brutes du banc](https://github.com/paulhug/programme-sport/actions/runs/40779659170/artifacts/12858416216). Rétention existante : APK sept jours, preuves brutes trois jours ; les résultats, dimensions, empreintes et métadonnées sont aussi conservés dans les JSON versionnés de ce dossier. Les checkpoints suivants ne changent que la documentation ; ils ne nécessitent pas de reconstruire le même code.

## Reproduire et passer sur Galaxy

Pour les tests hôte : la commande filtrée et le script de reçu sont dans le workflow existant codex-convergence-candidate.yml. Ils sélectionnent uniquement les six suites ci-dessus, avec vérification stricte des dépendances. Pour la recette native, le même workflow construit et vérifie les trois fixtures Debug avant accelerated.py --campaign experience-week-review ; KVM est requis, sans repli CPU logiciel.

Voir [RECETTE-PHYSIQUE.md](RECETTE-PHYSIQUE.md). Lecture, preuve, brouillon non envoyé et aperçu fermé n’ajoutent aucun fait sportif. **Envoyer sauvegarde une conversation** ; P4, démarrage/clôture, import, correction et restauration sont réservés au journal de test.

Galaxy réel et service TalkBack physique ne sont pas attestés par l’inspection de l’arbre Android. GPS réel, poids Gemma, SDK Samsung officiel, voix et vibrations restent des qualifications physiques séparées.

## Le Chemin

La décision Claude D-04 à D-07, publiée par #228, approuve C0 sous M1–M6. Ses quatre documents ont été préservés intégralement. Aucune donnée C0 n’est intégrée à ce correctif Android, aucune ontologie n’est activée et C2 n’est pas commencé. La branche C0 reste isolée au reçu ab790926.
