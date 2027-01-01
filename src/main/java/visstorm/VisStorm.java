package visstorm;

import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(VisStorm.ID)
public final class VisStorm {
    public static final String ID = "visstorm";
    public static final Logger LOG = LoggerFactory.getLogger(ID);

    public VisStorm() {
        LOG.info("Vis Storm loaded");
    }
}
