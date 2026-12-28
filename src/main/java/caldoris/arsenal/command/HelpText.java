package caldoris.arsenal.command;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class HelpText {
    private HelpText() {
    }

    record Line(String text, boolean white) {
    }

    private static Line w(String text) {
        return new Line(text, true);
    }

    private static Line g(String text) {
        return new Line(text, false);
    }

    record IndexEntry(String label, String topic) {
    }

    static final List<IndexEntry> INDEX = List.of(
            //#full
            new IndexEntry("/arsenal count", "count"),
            new IndexEntry("/arsenal scan", "scan"),
            new IndexEntry("/arsenal track", "track"),
            //#end
            new IndexEntry("/arsenal stop", "stop"),
            //#full
            new IndexEntry("/arsenal panic", "panic"),
            //#end
            new IndexEntry("/arsenal lightlevel", "lightlevel"),
            new IndexEntry("/arsenal rotation", "rotation"),
            new IndexEntry("/arsenal dimension", "dimension"),
            new IndexEntry("/arsenal help", "help"),
            //#full
            new IndexEntry("/arsenal enchant", "enchant"),
            //#end
            new IndexEntry("/arsenal kit", "kit"),
            new IndexEntry("/arsenal ping", "ping"),
            new IndexEntry("/arsenal alias", "alias"),
            new IndexEntry("/arsenal stack", "stack"),
            new IndexEntry("/arsenal note", "note"),
            new IndexEntry("/arsenal player", "player"),
            new IndexEntry("Larger Chat History", "chathistory"),
            new IndexEntry("Chat Panel", "chatpanel"),
            new IndexEntry("Chat Copy", "chatcopy"));

    record Extra(String title, List<IndexEntry> index, Map<String, Line[]> topics) {
    }

    private static List<Extra> extras;

    static synchronized List<Extra> extras() {
        if (extras != null) return extras;
        List<Extra> out = new java.util.ArrayList<>();
        for (net.fabricmc.loader.api.ModContainer mod : net.fabricmc.loader.api.FabricLoader.getInstance().getAllMods()) {
            if (mod.getMetadata().getId().equals("arsenal")) continue;
            try {
                net.fabricmc.loader.api.metadata.CustomValue v = mod.getMetadata().getCustomValue("arsenal-help");
                if (v == null || v.getType() != net.fabricmc.loader.api.metadata.CustomValue.CvType.OBJECT) continue;
                net.fabricmc.loader.api.metadata.CustomValue.CvObject d = v.getAsObject();
                List<IndexEntry> idx = new java.util.ArrayList<>();
                for (net.fabricmc.loader.api.metadata.CustomValue e : d.get("index").getAsArray()) {
                    var o = e.getAsObject();
                    idx.add(new IndexEntry(o.get("label").getAsString(), o.get("topic").getAsString()));
                }
                Map<String, Line[]> topics = new LinkedHashMap<>();
                for (var e : d.get("topics").getAsObject()) {
                    List<Line> ls = new java.util.ArrayList<>();
                    for (net.fabricmc.loader.api.metadata.CustomValue l : e.getValue().getAsArray()) {
                        var o = l.getAsObject();
                        ls.add(new Line(o.get("text").getAsString(), o.get("white").getAsBoolean()));
                    }
                    topics.put(e.getKey().toLowerCase(), ls.toArray(new Line[0]));
                }
                out.add(new Extra(d.get("title").getAsString(), idx, topics));
            } catch (RuntimeException ex) {
                System.err.println("[Arsenal] bad arsenal-help in " + mod.getMetadata().getId() + ": " + ex);
            }
        }
        extras = out;
        return out;
    }

    public static List<String> externalTopics() {
        List<String> out = new java.util.ArrayList<>();
        for (Extra x : extras()) out.addAll(x.topics().keySet());
        return out;
    }

    static final Map<String, Line[]> TOPICS = new LinkedHashMap<>();

    static {
        //#full
        TOPICS.put("count", new Line[]{
                w("/arsenal count <block|entity> [specific]"),
                g("Counts blocks or entities in loaded chunks."),
                g("Putting “player” in [specific] will allow you to pick a username."),
                g("Putting “item” in [specific] will allow you to pick certain items."),
                g("Leaving [specific] empty will instead give you the amounts of the top blocks/entities."),
                g("There are groups you can put into [specific] to search for multiple types of blocks/entities at the same time. For a list, use /arsenal help groups")
        });
        //#end
        //#full
        TOPICS.put("scan", new Line[]{
                w("/arsenal scan [continuous] [specific] [color] [amount]"),
                g("Finds the nearest blocks in loaded chunks and outlines them with a glow only you can see."),
                g("Leaving [continuous] out scans once."),
                g("A continuous scan keeps re-checking loaded chunks, adding new matches and dropping ones that are gone. It needs [specific], ignores [amount] and shows up to the nearest 500."),
                g("In a one-time scan, leaving [specific] empty will instead find the nearest blocks of any kind."),
                g("Leaving [color] empty will default it to the next unused color."),
                g("Leaving [amount] empty will default it to " + caldoris.arsenal.util.Tail.DEFAULT_AMOUNT + "."),
                g("There are groups you can put into [specific] to search for multiple types of blocks at the same time. For a list, use /arsenal help groups")
        });
        //#end
        //#full
        TOPICS.put("track", new Line[]{
                w("/arsenal track [continuous] [specific] [color] [amount]"),
                g("Finds the nearest entities in loaded chunks and gives them a glowing outline only you can see."),
                g("Leaving [continuous] out tracks once."),
                g("If the track is continuous, every matching entity will continue to be tracked as they come into your render distance. It ignores [amount]."),
                g("Putting “player” in [specific] will allow you to pick a username before the color."),
                g("Putting “item” in [specific] will allow you to pick certain items before the color."),
                g("Leaving [specific] empty will instead find the nearest entities of any kind."),
                g("Leaving [color] empty will default it to the next unused color."),
                g("Leaving [amount] empty will default it to " + caldoris.arsenal.util.Tail.DEFAULT_AMOUNT + "."),
                g("There are groups you can put into [specific] to search for multiple types of entities at the same time. For a list, use /arsenal help groups")
        });
        //#end
        TOPICS.put("alias", new Line[]{
                w("/arsenal alias \"<command>\" \"<name>\""),
                g("Makes /<name> run that command, e.g. /arsenal alias \"arsenal kit load axe\" \"axe\" makes /axe run /arsenal kit load axe. Anything you type after the alias is added on the end. Aliases are saved and still work after restarting the game."),
                w("/arsenal alias list"),
                g("Shows your aliases."),
                w("/arsenal alias remove <name>"),
                g("Deletes an alias.")
        });
        TOPICS.put("stack", new Line[]{
                w("/arsenal stack <number> [stack-size]"),
                g("Says how many stacks a number of items makes, e.g. 100 is 1 stack and 36 blocks."),
                g("Leaving [stack-size] empty will default it to 64.")
        });
        TOPICS.put("note", new Line[]{
                w("/arsenal note"),
                g("Opens your notebook shelf. Right-click a note for rename, duplicate, pin, export, tags (up to 5), color and delete. In Manual order you can drag notes to reorder them."),
                w("/arsenal note <name>"),
                g("Opens that note directly. Press Tab to see your notes."),
                g("Notes are shared between all worlds and servers. Export and Import as .txt open your computer's file window. Every note needs its own name.")
        });
        TOPICS.put("stop", new Line[]{
                w("/arsenal stop [name]"),
                g("Stops everything the mod currently has running, such as highlights, and tells you what stopped. Earlier chat messages stay."),
                g("Putting a [name] will stop only that one. Press Tab to see what is running right now.")
        });
        //#full
        TOPICS.put("panic", new Line[]{
                w("/arsenal panic"),
                g("Stops everything the mod currently has running, such as highlights, and removes this mod's messages (and its command errors) from your chat. Other mods' messages stay.")
        });
        //#end
        TOPICS.put("lightlevel", new Line[]{
                w("/arsenal lightlevel <level> [color] [amount]"),
                g("Finds the nearest solid blocks with nothing directly above them that have the specified light level, and outlines them with a glow only you can see."),
                g("Leaving [color] empty will default it to the next unused color."),
                g("Leaving [amount] empty will default it to " + caldoris.arsenal.feature.LightLevelFeature.DEFAULT_AMOUNT + "."),
                g("Putting numbers alone (e.g. 4) asks for an exact match, while including a < (e.g. <4) asks for every level below 4.")
        });
        TOPICS.put("rotation", new Line[]{
                w("/arsenal rotation <yaw> <pitch>"),
                g("Turns you to the specified yaw (-180 to 180) and pitch (-90 to 90).")
        });
        TOPICS.put("dimension", new Line[]{
                w("/arsenal dimension <overworld|nether|end> [x y z]"),
                g("Teleports you to another dimension. Without coordinates it converts yours the way portals do: overworld to nether divides x and z by 8, nether to overworld multiplies them by 8, and the End defaults to its spawn platform. Without coordinates it then moves you to the nearest safe spot (solid floor, room to stand, no lava or water), so your height and exact x/z may change."),
                g("Add x y z to choose where you land. Uses the server's /tp, so you need permission for it.")
        });
        TOPICS.put("help", new Line[]{
                w("/arsenal help [command]"),
                g("Explains a command in detail, or gives a list of all commands if you didn't include [command].")
        });
        //#full
        TOPICS.put("enchant", new Line[]{
                w("/arsenal enchant crackrng"),
                g("Throws ~12 items to crack the player's rng. Sprinting, gaining experience, eating, and many other things will change your rng, making it so you have to run this command again."),
                w("/arsenal enchant get <item> <enchant[:level]>"),
                g("Throws items until your next enchant (after a dummy enchant) will have the enchants you asked for."),
                g("Putting an enchant alone (e.g. knockback) asks for that enchant to be included, while including an ! (e.g. !knockback) asks for that enchant to be excluded. Enchants that weren't specified might or might not be there."),
                g("Putting a level (e.g. knockback:1) asks for that specific level of the enchant to be included."),
                g("Example command: /arsenal enchant get diamond_sword sharpness:4 fire_aspect:2 !knockback unbreaking:3"),
                w("/arsenal enchant stop"),
                g("Cancels a running crackrng or get.")
        });
        //#end
        TOPICS.put("kit", new Line[]{
                w("/arsenal kit list | save <name> | load <name> | delete <name>"),
                g("Saves and restores your whole inventory (hotbar, inventory, armor, offhand). Only works in creative mode."),
                g("Saving a kit will overwrite the previous kit with that name."),
                g("Loading a kit will delete any items you currently have in your inventory, since it replaces everything."),
                g("Kits are saved in config/arsenal/kits")
        });
        TOPICS.put("ping", new Line[]{
                w("/arsenal ping <player>"),
                g("Shows another player's ping.")
        });
        TOPICS.put("player", new Line[]{
                w("/arsenal player <name> <action>"),
                g("Spawns and controls fake players. This only works on servers with the mod installed."),
                w("/arsenal player <name> spawn [at <x y z> [facing <yaw pitch> [in <dimension>]]] [in <gamemode>]"),
                g("Spawns the player. (default: where you stand, in your game mode)."),
                w("/arsenal player <name> use|attack|jump|drop|dropStack|swapHands [once|continuous|interval <ticks>]"),
                g("Repeats that action. drop and dropStack also take all, mainhand, offhand or a slot number.")
        });
        TOPICS.put("chathistory", new Line[]{
                w("Raises vanilla's 100-line chat history to 10,000 lines.")
        });
        TOPICS.put("chatpanel", new Line[]{
                w("Chat Panel (click the ☺ button at the bottom right)"),
                g("Left Click to paste a symbol in chat, Right Click to favorite a symbol."),
                g("The notify tab will let you hear a sound when certain words are said, such as your username."),
                g("The unicode table opens a fullscreen menu with every unicode symbol, Left Click to paste a symbol in chat, Right Click to copy it to your clipboard.")
        });
        TOPICS.put("chatcopy", new Line[]{
                w("Ctrl + Left Click a chat message to copy the entire message."),
                w("Alt + Left Click a chat line to copy only that line."),
                g("Hold Shift as well (Ctrl + Shift or Alt + Shift) to copy it as a picture instead.")
        });
    }

    //#full
    private static final String[] BLOCK_GROUP_LABELS = {"Doors", "Trapdoors", "Buttons", "Pressure Plates", "Fences", "Fence Gates",
            "Walls", "Slabs", "Stairs", "Logs", "Wood", "Planks", "Leaves", "Saplings", "Signs", "Carpet", "Wool", "Concrete",
            "Concrete Powder", "Terracotta", "Glazed Terracotta", "Glass", "Glass Panes", "Beds", "Shulker Boxes", "Banners",
            "Stone Bricks", "Ores", "Storage"};
    private static final String[] ENTITY_GROUP_LABELS = {"Boats", "Chest Boats", "Minecarts", "Horses", "Fish"};
    //#end

    //#full
    private static String pretty(net.minecraft.resources.Identifier id) {
        StringBuilder sb = new StringBuilder();
        for (String part : id.getPath().split("_")) {
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }
    //#end

    //#full
    private static net.minecraft.network.chat.Component groupLine(String[] labels, boolean blocks) {
        net.minecraft.network.chat.MutableComponent line = caldoris.arsenal.util.Chat.gray("");
        for (int i = 0; i < labels.length; i++) {
            String key = labels[i].toLowerCase().replace(' ', '_');
            List<net.minecraft.resources.Identifier> ids = blocks
                    ? caldoris.arsenal.util.RegistryUtil.resolveBlockGroup(key)
                    : caldoris.arsenal.util.RegistryUtil.resolveEntityGroup(key);
            StringBuilder tip = new StringBuilder();
            for (net.minecraft.resources.Identifier id : ids) {
                if (tip.length() > 0) tip.append(", ");
                tip.append(pretty(id));
            }
            String tipText = tip.toString();
            line.append(net.minecraft.network.chat.Component.literal(labels[i]).withStyle(st -> st
                    .withColor(net.minecraft.ChatFormatting.GRAY)
                    .withHoverEvent(caldoris.arsenal.util.HoverTip.of(tipText.isEmpty() ? "(nothing)" : tipText))));
            if (i < labels.length - 1) line.append(caldoris.arsenal.util.Chat.gray(", "));
        }
        return line;
    }
    //#end

    static List<net.minecraft.network.chat.Component> render(String topic) {
        String t = topic.toLowerCase();
        List<net.minecraft.network.chat.Component> out = new java.util.ArrayList<>();
        //#full
        if (t.equals("group") || t.equals("groups")) {
            out.add(caldoris.arsenal.util.Chat.white("Blocks:"));
            out.add(groupLine(BLOCK_GROUP_LABELS, true));
            out.add(caldoris.arsenal.util.Chat.white("Entities:"));
            out.add(groupLine(ENTITY_GROUP_LABELS, false));
            return out;
        }
        //#end
        Line[] lines = TOPICS.get(t);
        if (lines == null) for (Extra x : extras()) if ((lines = x.topics().get(t)) != null) break;
        if (lines == null) return null;
        for (Line l : lines) out.add(l.white() ? caldoris.arsenal.util.Chat.white(l.text()) : caldoris.arsenal.util.Chat.gray(l.text()));
        return out;
    }
}
