import com.programmesport.GeoPoint
import com.programmesport.regional.*
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions

fun main() {
    val root=Files.createTempDirectory("SYNTHETIC-delete-io-").toFile()
    val store=RegionalMapStore(root)
    val card=RegionalAtlas.Card("synthetic-delete-io","SYNTHETIC",6.96,45.79,6.99,45.82,
        "ODbL-1.0","SYNTHETIC OpenStreetMap attribution","2026-10-15T00:00:00Z","Synthetic deletion probe")
    val bytes=RegionalAtlas.build(card,listOf(RegionalAtlas.Line("roads","residential","SYNTHETIC",
        listOf(GeoPoint(45.800,6.970),GeoPoint(45.801,6.972)))),emptyList(),14..14)
    store.publish(bytes,card)
    val dir=File(root,card.slug)
    val old=Files.getPosixFilePermissions(dir.toPath())
    try {
        check(store.presence(card.slug)==RegionalMapStore.Presence.READY)
        Files.setPosixFilePermissions(dir.toPath(),PosixFilePermissions.fromString("r-xr-x---"))
        var thrown:Throwable?=null
        try {store.delete(card.slug)} catch(t:Throwable) {thrown=t}
        val remaining=dir.listFiles().orEmpty().count {it.isFile}
        val presence=store.presence(card.slug)
        println("readOnlyDirectory deleteThrew=${thrown?.javaClass?.simpleName} remainingFiles=$remaining presence=$presence")
        check(thrown==null && remaining>=2 && presence==RegionalMapStore.Presence.READY) {"Baseline silent failure not reproduced"}
    } finally {Files.setPosixFilePermissions(dir.toPath(),old)}
    val obstruction=File(dir,"unexpected-nonempty-directory").apply {mkdir()}
    File(obstruction,"synthetic-only.txt").writeText("SYNTHETIC")
    try {
        var thrown:Throwable?=null
        try {store.delete(card.slug)} catch(t:Throwable) {thrown=t}
        println("nonemptyChild deleteThrew=${thrown?.javaClass?.simpleName} directoryRemains=${dir.exists()} obstructionRemains=${obstruction.exists()} presence=${store.presence(card.slug)}")
        check(thrown==null && dir.exists() && obstruction.exists()) {"Baseline partial failure not reproduced"}
    } finally {root.deleteRecursively()}
}
