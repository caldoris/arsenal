package caldoris.arsenal.util;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class RegistryUtil {
    private RegistryUtil() {
    }

    public static Optional<Identifier> resolveBlockId(String input) {
        return resolve(input, BuiltInRegistries.BLOCK.keySet());
    }

    public static Optional<Identifier> resolveEntityTypeId(String input) {
        return resolve(input, BuiltInRegistries.ENTITY_TYPE.keySet());
    }

    public static Optional<Identifier> resolveItemId(String input) {
        return resolve(input, BuiltInRegistries.ITEM.keySet());
    }

    private static Optional<Identifier> resolve(String input, Iterable<Identifier> knownIds) {
        if (input == null || input.isBlank()) return Optional.empty();

        if (input.contains(":")) {
            Identifier id = Identifier.tryParse(input);
            if (id != null) {
                for (Identifier known : knownIds) {
                    if (known.equals(id)) return Optional.of(known);
                }
            }
            return Optional.empty();
        }

        Identifier vanilla = Identifier.tryParse("minecraft:" + input);
        if (vanilla != null) {
            for (Identifier known : knownIds) {
                if (known.equals(vanilla)) return Optional.of(known);
            }
        }

        for (Identifier known : knownIds) {
            if (known.getPath().equals(input)) return Optional.of(known);
        }
        return Optional.empty();
    }

    public static boolean isBlockGroup(String name) {
        return name != null && GroupRegistry.BLOCK_GROUPS.containsKey(name.toLowerCase(Locale.ROOT));
    }

    public static boolean isEntityGroup(String name) {
        return name != null && GroupRegistry.ENTITY_GROUPS.containsKey(name.toLowerCase(Locale.ROOT));
    }

    public static List<Identifier> resolveBlockGroup(String groupName) {
        List<String> ids = GroupRegistry.BLOCK_GROUPS.get(groupName.toLowerCase(Locale.ROOT));
        if (ids == null) return List.of();
        List<Identifier> out = new ArrayList<>();
        for (String id : ids) resolveBlockId(id).ifPresent(out::add);
        return out;
    }

    public static List<Identifier> resolveEntityGroup(String groupName) {
        List<String> ids = GroupRegistry.ENTITY_GROUPS.get(groupName.toLowerCase(Locale.ROOT));
        if (ids == null) return List.of();
        List<Identifier> out = new ArrayList<>();
        for (String id : ids) resolveEntityTypeId(id).ifPresent(out::add);
        return out;
    }

    private static final java.util.Map<String, List<String>> ENTITY_ALIASES = java.util.Map.of(
            "llama", List.of("llama", "trader_llama"),
            "minecraft:llama", List.of("llama", "trader_llama"));

    public static List<Identifier> resolveEntityTargets(String input) {
        if (input == null) return List.of();
        String key = input.toLowerCase(Locale.ROOT);
        if (isEntityGroup(key)) return resolveEntityGroup(key);
        List<String> alias = ENTITY_ALIASES.get(key);
        if (alias != null) {
            List<Identifier> out = new ArrayList<>();
            for (String id : alias) resolveEntityTypeId(id).ifPresent(out::add);
            return out;
        }
        return resolveEntityTypeId(input).map(List::of).orElse(List.of());
    }

    public static boolean isPlayerKeyword(String specific) {
        return specific != null && specific.equalsIgnoreCase("player");
    }
}
