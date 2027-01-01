package thaumation.client;

import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import thaumation.Config;
import thaumation.engine.EngineState;
import thaumation.engine.EssentiaEngineBlockEntity;

/**
 * Where one Engine's parts are. It moves once for each frame, however often the Engine is drawn in it: a headset draws
 * two eyes, and shader packs draw shadows.
 */
final class EngineMotion {
    static final int ARMS = 6;
    static final int HOOPS = 3;
    /** Springs stay steady in steps of this length. */
    private static final float SPRING_STEP = 1 / 60F;
    private static final float FOLD_SECONDS = 0.55F;
    private static final float CRUMB_SECONDS = 0.15F;
    private static final int SPARKS = 12;
    private static final Map<EssentiaEngineBlockEntity, EngineMotion> ALL = new WeakHashMap<>();

    final float[][] arms = new float[ARMS][];
    private final float[][] speeds = new float[ARMS][5];
    /** Radius, height, tilt, second tilt, turn and tumble. */
    final float[][] hoops = new float[HOOPS][6];
    final float[] orbColour = new float[3];
    float orbHeight = EngineShape.FOLDED.orbHeight;
    float orbSize = EngineShape.FOLDED.orbSize;
    float orbTurn;
    float spikes;
    float ripples;
    float itemHeight = EngineShape.FOLDED.itemHeight;
    /** How lively it is: 1 at work. */
    float speed = 0.12F;
    float table;
    float runes;
    float wheels;
    float governor;
    float jars;
    float time;
    float work;
    boolean holds;
    private EngineShape shape = EngineShape.FOLDED;
    private float fold;
    private float spin;
    private long moved = -1;
    private int done = -1;
    /** Goes from 1 to 0 after something was made. */
    float made;
    /** What a single thing was last made into. */
    ItemStack out = ItemStack.EMPTY;
    private ItemStack coming = ItemStack.EMPTY;
    private float crumbs;

    private EngineMotion(EssentiaEngineBlockEntity engine) {
        shape = EngineShape.of(engine.aspect());
        for (int i = 0; i < ARMS; i++) {
            arms[i] = shape.arm(i).clone();
        }
        for (int i = 0; i < HOOPS; i++) {
            System.arraycopy(shape.hoops[i], 0, hoops[i], 0, 4);
        }
        orbHeight = shape.orbHeight;
        orbSize = shape.orbSize;
        spikes = shape.spikes;
        ripples = shape.ripples;
        itemHeight = shape.itemHeight;
        int colour = colour(engine);
        for (int i = 0; i < 3; i++) {
            orbColour[i] = (colour >> (16 - 8 * i) & 0xFF) / 255F;
        }
    }

    static void forget() {
        ALL.clear();
    }

    static EngineMotion of(EssentiaEngineBlockEntity engine) {
        EngineMotion motion = ALL.computeIfAbsent(engine, EngineMotion::new);
        if (motion.moved != Frames.number) {
            // One that was out of sight goes on from where it was.
            motion.moved = Frames.number;
            motion.move(engine, Frames.seconds);
        }
        return motion;
    }

    private static int colour(EssentiaEngineBlockEntity engine) {
        EngineShape shape = EngineShape.of(engine.aspect());
        return engine.aspect() == null || shape != EngineShape.FOLDED ? shape.colour : engine.aspect().value().color();
    }

