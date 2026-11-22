# D51 — réception bornée sur fe020, sans rejeu

| Preuve distincte | Source | Résultat réellement acquis | Limite |
|---|---|---|---|
| GREEN13 | 4c141a41 | 13PASS ; champ2640,123456 et callback SAVE exact2640.123456,5formats Claude,7gardes période/source. Nativecompile/Lint0/98/8 | Le callback n'est pas, à lui seul, une réouverture Room. |
| Accessibilité | 75630812 | 1PASS ;360dp/densité2/sombre, refus d'ambiguïté et saisie manuelle accessibles, callback2401/720/respect/FCnull | Pas IME/TalkBack/HC physique ; native/Lint non sélectionnés. |
| Vraie réouverture Room | 31d4e0db | 1PASS/OS0/gateTRUE ; refus frais0append, vraie sauvegarde explicitement confirmée, fermeture puis nouvelle instance Room/Repository, résultat2640.123456 et historique identiques | Passerelle et clé logicielles synthétiques ; ni permission OS réelle, ni fournisseur physique, ni mort de processus. |

Les11fichiers produit ciblés et les trois tests exécutés sont byte-identiques entre leurs sources acquises et fe020d65. Aucun nouveau résultat global ou physique n'est déduit de cette parité.

Le haut de KNOWN_ISSUES identifie déjà Room comme ACQUIS CIBLÉ. Clarification facultative de la ligne callback : « GREEN13 prouve le champ exact et le callback de sauvegarde ; la persistance est acquise séparément par le test Room31d4, qui ferme puis rouvre réellement le journal et relit2640.123456 sans perte. » Puis : « Les passerelles et clés restent synthétiques : la permission OS, le fournisseur Health Connect physique, sa latence et la mort de processus ne sont pas acquis. »

Aucun fichier intégrateur modifié ; aucun test, Gradle, ADB ou GET de campagne native rejoué.
