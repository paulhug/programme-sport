/** Diagnostic autonome, jamais un substitut à JUnit : conserve l'échec de chaque phase. */
public class NotificationOrderProbe {
    public static void main(String[] args) throws Exception {
        Class<?> tests = Class.forName("com.programmesport.OutingNotificationTest");
        java.lang.reflect.Method method = tests.getDeclaredMethod("buildingTheCardDoesNotGrowWithALongTrace");
        boolean failed = false;
        for (String phase : new String[]{"premier_appel", "meme_JVM_apres_premier_appel"}) {
            System.out.println("PHASE=" + phase);
            try {
                method.invoke(tests.getConstructor().newInstance());
                System.out.println("ASSERTION=REUSSIE");
            } catch (java.lang.reflect.InvocationTargetException e) {
                failed = true;
                System.out.println("ASSERTION=ECHEC " + e.getCause().getClass().getSimpleName());
            }
        }
        if (failed) System.exit(1);
    }
}