    private void move(EssentiaEngineBlockEntity engine, float dt) {
        EngineShape wanted = EngineShape.of(engine.aspect());
        if (wanted != shape) {
            shape = wanted;
            fold = FOLD_SECONDS;
        }
        if (done >= 0 && engine.done() != done) {
            made = 1;
            if (engine.engineWork().single()) {
                out = coming;
                crumbs(engine, out, SPARKS);
            }
        }
        coming = engine.result();
        done = engine.done();
        made = Math.max(0, made - dt * 1.6F);
        holds = engine.aspect() != null;
        boolean runs = engine.state() == EngineState.WORKING;
        fold = Math.max(0, fold - dt);
        boolean folded = fold > 0;
        time += dt;
        crumbs += runs && engine.engineWork().single() ? dt : 0;
        if (crumbs > CRUMB_SECONDS) {
            crumbs = 0;
            crumbs(engine, engine.input(), 1);
        }
        speed = near(speed, runs ? 1 : holds ? 0.22F : 0.12F, dt * 2.4F);
        work += dt * speed * 2.6F;
        for (float left = dt; left > 1e-5F; left -= SPRING_STEP) {
            spring(Math.min(left, SPRING_STEP), folded, runs);
        }

        float ease = dt * 3.2F;
        spin = near(spin, folded ? 0 : shape.spin * speed, dt * 2);
        table = turn(table + spin * dt);
        for (int i = 0; i < HOOPS; i++) {
            float[] now = hoops[i];
            float[] to = shape.hoops[i];
            now[0] = near(now[0], folded ? 0.3F : to[0], ease);
            now[1] = near(now[1], folded ? 1.5F : to[1], ease);
            now[2] = near(now[2], to[2], ease);
            now[3] = near(now[3], to[3], ease);
            boolean level = to[2] == 90;
            now[4] = turn(now[4] + dt * to[4] * speed * (level ? 1 : 0.5F));
            now[5] = level ? near(now[5], Math.round(now[5] / Mth.PI) * Mth.PI, ease) : turn(now[5] + dt * to[4] * speed);
        }
        int colour = colour(engine);
        for (int i = 0; i < 3; i++) {
            orbColour[i] = near(orbColour[i], (colour >> (16 - 8 * i) & 0xFF) / 255F, ease);
        }
        orbHeight = near(orbHeight, folded ? 1.5F : shape.orbHeight, ease);
        orbSize = near(orbSize, folded ? 0.17F : shape.orbSize, ease);
        spikes = near(spikes, folded ? 0 : shape.spikes, ease);
        ripples = near(ripples, folded ? 0 : shape.ripples, ease);
        itemHeight = near(itemHeight, shape.itemHeight, ease);
        orbTurn = turn(orbTurn + dt * speed);
        runes = (runes + dt * speed * 0.024F) % 1;
        wheels = turn(wheels + dt * speed * 1.6F);
        governor = turn(governor + dt * (1 + speed * 7));
        jars = near(jars, Math.min(1, (float) engine.amount() / Math.max(1, Config.ENGINE_ESSENTIA.get())), dt * 2);
    }

    private void spring(float dt, boolean folded, boolean runs) {
        float stiff = folded ? 150 : 78;
        float damping = folded ? 22 : 13.5F;
        float[] add = new float[5];
        for (int i = 0; i < ARMS; i++) {
            Arrays.fill(add, 0);
            if (folded || shape == EngineShape.FOLDED) {
                add[3] = (float) Math.pow(Math.max(0, Math.sin(time * Mth.PI)), 14) * 4;
            } else {
                shape.beat(work + i * Mth.TWO_PI / ARMS, work, i, runs ? 1 : 0.15F, add);
            }
            float[] to = (folded ? EngineShape.FOLDED : shape).arm(i);
            for (int q = 0; q < 5; q++) {
                speeds[i][q] += ((to[q] + add[q] - arms[i][q]) * stiff * (1 - 0.05F * i) - speeds[i][q] * damping) * dt;
                arms[i][q] += speeds[i][q] * dt;
            }
        }
    }

    /** Chips fly from what is ground or cut, and drops from what is washed. */
    private void crumbs(EssentiaEngineBlockEntity engine, ItemStack stack, int count) {
        Level level = engine.getLevel();
        if (level == null || stack.isEmpty()) {
            return;
        }
        ParticleOptions crumb = shape == EngineShape.AQUA ? ParticleTypes.SPLASH : new ItemParticleOption(ParticleTypes.ITEM, stack);
        BlockPos pos = engine.getBlockPos();
        for (int i = 0; i < count; i++) {
            float angle = level.random.nextFloat() * Mth.TWO_PI;
            float push = 0.04F + 0.05F * level.random.nextFloat();
            level.addParticle(crumb, pos.getX() + 1 + 0.15 * Mth.cos(angle), pos.getY() + itemHeight, pos.getZ() + 1 + 0.15 * Mth.sin(angle),
                    push * Mth.cos(angle), 0.08, push * Mth.sin(angle));
        }
    }

    private static float near(float from, float to, float share) {
        return from + (to - from) * Math.min(1, share);
    }

    private static float turn(float angle) {
        return angle % Mth.TWO_PI;
    }
}
