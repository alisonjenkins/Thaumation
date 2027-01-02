package thaumationdev;

import static thaumationdev.StorageTests.equal;

import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.casters.FocusCaster;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import dan200.computercraft.api.ComputerCraftAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import thaumation.Lore;

/** A mind that runs whatever Lua a test gives it, and tells what came of it. */
final class Talk {
    private static final String LISTEN = """
            _G.aura, _G.storm, _G.engines, _G.spouts = nil
            for _, name in ipairs({"aura", "storm", "engines", "spouts"}) do
              local there, found = pcall(require, "thaumation." .. name)
              if there then _G[name] = found end
            end
            local function told(value)
              return type(value) == "table" and textutils.serialise(value, {compact = true, allow_repetitions = true}) or tostring(value)
            end
            while true do
              if fs.exists("ask") then
                local f = fs.open("ask", "r") local id = f.readLine() local text = f.readAll() f.close() fs.delete("ask")
                local results = table.pack(pcall(load(text, "=ask", nil, _ENV)))
                local words = {}
                for i = 2, results.n do words[i - 1] = told(results[i]) end
                f = fs.open("answer.part", "w") f.write(id .. "\\n" .. table.concat(words, " ")) f.close()
                fs.delete("answer") fs.move("answer.part", "answer")
              end
              sleep(0.05)
            end
            """;

    final GameTestHelper h;
    final MinecraftServer server;
    final int id;
    private int asked;

    Talk(GameTestHelper h) {
        this.h = h;
        server = h.getLevel().getServer();
        id = ComputerCraftAPI.createUniqueNumberedSaveDir(server, "computer");
        Minds.write(server, id, "startup.lua", LISTEN);
    }

    /** As a computer that was saved with this number, turned on. */
    Talk at(BlockPos pos, Block block) {
        h.setBlock(pos, block);
        CompoundTag tag = new CompoundTag();
        tag.putInt("ComputerId", id);
        tag.putBoolean("On", true);
        h.getBlockEntity(pos).loadWithComponents(tag, h.getLevel().registryAccess());
        return this;
    }

    void ask(String lua) {
        asked++;
        Minds.write(server, id, "ask.part", asked + "\n" + lua);
        Minds.move(server, id, "ask.part", "ask");
    }

    /** Null until there is one. */
    String answer() {
        String[] parts = Minds.read(server, id, "answer").split("\n", 2);
        return parts[0].equals(Integer.toString(asked)) ? parts[1] : null;
    }

    /** Asks once. */
    GameTestSequence once(GameTestSequence then, String lua, String expected) {
        return then.thenExecute(() -> ask(lua)).thenWaitUntil(() -> equal(h, expected, answer()));
    }

    /** Asks over and over until the answer is this. */
    GameTestSequence until(GameTestSequence then, String lua, String expected) {
        return then.thenExecute(() -> ask(lua)).thenWaitUntil(() -> {
            String answer = answer();
            if (answer != null && !answer.equals(expected)) {
                ask(lua);
            }
            equal(h, expected, answer);
        });
    }

    static void teach(GameTestHelper h, ServerPlayer player, Lore... lore) {
        for (Lore entry : lore) {
            PlayerResearchAccess.of(player).learn(entry.entry);
            h.assertTrue(ResearchManager.complete(player, entry.entry), "could not finish " + entry);
        }
    }

    static ItemStack wand() {
        return new ItemStack(BuiltInRegistries.ITEM.stream().filter(item -> item instanceof FocusCaster).findFirst().orElseThrow());
    }

    /** As a player does, with a wand in the hand. */
    static void touch(GameTestHelper h, ServerPlayer player, BlockPos at) {
        BlockPos pos = h.absolutePos(at);
        player.setItemInHand(InteractionHand.MAIN_HAND, wand());
        player.setPos(Vec3.atBottomCenterOf(pos.above()));
        player.gameMode.useItemOn(player, h.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }
}
