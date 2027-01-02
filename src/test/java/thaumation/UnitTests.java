package thaumation;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Objects;
import thaumation.block.BalanceTest;
import thaumation.calling.PullsTest;
import thaumation.making.JobsTest;
import thaumation.making.PlannerTest;
import thaumation.storage.VaultTest;
import thaumation.stream.TrafficTest;
import thaumation.stream.WebTest;

/** Runs every public static method of the test classes. Needs no game and no test library. */
public final class UnitTests {
    private static final List<Class<?>> TESTS = List.of(VaultTest.class, WebTest.class, TrafficTest.class, PullsTest.class, BalanceTest.class,
            PlannerTest.class, JobsTest.class, ComputerCraftVersionTest.class);

    public static void main(String[] args) throws IllegalAccessException {
        int ran = 0;
        int failed = 0;
        for (Class<?> c : TESTS) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getParameterCount() != 0 || !java.lang.reflect.Modifier.isPublic(m.getModifiers())) {
                    continue;
                }
                ran++;
                try {
                    m.invoke(null);
                } catch (InvocationTargetException e) {
                    failed++;
                    System.out.println("FAIL " + c.getSimpleName() + "." + m.getName());
                    e.getCause().printStackTrace(System.out);
                }
            }
        }
        System.out.println(ran + " unit tests, " + failed + " failed");
        if (failed > 0 || ran == 0) {
            System.exit(1);
        }
    }

    public static void equal(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError("expected " + expected + " but got " + actual);
        }
    }

    public static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError(what);
        }
    }
}
