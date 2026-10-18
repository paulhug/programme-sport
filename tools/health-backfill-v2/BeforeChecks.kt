package com.programmesport.experience.health
import java.time.*
fun main() {
 val zone=ZoneId.of("Europe/Paris");val today=LocalDate.parse("2026-10-19");val from=today.minusDays(2);val end=today.plusDays(1)
 val confirmed=HealthSync.confirmBackfillPending(HealthSync.markBackfillPending(BackfillCursor(),from,end),from,end)
 val later=HealthSync.planBackfill(today,Instant.parse("2026-10-19T07:00:00Z"),today,zone,confirmed,from,true,null)
 check(later.request==null);println("AVANT 1 : à 16 h, la fenêtre récente confirmée à 9 h n'est plus proposée.")
 val old=BackfillCursor(confirmedFrom=LocalDate.parse("2026-01-01"),confirmedUntilExclusive=LocalDate.parse("2026-02-01"))
 val absence=HealthSync.planBackfill(today,null,null,zone,old,old.confirmedFrom!!,true,null)
 check(absence.cursor.confirmedFrom==null);println("AVANT 2 : l'ancienne couverture disjointe disparaît du curseur.")
 val pending=BackfillCursor(pendingFrom=LocalDate.parse("2026-08-01"),pendingUntilExclusive=LocalDate.parse("2026-08-29"))
 check(HealthSync.planBackfill(today,null,null,zone,pending,LocalDate.parse("2026-01-01"),true,null).kind==BackfillKind.RETRY)
 println("AVANT 3 : une ancienne attente passe avant les derniers jours.")
 check(HealthSync.confirmBackfillPending(pending,LocalDate.parse("2024-01-01"),end)==pending)
 println("AVANT 4 : la confirmation existante ne sait pas inscrire plusieurs années.")
}
