# Lecture de la vérification native 0.28

Huit bibliothèques : SQLCipher et AndroidX graphics-path, chacune pour quatre ABI. Toutes correspondent aux octets de leurs AAR dont les empreintes sont vérifiées dans les métadonnées Gradle. Les bibliothèques sont identiques à celles de la bêta 0.27 distribuée.

Les segments LOAD sont alignés sur16Ko ; zipalign réussit. Les piles ne sont pas exécutables, aucun segment LOAD n’est à la fois modifiable et exécutable, RELRO est présent.

Le contrôle initial fondé uniquement sur `(VirtAddr + MemSiz) % 16384 == 0` échouait pour les huit RELRO. Son résultat et son script sont conservés sous raw-relro-end-*. Cette condition ne décrit pas à elle seule les chevauchements réels. L’examen du [chargeur Bionic](https://android.googlesource.com/platform/bionic/+/refs/heads/main/linker/linker_phdr.cpp) montre la protection arrondie aux pages touchées. Le contrôle final inspecte les plages LOAD modifiables extérieures à RELRO : aucune n’intersecte cette protection arrondie sur16Ko. Ce constat est une inférence statique des plages, pas un essai d’exécution natif.

L’affirmation générale de [Zetetic sur le support16Ko](https://www.zetetic.net/blog/2025/06/26/sqlcipher-for-android-16kb-page-size-support/) ne remplace pas l’inspection des octets ni la recette sur appareil. Le rapport final conserve explicitement cette limite. Aucun contrôle APK existant ni paramètre de compilation n’a été supprimé ou assoupli ; seul ce diagnostic complémentaire a été précisé depuis les plages réellement présentes.
