# Bêta 0.26 — programme de course adaptatif

Version 0.26.0/code 34 ; moteur 0.26.0 ; Room 16 et pack 1.6.0 inchangés. Cette bêta regroupe la carte corporelle 0.24, les objectifs de course 0.25 et le programme adaptatif 0.26.

## Accès et principe

Le programme est accessible depuis **Aujourd’hui**, **Rechercher** et **Course et tests**. Il reconnaît uniquement Cooper, Luc Léger et les distances exactes 5, 10, 15, 21, 30 et 42 km. L’objectif actif de plus forte priorité est proposé ; l’utilisateur peut en sélectionner un autre.

L’écran ne construit ni calendrier figé ni date de fin. Il recalcule des prochaines séances optionnelles depuis les faits enregistrés. Un repos, un refus ou une séance manquée ne crée rien à rattraper. Le réalisé reste saisi séparément pendant la séance.

## Trois propositions

1. **Endurance facile** : échauffement progressif, course principale, tronc, mobilité et retour au calme. L’allure vient de la préférence actuelle. La durée principale reprend la dernière durée facile réellement tolérée dans les 28 jours, bornée entre 20 et 60 minutes ; sans fait exploitable, le départ prudent de 20 minutes est annoncé explicitement.
2. **Appuis, mollets, tronc et mobilité** : séance de soutien distincte, sans allure rapide ni extrapolation de performance.
3. **Spécifique à l’épreuve** : visible seulement après un résultat standardisé exploitable de l’épreuve choisie. La dose varie selon Cooper, Luc Léger, distances courtes, intermédiaires ou longues. L’allure vient exclusivement de ce résultat daté ; la cible future de l’objectif n’est jamais utilisée comme capacité actuelle.

Chaque proposition passe les mêmes contrôles de matériel, de sécurité et de restrictions que les autres prescriptions. Un signal d’alerte, une restriction `no_run`/`no_impact` ou pertinente pour hanche, genou ou cheville, une course indisponible, une allure facile inconnue ou une séance déjà active produit une abstention expliquée.

## Données et limites

Aucun résultat de test, activité, série réalisée ou progression n’est créé lors de l’affichage ou de l’ouverture d’un aperçu. Le démarrage crée seulement une séance active après une seconde validation des données courantes. Si les faits ont changé depuis l’aperçu, l’application demande de revenir aux propositions.

Le programme ne prédit pas une date d’atteinte et ne transforme pas une cible en allure. Il ne calcule pas encore une périodisation complète, une fatigue musculaire automatique ou une progression spécialisée de toutes les qualités. Un terrain Luc Léger doit toujours être mesuré et vérifié sur place.

## Vérifications prévues pour la remise

Les tests métier couvrent les huit épreuves, l’absence de faits, la durée d’endurance, les doses propres aux familles d’épreuves, l’indépendance vis-à-vis de la cible, la priorité des objectifs, le repos, la séance active, les disponibilités et les douleurs.

Les parcours Android locaux API 34/36 couvrent l’accès direct, les trois états de proposition, l’aperçu complet et le démarrage sans activité ni test inventé. Les captures sont inspectées. Les résultats complets et l’empreinte du véritable APK sont consignés dans `docs/BILAN.md` après la validation générale.
