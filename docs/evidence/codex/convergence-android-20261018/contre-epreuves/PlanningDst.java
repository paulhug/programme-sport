import java.time.*;
/** Reproduction du calcul des lignes occurrence/slotStartAt ; ne lance pas SportPlanner. */
class PlanningDst {
    public static void main(String[] args) {
        ZoneId zone = ZoneId.of("Europe/Paris");
        for (String date : new String[]{"2026-10-25", "2027-03-28"}) {
            LocalDate day = LocalDate.parse(date);
            long midnight = day.atStartOfDay(zone).toInstant().toEpochMilli();
            long obtained = midnight + 18 * 60 * 60_000L; // formule SportPlanner actuelle
            long expected = day.atTime(18, 0).atZone(zone).toInstant().toEpochMilli();
            if (obtained == expected) throw new AssertionError("Le scénario ne reproduit pas l'écart attendu");
            System.out.println(date + " attendu=18:00 obtenu=" + Instant.ofEpochMilli(obtained).atZone(zone).toLocalTime());
        }
    }
}
