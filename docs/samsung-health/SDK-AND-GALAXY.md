# Samsung officiel, licence et recette Galaxy

> **Intégration après 0.43 :** le SDK est maintenant raccordé à Android sur `chatgpt/samsung-health-android-043`. L’état courant et les preuves sont dans [INTEGRATION-043.md](INTEGRATION-043.md). Les mentions « à raccorder / après 0.43 / hors Gradle » ci-dessous décrivent le WIP historique et ne constituent plus un motif de report. Aucune lecture Galaxy n’est revendiquée.

## Ce qui est vérifié au 2 octobre 2026

- La page officielle annonce **Samsung Health Data SDK v1.1.0**, 1,78 MB, sortie **12 mars 2026**.
- Contenu annoncé : AAR, documentation, sample HealthDiary,
  outil DataViewer. Minimum Samsung Health 6.30.2, Android 10, Java 17 ; émulateurs non supportés.
- Le lien officiel relevé est
  `https://developer.samsung.com/SHealth/file/f11b8b9d-8bd6-4e9d-9899-3711375a91bf`.
  Test effectué : redirection vers `/login?redirectURL=...`, retour HTML de connexion,
  **pas une archive SDK**. Puis le propriétaire a fourni le ZIP 1.1.0 ; l'AAR exact
  `1.1.0/libs/samsung-health-data-api-1.1.0.aar` est maintenant utilisé hors Git pour compiler
  l'adaptateur. Réception, hashes, manifeste et tests : [SDK-ADAPTER.md](SDK-ADAPTER.md).
- Le bouton porte `data-terms="terms/sdk-license-partner-service-agreement.txt"` et le texte
  Samsung Health Partner Service & SDK License Agreement. Le contrat n'a **pas été accepté**.
  Le HTML public permet d'en lire les clauses ; cette lecture ne démontre pas une autorisation
  contractuelle d'usage/distribution déjà acquise pour Programme Sport.
- Documentation développement : mode développeur pour tests/debug ; ce mode n'est pas une
  exemption générale de distribution. Avant distribution, demande partenaire, applicationId
  et SHA-256 du certificat enregistrés. Écriture : autorisation/code partenaire supplémentaire.
  Le chantier demande uniquement READ, pas WRITE.

## Restrictions contractuelles à ne pas confondre avec l'API

Le texte proposé définit un SDK propriétaire et des obligations de confidentialité. Il prévoit
un traitement des données limité au service autorisé, des restrictions sur les usages/transferts
(publicité, marketing, vente, data mining), des engagements de sécurité et des restrictions
sur les finalités médicales. Annexe 1 §3.10(m) : Samsung prévoit aussi une possibilité de collecte
d'informations sur le service/son usage et les consentements associés. **Cela ne prouve pas qu'une
télémétrie réseau donnée s'exécute**, mais interdit d'affirmer « aucune télémétrie SDK » sans audit.

L'application mono-utilisateur n'annule pas automatiquement ces clauses. L'adéquation exacte de
la conservation pluriannuelle et de l'analyse locale/LLM doit être revue au moment de l'accord
et, si ambiguë, clarifiée auprès de Samsung. Aucune autorisation d'entraîner un modèle sur ces
données n'est supposée. Le WIP n'entraîne rien et n'envoie aucune donnée à un modèle.

Ceci consigne les points d'intégration à vérifier, pas un avis juridique. Ne pas redistribuer
le SDK nu dans GitHub ni contourner l'authentification. Ne pas remplacer le fichier par un AAR
reconstitué ou trouvé sur un miroir.

## Téléchargement déjà débloqué ; étapes restantes

1. Archive fournie par le propriétaire : **terminé**, aucun nouveau téléchargement demandé.
2. Version/empreintes du ZIP et de l'AAR relevées ; aucune signature d'éditeur indépendante
   vérifiée. Aucun compte, secret ni donnée personnelle nécessaire au harness.
