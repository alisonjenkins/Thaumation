package thaumationdev;

import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.engine.EngineCrafts;
import thaumation.engine.EssentiaEngineBlockEntity;
import thaumation.making.Plan;
import thaumation.storage.ItemKey;
import thaumation.stream.Making;
import thaumation.stream.Portion;
import thaumation.stream.SpoutBlockEntity;

/** Sigils of Making, and what is asked of them, for scripts. */
final class Makings {
    private Makings() {
    }

    private static Making making(ServerLevel level, BlockPos heart) {
        return ((EddyHeartBlockEntity) level.getBlockEntity(heart)).streams().making();
    }

    /** As in {@code minecraft:raw_iron*1,minecraft:coal*1}, or "-" for none. */
    private static List<Portion> portions(String words) {
        return words.equals("-") ? List.of() : Stream.of(words.split(",")).map(word -> word.split("\\*"))
                .map(word -> new Portion(item(word[0]), Integer.parseInt(word[1]))).toList();
    }

    private static ItemKey item(String id) {
        return ItemKey.of(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))));
    }

    static void teach(ServerLevel level, BlockPos pos, String takes, String gives, int stock) {
        ((SpoutBlockEntity) level.getBlockEntity(pos)).setMaking(level.players().getFirst(), portions(takes), portions(gives), stock);
    }

    /** Plans and begins, and writes how long the thinking took. */
    static void ask(ServerLevel level, BlockPos heart, String id, int amount) {
        ServerPlayer player = level.players().getFirst();
        Making making = making(level, heart);
        long from = System.nanoTime();
        making.plan(level, item(id), amount, plan -> {
            double ms = (System.nanoTime() - from) / 1e6;
            boolean begun = plan.outcome() == Plan.Outcome.READY && making.begin(plan, player.getUUID(), null) != null;
            LogUtils.getLogger().info("SCRIPT plan of {} {} among {} things: {}, {} steps, {} ms until the answer, begun {}", amount, id, making.makeable().size(),
                    plan.outcome(), plan.steps().size(), String.format(Locale.ROOT, "%.2f", ms), begun);
        });
        LogUtils.getLogger().info("SCRIPT the server itself gave {} ms to it", String.format(Locale.ROOT, "%.2f", (System.nanoTime() - from) / 1e6));
    }

    static int count(ServerLevel level, BlockPos heart) {
        return making(level, heart).jobs().all().size();
    }

    static void jobs(ServerLevel level, BlockPos heart) {
        Making making = making(level, heart);
        making.jobs().all().forEach(job -> LogUtils.getLogger().info("SCRIPT job {}: {} of {} {}, {}", job.id(), job.made(), job.amount(),
                job.wanted().toStack(1).getItem(), job.tasks().stream().map(task -> making.why(level, job, task).getString()).toList()));
        LogUtils.getLogger().info("SCRIPT {} jobs", making.jobs().all().size());
    }

    /** What it costs the server to find out all that an Engine can make. */
    static void learn(ServerLevel level, BlockPos pos) {
        long from = System.nanoTime();
        int found = EngineCrafts.of(level, (EssentiaEngineBlockEntity) level.getBlockEntity(pos), pos).size();
        LogUtils.getLogger().info("SCRIPT {} recipes learnt in {} ms", found, String.format(Locale.ROOT, "%.2f", (System.nanoTime() - from) / 1e6));
    }
}
