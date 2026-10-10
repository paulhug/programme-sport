# Preuves — achèvement fonctionnel après lot 5

42 cas ciblés distincts réussis, pas un gate complet. Les XML sauvegardés correspondent aux
rejeux utiles successifs : santé après pagination/fixture révisée, Progrès après contre-épreuve
de recréation Activity, moteur/adaptateur/cache et bridge selon leur dernier test ciblé.
Commandes, hashes des sources et journaux dans `validation.json`. Le wrapper local de transport
Gradle et le SDK Samsung officiel restent hors Git ; les commandes ci-dessus utilisent le graphe
standard du dépôt, dépendances vérifiées strictement. Les sources sont gelées avant chaque rejeu final.

Tout le contenu d’archive testé est **synthétique**. Framework SQLite sous Robolectric, pas
SQLCipher ART/Keystore ; Compose Skia, pas GPU/TalkBack/Galaxy. Recréation d’Activity, pas mort
OS du processus. Aucun ancien test natif ajouté au total, aucun modèle Gemma chargé, aucune APK
nouvelle, aucun workflow Actions exécuté. Le coût hôte n’est ni un benchmark Galaxy ni un pic mémoire.

`health-search-host.json` : 20 161 observations sur 2014–2026, une série retenue, compte exact,
référence au véritable original. Le refus de l’ancienne vue exhaustive reste contre-testé. Les
budgets/corrections/receipts restent actifs ; mutation => refus sans résultats partiels.
