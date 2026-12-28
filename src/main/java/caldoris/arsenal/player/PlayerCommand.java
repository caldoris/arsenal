package caldoris.arsenal.player;

import caldoris.arsenal.player.EntityPlayerActionPack.Action;
import caldoris.arsenal.player.EntityPlayerActionPack.ActionType;
import caldoris.arsenal.util.Chat;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.GameModeArgument;
import net.minecraft.commands.arguments.coordinates.RotationArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.OldUsersConverter;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import static net.minecraft.commands.SharedSuggestionProvider.suggest;

public final class PlayerCommand {
    private PlayerCommand() {}

    private interface Runner<S> {
        Command<S> run(Command<CommandSourceStack> real);
    }

    private static final CommandDispatcher<CommandSourceStack> SERVER = new CommandDispatcher<>();

    static {
        SERVER.register(tree(real -> real));
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> clientTree() {
        return tree(real -> ctx -> forward(ctx));
    }

    private static int forward(CommandContext<FabricClientCommandSource> ctx) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) {
            Chat.send(ctx.getSource(), Chat.white("Fake players only work in singleplayer or on a world you host."));
            return 0;
        }
        String input = ctx.getInput();
        int i = input.indexOf(" player ");
        if (i < 0) return 0;
        String rest = "player " + input.substring(i + " player ".length()).trim();
        java.util.UUID me = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayer(me);
            if (sp == null) return;
            try {
                SERVER.execute(rest, sp.createCommandSourceStack());
            } catch (CommandSyntaxException e) {
                FakePlayers.say(e.getMessage());
            } catch (Throwable t) {
                FakePlayers.LOG.error("player command failed", t);
                FakePlayers.say("That player command failed (see the log).");
            }
        });
        return 1;
    }

    private static <S extends SharedSuggestionProvider> LiteralArgumentBuilder<S> tree(Runner<S> r) {
        return LiteralArgumentBuilder.<S>literal("player")
                .then(arg(r, "player", StringArgumentType.word())
                        .suggests((c, b) -> suggest(names(c.getSource()), b))
                        .then(lit("stop", r, manipulation(EntityPlayerActionPack::stopAll)))
                        .then(action("use", ActionType.USE, r))
                        .then(action("jump", ActionType.JUMP, r))
                        .then(action("attack", ActionType.ATTACK, r))
                        .then(action("drop", ActionType.DROP_ITEM, r))
                        .then(dropTree("drop", false, r))
                        .then(action("dropStack", ActionType.DROP_STACK, r))
                        .then(dropTree("dropStack", true, r))
                        .then(action("swapHands", ActionType.SWAP_HANDS, r))
                        .then(LiteralArgumentBuilder.<S>literal("hotbar")
                                .then(arg(r, "slot", IntegerArgumentType.integer(1, 9))
                                        .executes(r.run(c -> manipulate(c, ap -> ap.setSlot(IntegerArgumentType.getInteger(c, "slot")))))))
                        .then(lit("kill", r, PlayerCommand::kill))
                        .then(lit("mount", r, manipulation(ap -> ap.mount(true)))
                                .then(lit("anything", r, manipulation(ap -> ap.mount(false)))))
                        .then(lit("dismount", r, manipulation(EntityPlayerActionPack::dismount)))
                        .then(lit("sneak", r, manipulation(ap -> ap.setSneaking(true))))
                        .then(lit("unsneak", r, manipulation(ap -> ap.setSneaking(false))))
                        .then(lit("sprint", r, manipulation(ap -> ap.setSprinting(true))))
                        .then(lit("unsprint", r, manipulation(ap -> ap.setSprinting(false))))
                        .then(LiteralArgumentBuilder.<S>literal("look")
                                .then(lit("north", r, manipulation(ap -> ap.look(Direction.NORTH))))
                                .then(lit("south", r, manipulation(ap -> ap.look(Direction.SOUTH))))
                                .then(lit("east", r, manipulation(ap -> ap.look(Direction.EAST))))
                                .then(lit("west", r, manipulation(ap -> ap.look(Direction.WEST))))
                                .then(lit("up", r, manipulation(ap -> ap.look(Direction.UP))))
                                .then(lit("down", r, manipulation(ap -> ap.look(Direction.DOWN))))
                                .then(LiteralArgumentBuilder.<S>literal("at")
                                        .then(arg(r, "position", Vec3Argument.vec3())
                                                .executes(r.run(c -> manipulate(c, ap -> ap.lookAt(Vec3Argument.getVec3(c, "position")))))))
                                .then(arg(r, "direction", RotationArgument.rotation())
                                        .executes(r.run(c -> manipulate(c, ap -> ap.look(RotationArgument.getRotation(c, "direction").getRotation(c.getSource())))))))
                        .then(LiteralArgumentBuilder.<S>literal("turn")
                                .then(lit("left", r, manipulation(ap -> ap.turn(-90, 0))))
                                .then(lit("right", r, manipulation(ap -> ap.turn(90, 0))))
                                .then(lit("back", r, manipulation(ap -> ap.turn(180, 0))))
                                .then(arg(r, "rotation", RotationArgument.rotation())
                                        .executes(r.run(c -> manipulate(c, ap -> ap.turn(RotationArgument.getRotation(c, "rotation").getRotation(c.getSource())))))))
                        .then(lit("move", r, manipulation(EntityPlayerActionPack::stopMovement))
                                .then(lit("forward", r, manipulation(ap -> ap.setForward(1))))
                                .then(lit("backward", r, manipulation(ap -> ap.setForward(-1))))
                                .then(lit("left", r, manipulation(ap -> ap.setStrafing(1))))
                                .then(lit("right", r, manipulation(ap -> ap.setStrafing(-1)))))
                        .then(lit("spawn", r, PlayerCommand::spawn)
                                .then(LiteralArgumentBuilder.<S>literal("in")
                                        .then(arg(r, "gamemode", GameModeArgument.gameMode())
                                                .executes(r.run(PlayerCommand::spawn))))
                                .then(LiteralArgumentBuilder.<S>literal("at")
                                        .then(arg(r, "position", Vec3Argument.vec3())
                                                .executes(r.run(PlayerCommand::spawn))
                                                .then(LiteralArgumentBuilder.<S>literal("facing")
                                                        .then(arg(r, "direction", RotationArgument.rotation())
                                                                .executes(r.run(PlayerCommand::spawn))
                                                                .then(LiteralArgumentBuilder.<S>literal("in")
                                                                        .then(arg(r, "dimension", DimensionArgument.dimension())
                                                                                .executes(r.run(PlayerCommand::spawn))
                                                                                .then(LiteralArgumentBuilder.<S>literal("in")
                                                                                        .then(arg(r, "gamemode", GameModeArgument.gameMode())
                                                                                                .executes(r.run(PlayerCommand::spawn)))))))))))
                );
    }

    private static <S extends SharedSuggestionProvider> LiteralArgumentBuilder<S> lit(String name, Runner<S> r, Command<CommandSourceStack> real) {
        return LiteralArgumentBuilder.<S>literal(name).executes(r.run(real));
    }

    private static <S extends SharedSuggestionProvider> LiteralArgumentBuilder<S> action(String name, ActionType type, Runner<S> r) {
        return LiteralArgumentBuilder.<S>literal(name)
                .executes(r.run(manipulation(ap -> ap.start(type, Action.once()))))
                .then(lit("once", r, manipulation(ap -> ap.start(type, Action.once()))))
                .then(lit("continuous", r, manipulation(ap -> ap.start(type, Action.continuous()))))
                .then(LiteralArgumentBuilder.<S>literal("interval")
                        .then(arg(r, "ticks", IntegerArgumentType.integer(1))
                                .executes(r.run(c -> manipulate(c, ap -> ap.start(type, Action.interval(IntegerArgumentType.getInteger(c, "ticks"))))))));
    }

    private static <S extends SharedSuggestionProvider> LiteralArgumentBuilder<S> dropTree(String name, boolean all, Runner<S> r) {
        return LiteralArgumentBuilder.<S>literal(name)
                .then(lit("all", r, manipulation(ap -> ap.drop(-2, all))))
                .then(lit("mainhand", r, manipulation(ap -> ap.drop(-1, all))))
                .then(lit("offhand", r, manipulation(ap -> ap.drop(40, all))))
                .then(arg(r, "slot", IntegerArgumentType.integer(0, 40))
                        .executes(r.run(c -> manipulate(c, ap -> ap.drop(IntegerArgumentType.getInteger(c, "slot"), all)))));
    }

    private static <S, T> com.mojang.brigadier.builder.RequiredArgumentBuilder<S, T> arg(Runner<S> pin, String name, com.mojang.brigadier.arguments.ArgumentType<T> type) {
        return com.mojang.brigadier.builder.RequiredArgumentBuilder.argument(name, type);
    }

    private static Set<String> names(SharedSuggestionProvider source) {
        java.util.Map<String, String> byLower = new java.util.LinkedHashMap<>();
        for (String n : source.getOnlinePlayerNames()) byLower.put(n.toLowerCase(java.util.Locale.ROOT), n);
        java.util.List<String> rest = new java.util.ArrayList<>(java.util.List.of("Steve", "Alex"));
        rest.addAll(FakePlayers.NAMES);
        for (String n : rest) {
            String k = n.toLowerCase(java.util.Locale.ROOT);
            String have = byLower.get(k);
            if (have == null || (!n.equals(k) && have.equals(k) && !source.getOnlinePlayerNames().contains(have))) byLower.put(k, n);
        }
        return new LinkedHashSet<>(byLower.values());
    }

    private static ServerPlayer getPlayer(CommandContext<CommandSourceStack> context) {
        String playerName = StringArgumentType.getString(context, "player");
        return context.getSource().getServer().getPlayerList().getPlayerByName(playerName);
    }

    private static boolean cantManipulate(CommandContext<CommandSourceStack> context) {
        if (getPlayer(context) == null) {
            FakePlayers.say("Can only manipulate existing players");
            return true;
        }
        return false;
    }

    private static boolean cantReMove(CommandContext<CommandSourceStack> context) {
        if (cantManipulate(context)) return true;
        if (getPlayer(context) instanceof EntityPlayerMPFake) return false;
        FakePlayers.say("Only fake players can be moved or killed");
        return true;
    }

    private static boolean cantSpawn(CommandContext<CommandSourceStack> context) {
        String playerName = StringArgumentType.getString(context, "player");
        MinecraftServer server = context.getSource().getServer();
        PlayerList manager = server.getPlayerList();
        if (EntityPlayerMPFake.isSpawningPlayer(playerName)) {
            FakePlayers.say("Player " + playerName + " is currently logging on");
            return true;
        }
        if (manager.getPlayerByName(playerName) != null) {
            FakePlayers.say("Player " + playerName + " is already logged on");
            return true;
        }
        UUID uuid = OldUsersConverter.convertMobOwnerIfNecessary(server, playerName);
        if (uuid == null) uuid = UUIDUtil.createOfflinePlayerUUID(playerName);
        NameAndId profile = server.services().nameToIdCache().get(uuid).orElse(null);
        if (profile == null) profile = new NameAndId(UUIDUtil.createOfflinePlayerUUID(playerName), playerName);
        if (manager.getBans().isBanned(profile)) {
            FakePlayers.say("Player " + playerName + " is banned on this server");
            return true;
        }
        return false;
    }

    private static int kill(CommandContext<CommandSourceStack> context) {
        if (cantReMove(context)) return 0;
        ServerPlayer player = getPlayer(context);
        player.kill(player.level());
        return 1;
    }

    private interface Getter<T> {
        T get() throws CommandSyntaxException;
    }

    private static <T> T orDefault(Getter<T> getter, T defaultValue) throws CommandSyntaxException {
        try {
            return getter.get();
        } catch (IllegalArgumentException e) {
            return defaultValue;
        }
    }

    private static int spawn(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        if (cantSpawn(context)) return 0;
        CommandSourceStack source = context.getSource();
        Vec3 pos = orDefault(() -> Vec3Argument.getVec3(context, "position"), source.getPosition());
        Vec2 facing = orDefault(() -> RotationArgument.getRotation(context, "direction").getRotation(source), source.getRotation());
        ResourceKey<Level> dimType = orDefault(() -> DimensionArgument.getDimension(context, "dimension").dimension(), source.getLevel().dimension());
        GameType mode = GameType.CREATIVE;
        boolean flying = false;
        if (source.getEntity() instanceof ServerPlayer sender) {
            mode = sender.gameMode.getGameModeForPlayer();
            flying = sender.getAbilities().flying;
        }
        try {
            mode = GameModeArgument.getGameMode(context, "gamemode");
        } catch (IllegalArgumentException notPresent) {
        }
        if (mode == GameType.SPECTATOR) flying = true;
        else if (mode.isSurvival()) flying = false;
        String playerName = StringArgumentType.getString(context, "player");
        int max = source.getServer().getPort() >= 0 ? SharedConstants.MAX_PLAYER_NAME_LENGTH : 40;
        if (playerName.length() > max) {
            FakePlayers.say("Player name " + playerName + " is too long");
            return 0;
        }
        if (!Level.isInSpawnableBounds(BlockPos.containing(pos))) {
            FakePlayers.say("Player " + playerName + " cannot be placed outside of the world");
            return 0;
        }
        if (!EntityPlayerMPFake.createFake(playerName, source.getServer(), pos, facing.y, facing.x, dimType, mode, flying)) {
            FakePlayers.say("Couldn't spawn " + playerName);
            return 0;
        }
        return 1;
    }

    private static int manipulate(CommandContext<CommandSourceStack> context, Consumer<EntityPlayerActionPack> action) {
        if (cantManipulate(context)) return 0;
        action.accept(((ServerPlayerInterface) getPlayer(context)).getActionPack());
        return 1;
    }

    private static Command<CommandSourceStack> manipulation(Consumer<EntityPlayerActionPack> action) {
        return c -> manipulate(c, action);
    }
}
