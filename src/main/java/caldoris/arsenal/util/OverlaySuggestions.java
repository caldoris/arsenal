package caldoris.arsenal.util;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

public final class OverlaySuggestions {
    private OverlaySuggestions() {
    }

    //#full
    public static final SuggestionProvider<FabricClientCommandSource> TYPE =
            (context, builder) -> SharedSuggestionProvider.suggest(new String[]{"block", "entity"}, builder);
    //#end

    private static final String[] HELP_TOPIC_NAMES = {
            //#full
            "count", "scan", "track", "groups", "panic", "enchant",
            //#end
            "stop", "lightlevel", "rotation", "dimension", "help", "kit", "ping", "chathistory", "chatpanel", "chatcopy"};

    //#full
    public static final SuggestionProvider<FabricClientCommandSource> ENCHANTMENTS = (context, builder) -> {
        List<String> ids = new ArrayList<>();
        var level = Minecraft.getInstance().level;
        if (level != null) {
            for (Identifier id : level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).keySet()) {
                ids.add(id.getPath());
            }
        }
        return SharedSuggestionProvider.suggest(ids, builder);
    };
    //#end

    public static final SuggestionProvider<FabricClientCommandSource> KIT_NAMES =
            (context, builder) -> SharedSuggestionProvider.suggest(caldoris.arsenal.feature.KitFeature.kitNames(), builder);

    public static final SuggestionProvider<FabricClientCommandSource> HELP_TOPICS =
            (context, builder) -> {
                List<String> all = new ArrayList<>(List.of(HELP_TOPIC_NAMES));
                all.add("player");
                all.add("alias");
                all.add("stack");
                all.add("note");
                all.addAll(caldoris.arsenal.command.HelpText.externalTopics());
                return SharedSuggestionProvider.suggest(all, builder);
            };

    public static final SuggestionProvider<FabricClientCommandSource> ONLINE_PLAYERS = (context, builder) -> {
        List<String> names = new ArrayList<>();
        ClientPacketListener handler = Minecraft.getInstance().getConnection();
        if (handler != null) {
            for (PlayerInfo info : handler.getOnlinePlayers()) {
                names.add(info.getProfile().name());
            }
        }
        return SharedSuggestionProvider.suggest(names, builder);
    };

    //#full
    private static List<String> enchantableCache;

    public static final SuggestionProvider<FabricClientCommandSource> ENCHANTABLE_ITEMS = (context, builder) -> {
        if (enchantableCache == null) {
            List<String> ids = new ArrayList<>();
            for (Identifier id : BuiltInRegistries.ITEM.keySet()) {
                var item = BuiltInRegistries.ITEM.get(id).map(net.minecraft.core.Holder.Reference::value).orElse(null);
                if (item != null && new net.minecraft.world.item.ItemStack(item).isEnchantable()) {
                    ids.add(id.getPath());
                }
            }
            enchantableCache = ids;
        }
        return SharedSuggestionProvider.suggest(enchantableCache, builder);
    };

    public static final SuggestionProvider<FabricClientCommandSource> ENCHANT_SPECS = (context, builder) -> {
        var level = Minecraft.getInstance().level;
        if (level == null) return builder.buildFuture();
        var registry = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);

        net.minecraft.world.item.Item item = null;
        try {
            var resolved = RegistryUtil.resolveItemId(StringArgumentType.getString(context, "item"));
            if (resolved.isPresent()) {
                item = BuiltInRegistries.ITEM.get(resolved.get()).map(net.minecraft.core.Holder.Reference::value).orElse(null);
            }
        } catch (IllegalArgumentException ignored) {
        }
        if (item == null) return builder.buildFuture();

        String remaining = builder.getRemaining();
        int sp = remaining.lastIndexOf(' ');
        var b = builder.createOffset(builder.getStart() + sp + 1);
        String token = remaining.substring(sp + 1);

        java.util.Set<String> used = new java.util.HashSet<>();
        List<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>> wanted = new ArrayList<>();
        if (sp >= 0) {
            for (String part : remaining.substring(0, sp).trim().split("\\s+")) {
                boolean neg = part.startsWith("!");
                String n = neg ? part.substring(1) : part;
                int c = n.indexOf(':');
                String name = c >= 0 ? n.substring(0, c) : n;
                used.add(name);
                if (!neg) {
                    var wid = Identifier.tryParse("minecraft:" + name);
                    if (wid != null) registry.get(wid).ifPresent(wanted::add);
                }
            }
        }

        boolean negate = token.startsWith("!");
        String prefix = negate ? "!" : "";
        String body = negate ? token.substring(1) : token;
        int colon = body.indexOf(':');
        List<String> out = new ArrayList<>();
        if (colon >= 0) {
            String name = body.substring(0, colon);
            var id = Identifier.tryParse("minecraft:" + name);
            var holder = id == null ? java.util.Optional.<net.minecraft.core.Holder.Reference<net.minecraft.world.item.enchantment.Enchantment>>empty() : registry.get(id);
            if (holder.isPresent() && tableApplicable(item, holder.get())) {
                int max = maxTableLevel(item, holder.get());
                for (int i = 1; i <= max; i++) out.add(prefix + name + ":" + i);
            }
        } else {
            for (Identifier id : registry.keySet()) {
                String name = id.getPath();
                if (used.contains(name)) continue;
                var holder = registry.get(id);
                if (holder.isEmpty() || !tableApplicable(item, holder.get())) continue;
                if (!negate && !compatibleWithAll(holder.get(), wanted)) continue;
                out.add(prefix + name);
                if (body.equals(name)) {
                    int max = maxTableLevel(item, holder.get());
                    for (int i = 1; i <= max; i++) out.add(prefix + name + ":" + i);
                }
            }
        }
        return SharedSuggestionProvider.suggest(out, b);
    };

    public static boolean compatibleWithAll(
            net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> ench,
            List<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>> others) {
        for (var other : others) {
            if (!net.minecraft.world.item.enchantment.Enchantment.areCompatible(ench, other)) return false;
        }
        return true;
    }

    public static boolean tableApplicable(net.minecraft.world.item.Item item,
            net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> ench) {
        return ench.is(net.minecraft.tags.EnchantmentTags.IN_ENCHANTING_TABLE)
                && (item == net.minecraft.world.item.Items.BOOK
                || ench.value().isPrimaryItem(new net.minecraft.world.item.ItemStack(item)));
    }

    public static int maxTableLevel(net.minecraft.world.item.Item item,
            net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> ench) {
        var stack = new net.minecraft.world.item.ItemStack(item);
        net.minecraft.world.item.enchantment.Enchantable enchantable =
                stack.get(net.minecraft.core.component.DataComponents.ENCHANTABLE);
        int enchantability = enchantable == null ? 0 : enchantable.value();
        int level = 30 + 1 + enchantability / 4 + enchantability / 4;
        level += Math.round(level * 0.15f);
        int maxLevel;
        for (maxLevel = ench.value().getMaxLevel(); maxLevel >= 1; maxLevel--) {
            if (level >= ench.value().getMinCost(maxLevel)) break;
        }
        return Math.max(maxLevel, 1);
    }
    //#end

    public static final SuggestionProvider<FabricClientCommandSource> ITEM_IDS = (context, builder) -> {
        List<String> ids = new ArrayList<>();
        for (Identifier id : BuiltInRegistries.ITEM.keySet()) {
            ids.add(id.getPath());
        }
        return SharedSuggestionProvider.suggest(ids, builder);
    };

    public static final SuggestionProvider<FabricClientCommandSource> COLORS =
            (context, builder) -> SharedSuggestionProvider.suggest(HighlightColor.list().split(", "), builder);

    //#full
    public static final SuggestionProvider<FabricClientCommandSource> BLOCK_SPECIFIC = (context, builder) -> {
        List<String> out = new ArrayList<>(GroupRegistry.BLOCK_GROUPS.keySet());
        for (Identifier id : BuiltInRegistries.BLOCK.keySet()) out.add(id.getPath());
        return SharedSuggestionProvider.suggest(out, builder);
    };

    public static final SuggestionProvider<FabricClientCommandSource> ENTITY_SPECIFIC = (context, builder) -> {
        List<String> out = new ArrayList<>(GroupRegistry.ENTITY_GROUPS.keySet());
        out.add("llama");
        for (Identifier id : BuiltInRegistries.ENTITY_TYPE.keySet()) out.add(id.getPath());
        return SharedSuggestionProvider.suggest(out, builder);
    };

    public static SuggestionProvider<FabricClientCommandSource> specific(String typeArgName) {
        return (context, builder) -> {
            String typeWord;
            try {
                typeWord = StringArgumentType.getString(context, typeArgName);
            } catch (IllegalArgumentException e) {
                return builder.buildFuture();
            }
            TargetType type = TargetType.parse(typeWord);
            if (type == TargetType.BLOCK) return BLOCK_SPECIFIC.getSuggestions(context, builder);
            if (type == TargetType.ENTITY) return ENTITY_SPECIFIC.getSuggestions(context, builder);
            return builder.buildFuture();
        };
    }
    //#end
}
