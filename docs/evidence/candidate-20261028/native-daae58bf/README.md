# Build strict réussi — instrumentation non démarrée

Source `daae58bfea6913d27ff3add1b4f7a4cf3bb1c2e0`, run `40662651441`, job `122729229760`. La compilation Debug stricte a réussi en 15 min 11. Aucun test natif n'a démarré : marge après nettoyage 8 464 502 784 octets, inférieure au seuil inchangé de 8 589 934 592.

Le contrôle initial trouvait 8 929 865 728 octets et n'avait donc pas retiré l'outil .NET inutilisé. Après compilation, le nettoyage des caches/intermédiaires a laissé une marge insuffisante. Le workflow suivant réutilise le même nettoyage borné de .NET après compilation ; aucune suppression arbitraire, baisse du seuil, modification du SDK, clé ou donnée applicative. Preuves brutes conservées ici. Ce passage ne fournit aucun reçu positif de notification.

Les sources produit restent celles de `9c22eb23`. L'APK de ce passage est construit, sans qualification native nouvelle ; ne pas le présenter comme une réception finale.
