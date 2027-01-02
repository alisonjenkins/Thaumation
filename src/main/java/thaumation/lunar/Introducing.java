package thaumation.lunar;

import com.leclowndu93150.thaumaturge.api.casters.FocusCaster;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import thaumation.Lore;
import thaumation.Permission;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.golem.LunarHead;
import thaumation.golem.LunarMemory;
import thaumation.stream.Wand;

/** A wand that has touched a storm touches a mind, and from then on the two can speak. */
final class Introducing {
    private Introducing() {
    }

    static void desk(ServerPlayer player, BlockPos pos, int number) {
        EddyHeartBlockEntity storm = Wand.offered(player, pos);
        if (storm != null && !Permission.mayOpen(player, pos)) {
            Wand.letGo(player);
            say(player, "forbidden");
        } else if (storm != null) {
            introduce(player, pos, number, storm);
        }
    }

    static void golem(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        if (!(event.getItemStack().getItem() instanceof FocusCaster) || player.isShiftKeyDown() || player.isSpectator()
                || !(event.getTarget() instanceof IGolemAPI golem) || !LunarHead.isWornBy(golem)
                || !golem.ownerIdentity().filter(player.getUUID()::equals).isPresent()) {
            return;
        }
        if (player instanceof ServerPlayer server) {
            LunarMemory memory = LunarHead.memory(golem.asEntity());
            BlockPos pos = golem.asEntity().blockPosition();
            EddyHeartBlockEntity storm = memory.isNone() ? null : Wand.offered(server, pos);
            if (storm != null) {
                introduce(server, pos, memory.number(), storm);
            }
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
        event.setCanceled(true);
    }

    private static void introduce(ServerPlayer player, BlockPos pos, int number, EddyHeartBlockEntity storm) {
        Wand.letGo(player);
        if (!Lore.STREAMS.knownTo(player)) {
            say(player, "unlearned");
            return;
        }
        Introductions.of(player.server).put(number, new Introduction(player.getUUID(),
                GlobalPos.of(player.level().dimension(), storm.getBlockPos().immutable()), storm.identity(), Introduction.loreOf(player)));
        say(player, "introduced");
        player.level().playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1, 0.8F);
    }

    private static void say(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("message.thaumation.lunar." + key), true);
    }
}
