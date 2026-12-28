package caldoris.arsenal.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
//#full
import caldoris.arsenal.feature.CounterFeature;
//#end
import caldoris.arsenal.feature.DimensionHop;
import caldoris.arsenal.Features;
//#full
import caldoris.arsenal.enchant.ChatUtil;
//#end
//#full
import caldoris.arsenal.enchant.EnchantEngine;
//#end
//#full
import caldoris.arsenal.enchant.PlayerRng;
//#end
//#full
import caldoris.arsenal.feature.FinderFeature;
//#end
import caldoris.arsenal.feature.KitFeature;
import caldoris.arsenal.feature.PingFeature;
import caldoris.arsenal.feature.SymbolsFeature;
import caldoris.arsenal.ArsenalClient;
import caldoris.arsenal.feature.LightLevelFeature;
import caldoris.arsenal.util.Chat;
import caldoris.arsenal.util.OverlayState;
import caldoris.arsenal.util.OverlaySuggestions;
//#full
import caldoris.arsenal.util.TargetType;
//#end
import caldoris.arsenal.util.Tail;

public final class ArsenalCommand {
    private ArsenalCommand() {
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> literal(String name) {
        return LiteralArgumentBuilder.literal(name);
    }

    private static <T> RequiredArgumentBuilder<FabricClientCommandSource, T> argument(String name, ArgumentType<T> type) {
        return RequiredArgumentBuilder.argument(name, type);
    }

    //#full
    private static final int MAX_SCAN = 150;
    private static final int MAX_TRACK = 150;
    //#end

    private static String str(CommandContext<FabricClientCommandSource> ctx, String name) {
        return StringArgumentType.getString(ctx, name);
    }

    //#full
    private static RequiredArgumentBuilder<FabricClientCommandSource, String> trackTail(String nameArg,
            com.mojang.brigadier.suggestion.SuggestionProvider<FabricClientCommandSource> suggestions, String kind, boolean cont) {
        return argument(nameArg, StringArgumentType.word()).suggests(suggestions)
                .executes(ctx -> runTrack(ctx, kind, str(ctx, nameArg), null, null, cont))
                .then(argument("color", StringArgumentType.word()).suggests(OverlaySuggestions.COLORS)
                        .executes(ctx -> runTrack(ctx, kind, str(ctx, nameArg), str(ctx, "color"), null, cont))
                        .then(argument("amount", IntegerArgumentType.integer(1, MAX_TRACK))
                                .executes(ctx -> runTrack(ctx, kind, str(ctx, nameArg), str(ctx, "color"), IntegerArgumentType.getInteger(ctx, "amount"), cont))));
    }
    //#end

    //#full
    private static LiteralArgumentBuilder<FabricClientCommandSource> trackBranches(LiteralArgumentBuilder<FabricClientCommandSource> b, boolean cont) {
        return b.executes(ctx -> runTrack(ctx, null, null, null, null, cont))
                .then(literal("player")
                        .executes(ctx -> runTrack(ctx, "player", null, null, null, cont))
                        .then(trackTail("playerName", OverlaySuggestions.ONLINE_PLAYERS, "player", cont)))
                .then(literal("item")
                        .executes(ctx -> runTrack(ctx, "item", null, null, null, cont))
                        .then(trackTail("itemId", OverlaySuggestions.ITEM_IDS, "item", cont)))
                .then(trackTail("specific", OverlaySuggestions.ENTITY_SPECIFIC, null, cont));
    }
    //#end

    //#full
    private static LiteralArgumentBuilder<FabricClientCommandSource> scanBranches(LiteralArgumentBuilder<FabricClientCommandSource> b, boolean cont) {
        return b.executes(ctx -> runScan(ctx, null, null, null, cont))
                .then(argument("specific", StringArgumentType.word()).suggests(OverlaySuggestions.BLOCK_SPECIFIC)
                        .executes(ctx -> runScan(ctx, str(ctx, "specific"), null, null, cont))
                        .then(argument("color", StringArgumentType.word()).suggests(OverlaySuggestions.COLORS)
                                .executes(ctx -> runScan(ctx, str(ctx, "specific"), str(ctx, "color"), null, cont))
                                .then(argument("amount", IntegerArgumentType.integer(1, MAX_SCAN))
                                        .executes(ctx -> runScan(ctx, str(ctx, "specific"), str(ctx, "color"), IntegerArgumentType.getInteger(ctx, "amount"), cont)))));
    }
    //#end

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        registerEm(dispatcher);
        caldoris.arsenal.feature.AliasFeature.registerAll(dispatcher);
    }

