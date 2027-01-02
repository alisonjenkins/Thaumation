package thaumation.calling;

import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** What a storm can ask for while it is called. */
public enum Want {
    ORDO(TTAspects.ORDO),
    VACUOS(TTAspects.VACUOS),
    MOTUS(TTAspects.MOTUS);

    private final ResourceKey<IAspect> aspect;

    Want(ResourceKey<IAspect> aspect) {
        this.aspect = aspect;
    }

    @Nullable
    public Holder<IAspect> aspect(Level level) {
        return Aspects.resolve(level, aspect);
    }

    public Component title() {
        return Component.translatable(aspect.location().toLanguageKey("aspect"));
    }
}
