# Samsung officiel, licence et recette Galaxy

## Ce qui est vérifié au 2 octobre 2026

- La page officielle annonce **Samsung Health Data SDK v1.1.0**, 1,78 MB, sortie **12 mars 2026**.
- Contenu annoncé : `libs/samsung-health-data-api.aar`, documentation, sample HealthDiary,
  outil DataViewer. Minimum Samsung Health 6.30.2, Android 10, Java 17 ; émulateurs non supportés.
- Le lien officiel relevé est
  `https://developer.samsung.com/SHealth/file/f11b8b9d-8bd6-4e9d-9899-3711375a91bf`.
  Test effectué : redirection vers `/login?redirectURL=...`, retour HTML de connexion,
  **pas une archive SDK**. Aucun binaire Samsung téléchargé.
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

## Action minimale quand le propriétaire voudra débloquer Samsung

1. Ouvrir la [page officielle du SDK](https://developer.samsung.com/health/data/overview.html),
   se connecter au compte Samsung, lire et accepter le contrat **si souhaité**, télécharger 1.1.0.
2. Fournir l'archive officielle ou `libs/samsung-health-data-api.aar` par canal de fichier privé,
   en s'assurant que ce mode de partage est permis ; sinon conserver le fichier sur son poste
   et compiler/tester l'adaptateur dans son environnement autorisé. Pas de santé personnelle
   ni identifiants de compte à communiquer.
3. Relever provenance, version et SHA-256 du fichier reçu. Une empreinte calculée localement
   atteste le fichier reçu, pas une signature d'éditeur vérifiée si Samsung n'en fournit pas.
4. Ajouter l'adaptateur dans un module/fichier dédié, SDK non commité, accès via interface.
   Vérifier les dépendances exactes indiquées dans le guide courant (dont Gson) et leurs
   licences/empreintes ; ne pas ajouter un `fileTree` qui accepte tous les binaires arbitraires.
5. En développement sur le Galaxy, suivre le [guide développeur Samsung](https://developer.samsung.com/health/data/process.html)
   pour les tests. Ne pas présenter son activation comme un parcours utilisateur de distribution.
6. Utiliser l'applicationId et le certificat Preview existants ; ne pas changer de clé Android.
   Consulter `app-ui/build.gradle.kts` et les preuves de signature de la release courante, puis
   confirmer les valeurs sur l'APK réellement testé. Le partenariat ne doit jamais être demandé
   avec une empreinte inventée ou une clé temporaire du harness.

**Ne pas interrompre le travail HC en attendant.** Son AAR 1.1.0 a été obtenu depuis Google Maven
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
