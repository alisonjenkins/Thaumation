package thaumation.lunar;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import thaumation.Lore;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.storage.ItemKey;
import thaumation.storage.Vault;
import thaumation.stream.Delivery;
import thaumation.stream.SpoutDelivery;

/** Things on their way to a Spout because a program said so. What has set out arrives even if the program ends. */
final class Sending implements Voice.Thought {
    private static final int MOST_AT_ONCE = 4;
    /** A program that no longer waits is not asked again, which shows after this many ticks. */
    private static final int SILENCE = 2;
    private static final Map<Integer, Map<Sending, Long>> ALL = new HashMap<>();

    private final Speaker speaker;
    private final Item item;
    private final String name;
    private final Haul haul;
    private BlockPos spout;
    private UUID by;
    private Vault<ItemKey> vault;

    Sending(Speaker speaker, Item item, int amount, String name) {
        this.speaker = speaker;
        this.item = item;
        this.name = name;
        haul = new Haul(amount, this::leg);
    }

    static void forget() {
        ALL.clear();
    }

    @Override
    public Object[] ponder() throws Refusal {
        Map<Sending, Long> own = ALL.computeIfAbsent(speaker.number(), number -> new HashMap<>());
        own.values().removeIf(seen -> isSilent(seen));
        Object[] result = null;
        try {
            speaker.knowing(Lore.SPOUTS, "how Spouts work");
            EddyHeartBlockEntity heart = speaker.storm();
            if (spout == null) {
                if (own.size() >= MOST_AT_ONCE) {
                    throw new Refusal("the mind is busy sending other things");
                }
                spout = SpoutApi.called(speaker, name).getBlockPos();
                by = speaker.introduction().by();
                vault = heart.contents().vault();
                if (kind() == null) {
                    throw none();
                }
            } else if (vault != heart.contents().vault()) {
                throw new Refusal("that was asked of another storm");
            }
            own.put(this, now());
            result = haul.look(heart.streams());
        } finally {
            if (result != null) {
                own.remove(this);
            }
        }
        return result;
    }

    private Refusal none() {
        return new Refusal((Tally.of(vault).count(item) == 0 ? "no " : "the storm has promised all its ") + Names.of(item));
    }

    private ItemKey kind() {
        return Tally.of(vault).most(vault, item);
    }

    private Delivery leg(int most) {
        return new SpoutDelivery(spout, by, this::kind, most, () -> !isSilent(ALL.getOrDefault(speaker.number(), Map.of()).getOrDefault(this, 0L)));
    }

    private long now() {
        return speaker.level().getServer().getTickCount();
    }

    private boolean isSilent(long seen) {
        return now() - seen > SILENCE;
    }
}
