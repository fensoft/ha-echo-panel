import com.fensoft.echopanel.Catalog;
import java.util.Locale;

public final class CatalogTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        check(Catalog.matches("", "Calculator"), "Empty search must include all apps");
        check(Catalog.matches("  CALC ", "Calculator", "com.example.calc"), "Trimmed case-insensitive search");
        check(Catalog.matches("hiddenactivity", "Settings", "com.example.HiddenActivity"), "Activity class search");
        check(!Catalog.matches("camera", "Calculator", null), "Unrelated and null fields");
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(new Locale("tr", "TR"));
            check(Catalog.matches("input", "INPUT"), "Search must be locale independent");
        } finally { Locale.setDefault(previous); }
        check("Application désactivée".equals(Catalog.restriction(false, true, true, true)), "Disabled app must block launch");
        check("Activité désactivée".equals(Catalog.restriction(true, false, true, true)), "Disabled component must block launch");
        check("Activité privée".equals(Catalog.restriction(true, true, false, true)), "Activité privée must block launch");
        check("Autorisation requise".equals(Catalog.restriction(true, true, true, false)), "Permission denial must block launch");
        check("".equals(Catalog.restriction(true, true, true, true)), "Public enabled activity can launch");
        System.out.println("PASS: catalog search and launch restrictions (10 checks)");
    }
}
