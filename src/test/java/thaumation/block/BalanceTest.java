package thaumation.block;

import static thaumation.UnitTests.equal;

import java.util.ArrayList;
import java.util.List;
import thaumation.block.Balance.Side;

public final class BalanceTest {
    private static int lone(int... xz) {
        List<Side> sides = new ArrayList<>();
        for (int i = 0; i < xz.length; i += 2) {
            sides.add(new Side(xz[i], xz[i + 1]));
        }
        return Balance.lone(sides);
    }

    public static void onlyAPartnerAcrossTheHeartSteadies() {
        equal(0, lone());
        equal(1, lone(3, 0));
        equal(0, lone(3, 0, -5, 0));
        equal(0, lone(4, 1, -4, 1));
        equal(2, lone(3, 0, 0, 3));
        equal(2, lone(3, 0, 5, 0));
        equal(1, lone(3, 0, -3, 0, 4, 0));
    }

    public static void oneAboveTheHeartPullsToNoSide() {
        equal(0, lone(0, 0));
        equal(1, lone(0, 0, 3, 0));
    }

    /** The first could take the partner that the second needs. */
    public static void asManyAsPossibleFindAPartner() {
        equal(0, lone(10, 0, -10, 4, 10, -4, -10, -1));
        equal(0, lone(10, 4, -10, 0, 10, 0, -10, -9));
    }
}
