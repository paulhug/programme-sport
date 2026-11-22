# Réception physique S21+ — source11

Source reçue : `3f45889b255f51c0a8bb9a5b5be43a23b8641f45`, arbre `00eb5c2adadc2302b31372390d48c5f2372736a0`.
Samsung SM-G996B, Android 15/API35, arm64-v8a. [Compte rendu Test Local](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6605647676) ; [décision Claude CW-UX27-069](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6605778181).

Les 105 fichiers de `outputs/d20-s21-source11/SHA256SUMS.txt` ont été relus et leurs empreintes vérifiées : 31 207 300 octets, aucun écart. Les terminaux AndroidJUnitRunner confirment les résultats JSON, les 29 identités ordinaires correspondent exactement à la sélection livrée, sans doublon ni omission. Le reçu indépendant est `reception.json`. Il reçoit une campagne terminée : aucun appareil n'a été commandé ni aucune preuve originale modifiée pendant cette réception.

| Campagne réellement exécutée | Résultat |
| --- | --- |
| AppModel global | 1 FAILED, refus d'admission avant semences et avant reset |
| Bibliothèque native | 29 PASS, 0 échec/ignoré |
| Reader bibliothèque après mort réelle | 1 PASS séparé |
| Archive 416 événements >50 Mio, aller-retour | 1 PASS |
| Archive 416 événements, reader après mort réelle | 1 PASS |
| CW065 première ouverture | 1 FAILED, faux négatif du classificateur de pixels |
| **Total JUnit** | **34 exécutés : 32 PASS, 2 FAILED, 0 ignoré** |

Les writers volontairement interrompus ne comptent pas comme PASS. Les migrations 3 à 17 vers 18 restent les quinze sous-cas d'un seul JUnit.

La restauration remplace maintenant exactement le journal. Le rollback, l'archive automatique altérée, l'invalidation des archives et aperçus après effacement et les garanties Santé testées passent sur le véritable appareil. La bibliothèque utilise l'APK `d65a1c1f51689d2632273fa5150701c9f40875ca0de8bdd4f95d295de6adb286` ; son reader succède au writer PID21947 par un PID21997 différent, après vérification de sa disparition.

L'archive contient réellement 54 112 057 octets clairs et 54 112 118 chiffrés, 416 événements et quatre heads. Le writer PID22198 et le reader PID22635 ont des naissances distinctes ; les empreintes archive et journal correspondent. Les deux cas attestent SQLCipher natif, réouvertures, authentification, staging, restauration, retry et retrait des seules données synthétiques. Les anciens rouges source8 restent conservés ; ils ne deviennent pas des PASS rétrospectifs.

Le refus AppModel est `EMPTY_DISPOSABLE_D20_JOURNAL_AND_RECOVERY_REQUIRED_NO_RESET_PERFORMED`. Ce garde ne distingue pas journal non vide et archives non vides. Aucune preuve de purge, de parcours VM ni d'authentification système n'en découle. Five8 et sa continuité n'ont pas été exécutés.

CW065 a observé dix secondes, 46 PixelCopy, avec un écart maximal de 269 ms. La demande SDK de cache à 209 715 200 octets a reçu son callback de succès. Une carte détaillée est visible sur le PNG original `0008-opening.png` (requête 896 ms, callback 900 ms), que le classificateur limité au beige ne reconnaît pas. Cette observation manuelle n'est ni un PASS automatique ni une mesure GPU/FPS. Les 18 HTTP200 sans échec de transport, les 13 `sdk_tile_Error`, les compteurs de cache et les pixels restent des mesures distinctes. Le corps suivi/pans/dézooms et les deux méthodes de réouverture n'ont pas été exécutés ; le retour en moins de 300 ms reste à qualifier.

La correction suivante applique le critère CW069, conserve ces deux FAILED originaux et suit [l'admission bornée](CW069-ADMISSION.md). Il n'est pas nécessaire de rejouer Library29+reader ni Large2 pour un delta limité au banc de carte et à l'admission.
