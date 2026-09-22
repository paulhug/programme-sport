package com.programmesport.adaptive

import androidx.room.Room
import com.programmesport.HealthGateway
import com.programmesport.LocalDatabase
import org.junit.rules.ExternalResource

/**
 * JVM UI tests use Room without Android-native SQLCipher. Production encryption is tested on
 * Android.
 */
open class TestSportApplication : SportApplication() {
    override fun createDatabase(): LocalDatabase =
        Room.inMemoryDatabaseBuilder(this, LocalDatabase::class.java).build()

    /**
     * La source de santé posée par [InstalledHealthGateway], ou la vraie source Android.
     *
     * Le premier jet passait par une sous-classe d'application nommée dans `@Config`. Elle
     * n'a jamais été installée : les onze parcours du Centre de synchronisation tournaient
     * sur le fournisseur réel, qui répond « indisponible » sous Robolectric quel que soit
     * l'état scripté — trois tours de CI à lire des échecs qui décrivaient autre chose que
     * leur cause. Une seule application de test, dont le point d'entrée est une variable,
     * supprime la question.
     */
    override fun createHealthGateway(): HealthGateway = installedHealthGateway ?: super.createHealthGateway()

    companion object {
        @Volatile var installedHealthGateway: HealthGateway? = null
    }
}

/**
 * Pose une source de santé scriptée **avant** le lancement de l'activité, et la retire après.
 *
 * L'ordre est la raison d'être de cette règle. Robolectric construit l'application avant que
 * les règles JUnit ne tournent, mais [SportApplication.createHealthGateway] n'est résolu
 * qu'au premier usage — c'est-à-dire au lancement de l'activité, donc dans la règle Compose.
 * Une règle placée **en amont** de celle-ci arrive donc à temps, et un `@Before` non :
 *
 * ```
 * @get:Rule val rules: RuleChain =
 *     RuleChain.outerRule(InstalledHealthGateway(ScriptedHealthGateway)).around(compose)
 * ```
 *
 * Le retrait en fin de test n'est pas une politesse : le bac à sable Robolectric est partagé
 * entre les classes d'une même exécution, et un réglage laissé derrière soi a coûté six tours
 * de CI au cycle 0.38.
 */
class InstalledHealthGateway(private val gateway: HealthGateway) : ExternalResource() {
    override fun before() {
        TestSportApplication.installedHealthGateway = gateway
    }

    override fun after() {
        TestSportApplication.installedHealthGateway = null
    }
}
