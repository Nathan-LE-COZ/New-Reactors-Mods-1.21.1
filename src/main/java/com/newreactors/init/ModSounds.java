package com.newreactors.init;

import com.newreactors.core.Registration;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Sons du mod (assets/newreactors/sounds.json, OGG générés par tools/gen_sounds.py). */
public final class ModSounds {
    public static SoundEvent GEIGER_CLICK;
    public static SoundEvent REACTOR_ALARM;
    public static SoundEvent TURBINE_RUN;
    public static SoundEvent CRUSHER_RUN;

    private ModSounds() {}

    public static void register(RegisterEvent.RegisterHelper<SoundEvent> h) {
        GEIGER_CLICK = reg(h, "item.geiger.click");
        REACTOR_ALARM = reg(h, "block.reactor.alarm");
        TURBINE_RUN = reg(h, "block.turbine.run");
        CRUSHER_RUN = reg(h, "block.crusher.run");
    }

    private static SoundEvent reg(RegisterEvent.RegisterHelper<SoundEvent> h, String name) {
        SoundEvent s = SoundEvent.createVariableRangeEvent(Registration.rl(name));
        h.register(Registration.rl(name), s);
        return s;
    }
}
