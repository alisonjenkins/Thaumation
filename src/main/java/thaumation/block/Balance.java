package thaumation.block;

import java.util.List;

/** How evenly the full Moorings stand around a Heart. */
public final class Balance {
    /** Two stand opposite when the corner between them, seen from the Heart, is no narrower than 150 degrees. */
    private static final double OPPOSITE = Math.cos(Math.toRadians(150));

    /** Where a Mooring stands, seen from the Heart. */
    public record Side(int x, int z) {
    }

    private Balance() {
    }

    /** How many have no partner on the other side, when as many as possible have one. One right above or below needs none. */
    public static int lone(List<Side> sides) {
        List<Side> beside = sides.stream().filter(side -> side.x != 0 || side.z != 0).toList();
        return beside.size() - 2 * pairs(beside, 0);
    }

    private static int pairs(List<Side> sides, int paired) {
        int first = Integer.numberOfTrailingZeros(~paired);
        if (first >= sides.size()) {
            return 0;
        }
        int most = pairs(sides, paired | 1 << first);
        for (int other = first + 1; other < sides.size(); other++) {
            if ((paired & 1 << other) == 0 && opposite(sides.get(first), sides.get(other))) {
                most = Math.max(most, 1 + pairs(sides, paired | 1 << first | 1 << other));
            }
        }
        return most;
    }

    private static boolean opposite(Side a, Side b) {
        double cosine = ((double) a.x * b.x + (double) a.z * b.z) / (Math.hypot(a.x, a.z) * Math.hypot(b.x, b.z));
        return cosine <= OPPOSITE + 1e-9;
    }
}
