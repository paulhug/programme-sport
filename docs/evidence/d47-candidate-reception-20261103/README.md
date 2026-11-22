# Réception D47 conservée pour reprise — qualification applicative encore ouverte

Le bundle contient les 22 patches reçus et relus, base 792d4d0fced927445af0071383cedd4016de0faa. Aucun patch n’est appliqué à la production centrale par ce commit documentaire. Le manifeste 6f5caaabab1a6fa556e94a45f97bf813660a21c0f256fa6fa12896c46617810c et les empreintes permettent de récupérer les travaux si la connexion au runtime se coupe.

Le premier banc D47 conserve 23 cas moteur réussis mais un résultat global rouge : compilation app bloquée par deux raccords ensuite corrigés. Le banc suivant sur 21 patches compile la production et AndroidTest mais rencontre une ancienne lambda ambiguë dans MapNativeLifetimeTest ; sa clôture Lint est encore en cours au moment de cette réception. Le patch 22 nomme fetch et conserve les garanties d’annulation. Les 24 classes app de la variante à 22 patches restent à qualifier : aucun succès applicatif n’est inventé ici.

Les contrôles des verrous ont 7 critères réussis ; le verrou provient de la résolution Gradle effective et n’ajoute aucune version. Les 23 cas moteur acquis sont conservés séparément avec leurs entrées inchangées. Les revues de threads et des endpoints sont bornées : elles ne prouvent ni latence SDK, ni affichage GL, ni performances sur appareil.

La qualification corrective antérieure est indépendante : 311 cas ciblés uniques, répartis sur quatre sources documentées, dans ../baseline-a-corrected-green-20261103. Aucune APK, signature ni visa final privé n’est établi par ce dossier.
