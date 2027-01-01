package thaumation.block;

import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;

/** What a Mooring has drunk, which decides what it does for the storm. */
public enum Essence implements StringRepresentable {
    NONE(null),
    /** More kinds of item. */
    ORDO(TTAspects.ORDO),
    /** More items. */
    VACUOS(TTAspects.VACUOS);

    public static final StringRepresentable.EnumCodec<Essence> CODEC = StringRepresentable.fromEnum(Essence::values);

    @Nullable
    private final ResourceKey<IAspect> aspect;

    Essence(@Nullable ResourceKey<IAspect> aspect) {
        this.aspect = aspect;
    }

    static Essence of(@Nullable Holder<IAspect> aspect) {
        for (Essence e : values()) {
            if (e.aspect != null && aspect != null && aspect.is(e.aspect)) {
                return e;
            }
        }
        return NONE;
    }

    @Nullable
    Holder<IAspect> aspect(@Nullable Level level) {
        return aspect == null || level == null ? null : Aspects.resolve(level, aspect);
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
