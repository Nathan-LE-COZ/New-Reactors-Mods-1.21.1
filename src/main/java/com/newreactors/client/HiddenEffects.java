package com.newreactors.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Effets de l'armure Nébrium invisibles : ni particules (posés sans particules côté serveur), ni icône HUD
 * (vanilla masque déjà les effets sans icône), ni liste à gauche de l'inventaire (ici).
 * Effet discret = ambiant + sans particules (balise de l'armure). Le temps de construire puis de dessiner l'écran
 * d'inventaire, ces effets sont retirés de la table client du joueur, puis remis : l'effet réel (serveur) ne change pas.
 */
public final class HiddenEffects {

    private final Map<Holder<MobEffect>, MobEffectInstance> stash = new HashMap<>();

    public static boolean hidden(MobEffectInstance e) {
        return e.isAmbient() && !e.isVisible();
    }

    private void hide(Screen gui) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (!(gui instanceof EffectRenderingInventoryScreen<?>) || p == null || !stash.isEmpty()) return;
        for (Iterator<Map.Entry<Holder<MobEffect>, MobEffectInstance>> it = p.getActiveEffectsMap().entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Holder<MobEffect>, MobEffectInstance> e = it.next();
            if (hidden(e.getValue())) {
                stash.put(e.getKey(), e.getValue());
                it.remove();
            }
        }
    }

    private void restore() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (stash.isEmpty()) return;
        if (p != null) {
            Map<Holder<MobEffect>, MobEffectInstance> m = p.getActiveEffectsMap();
            for (Map.Entry<Holder<MobEffect>, MobEffectInstance> e : stash.entrySet()) m.putIfAbsent(e.getKey(), e.getValue());
        }
        stash.clear();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void initPre(ScreenEvent.Init.Pre e) { hide(e.getScreen()); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void initPost(ScreenEvent.Init.Post e) { restore(); }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void drawPre(ScreenEvent.Render.Pre e) { hide(e.getScreen()); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void drawPost(ScreenEvent.Render.Post e) { restore(); }
}
