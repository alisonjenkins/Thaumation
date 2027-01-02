package thaumation.client;

import java.util.Map;
import java.util.WeakHashMap;
import thaumation.ClientConfig;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.calling.CallingPayload;
import thaumation.storage.StormState;

/** How a storm turns and how dark it is, which changes slowly with what has become of it. */
final class Mood {
    private static final Map<EddyHeartBlockEntity, Mood> MOODS = new WeakHashMap<>();

    private static final float SLEEPING = 0.22F;
    private static final float LISTENING = 0.03F;
    private static final float CALLED = 0.6F;
    private static final float DIM = 0.55F;
    /** Shares of the way gone in a second. */
    private static final float EASE = 1.2F;
    private static final float HUSH = 4;
    private static final float LEAN = 0.05F;
    private static final float LEAN_MORE = 0.015F;
    private static final float MOST_LEAN = 0.1F;

    private double clock;
    private double turned;
    private float speed;
    private float deep;
    private float light;
    private float lean;

    private Mood(EddyHeartBlockEntity storm, double clock) {
        this.clock = clock;
        turned = clock;
        speed = speed(storm);
        deep = deep(storm);
        light = light(storm);
        lean = lean(storm);
    }

    static Mood of(EddyHeartBlockEntity storm) {
        double clock = Storms.clock();
        Mood mood = MOODS.computeIfAbsent(storm, s -> new Mood(s, clock));
        mood.advance(storm, clock);
        return mood;
    }

    private void advance(EddyHeartBlockEntity storm, double now) {
        double passed = Math.max(0, now - clock);
        clock = now;
        float ease = 1 - (float) Math.exp(-passed * EASE);
        boolean waiting = storm.state().phase() == StormState.Phase.WAITING;
        speed += (speed(storm) - speed) * (waiting ? 1 - (float) Math.exp(-passed * HUSH) : ease);
        deep += (deep(storm) - deep) * ease;
        light += (light(storm) - light) * ease;
        lean += (lean(storm) - lean) * ease;
        turned += passed * speed;
    }

    private static float speed(EddyHeartBlockEntity storm) {
        CallingPayload calling = storm.sight().now();
        if (calling != null) {
            return CALLED + calling.progress();
        }
        return switch (storm.state().phase()) {
            case AWAKE -> 1;
            case ASLEEP -> SLEEPING;
            case WAITING -> LISTENING;
        };
    }

    private static float deep(EddyHeartBlockEntity storm) {
        return storm.state().gyre() ? 1 : 0;
    }

    private static float light(EddyHeartBlockEntity storm) {
        return storm.state().phase() == StormState.Phase.ASLEEP && storm.sight().now() == null ? DIM : 1;
    }

    private static float lean(EddyHeartBlockEntity storm) {
        return storm.lopsided() == 0 || ClientConfig.REDUCED_EFFECTS.get() ? 0 : Math.min(MOST_LEAN, LEAN + LEAN_MORE * (storm.lopsided() - 1));
    }

    /** Seconds that the storm has turned, at the pace of one that is awake. */
    double turned() {
        return turned;
    }

    /** From 0 for an Eddy to 1 for a Gyre. */
    float deep() {
        return deep;
    }

    float light() {
        return light;
    }

    /** How far it wobbles for each block of height. */
    float lean() {
        return lean;
    }
}
