package com.newreactors.client.manual;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.newreactors.core.NewReactors;
import com.newreactors.core.Registration;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.Resource;

import java.io.Reader;
import java.util.Locale;
import java.util.Optional;

/** Charge assets/newreactors/manual/<langue>.json (langue du client, sinon en_us). Surchargeable par resource pack. */
public final class ManualLoader {

    private ManualLoader() {}

    public static JsonObject load() {
        Minecraft mc = Minecraft.getInstance();
        String code = mc.getLanguageManager().getSelected().toLowerCase(Locale.ROOT);
        for (String c : new String[] {code, "en_us"}) {
            Optional<Resource> r = mc.getResourceManager().getResource(Registration.rl("manual/" + c + ".json"));
            if (r.isEmpty()) continue;
            try (Reader in = r.get().openAsReader()) {
                return JsonParser.parseReader(in).getAsJsonObject();
            } catch (Exception e) {
                NewReactors.LOGGER.warn("Manuel : lecture de {} impossible ({})", c, e.toString());
            }
        }
        return null;
    }
}
