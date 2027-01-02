package thaumation.lunar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.entity.player.Player;
import thaumation.Lore;

/**
 * Which storm a mind may speak to, and in whose name.
 *
 * @param storm of the Heart itself, as another one may be put in its place
 * @param known what whoever introduced them knew when last seen
 */
public record Introduction(UUID by, GlobalPos heart, UUID storm, List<String> known) {
    static final Codec<Introduction> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("by").forGetter(Introduction::by),
            GlobalPos.CODEC.fieldOf("heart").forGetter(Introduction::heart),
            UUIDUtil.CODEC.fieldOf("storm").forGetter(Introduction::storm),
            Codec.STRING.listOf().fieldOf("known").forGetter(Introduction::known)).apply(i, Introduction::new));

    static List<String> loreOf(Player player) {
        return Stream.of(Lore.values()).filter(lore -> lore.knownTo(player)).map(lore -> lore.entry.getPath()).toList();
    }

    boolean knows(Lore lore) {
        return known.contains(lore.entry.getPath());
    }

    Introduction knowing(List<String> lore) {
        return new Introduction(by, heart, storm, List.copyOf(lore));
    }
}
