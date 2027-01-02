package thaumation.menu;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import thaumation.Config;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.making.Job;
import thaumation.making.Job.Task;
import thaumation.making.Plan;
import thaumation.menu.PlanPayload.Answer;
import thaumation.menu.PlanPayload.Line;
import thaumation.menu.PlanPayload.Part;
import thaumation.storage.ItemKey;
import thaumation.stream.Making;

/** What somebody who looks at the Heart sees of what it can have made, and what they ask of it. The same on both sides. */
public final class MakingView {
    private static final int KINDS_PER_PACKET = 256;
    private static final int LOOK_TICKS = 10;
    private static final int MOST_LINES = 256;

    private final EddyMenu menu;
    private final Map<Integer, ItemStack> makeable = new LinkedHashMap<>();
    private List<JobsPayload.Row> jobs = List.of();
    @Nullable
    private PlanPayload shown;
    private boolean changed;
    private int revision;

    private int told;
    private int looks;
    /** What the player was shown, and may agree to. */
    @Nullable
    private Plan<ItemKey, BlockPos> plan;
    private int planned;
    private int serial;
    private boolean planning;
    @Nullable
    private MakingActionPayload next;

    MakingView(EddyMenu menu) {
        this.menu = menu;
    }

    // ---- what the client knows ----

    /** One of each thing that can be made, by an id that has nothing to do with those of the storm. */
    public Map<Integer, ItemStack> makeable() {
        return makeable;
    }

    public List<JobsPayload.Row> jobs() {
        return jobs;
    }

    /** The last answer, or null if there is none yet. */
    @Nullable
    public PlanPayload shown() {
        return shown;
    }

    /** Whether the plan shown takes the place of one that the player agreed to, but that no longer held. */
    public boolean changed() {
        return changed;
    }

    public void forgetPlan() {
        shown = null;
        changed = false;
    }

    /** Changes whenever {@link #makeable} does. */
    public int revision() {
        return revision;
    }

    void receive(MakeablePayload payload) {
        if (payload.first()) {
            makeable.clear();
        }
        payload.kinds().forEach(kind -> makeable.put(kind.id(), kind.stack()));
        revision++;
    }

    void receive(JobsPayload payload) {
        jobs = payload.rows();
    }

    void receive(PlanPayload payload) {
        shown = payload;
        changed |= payload.answer() == Answer.CHANGED;
    }

    // ---- what the server tells ----

    private void send(ServerPlayer to, CustomPacketPayload payload) {
        switch (payload) {
            case MakeablePayload p -> receive(p);
            case JobsPayload p -> receive(p);
            case PlanPayload p -> receive(p);
            default -> throw new IllegalArgumentException(payload.toString());
        }
        PacketDistributor.sendToPlayer(to, payload);
    }

    void tell(ServerPlayer to, EddyHeartBlockEntity storm) {
        Making making = storm.streams().making();
        if (told != making.revision()) {
            told = making.revision();
            List<MakeablePayload.Kind> kinds = making.makeable().entrySet().stream()
                    .map(e -> new MakeablePayload.Kind(e.getKey(), e.getValue().toStack(1))).toList();
            for (int i = 0; i == 0 || i < kinds.size(); i += KINDS_PER_PACKET) {
                send(to, new MakeablePayload(menu.containerId, i == 0, kinds.subList(i, Math.min(kinds.size(), i + KINDS_PER_PACKET))));
            }
        }
        if (looks++ % LOOK_TICKS == 0) {
            tellJobs(to, making);
        }
    }

    private void tellJobs(ServerPlayer to, Making making) {
        List<JobsPayload.Row> now = making.jobs().all().stream().map(job -> row(to.serverLevel(), making, job)).toList();
        boolean same = now.size() == jobs.size();
        for (int i = 0; same && i < now.size(); i++) {
            same = now.get(i).same(jobs.get(i));
        }
        if (!same) {
            send(to, new JobsPayload(menu.containerId, now));
        }
    }

    private static JobsPayload.Row row(ServerLevel level, Making making, Job<ItemKey, BlockPos> job) {
        return new JobsPayload.Row(job.id(), job.wanted().toStack(1), job.amount(), new JobsPayload.Parts(job.made(), job.progress()),
                why(level, making, job), job.ending());
    }

