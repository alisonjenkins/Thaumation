package thaumation.engine;

import com.leclowndu93150.thaumaturge.api.recipe.IArcaneRecipe;
import com.leclowndu93150.thaumaturge.api.recipe.ResearchGate;
import com.mojang.authlib.GameProfile;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** The stand-in that signs for arcane work while the owner is elsewhere. */
public final class EngineOwner {
    private static final String NAME = "[Engine]";
    private static final ResourceLocation KNOWLEDGE = ResourceLocation.fromNamespaceAndPath("thaumaturge", "knowledge");

    private EngineOwner() {
    }

    /**
     * A stand-in that knows just enough for this one recipe. Callers check the real owner first. It has a UUID of
     * its own, so nothing it learns or does is ever written to the owner.
     */
    public static ServerPlayer standIn(ServerLevel level, UUID owner, IArcaneRecipe recipe) {
        UUID id = UUID.nameUUIDFromBytes(("thaumation:engine:" + owner).getBytes(StandardCharsets.UTF_8));
        FakePlayer player = FakePlayerFactory.get(level, new GameProfile(id, NAME));
        ListTag known = new ListTag();
        recipe.researchGate().filter(gate -> !gate.negate()).ifPresent(gate -> known.add(known(gate)));
        CompoundTag knowledge = new CompoundTag();
        knowledge.put("research", known);
        teach(player, NeoForgeRegistries.ATTACHMENT_TYPES.get(KNOWLEDGE), knowledge, level.registryAccess());
        return player;
    }

    private static CompoundTag known(ResearchGate gate) {
        CompoundTag entry = new CompoundTag();
        entry.putString("id", gate.entry().toString());
        gate.stage().ifPresent(stage -> entry.putInt("stage", stage));
        entry.putBoolean("complete", gate.stage().isEmpty());
        return entry;
    }

    /** Reads knowledge the way a saved player does, as the public API cannot complete an entry. */
    private static <T> void teach(ServerPlayer player, AttachmentType<T> type, CompoundTag knowledge, HolderLookup.Provider registries) {
        player.setData(type, new Saved(knowledge, registries).getData(type));
    }

    private static final class Saved extends AttachmentHolder {
        Saved(CompoundTag knowledge, HolderLookup.Provider registries) {
            CompoundTag all = new CompoundTag();
            all.put(KNOWLEDGE.toString(), knowledge);
            deserializeAttachments(registries, all);
        }
    }
}
