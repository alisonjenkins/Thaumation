package thaumation.lunar;

import dan200.computercraft.api.lua.IComputerSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import thaumation.Lore;
import thaumation.block.EddyHeartBlockEntity;

/** A mind, as a storm knows it. Everything is looked up anew for every question, as any of it can be gone by the next. */
final class Speaker {
    private final IComputerSystem computer;

    Speaker(IComputerSystem computer) {
        this.computer = computer;
    }

    int number() {
        return computer.getID();
    }

    ServerLevel level() {
        return computer.getLevel();
    }

    BlockPos place() {
        return computer.getPosition();
    }

    Introduction introduction() throws Refusal {
        Introduction found = Introductions.of(level().getServer()).get(level().getServer(), number());
        if (found == null) {
            throw new Refusal("nobody has introduced this mind to a storm");
        }
        return found;
    }

    Introduction knowing(Lore lore, String what) throws Refusal {
        Introduction found = introduction();
        if (!found.knows(lore)) {
            throw new Refusal("whoever introduced this mind has not learned " + what);
        }
        return found;
    }

    EddyHeartBlockEntity storm() throws Refusal {
        Introduction found = knowing(Lore.STREAMS, "how streams work");
        BlockPos at = found.heart().pos();
        if (found.heart().dimension() != level().dimension()) {
            throw new Refusal("the storm is in another world");
        }
        if (!level().isLoaded(at)) {
            throw new Refusal("the storm is too far away to hear");
        }
        if (!(level().getBlockEntity(at) instanceof EddyHeartBlockEntity heart) || !heart.is(found.storm())) {
            throw new Refusal("the storm is gone");
        }
        if (!heart.awake()) {
            throw new Refusal("the storm is asleep");
        }
        if (!at.closerThan(place(), heart.streamReach() + 0.01)) {
            throw new Refusal("too far from the storm");
        }
        return heart;
    }
}
