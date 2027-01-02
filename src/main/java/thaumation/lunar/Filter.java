package thaumation.lunar;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import dan200.computercraft.api.lua.LuaException;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;

/** What a program is looking for: {@code {name = "wheat", aspect = "herba"}}, either or both. */
record Filter(String name, Holder<IAspect> aspect) {
    static Filter of(ServerLevel level, Map<?, ?> table) throws LuaException {
        for (Object key : table.keySet()) {
            if (!"name".equals(key) && !"aspect".equals(key)) {
                throw new LuaException("Look for things by name or aspect, not by " + key);
            }
        }
        String aspect = text(table, "aspect");
        return new Filter(text(table, "name"), aspect == null ? null : Names.aspect(level, aspect));
    }

    private static String text(Map<?, ?> table, String key) throws LuaException {
        Object value = table.get(key);
        if (value != null && !(value instanceof String)) {
            throw new LuaException("The " + key + " to look for must be a string");
        }
        return (String) value;
    }

    boolean fits(String id) {
        return name == null || id.contains(name);
    }
}
