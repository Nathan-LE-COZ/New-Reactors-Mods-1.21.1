package com.newreactors.gui;

import com.newreactors.block.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import javax.annotation.Nullable;

/** Ouverture des GUI : menu serveur + tampon (position, id) lu par les fabriques de ModMenus. */
public final class GuiHandler {
    public static final int REACTOR = 0;
    public static final int MACHINE = 1;
    public static final int BATTERY = 2;
    public static final int TURBINE = 3;
    public static final int CONDENSER = 4;
    public static final int POWER = 5;
    /** Équipement du réacteur : GUI ouverte sur la position du contrôleur. */
    public static final int PRESSURIZER = 6;
    public static final int SEPARATOR = 7;
    /** Core catcher : GUI à slots ouverte sur sa propre position. */
    public static final int CORE_CATCHER = 8;
    /** Ports combustible (entrée / sortie) : GUI ouverte sur la position du port. */
    public static final int FUEL_PORT = 9;
    /** Extracteur d'objets (filtre). */
    public static final int EXTRACTOR = 10;
    /** Port Nébrium : GUI d'information ouverte sur la position du contrôleur. */
    public static final int NEBRIUM = 11;

    private GuiHandler() {}

    public static void open(Player player, int id, BlockPos pos) {
        if (!(player instanceof ServerPlayer sp)) return;
        Level level = sp.level();
        BlockEntity be = level.getBlockEntity(pos);
        if (create(id, 0, sp.getInventory(), pos, be) == null) return;
        InfoKind k = infoKind(id);
        Component title = k != null && k.titleKey != null ? Component.translatable(k.titleKey)
                : level.getBlockState(pos).getBlock().getName();
        sp.openMenu(new SimpleMenuProvider((cid, inv, pl) -> create(id, cid, inv, pos, be), title), buf -> {
            buf.writeVarInt(id);
            buf.writeBlockPos(pos);
        });
    }

    /** Fabrique client (ModMenus) : relit (id, position) puis la BE locale. */
    public static AbstractContainerMenu fromNetwork(int cid, Inventory inv, RegistryFriendlyByteBuf buf) {
        int id = buf.readVarInt();
        BlockPos pos = buf.readBlockPos();
        AbstractContainerMenu m = create(id, cid, inv, pos, inv.player.level().getBlockEntity(pos));
        if (m == null) throw new IllegalStateException("Unknown newreactors GUI " + id + " at " + pos);
        return m;
    }

    @Nullable
    static AbstractContainerMenu create(int id, int cid, Inventory inv, BlockPos pos, @Nullable BlockEntity be) {
        switch (id) {
            case REACTOR: return new ContainerReactor(cid, inv, pos, be instanceof ReactorTile t ? t : null);
            case MACHINE: return new ContainerMachine(cid, inv, pos, be instanceof MachineTile t ? t : null);
            case BATTERY: return new ContainerBattery(cid, inv, pos, be instanceof BatteryTile t ? t : null);
            case FUEL_PORT: return be instanceof ReactorPortTile t || inv.player.level().isClientSide
                    ? new ContainerFuelPort(cid, inv, pos, be instanceof ReactorPortTile t2 ? t2 : null) : null;
            case EXTRACTOR: return new ContainerExtractor(cid, inv, pos, be instanceof ItemExtractorTile t ? t : null);
            case CORE_CATCHER: return new ContainerCoreCatcher(cid, inv, pos, be instanceof CoreCatcherTile t ? t : null);
            default:
                InfoKind k = infoKind(id);
                if (k == null) return null;
                if (!inv.player.level().isClientSide && !(be instanceof InfoTile)) return null;
                return new ContainerInfo(cid, inv, pos, be, k);
        }
    }

    @Nullable
    public static InfoKind infoKind(int id) {
        switch (id) {
            case TURBINE: return InfoKind.TURBINE;
            case CONDENSER: return InfoKind.CONDENSER;
            case POWER: return InfoKind.POWER;
            case PRESSURIZER: return InfoKind.PRESSURIZER;
            case SEPARATOR: return InfoKind.SEPARATOR;
            case NEBRIUM: return InfoKind.NEBRIUM;
            default: return null;
        }
    }
}
