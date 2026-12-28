package caldoris.arsenal.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class GroupRegistry {
    private GroupRegistry() {
    }

    private static final List<String> WOOD_TYPES = List.of(
            "oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry",
            "bamboo", "crimson", "warped"
    );

    private static final List<String> STONE_LIKE = List.of(
            "stone", "smooth_stone", "sandstone", "cut_sandstone", "petrified_oak", "cobblestone",
            "brick", "stone_brick", "mud_brick", "nether_brick", "quartz", "red_sandstone",
            "cut_red_sandstone", "purpur", "prismarine", "prismarine_brick", "dark_prismarine",
            "andesite", "granite", "polished_andesite", "diorite", "polished_diorite", "polished_granite",
            "mossy_stone_brick", "smooth_quartz", "smooth_red_sandstone", "mossy_cobblestone",
            "end_stone_brick", "red_nether_brick", "blackstone", "polished_blackstone",
            "polished_blackstone_brick", "cobbled_deepslate", "polished_deepslate", "deepslate_brick",
            "deepslate_tile", "tuff", "polished_tuff", "tuff_brick",
            "cut_copper", "exposed_cut_copper", "weathered_cut_copper", "oxidized_cut_copper",
            "waxed_cut_copper", "waxed_exposed_cut_copper", "waxed_weathered_cut_copper", "waxed_oxidized_cut_copper"
    );

    private static final List<String> COLORS = List.of(
            "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"
    );

    private static List<String> suffixed(String suffix, List<String> bases) {
        return bases.stream().map(b -> b + suffix).collect(Collectors.toList());
    }

    private static List<String> stripped(List<String> withSuffix) {
        return withSuffix.stream().map(s -> "stripped_" + s).collect(Collectors.toList());
    }

    @SafeVarargs
    private static List<String> combine(List<String>... lists) {
        List<String> out = new ArrayList<>();
        for (List<String> l : lists) out.addAll(l);
        return out;
    }

    public static final Map<String, List<String>> BLOCK_GROUPS = Map.ofEntries(
            Map.entry("buttons", combine(suffixed("_button", WOOD_TYPES),
                    List.of("stone_button", "polished_blackstone_button"))),
            Map.entry("pressure_plates", combine(suffixed("_pressure_plate", WOOD_TYPES),
                    List.of("stone_pressure_plate", "polished_blackstone_pressure_plate",
                            "light_weighted_pressure_plate", "heavy_weighted_pressure_plate"))),
            Map.entry("doors", combine(suffixed("_door", WOOD_TYPES),
                    List.of("iron_door", "copper_door", "exposed_copper_door", "weathered_copper_door",
                            "oxidized_copper_door", "waxed_copper_door", "waxed_exposed_copper_door",
                            "waxed_weathered_copper_door", "waxed_oxidized_copper_door"))),
            Map.entry("trapdoors", combine(suffixed("_trapdoor", WOOD_TYPES),
                    List.of("iron_trapdoor", "copper_trapdoor", "exposed_copper_trapdoor", "weathered_copper_trapdoor",
                            "oxidized_copper_trapdoor", "waxed_copper_trapdoor", "waxed_exposed_copper_trapdoor",
                            "waxed_weathered_copper_trapdoor", "waxed_oxidized_copper_trapdoor"))),
            Map.entry("fences", combine(suffixed("_fence", WOOD_TYPES), List.of("nether_brick_fence"))),
            Map.entry("fence_gates", suffixed("_fence_gate", WOOD_TYPES)),
            Map.entry("walls", suffixed("_wall", STONE_LIKE)),
            Map.entry("slabs", combine(suffixed("_slab", WOOD_TYPES), suffixed("_slab", STONE_LIKE),
                    List.of("bamboo_mosaic_slab"))),
            Map.entry("stairs", combine(suffixed("_stairs", WOOD_TYPES), suffixed("_stairs", STONE_LIKE),
                    List.of("bamboo_mosaic_stairs"))),
            Map.entry("logs", combine(suffixed("_log", WOOD_TYPES), stripped(suffixed("_log", WOOD_TYPES)),
                    List.of("crimson_stem", "warped_stem", "stripped_crimson_stem", "stripped_warped_stem"))),
            Map.entry("wood", combine(suffixed("_wood", WOOD_TYPES), stripped(suffixed("_wood", WOOD_TYPES)),
                    List.of("crimson_hyphae", "warped_hyphae", "stripped_crimson_hyphae", "stripped_warped_hyphae"))),
            Map.entry("planks", combine(suffixed("_planks", WOOD_TYPES), List.of("bamboo_mosaic"))),
            Map.entry("leaves", combine(
                    suffixed("_leaves", List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry")),
                    List.of("azalea_leaves", "flowering_azalea_leaves"))),
            Map.entry("saplings", combine(
                    suffixed("_sapling", List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "cherry")),
                    List.of("mangrove_propagule", "azalea", "flowering_azalea"))),
            Map.entry("signs", combine(suffixed("_sign", WOOD_TYPES), suffixed("_wall_sign", WOOD_TYPES),
                    suffixed("_hanging_sign", WOOD_TYPES), suffixed("_wall_hanging_sign", WOOD_TYPES))),
            Map.entry("carpet", suffixed("_carpet", COLORS)),
            Map.entry("wool", suffixed("_wool", COLORS)),
            Map.entry("concrete", suffixed("_concrete", COLORS)),
            Map.entry("concrete_powder", suffixed("_concrete_powder", COLORS)),
            Map.entry("terracotta", combine(List.of("terracotta"), suffixed("_terracotta", COLORS))),
            Map.entry("glazed_terracotta", suffixed("_glazed_terracotta", COLORS)),
            Map.entry("glass", combine(List.of("glass"), suffixed("_stained_glass", COLORS))),
            Map.entry("glass_panes", combine(List.of("glass_pane"), suffixed("_stained_glass_pane", COLORS))),
            Map.entry("beds", suffixed("_bed", COLORS)),
            Map.entry("shulker_boxes", combine(List.of("shulker_box"), suffixed("_shulker_box", COLORS))),
            Map.entry("banners", combine(suffixed("_banner", COLORS), suffixed("_wall_banner", COLORS))),
            Map.entry("storage", combine(
                    List.of("chest", "trapped_chest", "ender_chest", "barrel", "shulker_box"),
                    suffixed("_shulker_box", COLORS),
                    List.of("copper_chest", "exposed_copper_chest", "weathered_copper_chest", "oxidized_copper_chest",
                            "waxed_copper_chest", "waxed_exposed_copper_chest", "waxed_weathered_copper_chest",
                            "waxed_oxidized_copper_chest"))),
            Map.entry("stone_bricks", List.of("stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks", "chiseled_stone_bricks")),
            Map.entry("ores", List.of("coal_ore", "deepslate_coal_ore", "iron_ore", "deepslate_iron_ore",
                    "copper_ore", "deepslate_copper_ore", "gold_ore", "deepslate_gold_ore",
                    "redstone_ore", "deepslate_redstone_ore", "emerald_ore", "deepslate_emerald_ore",
                    "lapis_ore", "deepslate_lapis_ore", "diamond_ore", "deepslate_diamond_ore",
                    "nether_gold_ore", "nether_quartz_ore", "ancient_debris"))
    );

    public static final Map<String, List<String>> ENTITY_GROUPS = Map.ofEntries(
            Map.entry("boats", combine(
                    suffixed("_boat", List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry")),
                    List.of("bamboo_raft"))),
            Map.entry("chest_boats", combine(
                    suffixed("_chest_boat", List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry")),
                    List.of("bamboo_chest_raft"))),
            Map.entry("minecarts", List.of("minecart", "chest_minecart", "furnace_minecart", "tnt_minecart",
                    "hopper_minecart", "command_block_minecart", "spawner_minecart")),
            Map.entry("horses", List.of("horse", "skeleton_horse", "zombie_horse", "donkey", "mule")),
            Map.entry("fish", List.of("cod", "salmon", "tropical_fish", "pufferfish"))
    );
}
