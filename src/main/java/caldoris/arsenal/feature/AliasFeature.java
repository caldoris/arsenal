package caldoris.arsenal.feature;

import caldoris.arsenal.ConfigDir;
import caldoris.arsenal.util.Chat;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class AliasFeature {
    private AliasFeature() {}

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String, String> ALIASES = new TreeMap<>();
    private static boolean loaded = false;
    private static CommandDispatcher<FabricClientCommandSource> dispatcher;
    private static int depth = 0;

    private static Path file() {
        return ConfigDir.get().resolve("aliases.json");
    }

    private static synchronized void load() {
        if (loaded) return;
        loaded = true;
        try {
            if (!Files.exists(file())) return;
            JsonObject o = GSON.fromJson(Files.readString(file()), JsonObject.class);
            if (o != null) for (var e : o.entrySet()) ALIASES.put(e.getKey(), e.getValue().getAsString());
        } catch (IOException | RuntimeException e) {
            System.err.println("[Arsenal] couldn't read aliases.json: " + e);
        }
    }

    private static void save() {
        try {
            Files.createDirectories(file().getParent());
            JsonObject o = new JsonObject();
            for (var e : ALIASES.entrySet()) o.addProperty(e.getKey(), e.getValue());
            Files.writeString(file(), GSON.toJson(o));
        } catch (IOException e) {
            System.err.println("[Arsenal] couldn't save aliases.json: " + e);
        }
    }

    public static void registerAll(CommandDispatcher<FabricClientCommandSource> d) {
        load();
        dispatcher = d;
        for (String name : ALIASES.keySet()) addNode(name);
    }

    private static void addNode(String name) {
        if (dispatcher == null) return;
        CommandNode<FabricClientCommandSource> existing = dispatcher.getRoot().getChild(name);
        if (existing != null && !isAliasNode(existing)) return;
        if (existing != null) removeNode(dispatcher, name);
        dispatcher.register(builder(name,
                ctx -> run(ctx.getSource(), name, "", ctx.getInput()),
                ctx -> run(ctx.getSource(), name, StringArgumentType.getString(ctx, "args"), ctx.getInput())));
        addMerged(name);
    }

    private static <S> LiteralArgumentBuilder<S> builder(String name, com.mojang.brigadier.Command<S> bare, com.mojang.brigadier.Command<S> withArgs) {
        return LiteralArgumentBuilder.<S>literal(name).executes(bare)
                .then(RequiredArgumentBuilder.<S, String>argument("args", StringArgumentType.greedyString())
                        .suggests((ctx, b) -> suggestFor(name, ctx.getSource(), b))
                        .executes(withArgs));
    }

    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggestFor(
            String name, Object source, com.mojang.brigadier.suggestion.SuggestionsBuilder builder) {
        String target = ALIASES.get(name);
        if (target == null || dispatcher == null || !(source instanceof FabricClientCommandSource fs)) return builder.buildFuture();
        String text = target + " " + builder.getRemaining();
        int prefix = target.length() + 1;
        return dispatcher.getCompletionSuggestions(dispatcher.parse(text, fs)).thenApply(sugs -> {
            com.mojang.brigadier.suggestion.SuggestionsBuilder out = builder.createOffset(builder.getStart() + Math.max(0, sugs.getRange().getStart() - prefix));
            for (com.mojang.brigadier.suggestion.Suggestion sg : sugs.getList()) out.suggest(sg.getText());
            return out.build();
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static CommandDispatcher mergedTree() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getConnection() == null) return null;
            for (java.lang.reflect.Method m : mc.getConnection().getClass().getMethods()) {
                if (m.getParameterCount() == 0 && CommandDispatcher.class.isAssignableFrom(m.getReturnType())) {
                    return (CommandDispatcher) m.invoke(mc.getConnection());
                }
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            System.err.println("[Arsenal] couldn't reach the command tree: " + e);
        }
        return null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addMerged(String name) {
        CommandDispatcher merged = mergedTree();
        if (merged == null || merged == dispatcher) return;
        try {
            if (merged.getRoot().getChild(name) != null) removeNode(merged, name);
            merged.register(builder(name, ctx -> 0, ctx -> 0));
        } catch (RuntimeException e) {
            System.err.println("[Arsenal] couldn't add alias to the command tree: " + e);
        }
    }

    private static boolean isAliasNode(CommandNode<FabricClientCommandSource> n) {
        return ALIASES.containsKey(n.getName());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void removeNode(CommandDispatcher d, String name) {
        if (d == null) return;
        try {
            CommandNode root = d.getRoot();
            for (String fieldName : new String[]{"children", "literals", "arguments"}) {
                Field f = CommandNode.class.getDeclaredField(fieldName);
                f.setAccessible(true);
                ((Map<String, ?>) f.get(root)).remove(name);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            System.err.println("[Arsenal] couldn't remove alias node: " + e);
        }
    }

    private static int run(FabricClientCommandSource source, String name, String extra, String original) {
        String target = ALIASES.get(name);
        if (target == null) {
            sendToGame(original);
            return 1;
        }
        String cmd = extra.isEmpty() ? target : target + " " + extra;
        if (depth >= 5) {
            Chat.send(source, Chat.white("That alias calls itself too many times."));
            return 0;
        }
        depth++;
        try {
            if (dispatcher != null) {
                ParseResults<FabricClientCommandSource> parsed = dispatcher.parse(cmd, source);
                if (!parsed.getReader().canRead() && parsed.getExceptions().isEmpty() && parsed.getContext().getCommand() != null) {
                    dispatcher.execute(parsed);
                    return 1;
                }
            }
            sendToGame(cmd);
        } catch (Exception e) {
            Chat.send(source, Chat.white("That alias didn't work: " + e.getMessage()));
            return 0;
        } finally {
            depth--;
        }
        return 1;
    }

    private static void sendToGame(String command) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != null) mc.getConnection().sendCommand(command);
    }

    public static int add(FabricClientCommandSource source, String command, String rawName) {
        load();
        String name = rawName.trim().toLowerCase().replaceFirst("^/", "");
        String cmd = command.trim().replaceFirst("^/+", "");
        if (!name.matches("[a-z0-9_\\-]{1,32}")) {
            Chat.send(source, Chat.white("Alias names can only use letters, numbers, - and _."));
            return 0;
        }
        if (cmd.isEmpty()) {
            Chat.send(source, Chat.white("Give the command to run, in quotes."));
            return 0;
        }
        CommandNode<FabricClientCommandSource> existing = dispatcher == null ? null : dispatcher.getRoot().getChild(name);
        if (existing != null && !isAliasNode(existing)) {
            Chat.send(source, Chat.white("/" + name + " is already a command, so it can't be an alias."));
            return 0;
        }
        ALIASES.put(name, cmd);
        save();
        addNode(name);
        Chat.send(source, Chat.white("/" + name + " now runs ").append(Chat.gray(cmd)));
        return 1;
    }

    public static int remove(FabricClientCommandSource source, String rawName) {
        load();
        String name = rawName.trim().toLowerCase().replaceFirst("^/", "");
        if (ALIASES.remove(name) == null) {
            Chat.send(source, Chat.white("There is no alias called " + name + "."));
            return 0;
        }
        save();
        removeNode(dispatcher, name);
        removeNode(mergedTree(), name);
        Chat.send(source, Chat.white("Removed /" + name + "."));
        return 1;
    }

    public static int list(FabricClientCommandSource source) {
        load();
        if (ALIASES.isEmpty()) {
            Chat.send(source, Chat.white("No aliases yet."));
            return 1;
        }
        List<Component> lines = new ArrayList<>();
        lines.add(Chat.aqua("Aliases"));
        for (var e : ALIASES.entrySet()) {
            lines.add(Chat.white("/" + e.getKey() + " ").append(Chat.gray(e.getValue())));
        }
        Chat.sendLines(source, lines);
        return 1;
    }
}
