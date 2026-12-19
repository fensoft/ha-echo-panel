import com.fensoft.echopanel.LanguagePolicy;
public final class LanguagePolicyTest {
 public static void main(String[] args) {
  check("fr", LanguagePolicy.resolve("system", "fr"));
  check("en", LanguagePolicy.resolve("system", "de"));
  check("en", LanguagePolicy.resolve("en", "fr"));
  check("fr", LanguagePolicy.resolve("fr", "en"));
  check("en", LanguagePolicy.resolve(null, null));
  check("fr", LanguagePolicy.resolve("invalid", "fr"));
  if(LanguagePolicy.valid("de") || LanguagePolicy.valid(null)) throw new AssertionError("Invalid setting accepted");
  if(!LanguagePolicy.valid("system") || !LanguagePolicy.valid("fr") || !LanguagePolicy.valid("en")) throw new AssertionError("Valid setting rejected");
  System.out.println("PASS: language override, automatic fallback and setting validation");
 }
 private static void check(String want,String got){if(!want.equals(got))throw new AssertionError(want+" != "+got);}
}
