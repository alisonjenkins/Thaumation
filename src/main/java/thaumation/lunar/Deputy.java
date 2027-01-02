package thaumation.lunar;

import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Stands in for the golem's owner, so that whoever protects land or listens for broken blocks is asked as for the owner. */
final class Deputy extends FakePlayer {
    private static final GameProfile NOBODY = new GameProfile(UUID.fromString("7a0c9c5e-3c0b-4b53-9b53-5b1f0c8f6a11"), "[Lunar Mind]");

    final GolemWork work;

    private Deputy(ServerLevel level, GameProfile profile, GolemWork work) {
        super(level, profile);
        this.work = work;
        // A world may start its players in another mode, and this one never joins it.
        gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
    }

    static Deputy of(ServerLevel level, UUID owner, GolemWork work) {
        return new Deputy(level, owner == null ? NOBODY
                : Optional.ofNullable(level.getServer().getProfileCache()).flatMap(known -> known.get(owner))
                        .orElseGet(() -> new GameProfile(owner, NOBODY.getName())), work);
    }

    void stand(Mob body, Direction towards, Direction facing) {
        float pitch = towards == Direction.DOWN ? 90 : towards == Direction.UP ? -90 : 0;
        moveTo(body.getX(), body.getY(), body.getZ(), facing.toYRot(), pitch);
        setYHeadRot(facing.toYRot());
    }
}
