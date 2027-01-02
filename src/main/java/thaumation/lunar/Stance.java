package thaumation.lunar;

import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.GolemTrait;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.minecraft.resources.ResourceLocation;

/**
 * Where a commanded golem stands and looks. It walks by its own legs and is stopped by what would stop them, but not by
 * finding paths: a program wants the next block, not a way around.
 */
final class Stance {
    private static final Supplier<GolemTrait> FLYER = trait("flyer");
    /** Blocks in a tick for each point of speed, which makes a step take about as long as a turtle's. */
    private static final double PACE = 0.5;
    private static final double THERE = 0.02;
    private static final float TURN_DEGREES = 15;
    /** How long a walker stays up over the hole that it has dug under itself, so that a program can fill it again. */
    private static final int TEETER_TICKS = 100;
    /** A floor this far above or below the feet is a step and not a wall or a drop. */
    private static final double STEP = 0.6;
    private static final double SKIN = 1e-3;
    private static final double STRAYED_SQUARED = 1;

    private final IGolemAPI golem;
    private final Mob body;
    private Vec3 from = Vec3.ZERO;
    private Vec3 spot = Vec3.ZERO;
    private Direction facing = Direction.NORTH;
    private boolean teeters;
    private final Patience teeter = new Patience(TEETER_TICKS);
    private double perch;
    private boolean taken;

    Stance(IGolemAPI golem, Mob body) {
        this.golem = golem;
        this.body = body;
    }

    static Supplier<GolemTrait> trait(String name) {
        return DeferredHolder.create(GolemTrait.REGISTRY_KEY, ResourceLocation.fromNamespaceAndPath("thaumaturge", name));
    }

    void take() {
        body.getNavigation().stop();
        // Lets go of wherever the last goal was steering to.
        body.getMoveControl().setWantedPosition(body.getX(), body.getY(), body.getZ(), 0);
        settle();
        facing = Direction.fromYRot(body.getYRot());
        taken = true;
    }

    void leave() {
        taken = false;
        teeters = false;
    }

    /** Makes the middle of the block that it is in the place to stay. */
    void settle() {
        spot = Vec3.atBottomCenterOf(cell());
        from = spot;
    }

    /** The block that the golem's body is in. Floors may be lower than a whole block. */
    BlockPos cell() {
        return BlockPos.containing(body.getX(), body.getY() + 0.5, body.getZ());
    }

    Direction facing() {
        return taken ? facing : Direction.fromYRot(body.getYRot());
    }

    void turn(boolean right) {
        facing = right ? facing.getClockWise() : facing.getCounterClockWise();
    }

    boolean isTurned() {
        return Math.abs(Mth.wrapDegrees(facing.toYRot() - body.getYRot())) < TURN_DEGREES;
    }

    void face() {
        float turned = Mth.approachDegrees(body.getYRot(), facing.toYRot(), TURN_DEGREES);
        body.setYRot(turned);
        body.setYBodyRot(turned);
        body.setYHeadRot(turned);
    }

    private boolean flies() {
        return golem.properties().hasTrait(FLYER.get());
    }

    /** Returns why the golem cannot go that way, or null when it is on its way. */
    String setOut(Way way) {
        Direction direction = way.from(facing);
        if (direction.getAxis().isVertical() && !flies()) {
            return "Only a golem that flies can go " + (way == Way.UP ? "up" : "down");
        }
        BlockPos next = cell().relative(direction);
        if (!((ServerLevel) body.level()).isPositionEntityTicking(next)) {
            return "The land there is not loaded";
        }
        Vec3 to = Vec3.atBottomCenterOf(next);
        if (!flies()) {
            double floor = floor(to);
            if (Double.isNaN(floor)) {
                return "There is no floor to walk on";
            }
            to = new Vec3(to.x, floor, to.z);
        }
        if (!body.level().noCollision(body, at(to))) {
            return "Something is in the way";
        }
        from = body.position();
        spot = to;
        return null;
    }

    private AABB at(Vec3 feet) {
        return body.getDimensions(body.getPose()).makeBoundingBox(feet).deflate(SKIN);
    }

    /** How high the floor is there, or not a number when there is none that the golem could step onto. */
    private double floor(Vec3 to) {
        double feet = body.getY();
        AABB box = at(new Vec3(to.x, feet, to.z));
        AABB steps = new AABB(box.minX, feet - STEP, box.minZ, box.maxX, feet + STEP, box.maxZ);
        double floor = Double.NaN;
        for (VoxelShape shape : body.level().getBlockCollisions(body, steps)) {
            double top = shape.max(Direction.Axis.Y);
            if (top <= feet + STEP && !(top <= floor)) {
                floor = top;
            }
        }
        // A wall with nothing to stand on below it is still a wall.
        return Double.isNaN(floor) && !body.level().noCollision(body, box) ? feet : floor;
    }

    /** Takes the next bit of the way. Returns true at the end of it. */
    boolean walk() {
        Vec3 left = spot.subtract(body.position());
        if (!flies()) {
            left = new Vec3(left.x, 0, left.z);
        }
        if (left.lengthSqr() < THERE * THERE) {
            body.setPos(spot.x, flies() ? spot.y : body.getY(), spot.z);
            teeters = false;
            stop();
            return true;
        }
        push(left, body.getAttributeValue(Attributes.MOVEMENT_SPEED) * PACE);
        return false;
    }

    /** Goes back to where the step began, so that the golem is never left between two blocks. */
    void giveUp() {
        if (body.level().noCollision(body, at(from))) {
            body.setPos(from);
        }
        stop();
        settle();
    }

    /** Stays where it is, whoever pushes. */
    void hold() {
        Vec3 off = spot.subtract(body.position());
        if (off.horizontalDistanceSqr() > STRAYED_SQUARED || flies() && off.lengthSqr() > STRAYED_SQUARED) {
            settle();
            off = spot.subtract(body.position());
        }
        push(flies() ? off : new Vec3(off.x, 0, off.z), body.getAttributeValue(Attributes.MOVEMENT_SPEED) * PACE);
    }

    private void stop() {
        push(Vec3.ZERO, 0);
    }

    private void push(Vec3 way, double most) {
        Vec3 now = way.length() > most ? way.normalize().scale(most) : way;
        double fall = body.getDeltaMovement().y;
        teeters = teeters && !teeter.runsOut();
        if (teeters) {
            fall = perch - body.getY();
        }
        body.setDeltaMovement(now.x, flies() ? now.y : fall, now.z);
    }

    void teeter() {
        teeters = true;
        teeter.renew();
        perch = body.getY();
    }
}
