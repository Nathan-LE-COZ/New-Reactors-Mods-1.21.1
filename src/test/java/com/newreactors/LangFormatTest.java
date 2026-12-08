package com.newreactors;

import static org.junit.Assert.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.Test;

/**
 * GUI : textes passés par I18n.get (String.format) → un « % » seul donne « Format error ».
 * Messages / infobulles : Component.translatable → seuls %s, %n$s et %% sont reconnus.
 */
public class LangFormatTest {

    private static final Pattern BAD_GUI = Pattern.compile("%(?!%|s|d|(\\d+\\$)?[sd]|\\.\\d+f)");
    private static final Pattern BAD_COMPONENT = Pattern.compile("%(?!%|s|\\d+\\$s)");

    @Test
    public void pourcentsEchappesDansGuiEtMessages() throws Exception {
        List<String> bad = new ArrayList<>();
        for (String lang : new String[]{"en_us", "fr_fr"}) {
            JsonObject o;
            try (Reader r = Files.newBufferedReader(Paths.get("src/main/resources/assets/newreactors/lang/" + lang + ".json"),
                    StandardCharsets.UTF_8)) {
                o = JsonParser.parseReader(r).getAsJsonObject();
            }
            for (Map.Entry<String, com.google.gson.JsonElement> e : o.entrySet()) {
                String key = e.getKey();
                String v = e.getValue().getAsString().replace("%%", "");
                Pattern p = key.startsWith("gui.") ? BAD_GUI : key.startsWith("msg.") || key.startsWith("tooltip.") ? BAD_COMPONENT : null;
                if (p != null && p.matcher(v).find()) bad.add(lang + ": " + key + "=" + e.getValue().getAsString());
            }
        }
        assertTrue("« % » invalide : " + bad, bad.isEmpty());
    }
}
