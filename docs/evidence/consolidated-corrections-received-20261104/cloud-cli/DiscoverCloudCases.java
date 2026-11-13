import org.junit.runner.Description;
import org.junit.runner.Request;
import java.util.ArrayList;
import java.util.Collections;
public final class DiscoverCloudCases {
    private static void leaves(Description d, ArrayList<String> out) {
        if (d.isTest()) out.add(d.getClassName() + "#" + d.getMethodName());
        else for (Description child : d.getChildren()) leaves(child, out);
    }
    public static void main(String[] args) throws Exception {
        ArrayList<String> found = new ArrayList<>();
        leaves(Request.aClass(Class.forName("com.programmesport.adaptive.CloudReceptionContractTest")).getRunner().getDescription(), found);
        Collections.sort(found);
        for (String id : found) System.out.println(id);
    }
}
