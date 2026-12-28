package caldoris.arsenal;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class ServerConfig {
    private ServerConfig() {
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static List<String> loadDisabled() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("arsenal-server.json");
        List<String> result = new ArrayList<>();
        try {
            if (!Files.exists(file)) {
                JsonObject def = new JsonObject();
                def.add("disabled", new JsonArray());
                JsonArray all = new JsonArray();
                for (String k : Features.ALL_KEYS) all.add(k);
                def.add("_available_keys", all);
                Files.createDirectories(file.getParent());
                Files.writeString(file, GSON.toJson(def));
                return result;
            }
            JsonObject obj = GSON.fromJson(Files.readString(file), JsonObject.class);
            if (obj != null && obj.has("disabled")) {
                for (JsonElement e : obj.getAsJsonArray("disabled")) result.add(e.getAsString().toLowerCase());
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[Arsenal] Could not read arsenal-server.json: " + e);
        }
        return result;
    }
}
