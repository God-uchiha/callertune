import com.callertune.app.Numbers;
import com.callertune.app.NameCompare;

/** Runs without Android. Compile and run with tools/run-tests.sh. Exits 1 if any check fails. */
public class PureJavaTests {
    static int failed = 0;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok) failed++;
    }

    public static void main(String[] args) {
        check("digits strips spaces and dashes", "919876543210".equals(Numbers.digits("+91 98765-43210")));
        check("same: country code vs local", Numbers.same("+91 98765 43210", "098765 43210"));
        check("same: different numbers differ", !Numbers.same("+91 98765 43210", "+91 98765 43211"));
        check("same: empty never matches", !Numbers.same("", ""));
        check("same: null never matches", !Numbers.same(null, "98765 43210"));
        check("1.0.9 < 1.0.10", NameCompare.compareNames("1.0.9", "1.0.10") < 0);
        check("1.0 == 1.0.0", NameCompare.compareNames("1.0", "1.0.0") == 0);
        check("2.0 > 1.9.9", NameCompare.compareNames("2.0", "1.9.9") > 0);
        System.out.println(failed == 0 ? "ALL PASSED" : failed + " FAILED");
        System.exit(failed == 0 ? 0 : 1);
    }
}