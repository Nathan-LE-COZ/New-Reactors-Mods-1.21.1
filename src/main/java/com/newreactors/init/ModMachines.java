package com.newreactors.init;

import com.newreactors.block.MachineBlock;
import com.newreactors.core.Registration;
import com.newreactors.sim.chem.MachineType;
import com.newreactors.sim.chem.Tier;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.ArrayList;
import java.util.List;

/** Les machines (type × MK1/MK2/MK3). Nom : &lt;type&gt;_&lt;palier&gt;. */
public final class ModMachines {

    public static final List<MachineBlock> ALL = new ArrayList<>();

    private ModMachines() {}

    public static void register(RegisterEvent.RegisterHelper<Block> h) {
        for (MachineType type : MachineType.values()) {
            for (Tier tier : Tier.values()) {
                ALL.add(Registration.block(h, type.id + "_" + tier.id, new MachineBlock(type, tier)));
            }
        }
    }
}
