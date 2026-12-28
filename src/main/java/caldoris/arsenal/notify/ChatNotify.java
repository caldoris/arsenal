package caldoris.arsenal.notify;

import caldoris.arsenal.Features;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ChatNotify {
    private ChatNotify() {
    }

    public static final class Rule {
        public String keyword = "";
        public boolean enabled = true;
        public boolean wholeMessage = false;
        public int color = 0xFFFF55;
        public String sound = "minecraft:block.note_block.pling";
        public int volume = 100;
        public int pitch = 100;
    }

    public record SoundChoice(String id, String label) {
    }

    public static final SoundChoice[] SOUNDS = {
            new SoundChoice("", "None"),
            new SoundChoice("minecraft:block.anvil.land", "Anvil"),
            new SoundChoice("minecraft:block.note_block.bell", "Bell"),
            new SoundChoice("minecraft:block.note_block.bit", "Bit"),
            new SoundChoice("minecraft:block.note_block.chime", "Chime"),
            new SoundChoice("minecraft:block.bell.use", "Church Bell"),
            new SoundChoice("minecraft:entity.arrow.hit_player", "Ding"),
            new SoundChoice("minecraft:block.note_block.harp", "Harp"),
            new SoundChoice("minecraft:block.note_block.pling", "Pling"),
    };

    public static String soundLabel(String id) {
        for (SoundChoice s : SOUNDS) if (s.id().equals(id)) return s.label();
        return id;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static List<Rule> rules;

    private static Path file() {
        return caldoris.arsenal.ConfigDir.get().resolve("chat-notify.json");
    }

    public static synchronized List<Rule> rules() {
        if (rules == null) {
            rules = new ArrayList<>();
            try {
                if (Files.exists(file())) {
                    Rule[] loaded = GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), Rule[].class);
                    if (loaded != null) for (Rule r : loaded) if (r != null && r.keyword != null) rules.add(r);
                }
            } catch (IOException | RuntimeException e) {
                System.err.println("[Arsenal] could not read chat-notify.json: " + e);
            }
        }
        return rules;
    }

    public static synchronized void save() {
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(rules()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("[Arsenal] could not write chat-notify.json: " + e);
        }
    }

    public static void play(Rule rule) {
        if (rule.sound == null || rule.sound.isEmpty()) return;
        Identifier id = Identifier.tryParse(rule.sound);
        if (id == null) return;
        Minecraft mc = Minecraft.getInstance();
        SoundEvent event = SoundEvent.createVariableRangeEvent(id);
        float pitch = Math.max(0.1f, rule.pitch / 100f);
        float remaining = Math.min(200, Math.max(0, rule.volume)) / 100f;
        while (remaining > 0.001f) {
            float v = Math.min(1f, remaining);
            mc.getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, v));
            remaining -= v;
        }
    }

    private static Component lastOutput = null;

    public static Component process(Component message) {
        if (message == null || message == lastOutput || Features.isDisabled("chatnotify")) return message;
        Component out = processInner(message);
        lastOutput = out;
        return out;
    }

    private static Component processInner(Component message) {
        List<Rule> list = rules();
        if (list.isEmpty()) return message;
        String text = message.getString().toLowerCase(Locale.ROOT);
        Component result = message;
        boolean played = false;
        for (Rule r : list) {
            if (!r.enabled || r.keyword.isBlank()) continue;
            if (!text.contains(r.keyword.toLowerCase(Locale.ROOT))) continue;
            result = highlight(result, r);
            if (!played && r.sound != null && !r.sound.isEmpty()) {
                played = true;
                play(r);
            }
        }
        return result;
    }

    private static Component highlight(Component message, Rule rule) {
        if (rule.wholeMessage) {
            MutableComponent wrapper = Component.empty();
            wrapper.append(message);
            wrapper.setStyle(Style.EMPTY.withColor(rule.color));
            return wrapper;
        }
        Pattern pattern = Pattern.compile(Pattern.quote(rule.keyword), Pattern.CASE_INSENSITIVE);
        MutableComponent out = Component.empty();
        message.visit((style, content) -> {
            Matcher m = pattern.matcher(content);
            int last = 0;
            while (m.find()) {
                if (m.start() > last) out.append(Component.literal(content.substring(last, m.start())).setStyle(style));
                out.append(Component.literal(m.group()).setStyle(style.withColor(rule.color)));
                last = m.end();
            }
            if (last < content.length()) out.append(Component.literal(content.substring(last)).setStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }
}
