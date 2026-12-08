package com.newreactors.block;

import com.newreactors.core.*;
import com.newreactors.init.*;
import com.newreactors.material.MaterialNBT;
import com.newreactors.sim.chem.*;
import com.newreactors.sim.fluid.*;
import com.newreactors.sim.power.*;
import com.newreactors.sim.rad.*;
import com.newreactors.sim.reactor.*;
import com.newreactors.sim.material.MaterialData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import javax.annotation.Nullable;
import java.util.*;
import com.newreactors.gui.GuiHandler;

/**
 * Port de coque du réacteur (à la Big Reactors). Compte comme coque ; relié au contrôleur quand la structure
 * est valide. Eau : entrée eau déminéralisée + acide borique (MK3). Vapeur : sortie vapeur poussée aux voisins.
 * Accès : entrée / sortie des assemblages sans filtre (hoppers, câble d'objets).
 * Combustible (entrée) : assemblages neufs seulement. Combustible usé (sortie) : pousse usés et corium aux voisins.
 * Nébrium (MK3) : entrée Nébrium enrichi (boost de production), sortie de l'appauvri poussée aux voisins.
 * Électrique : sortie RF des turbines alimentées par ce réacteur (rôle d'alternateur) vers ligne HT / sous-station.
 */
public class ReactorPortBlock extends FormedBlock {

    public enum Kind { WATER, STEAM, ACCESS, POWER, FUEL_IN, FUEL_OUT, NEBRIUM, NEBRIUM_OUT }

    private final Kind kind;

    public ReactorPortBlock(Kind kind) {
        super(NRBlock.metal(5.0f, 15.0f), () -> ModBlockEntities.REACTOR_PORT, true);
        this.kind = kind;
    }

    public Kind getKind() { return kind; }

    /** Clic droit à main nue : le port est-il relié à un contrôleur ? */
    @Override
    protected boolean activate(BlockState state, Level w, BlockPos pos, Player p, InteractionHand hand,
                               ItemStack held, Direction side) {
        if (!held.isEmpty()) {
            // port d'entrée Nébrium : seau d'enrichi ; port de sortie : seau vide = appauvri
            return (kind == Kind.NEBRIUM || kind == Kind.NEBRIUM_OUT)
                    && BucketHelper.interact(w, pos, p, hand, held, side);
        }
        if (!w.isClientSide) {
            BlockEntity te = w.getBlockEntity(pos);
            ReactorTile r = te instanceof ReactorPortTile ? ((ReactorPortTile) te).reactor() : null;
            if (r == null) {
                p.sendSystemMessage(Component.translatable("msg.newreactors.port_unlinked"));
            } else {
                BlockPos c = r.getBlockPos();
                if (kind != Kind.FUEL_IN && kind != Kind.FUEL_OUT && kind != Kind.NEBRIUM && kind != Kind.NEBRIUM_OUT) {
                    p.sendSystemMessage(Component.translatable("msg.newreactors.port_linked", c.getX(), c.getY(), c.getZ()));
                }
                if (kind == Kind.POWER) {
                    p.sendSystemMessage(Component.translatable("msg.newreactors.power_port", r.getLastPortRf()));
                }
                if (kind == Kind.NEBRIUM || kind == Kind.NEBRIUM_OUT) {
                    GuiHandler.open(p, GuiHandler.NEBRIUM, c);
                } else if (kind == Kind.FUEL_IN || kind == Kind.FUEL_OUT) {
                    GuiHandler.open(p, GuiHandler.FUEL_PORT, pos);
                } else {
                    GuiHandler.open(p, GuiHandler.REACTOR, c);
                }
            }
        }
        return true;
    }
}
