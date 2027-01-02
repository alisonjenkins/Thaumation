package thaumation;

import static thaumation.UnitTests.equal;

import thaumation.lunar.ComputerCraftVersion;

public final class ComputerCraftVersionTest {
    private ComputerCraftVersionTest() {
    }

    public static void knowsOnlyTheVersionsItWasTriedWith() {
        equal(false, fits("1.122.0"));
        equal(true, fits("1.123.0"));
        equal(true, fits("1.123.4"));
        equal(false, fits("1.124.0"));
        equal(false, fits("1.1230.0"));
    }

    private static boolean fits(String version) {
        return ComputerCraftVersion.fits(version);
    }
}
