package thaumation.stream;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;
import thaumation.Thaumation;
import thaumation.making.Craft;
import thaumation.making.Craft.Need;
import thaumation.making.Jobs.Saved;
import thaumation.making.Jobs.SavedTask;
import thaumation.storage.ItemKey;

/** Jobs as they are written down with the Heart. */
final class SavedJobs {
    private static final Codec<ItemKey> KEY = ItemStack.SINGLE_ITEM_CODEC.xmap(ItemKey::of, key -> key.toStack(1));
    private static final Codec<Map<ItemKey, Long>> ACCOUNT = RecordCodecBuilder.<Map.Entry<ItemKey, Long>>create(i -> i.group(
            KEY.fieldOf("item").forGetter(Map.Entry::getKey),
            Codec.LONG.fieldOf("count").forGetter(Map.Entry::getValue)).apply(i, Map::entry))
            .listOf().xmap(SavedJobs::gathered, account -> List.copyOf(account.entrySet()));
    private static final Codec<Need<ItemKey>> NEED = RecordCodecBuilder.create(i -> i.group(
            KEY.listOf(1, Integer.MAX_VALUE).fieldOf("options").forGetter(Need::options),
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("count").forGetter(Need::count)).apply(i, Need::new));
    private static final Codec<Craft<ItemKey, BlockPos>> CRAFT = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.fieldOf("maker").forGetter(Craft::maker),
            NEED.listOf().fieldOf("needs").forGetter(Craft::needs),
            KEY.fieldOf("result").forGetter(Craft::result),
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("makes").forGetter(Craft::makes),
            ACCOUNT.fieldOf("leftovers").forGetter(craft -> longs(craft.leftovers())))
            .apply(i, (maker, needs, result, makes, leftovers) -> new Craft<>(maker, needs, result, makes, ints(leftovers), 0)));
    private static final Codec<SavedTask<ItemKey, BlockPos>> TASK = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("errand").forGetter(SavedTask::errand),
            CRAFT.fieldOf("craft").forGetter(SavedTask::craft),
            Codec.LONG.fieldOf("runs").forGetter(SavedTask::runs),
            Codec.LONG.fieldOf("begun").forGetter(SavedTask::begun),
            ACCOUNT.listOf().fieldOf("inputs").forGetter(SavedTask::inputs),
            ACCOUNT.fieldOf("owed").forGetter(SavedTask::owed),
            ACCOUNT.fieldOf("travelling").forGetter(SavedTask::travelling),
            ACCOUNT.fieldOf("due").forGetter(SavedTask::due),
            Codec.BOOL.fieldOf("asked_back").forGetter(SavedTask::askedBack)).apply(i, SavedTask::new));
    private static final Codec<Saved<ItemKey, BlockPos>> JOB = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("id").forGetter(Saved::id),
            Codec.INT.fieldOf("errand").forGetter(Saved::errand),
            KEY.fieldOf("wanted").forGetter(Saved::wanted),
            Codec.LONG.fieldOf("amount").forGetter(Saved::amount),
            UUIDUtil.CODEC.fieldOf("owner").forGetter(Saved::owner),
            BlockPos.CODEC.optionalFieldOf("keeper").forGetter(job -> Optional.ofNullable(job.keeper())),
            Codec.LONG.fieldOf("made").forGetter(Saved::made),
            Codec.BOOL.fieldOf("ending").forGetter(Saved::ending),
            ACCOUNT.fieldOf("pot").forGetter(Saved::pot),
            ACCOUNT.fieldOf("fetching").forGetter(Saved::fetching),
            TASK.listOf().fieldOf("tasks").forGetter(Saved::tasks))
            .apply(i, (id, errand, wanted, amount, owner, keeper, made, ending, pot, fetching, tasks) ->
                    new Saved<>(id, errand, wanted, amount, owner, keeper.orElse(null), made, ending, pot, fetching, tasks)));

    private SavedJobs() {
    }

    private static Map<ItemKey, Long> gathered(List<Map.Entry<ItemKey, Long>> entries) {
        Map<ItemKey, Long> account = new LinkedHashMap<>();
        entries.forEach(entry -> account.merge(entry.getKey(), entry.getValue(), Long::sum));
        return account;
    }

    private static Map<ItemKey, Long> longs(Map<ItemKey, Integer> counts) {
        Map<ItemKey, Long> longs = new LinkedHashMap<>();
        counts.forEach((key, count) -> longs.put(key, count.longValue()));
        return longs;
    }

    private static Map<ItemKey, Integer> ints(Map<ItemKey, Long> counts) {
        Map<ItemKey, Integer> ints = new LinkedHashMap<>();
        counts.forEach((key, count) -> ints.put(key, Math.toIntExact(count)));
        return ints;
    }

    /** A job with an item that no longer exists is left out. What was set aside for it stays in the storm. */
    static CompoundTag write(List<Saved<ItemKey, BlockPos>> jobs, HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        for (Saved<ItemKey, BlockPos> job : jobs) {
            JOB.encodeStart(ops, job).resultOrPartial(problem -> Thaumation.LOG.warn("A job was not saved: {}", problem))
                    .ifPresent(saved -> tag.put(Integer.toString(job.id()), saved));
        }
        return tag;
    }

    static List<Saved<ItemKey, BlockPos>> read(CompoundTag tag, HolderLookup.Provider registries) {
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        return tag.getAllKeys().stream().flatMap(id -> JOB.parse(ops, tag.get(id)).resultOrPartial(problem ->
                Thaumation.LOG.warn("A job was forgotten: {}", problem)).stream()).toList();
    }
}