    private static void registerEm(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(literal("arsenal")
                .executes(ctx -> {
                    sendHelpIndex(ctx.getSource());
                    return 1;
                })

                .then(literal("help")
                        .executes(ctx -> {
                            sendHelpIndex(ctx.getSource());
                            return 1;
                        })
                        .then(argument("command", StringArgumentType.word())
                                .suggests(OverlaySuggestions.HELP_TOPICS)
                                .executes(ctx -> {
                                    sendHelpTopic(ctx.getSource(), StringArgumentType.getString(ctx, "command"));
                                    return 1;
                                })))

                //#full
                .then(literal("count")
                        .then(argument("type", StringArgumentType.word())
                                .suggests(OverlaySuggestions.TYPE)
                                .executes(ctx -> runCount(ctx, null, null))
                                .then(literal("player")
                                        .executes(ctx -> runCount(ctx, "player", null))
                                        .then(argument("playerName", StringArgumentType.word()).suggests(OverlaySuggestions.ONLINE_PLAYERS)
                                                .executes(ctx -> runCount(ctx, "player", StringArgumentType.getString(ctx, "playerName")))))
                                .then(literal("item")
                                        .executes(ctx -> runCount(ctx, "item", null))
                                        .then(argument("itemId", StringArgumentType.word()).suggests(OverlaySuggestions.ITEM_IDS)
                                                .executes(ctx -> runCount(ctx, "item", StringArgumentType.getString(ctx, "itemId")))))
                                .then(argument("specific", StringArgumentType.word()).suggests(OverlaySuggestions.specific("type"))
                                        .executes(ctx -> runCount(ctx, null, StringArgumentType.getString(ctx, "specific"))))))
                //#end

                //#full
                .then(scanBranches(literal("scan"), false)
                        .then(scanBranches(literal("continuous"), true)))

                .then(trackBranches(literal("track"), false)
                        .then(trackBranches(literal("continuous"), true)))
                //#end

                .then(caldoris.arsenal.player.PlayerCommand.clientTree())

                .then(literal("stack")
                        .then(argument("count", com.mojang.brigadier.arguments.LongArgumentType.longArg(0))
                                .executes(gated("stack", ctx -> caldoris.arsenal.feature.StackFeature.run(ctx.getSource(),
                                        com.mojang.brigadier.arguments.LongArgumentType.getLong(ctx, "count"), 64)))
                                .then(argument("stackSize", IntegerArgumentType.integer(1, 64))
                                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(new String[]{"1", "16", "64"}, b))
                                        .executes(gated("stack", ctx -> caldoris.arsenal.feature.StackFeature.run(ctx.getSource(),
                                                com.mojang.brigadier.arguments.LongArgumentType.getLong(ctx, "count"),
                                                IntegerArgumentType.getInteger(ctx, "stackSize")))))))

                .then(literal("note")
                        .executes(gated("note", ctx -> {
                            caldoris.arsenal.ArsenalClient.pendingScreen = new caldoris.arsenal.notes.NoteShelfScreen();
                            return 1;
                        }))
                        .then(argument("name", StringArgumentType.greedyString())
                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(caldoris.arsenal.notes.NoteStore.titles(), b))
                                .executes(gated("note", ctx -> {
                                    String name = str(ctx, "name");
                                    caldoris.arsenal.notes.NoteStore.Meta m = caldoris.arsenal.notes.NoteStore.find(name);
                                    if (m == null) {
                                        Chat.error(ctx.getSource(), "No note called " + name);
                                        return 0;
                                    }
                                    caldoris.arsenal.notes.NoteStore.Note n = caldoris.arsenal.notes.NoteStore.load(m.id);
                                    if (n == null) {
                                        Chat.error(ctx.getSource(), "Couldn't read that note.");
                                        return 0;
                                    }
                                    caldoris.arsenal.ArsenalClient.pendingScreen = new caldoris.arsenal.notes.NoteEditorScreen(n, new caldoris.arsenal.notes.NoteShelfScreen());
                                    return 1;
                                }))))