3. Adaptateur isolé et tests compilés : **terminé sur JVM**, source kit hors Gradle Android.
4. Après 0.43 : raccorder le module dédié, minSdk 29, AAR privé, Gson et Parcelize. Examiner le
   manifeste fusionné (INTERNET dans l'AAR) et mesurer le réseau. Voir SDK-ADAPTER.md ; ne pas
   ajouter un `fileTree` qui accepte tous les binaires arbitraires.
5. En développement sur le Galaxy, suivre le [guide développeur Samsung](https://developer.samsung.com/health/data/process.html)
   pour les tests. Ne pas présenter son activation comme un parcours utilisateur de distribution.
6. Utiliser l'applicationId et le certificat Preview existants ; ne pas changer de clé Android.
   Consulter `app-ui/build.gradle.kts` et les preuves de signature de la release courante, puis
   confirmer les valeurs sur l'APK réellement testé. Le partenariat ne doit jamais être demandé
   avec une empreinte inventée ou une clé temporaire du harness.

Le travail HC reste isolé et utilisable sans le SDK Samsung. Son AAR 1.1.0 a été obtenu depuis Google Maven
et son SHA-256 correspond exactement au verrou existant :
`ce1601af0ef671ec6a76b0f29d2af22acc578e408c7107d08ea23067d3822593`.

## Recette à réaliser sur le Galaxy — aucune ligne réalisée ici

Consigner pour chaque scénario : date, app/version/code/commit/APK, Android et extension HC,
versions Samsung Health/Health Monitor, montre/capteurs réellement utilisés, permissions,
familles et borne d'historique. Ne pas copier les valeurs personnelles dans Git : rapport avec
comptages, plages temporelles anonymisées et résultat ; preuves sensibles conservées localement.

| Scénario | Résultat attendu / question à trancher |
| --- | --- |
| Permission refusée puis partielle | seules familles choisies lues ; refus distinct d'absence |
| Révocation pendant lecture et après redémarrage | arrêt, tokens/staging invalidés selon politique ; archive confirmée traitée selon choix utilisateur |
| Historique ancien avec/sans autorisation | première date accessible mesurée ; aucune promesse de rétention sur plusieurs années sans constat |
| Même activité Samsung direct + HC + relais Garmin | nombre canonique stable après rapprochement prouvé ; traces source multiples conservées |
| Deux vraies activités voisines/simultanées | aucun amalgame automatique |
| Poids, composition, température, nutrition | valeurs/unités/nulls/méthodes/horodatages identiques à la source |
| Course longue avec séries | nombre de points, trous, cadence réelle d'échantillonnage, min/max, dernières 10 min, offsets préservés |
| Sommeil avec éveils et changement d'heure | stades et durée totale cohérents sans inventer des stades manquants |
| GPS autorisé/refusé | consentement dédié, précision conservée ; refuser GPS n'empêche pas les autres mesures |
| Modification/suppression source | nouvelle révision/tombstone ; dérivés recalculés ; correction locale non détruite |
| Import interrompu, disque presque plein, fermeture, Doze | reprise au dernier checkpoint durable ; pas de faux succès ni doublon |
| Fin de période / jeton expiré | relecture explicite, gaps annoncés ; absence jamais utilisée comme preuve de suppression |
| Gros historique et gros record unique | mémoire/temps/batterie mesurés ; limites explicites ; aucun enregistrement tronqué |
| Keystore indisponible / base altérée | erreur fermée ; pas de repli clair ni reset |
| Export/restauration chiffrés | clé portable distincte, mot de passe erroné refusé, comptes/empreintes cohérents |
| Purge locale / retrait d'une catégorie | raw, staging, index et dérivés absents après réouverture ; limites backups expliquées |
| Question « foulée » puis « fatigue » | premier contexte sans sommeil/HRV/vitals inutiles ; second niveau demandé explicitement avec preuves |
| Réseau et logs release/bêta | aucun contenu santé/token/GPS en Logcat/rapport ; trafic SDK mesuré et expliqué |

Sources : [version Samsung](https://developer.samsung.com/health/data/release-note.html),
[SDK et contrat proposé](https://developer.samsung.com/health/data/overview.html),
[processus et partenariat](https://developer.samsung.com/health/data/process.html),
[FAQ](https://developer.samsung.com/health/data/faq.html).
