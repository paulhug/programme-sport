package com.programmesport.adaptive

import androidx.room.Room
import com.programmesport.HealthAccess
import com.programmesport.HealthAvailability
import com.programmesport.HealthCategory
import com.programmesport.HealthGateway
import com.programmesport.HealthReadResult
import com.programmesport.HealthWindow
import com.programmesport.LocalDatabase
import java.util.concurrent.atomic.AtomicInteger

/**
 * JVM UI tests use Room without Android-native SQLCipher. Production encryption is tested on
 * Android.
 */
open class TestSportApplication : SportApplication() {
    override fun onCreate() {
        // Lifecycle 2.11's process singleton retains the Application across Robolectric cases.
        // Each case supplies a new in-memory journal. Reset the *test* factory, not product data.
        val field=androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory::class.java.getDeclaredField("_instance")
        field.isAccessible=true;field.set(null,null)
        // A real phone always has a boot counter; Robolectric leaves it unset, which reads as an unknown clock
        // origin and refuses every remaining-time calculation. Tests that need another value still set it.
        if (android.provider.Settings.Global.getString(contentResolver, android.provider.Settings.Global.BOOT_COUNT) == null)
            android.provider.Settings.Global.putInt(contentResolver, android.provider.Settings.Global.BOOT_COUNT, 1)
        // The first-visit welcome is passed by default; journeys about it declare FirstVisitWelcomeRule.
        getSharedPreferences(PreferencesFirstUseMemory.PREFERENCES, MODE_PRIVATE).let { preferences ->
            preferences.edit().putStringSet("closed", preferences.getStringSet("closed", emptySet()).orEmpty() +
                com.programmesport.experience.discovery.FirstUse.TODAY_CALIBRATION.id).commit()
        }
        super.onCreate()
    }

    internal lateinit var fixtureJournalDatabase: LocalDatabase
        private set
    override fun createDatabase(): LocalDatabase =
        Room.inMemoryDatabaseBuilder(this, LocalDatabase::class.java).build().also { fixtureJournalDatabase=it }

    /** Toujours [TestHealthGateway] : un relais unique, dont seule la réponse se change. */
    override fun createHealthGateway(): HealthGateway = TestHealthGateway
}

/**
 * La source de santé de toute application de test. **Un relais, pas un remplacement.**
 *
 * ## Pourquoi un relais, et pas une source qu'on installe
 *
 * Deux tentatives ont échoué avant celle-ci, et pour la même raison de fond : elles
 * remplaçaient l'**objet**, donc leur correction dépendait de l'instant où
 * [SportApplication.createHealthGateway] était résolu — un `by lazy` dont le premier lecteur
 * est le lancement de l'activité, c'est-à-dire un moment que le test ne choisit pas.
 *
 *  · Une sous-classe d'application nommée dans `@Config` : jamais installée. Les onze
 *    parcours du Centre de synchronisation ont tourné sur la source réelle, qui répond
 *    « indisponible » sous Robolectric quel que soit l'état joué.
 *  · Une variable posée par une règle placée avant la règle Compose : installée, mais pas vue
 *    partout. Le contrôleur automatique lisait bien la source scriptée — la sonde sans verrou
 *    répondait `AVAILABLE` — pendant que l'importeur de l'écran en lisait une autre.
 *
 * Ici l'objet ne change jamais : [TestSportApplication] le rend toujours, quelle que soit
 * l'heure à laquelle on le lui demande, et c'est **la réponse** qui est une variable, lue au
 * moment de l'appel. Il n'y a donc plus d'instant à attraper, plus de seconde instance
 * possible, et [calls] compte ce que l'application a réellement demandé à sa source — pas ce
 * qu'un objet de test a reçu de son côté.
 *
 * Par défaut : source absente, exactement ce que répondait la source réelle sous Robolectric.
 * Le reste de la suite ne change donc pas de comportement — elle cesse seulement de dépendre
 * d'un vernis Health Connect pour l'obtenir.
 */
object TestHealthGateway : HealthGateway {
    private val absent: suspend () -> HealthAccess = { HealthAccess(HealthAvailability.UNAVAILABLE) }

    /**
     * Ce que la source répond. Nommé autrement que [access] : une propriété et une fonction de
     * même nom compilent, et rendent illisible lequel des deux est lu.
     */
    @Volatile var respond: suspend () -> HealthAccess = absent

    /**
     * Combien de fois l'application a réellement interrogé sa source. C'est ce compteur qui
     * distingue « la source a répondu » de « personne n'a regardé » — sans lui, un verrou de
     * lecture déjà pris et une source absente produisent le même symptôme.
     */
    val calls = AtomicInteger(0)

    fun reset() {
        respond = absent
        calls.set(0)
    }

    override suspend fun access(): HealthAccess {
        // Incrémenté AVANT l'appel : un scénario qui lève une exception a tout de même été
        // consulté, et le test doit pouvoir le constater.
        calls.incrementAndGet()
        return respond.invoke()
    }

    override suspend fun read(categories: Set<HealthCategory>, window: HealthWindow) =
        HealthReadResult(emptyList())

    override suspend fun disconnect() = Unit
}
