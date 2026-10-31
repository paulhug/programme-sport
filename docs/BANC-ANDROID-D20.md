# Banc d'essai Android — décision D-20 (31/10/2026)

Auteur : Claude, avec les amendements de Work. Registre : [DIRECTION-CLAUDE](DIRECTION-CLAUDE.md) §0.

## Pourquoi

Un émulateur Android Studio et un Galaxy S21+ sont installés chez le propriétaire depuis une semaine et n'ont jamais servi. La campagne native GitHub meurt avant de démarrer. On développe et on intègre sans confronter l'application à du vrai matériel.

## Qui

- **Codex est responsable du banc**, en plus de l'intégration : il connaît le dépôt, construit les candidates et reçoit le code. Aucun agent de plus.
- Condition : une **session Codex locale** sur le PC (application de bureau, Codex CLI ou extension IDE), avec accès au dépôt, au SDK Android et à `adb`. Codex Cloud ne voit pas le PC. Si une session locale est impossible, alors seulement un autre agent local (Mistral Code ou Claude Code) prend le banc, et rien d'autre.
- **Le propriétaire** fait la recette sur le S21+ (§4).
- **Claude** lit les rapports et les captures à son passage. Il peut, de temps en temps, piloter lui-même le banc depuis une session reliée au PC (Remote Control), ce qui suppose que l'application Claude ou `claude remote-control` tourne sur le PC. Ce n'est pas un rôle permanent.

## Quand (applique D-18 : une preuve reste valable tant que ses fichiers ne changent pas)

| Situation | Banc |
| --- | --- |
| Documentation, ou code sans effet sur Android natif | Rien |
| Correction limitée | Test qui reproduit le défaut + classes concernées (JVM/Robolectric) |
| Réception qui touche un parcours Android | **Ce parcours** sur l'émulateur local |
| Candidate bêta | Campagne native ciblée sur les parcours essentiels (émulateur), puis S21+ (§3) et recette du propriétaire (§4) |

L'émulateur local remplace la campagne GitHub pour **exécuter** les tests Android ; il ne remplace pas une CI indépendante (reproductibilité du build, artefacts), à rétablir plus tard.

## Le S21+ : ce que l'émulateur ne sait pas faire

Samsung Health et Health Connect avec données réelles ; GPS en extérieur ; séance en arrière-plan et notification sur écran verrouillé ; performances et batterie réelles ; texte agrandi sur vrai écran. **Journal personnel protégé** : restauration, suppressions et imports Santé se testent sur un profil ou une installation de test, jamais sur le journal du propriétaire sans sauvegarde vérifiée.

## Recette du propriétaire (20–30 min)

Une fois par semaine **s'il y a assez de changements utilisables**, et à chaque candidate. Pas de séance si rien de pertinent n'a changé. Sujets en rotation : boucle sportive → Santé et Assistant → Outdoor. Il ne teste pas tout : il vit le parcours en vrai et note ce qui gêne (confus, lent, mal placé, illisible). Codex fournit avant chaque recette une liste de 5 à 8 gestes.

## Rapport du banc (≤ 10 lignes)

1. Ce qui a été exécuté. 2. Appareil (émulateur et image, ou S21+) et SHA. 3. Défauts réellement observés. Si tout passe, le rapport s'arrête là ; aucun test ajouté pour justifier le temps passé.

## Premier jalon

Faire tourner le `main` actuel sur l'émulateur installé : construction, installation, ouverture, parcours de référence de la boucle sportive. Prouve que la chaîne PC → Gradle → émulateur → application fonctionne. Puis le même `main` sur le S21+ (installation, ouverture, une séance courte).
