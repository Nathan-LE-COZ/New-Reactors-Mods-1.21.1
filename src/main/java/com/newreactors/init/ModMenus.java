package com.newreactors.init;

import com.newreactors.core.Registration;
import com.newreactors.gui.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Types de menu ; la fabrique client relit (id GUI, position) écrits par GuiHandler.open. */
public final class ModMenus {
    public static MenuType<ContainerReactor> REACTOR;
    public static MenuType<ContainerMachine> MACHINE;
    public static MenuType<ContainerBattery> BATTERY;
    public static MenuType<ContainerFuelPort> FUEL_PORT;
    public static MenuType<ContainerExtractor> EXTRACTOR;
    public static MenuType<ContainerCoreCatcher> CORE_CATCHER;
    public static MenuType<ContainerInfo> INFO;

    private ModMenus() {}

    @SuppressWarnings("unchecked")
    private static <T extends AbstractContainerMenu> MenuType<T> type(RegisterEvent.RegisterHelper<MenuType<?>> h, String name) {
        MenuType<T> t = IMenuTypeExtension.create((id, inv, buf) -> (T) GuiHandler.fromNetwork(id, inv, buf));
        h.register(Registration.rl(name), t);
        return t;
    }

    public static void register(RegisterEvent.RegisterHelper<MenuType<?>> h) {
        REACTOR = type(h, "reactor");
        MACHINE = type(h, "machine");
        BATTERY = type(h, "battery");
        FUEL_PORT = type(h, "fuel_port");
        EXTRACTOR = type(h, "extractor");
        CORE_CATCHER = type(h, "core_catcher");
        INFO = type(h, "info");
    }
}
