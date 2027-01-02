package thaumation.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.calling.CallingEventPayload;
import thaumation.calling.CallingPayload;
import thaumation.calling.Want;

/** What a player hears of a storm that is being called. */
final class CallingSounds {
    private static final int SLOWEST_BEAT = 44;
    private static final int FASTEST_BEAT = 18;
    /** Ticks of silence before the storm is heard to listen. */
    private static final int QUIET = 50;

    private final EddyHeartBlockEntity storm;
    private Wind wind;
    private int beat;
    private int quiet;

    CallingSounds(EddyHeartBlockEntity storm) {
        this.storm = storm;
    }

    /** Each essentia has its own note, for those who cannot tell the colours apart. */
    private static float note(Want want) {
        return switch (want) {
            case ORDO -> 1.5F;
            case VACUOS -> 0.6F;
            case MOTUS -> 1;
        };
    }

    void pulls(CallingPayload.Pull pull) {
        play(pull.mooring(), SoundEvents.NOTE_BLOCK_CHIME.value(), 1, note(pull.want()));
        play(pull.mooring(), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8F, note(pull.want()));
    }

    void hear(CallingEventPayload event) {
        switch (event.kind()) {
            case ANSWERED -> {
                play(event.from(), SoundEvents.BOTTLE_FILL, 0.9F, 0.7F);
                play(event.at(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, note(event.want()));
            }
            case SLIPPED -> play(event.at(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 0.5F, 0.6F);
            case LOST -> play(event.heart(), SoundEvents.BEACON_DEACTIVATE, 1, 0.5F);
            case WON -> {
                if (wind != null) {
                    wind.hush();
                }
                quiet = QUIET;
            }
        }
    }

    /** A progress below 0 means that nobody calls. */
    void tick(float progress) {
        if (quiet > 0 && --quiet == 0) {
            play(storm.getBlockPos(), SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8F, 0.5F);
            play(storm.getBlockPos(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 0.5F);
        }
        if (progress < 0) {
            if (wind != null) {
                wind.blow(0);
                wind = null;
            }
            beat = 0;
            return;
        }
        if (wind == null || wind.isStopped()) {
            wind = new Wind(storm);
            Minecraft.getInstance().getSoundManager().play(wind);
        }
        wind.blow(0.25F + 0.75F * progress);
        if (--beat <= 0) {
            beat = Math.round(Mth.lerp(progress, SLOWEST_BEAT, FASTEST_BEAT));
            play(storm.getBlockPos(), SoundEvents.WARDEN_HEARTBEAT, 0.5F + 0.5F * progress, 0.7F + 0.3F * progress);
        }
    }

    private void play(BlockPos pos, SoundEvent sound, float volume, float pitch) {
        storm.getLevel().playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, sound, SoundSource.BLOCKS, volume, pitch, false);
    }

    private static final class Wind extends AbstractTickableSoundInstance {
        private static final float EASE = 0.04F;

        private final EddyHeartBlockEntity storm;
        private float wanted;
        private float ease = EASE;

        Wind(EddyHeartBlockEntity storm) {
            super(SoundEvents.ELYTRA_FLYING, SoundSource.BLOCKS, RandomSource.create());
            this.storm = storm;
            looping = true;
            delay = 0;
            volume = 0.01F;
            x = storm.getBlockPos().getX() + 0.5;
            y = storm.getBlockPos().getY() + 2;
            z = storm.getBlockPos().getZ() + 0.5;
            attenuation = SoundInstance.Attenuation.LINEAR;
        }

        void blow(float strength) {
            wanted = strength;
        }

        void hush() {
            ease = 0.4F;
            wanted = 0;
        }

        @Override
        public void tick() {
            volume += (wanted * 0.8F - volume) * ease;
            pitch = 0.55F + 0.55F * volume;
            if (storm.isRemoved() || wanted == 0 && volume < 0.01F) {
                stop();
            }
        }
    }
}