                .then(literal("alias")
                        .then(literal("list").executes(gated("alias", ctx -> caldoris.arsenal.feature.AliasFeature.list(ctx.getSource()))))
                        .then(literal("remove")
                                .then(argument("name", StringArgumentType.word())
                                        .executes(gated("alias", ctx -> caldoris.arsenal.feature.AliasFeature.remove(ctx.getSource(), str(ctx, "name"))))))
                        .then(argument("command", StringArgumentType.string())
                                .then(argument("name", StringArgumentType.string())
                                        .executes(gated("alias", ctx -> caldoris.arsenal.feature.AliasFeature.add(ctx.getSource(), str(ctx, "command"), str(ctx, "name")))))))

                .then(literal("stop")
                        .executes(ctx -> {
                            java.util.List<OverlayState.Highlight> was = OverlayState.stopAll();
                            if (was.isEmpty()) {
                                Chat.send(ctx.getSource(), Chat.white("Nothing is running."));
                            } else {
                                for (OverlayState.Highlight h : was) Chat.send(ctx.getSource(), OverlayState.stoppedMessage(h));
                            }
                            return 1;
                        })
                        .then(argument("what", StringArgumentType.word())
                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(OverlayState.stopKeys(), b))
                                .executes(ctx -> {
                                    String what = str(ctx, "what");
                                    OverlayState.Highlight stopped = OverlayState.stopOne(what);
                                    if (stopped == null) {
                                        Chat.error(ctx.getSource(), "Nothing called " + what + " is running.");
                                        return 0;
                                    }
                                    Chat.send(ctx.getSource(), OverlayState.stoppedMessage(stopped));
                                    return 1;
                                })))

                //#full
                .then(literal("panic")
                        .executes(ctx -> {
                            OverlayState.stopAll();
                            Chat.deleteAllFromChat();
                            return 1;
                        }))
                //#end

                .then(literal("rotation")
                        .then(argument("yaw", FloatArgumentType.floatArg(-180, 180))
                                .then(argument("pitch", FloatArgumentType.floatArg(-90, 90))
                                        .executes(gated("rotation", ctx -> {
                                            float yaw = FloatArgumentType.getFloat(ctx, "yaw");
                                            float pitch = FloatArgumentType.getFloat(ctx, "pitch");
                                            LocalPlayer player = ctx.getSource().getPlayer();
                                            player.setYRot(yaw);
                                            player.setXRot(pitch);
                                            player.setYHeadRot(yaw);
                                            Chat.send(ctx.getSource(), Chat.white(
                                                    String.format("Rotated to yaw=%.1f pitch=%.1f", yaw, pitch)));
                                            return 1;
                                        })))))

                .then(literal("lightlevel")
                        .then(argument("level", LightLevelArgument.level())
                                .executes(ctx -> runLightLevel(ctx, null, null))
                                .then(argument("color", StringArgumentType.word()).suggests(OverlaySuggestions.COLORS)
                                        .executes(ctx -> runLightLevel(ctx, str(ctx, "color"), null))
                                        .then(argument("amount", IntegerArgumentType.integer(1, 100))
                                                .executes(ctx -> runLightLevel(ctx, str(ctx, "color"), IntegerArgumentType.getInteger(ctx, "amount")))))))

                .then(literal("dimension")
                        .then(argument("dimension", StringArgumentType.word())
                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(new String[]{"overworld", "nether", "end"}, b))
                                .executes(gated("dimension", ctx -> runDimension(ctx, null)))
                                .then(argument("x", DoubleArgumentType.doubleArg())
                                        .then(argument("y", DoubleArgumentType.doubleArg())
                                                .then(argument("z", DoubleArgumentType.doubleArg())
                                                        .executes(gated("dimension", ctx -> runDimension(ctx, new double[]{
                                                                DoubleArgumentType.getDouble(ctx, "x"),
                                                                DoubleArgumentType.getDouble(ctx, "y"),
                                                                DoubleArgumentType.getDouble(ctx, "z")}))))))))

                .then(literal("ping")
                        .then(argument("player", StringArgumentType.word()).suggests(OverlaySuggestions.ONLINE_PLAYERS)
                                .executes(gated("ping", ctx -> {
                                    PingFeature.ping(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                                    return 1;
                                }))))

                .then(literal("kit")
                        .then(literal("list").executes(gated("kit", ctx -> {
                            KitFeature.list(ctx.getSource());
                            return 1;
                        })))
                        .then(literal("save")
                                .then(argument("name", StringArgumentType.word())
                                        .executes(gated("kit", ctx -> {
                                            KitFeature.save(ctx.getSource(), StringArgumentType.getString(ctx, "name"));
                                            return 1;
                                        }))))
                        .then(literal("load")
                                .then(argument("name", StringArgumentType.word()).suggests(OverlaySuggestions.KIT_NAMES)
                                        .executes(gated("kit", ctx -> {
                                            KitFeature.load(ctx.getSource(), StringArgumentType.getString(ctx, "name"));
                                            return 1;
                                        }))))
                        .then(literal("delete")
                                .then(argument("name", StringArgumentType.word()).suggests(OverlaySuggestions.KIT_NAMES)
                                        .executes(gated("kit", ctx -> {
                                            KitFeature.delete(ctx.getSource(), StringArgumentType.getString(ctx, "name"));
                                            return 1;
                                        })))))

                //#full
                .then(buildEnchant())
                //#end
        );
    }

    //#full
    private static LiteralArgumentBuilder<FabricClientCommandSource> buildEnchant() {
        return literal("enchant")
                .then(literal("crackrng").executes(gated("enchant", ctx -> {
                    ChatUtil.setSource(ctx.getSource());
                    EnchantEngine.startCrackRng();
                    return 1;
                })))
                .then(literal("stop").executes(gated("enchant", ctx -> {
                    ChatUtil.setSource(ctx.getSource());
                    EnchantEngine.stop();
                    Chat.send(ctx.getSource(), Chat.white("Stopped."));
                    return 1;
                })))
                .then(literal("get")
                        .then(argument("item", StringArgumentType.word()).suggests(OverlaySuggestions.ENCHANTABLE_ITEMS)
                                .then(argument("enchantments", StringArgumentType.greedyString())
                                        .suggests(OverlaySuggestions.ENCHANT_SPECS)
                                        .executes(gated("enchant", ctx -> runManipulate(ctx, false))))));
    }
    //#end

    //#full
    private static int runManipulate(CommandContext<FabricClientCommandSource> ctx, boolean simulate) {
        ChatUtil.setSource(ctx.getSource());
        var source = ctx.getSource();
        var resolved = caldoris.arsenal.util.RegistryUtil.resolveItemId(StringArgumentType.getString(ctx, "item"));
        if (resolved.isEmpty()) {
            Chat.error(source, "Unknown item.");
            return 0;
        }
        net.minecraft.world.item.Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(resolved.get())
                .map(net.minecraft.core.Holder.Reference::value).orElseThrow();

        var registry = source.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        java.util.List<net.minecraft.world.item.enchantment.Enchantment> wanted = new java.util.ArrayList<>();
        java.util.List<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>> positiveHolders = new java.util.ArrayList<>();
        java.util.List<Integer> levels = new java.util.ArrayList<>();
        java.util.List<Boolean> negated = new java.util.ArrayList<>();
        for (String part : StringArgumentType.getString(ctx, "enchantments").trim().split("\\s+")) {
            if (part.isEmpty()) continue;
            boolean neg = part.startsWith("!");
            String name = neg ? part.substring(1) : part;
            int lvl = -1;
            int colon = name.lastIndexOf(':');
            if (colon > 0 && name.substring(colon + 1).matches("\\d+")) {
                lvl = Integer.parseInt(name.substring(colon + 1));
                name = name.substring(0, colon);
            }
            var id = net.minecraft.resources.Identifier.tryParse(name.contains(":") ? name : "minecraft:" + name);
            var holder = id == null ? java.util.Optional.<net.minecraft.core.Holder.Reference<net.minecraft.world.item.enchantment.Enchantment>>empty() : registry.get(id);
            if (holder.isEmpty()) {
                Chat.error(source, "Unknown enchantment: " + name);
                return 0;
            }
            if (!neg) {
                if (!OverlaySuggestions.tableApplicable(item, holder.get())) {
                    Chat.error(source, name + " can't be rolled on that item at an enchanting table.");
                    return 0;
                }
                if (!OverlaySuggestions.compatibleWithAll(holder.get(), positiveHolders)) {
                    Chat.error(source, name + " can't be combined with the other enchantments you asked for.");
                    return 0;
                }
                positiveHolders.add(holder.get());
                if (lvl > OverlaySuggestions.maxTableLevel(item, holder.get())) {
                    Chat.error(source, name + ":" + lvl + " is too high for a table (max "
                            + OverlaySuggestions.maxTableLevel(item, holder.get()) + " for that item).");
                    return 0;
                }
            }
            wanted.add(holder.get().value());
            levels.add(lvl);
            negated.add(neg);
        }
        if (wanted.isEmpty()) {
            Chat.error(source, "Give at least one enchantment, e.g. sharpness:5 !fire_aspect unbreaking.");
            return 0;
        }
        EnchantEngine.manipulate(item, list -> {
            for (int i = 0; i < wanted.size(); i++) {
                boolean present = false;
                for (var inst : list) {
                    if (inst.enchantment().value() == wanted.get(i) && (levels.get(i) < 0 || inst.level() == levels.get(i))) {
                        present = true;
                        break;
                    }
                }
                if (present == negated.get(i)) return false;
            }
            return true;
        }, simulate);
        return 1;
    }
    //#end

    private static Command<FabricClientCommandSource> gated(String key, Command<FabricClientCommandSource> inner) {
        return ctx -> {
            if (Features.isDisabled(key)) {
                Chat.error(ctx.getSource(), "This feature (" + key + ") is disabled by the server.");
                return 0;
            }
            return inner.run(ctx);
        };
    }

    //#full
    private static String typeOf(CommandContext<FabricClientCommandSource> ctx) {
        return StringArgumentType.getString(ctx, "type");
    }
    //#end

    //#full
    private static int runCount(CommandContext<FabricClientCommandSource> ctx, String kind, String detail) {
        FabricClientCommandSource source = ctx.getSource();
        TargetType type = TargetType.parse(typeOf(ctx));
        if (type == null) {
            Chat.error(source, "Type must be 'block' or 'entity'.");
            return 0;
        }
        if (locked(source, "count", kind != null ? kind : type == TargetType.BLOCK ? "block" : "entity")) return 0;
        CounterFeature.count(source, type, kind, detail);
        return 1;
    }
    //#end

    //#full
    private static int runScan(CommandContext<FabricClientCommandSource> ctx, String specific, String second, Integer third, boolean continuous) {
        FabricClientCommandSource source = ctx.getSource();
        if (locked(source, "scan", null)) return 0;
        Tail tail = Tail.parse(second, third);
        if (tail.error() != null) {
            Chat.error(source, tail.error());
            return 0;
        }
        FinderFeature.scan(source, specific, tail.color(), Math.min(MAX_SCAN, tail.amount()), continuous);
        return 1;
    }
    //#end

    //#full
    private static int runTrack(CommandContext<FabricClientCommandSource> ctx, String kind, String detail, String second, Integer third, boolean continuous) {
        FabricClientCommandSource source = ctx.getSource();
        if (locked(source, "track", kind == null ? "entity" : kind)) return 0;
        Tail tail = Tail.parse(second, third);
        if (tail.error() != null) {
            Chat.error(source, tail.error());
            return 0;
        }
        FinderFeature.track(source, kind, detail, tail.color(), Math.min(MAX_TRACK, tail.amount()), continuous);
        return 1;
    }
    //#end

    private static boolean locked(FabricClientCommandSource source, String command, String part) {
        for (String key : part == null ? new String[]{command} : new String[]{command, command + "." + part}) {
            if (Features.isDisabled(key)) {
                Chat.error(source, "This feature (" + key + ") is disabled by the server.");
                return true;
            }
        }
        return false;
    }

    private static int runLightLevel(CommandContext<FabricClientCommandSource> ctx, String second, Integer third) {
        FabricClientCommandSource source = ctx.getSource();
        if (Features.isDisabled("lightlevel")) {
            Chat.error(source, "This feature (lightlevel) is disabled by the server.");
            return 0;
        }
        Tail tail = Tail.parse(second, third);
        if (tail.error() != null) {
            Chat.error(source, tail.error());
            return 0;
        }
        boolean amountGiven = third != null || (second != null && second.matches("\\d+"));
        int amount = amountGiven ? tail.amount() : LightLevelFeature.DEFAULT_AMOUNT;
        String error = LightLevelFeature.scan(source, LightLevelArgument.getLevel(ctx, "level"), tail.color(), Math.min(100, amount));
        if (error != null) {
            Chat.error(source, error);
            return 0;
        }
        return 1;
    }

    private static int runDimension(CommandContext<FabricClientCommandSource> ctx, double[] coords) {
        FabricClientCommandSource source = ctx.getSource();
        LocalPlayer player = source.getPlayer();
        String want = StringArgumentType.getString(ctx, "dimension").toLowerCase(java.util.Locale.ROOT);
        String id;
        switch (want) {
            case "overworld", "over_world" -> id = "overworld";
            case "nether", "the_nether" -> id = "the_nether";
            case "end", "the_end" -> id = "the_end";
            default -> {
                Chat.error(source, "Dimension must be overworld, nether or end.");
                return 0;
            }
        }
        String here = player.level().dimension().toString();
        String current = here.contains("the_nether") ? "the_nether" : here.contains("the_end") ? "the_end" : "overworld";
        if (coords == null) {
            if (current.equals(id)) {
                Chat.error(source, "You're already in that dimension. Add coordinates to go somewhere in it.");
                return 0;
            }
            if (id.equals("the_end")) {
                coords = new double[]{100.5, 50, 0.5};
            } else {
                double k = current.equals("overworld") && id.equals("the_nether") ? 0.125
                        : current.equals("the_nether") && id.equals("overworld") ? 8.0 : 1.0;
                DimensionHop.begin(source, id, Math.floor(player.getX() * k), player.getY(), Math.floor(player.getZ() * k));
                return 1;
            }
        }
        player.connection.sendCommand(String.format(java.util.Locale.ROOT, "execute in minecraft:%s run tp @s %.2f %.2f %.2f", id, coords[0], coords[1], coords[2]));
        return 1;
    }

    private static void sendHelpIndex(FabricClientCommandSource source) {
        Chat.send(source, Chat.aqua("=== Arsenal ==="));
        for (HelpText.IndexEntry entry : HelpText.INDEX) {
            String command = "/arsenal help " + entry.topic();
            Chat.send(source, Component.literal(entry.label()).withStyle(style -> style
                    .withColor(ChatFormatting.WHITE)
                    .withClickEvent(new ClickEvent.RunCommand(command))
                    .withHoverEvent(new HoverEvent.ShowText(Component.literal("Click for details on " + entry.label())))));
        }
        for (HelpText.Extra x : HelpText.extras()) {
            Chat.send(source, Chat.aqua("=== " + x.title() + " ==="));
            for (HelpText.IndexEntry entry : x.index()) {
                String command = "/arsenal help " + entry.topic();
                Chat.send(source, Component.literal(entry.label()).withStyle(style -> style
                        .withColor(ChatFormatting.WHITE)
                        .withClickEvent(new ClickEvent.RunCommand(command))
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal("Click for details on " + entry.label())))));
            }
        }
        Chat.send(source, Chat.gray("Run /arsenal help <command> for details on any of the above."));
    }

    private static void sendHelpTopic(FabricClientCommandSource source, String topic) {
        java.util.List<Component> lines = HelpText.render(topic);
        if (lines == null) {
            Chat.error(source, "No such command: " + topic);
            return;
        }
        for (Component line : lines) Chat.send(source, line);
    }
}
