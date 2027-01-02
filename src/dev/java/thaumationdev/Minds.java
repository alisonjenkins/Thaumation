package thaumationdev;

import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.shared.computer.core.ServerContext;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import thaumation.golem.LunarHead;
import thaumation.golem.LunarMemory;

/** Golems made to order, with a program in their heads. */
final class Minds {
    /** Lets a program leave notes for a test: {@code say(...)} adds a line to the file {@code out}. */
    static final String SAY = """
            local function say(...)
              local words = {}
              for i, word in ipairs(table.pack(...)) do words[i] = tostring(word) end
              local f = fs.open("out", "a") f.writeLine(table.concat(words, " ")) f.close()
            end
            """;

    private Minds() {
    }

    record Build(String head, String arms, String legs, String addon) {
        static final Build WORKER = new Build("thaumation:lunar", "breakers", "walker", "hauler");
        static final Build FLYER = new Build("thaumation:lunar", "breakers", "flyer", "hauler");
        static final Build ARMLESS = new Build("thaumation:lunar", "basic", "walker", "none");
        /** With plain arms, as breakers are too clumsy for the seal that collects. */
        static final Build ORDINARY = new Build("thaumaturge:basic", "basic", "walker", "hauler");
    }

    /** A golem that looks south, not in the world yet. */
    static Mob make(ServerLevel level, Vec3 at, Build build, UUID owner) {
        return make(level, at, "iron", build, owner);
    }

    static Mob make(ServerLevel level, Vec3 at, String material, Build build, UUID owner) {
        Mob golem = (Mob) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("thaumaturge:golem")).create(level);
        golem.moveTo(at.x, at.y, at.z, 0, 0);
        CompoundTag tag = golem.saveWithoutId(new CompoundTag());
        tag.putByte("v", (byte) 1);
        tag.putUUID("Owner", owner);
        CompoundTag props = new CompoundTag();
        props.putString("material", "thaumaturge:" + material);
        props.putString("head", build.head);
        props.putString("arms", "thaumaturge:" + build.arms);
        props.putString("legs", "thaumaturge:" + build.legs);
        props.putString("addon", "thaumaturge:" + build.addon);
        tag.put("props", props);
        tag.remove("homepos");
        golem.load(tag);
        return golem;
    }

    /** Gives a golem a computer of its own, whose startup file is this. */
    static int teach(Mob golem, String program) {
        MinecraftServer server = golem.getServer();
        int id = ComputerCraftAPI.createUniqueNumberedSaveDir(server, "computer");
        golem.setData(LunarHead.MEMORY.get(), LunarMemory.of(id));
        write(server, id, "startup.lua", SAY + program);
        return id;
    }

    static void write(MinecraftServer server, int id, String file, String text) {
        try {
            Files.createDirectories(folder(server, id));
            Files.writeString(folder(server, id).resolve(file), text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static void move(MinecraftServer server, int id, String from, String to) {
        try {
            Files.move(folder(server, id).resolve(from), folder(server, id).resolve(to), StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String said(MinecraftServer server, int id) {
        return read(server, id, "out");
    }

    /** Empty if there is no such file. */
    static String read(MinecraftServer server, int id, String file) {
        Path out = folder(server, id).resolve(file);
        try {
            return Files.readString(out);
        } catch (NoSuchFileException e) {
            return "";
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** How many computers with this number are there at the moment. */
    static long running(MinecraftServer server, int id) {
        return ServerContext.get(server).registry().getComputers().stream().filter(c -> c.getID() == id).count();
    }

    private static Path folder(MinecraftServer server, int id) {
        return server.getWorldPath(new LevelResource("computercraft")).resolve("computer").resolve(Integer.toString(id));
    }
}