    /** About the step that is at work, or else about the first that waits. */
    private static Component why(ServerLevel level, Making making, Job<ItemKey, BlockPos> job) {
        Task<ItemKey, BlockPos> told = null;
        for (Task<ItemKey, BlockPos> task : job.tasks()) {
            if (!task.finished() && (told == null || told.due().isEmpty() && !task.due().isEmpty())) {
                told = task;
            }
        }
        if (told == null || job.ending()) {
            return Component.translatable("message.thaumation.making.ending");
        }
        return Component.translatable("screen.thaumation.making.at", told.craft().result().toStack(1).getHoverName(), making.why(level, job, told));
    }

    // ---- what the player asks ----

    void act(ServerPlayer player, MakingActionPayload wish) {
        EddyHeartBlockEntity storm = menu.storm();
        if (storm == null || !storm.gyre()) {
            return;
        }
        Making making = storm.streams().making();
        switch (wish.action()) {
            case PLAN -> plan(player, making, wish);
            case BEGIN -> begin(player, making, wish);
            case CALL_OFF -> {
                Job<ItemKey, BlockPos> job = making.jobs().job(wish.id());
                if (job != null && !job.ending()) {
                    making.cancel(player.serverLevel(), job);
                    tellJobs(player, making);
                }
            }
        }
    }

    /** One at a time. Of those asked for meanwhile only the last counts. */
    private void plan(ServerPlayer player, Making making, MakingActionPayload wish) {
        ItemKey key = making.makeable().get(wish.id());
        int amount = Math.clamp(wish.amount(), 1, Config.MAKING_MOST.get());
        if (planning) {
            next = wish;
            return;
        }
        plan = null;
        if (key == null) {
            tell(player, wish.id(), amount, Answer.NO_WAY, List.of());
            return;
        }
        planning = true;
        making.plan(player.serverLevel(), key, amount, found -> {
            planning = false;
            if (player.containerMenu != menu) {
                return;
            }
            if (next != null) {
                MakingActionPayload last = next;
                next = null;
                plan(player, making, last);
                return;
            }
            plan = found;
            planned = wish.id();
            serial++;
            tell(player, wish.id(), amount, answer(found.outcome()), lines(player.serverLevel(), making, found));
        });
    }

    private void begin(ServerPlayer player, Making making, MakingActionPayload wish) {
        // Another plan has been sent, or soon will be, and the player has not agreed to that one.
        if (planning || plan == null || serial != wish.id() || plan.outcome() != Plan.Outcome.READY) {
            return;
        }
        int amount = (int) plan.amount();
        Answer answer = making.tooBusy() ? Answer.BUSY : making.begin(plan, player.getUUID(), null) != null ? Answer.BEGUN : Answer.CHANGED;
        tell(player, planned, amount, answer, List.of());
        if (answer == Answer.BEGUN) {
            plan = null;
            tellJobs(player, making);
        } else if (answer == Answer.CHANGED) {
            plan(player, making, new MakingActionPayload(menu.containerId, MakingActionPayload.Action.PLAN, planned, amount));
        }
    }

    private void tell(ServerPlayer player, int id, int amount, Answer answer, List<Line> lines) {
        send(player, new PlanPayload(menu.containerId, serial, id, amount, answer, lines));
    }

    private static Answer answer(Plan.Outcome outcome) {
        return switch (outcome) {
            case READY -> Answer.READY;
            case MISSING -> Answer.MISSING;
            case NO_WAY -> Answer.NO_WAY;
            case TOO_LARGE -> Answer.TOO_LARGE;
        };
    }

    private static List<Line> lines(ServerLevel level, Making making, Plan<ItemKey, BlockPos> plan) {
        List<Line> lines = new ArrayList<>();
        plan.missing().forEach((key, count) -> lines.add(new Line(Part.LACKS, key.toStack(1), count, Component.empty())));
        record Place(ItemKey result, BlockPos maker) {
        }
        Map<Place, Long> made = new LinkedHashMap<>();
        plan.steps().forEach(step -> made.merge(new Place(step.craft().result(), step.craft().maker()), step.runs() * step.craft().makes(), Long::sum));
        made.forEach((place, count) -> lines.add(new Line(Part.MAKES, place.result.toStack(1), count, making.nameOf(level, place.maker))));
        plan.used().forEach((key, count) -> lines.add(new Line(Part.TAKES, key.toStack(1), count, Component.empty())));
        return List.copyOf(lines.subList(0, Math.min(lines.size(), MOST_LINES)));
    }
}
