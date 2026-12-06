package dev.omkar.eternalset;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the exact 1.21.11 item-component strings for each relic.
 * These are the same strings you can paste into /give by hand.
 */
public final class RelicItems {
    private RelicItems() {}

    public static String giveCommand(String selector, Relic r) {
        return "give " + selector + " minecraft:" + r.baseItem + "[" + components(r) + "]";
    }

    public static String components(Relic r) {
        List<String> c = new ArrayList<>();
        c.add("custom_data={" + RelicUtil.KEY + ":\"" + r.id + "\"}");
        c.add("custom_name={text:\"" + name(r) + "\",color:\"" + color(r) + "\",bold:true,italic:false}");
        c.add("lore=[{text:\"" + lore(r) + "\",color:\"" + color(r) + "\",italic:true}]");
        String ench = enchants(r);
        if (!ench.isEmpty()) c.add("enchantments={" + ench + "}");
        String attrs = attributes(r);
        if (!attrs.isEmpty()) c.add("attribute_modifiers=[" + attrs + "]");
        String trim = trim(r);
        if (trim != null) c.add(trim);
        if (r.armorSlot != null) c.add("unbreakable={}");
        return String.join(",", c);
    }

    private static String name(Relic r) {
        return switch (r) {
            case THE_END_OF_ALL_THINGS -> "The End of All Things";
            case VARDARIYAS_HEART -> "Vardariya's Heart";
            case THE_UNSPOKEN -> "The Unspoken";
            case HELLSTRIDERS -> "Hellstriders";
            case OBLIVION -> "OBLIVION";
            case LEVIATHAN -> "LEVIATHAN";
            case THE_GUARDIAN -> "The Guardian";
            case ETERNITY -> "ETERNITY";
        };
    }

    private static String color(Relic r) {
        return switch (r) {
            case THE_END_OF_ALL_THINGS -> "light_purple";
            case VARDARIYAS_HEART -> "green";
            case THE_UNSPOKEN -> "blue";
            case HELLSTRIDERS -> "red";
            case OBLIVION -> "dark_red";
            case LEVIATHAN -> "dark_aqua";
            case THE_GUARDIAN -> "aqua";
            case ETERNITY -> "light_purple";
        };
    }

    private static String lore(Relic r) {
        return switch (r) {
            case THE_END_OF_ALL_THINGS -> "Sees through walls. Never sees darkness.";
            case VARDARIYAS_HEART -> "When death is near, guardians answer.";
            case THE_UNSPOKEN -> "Sneak and vanish completely.";
            case HELLSTRIDERS -> "Double-tap jump to fly.";
            case OBLIVION -> "Sneak + right-click to stop time.";
            case LEVIATHAN -> "It always returns, with lightning.";
            case THE_GUARDIAN -> "Hold it and death cannot touch you.";
            case ETERNITY -> "Every impact shakes the world.";
        };
    }

    private static String e(String id, int level) {
        return "\"minecraft:" + id + "\":" + level;
    }

    private static String join(String... parts) {
        return String.join(",", parts);
    }

    private static String enchants(Relic r) {
        String armorCommon = join(e("protection", 20), e("fire_protection", 15), e("projectile_protection", 15),
                e("thorns", 7), e("unbreaking", 9), e("mending", 1));
        return switch (r) {
            case THE_END_OF_ALL_THINGS -> join(armorCommon, e("respiration", 7), e("aqua_affinity", 7));
            case VARDARIYAS_HEART -> armorCommon;
            case THE_UNSPOKEN -> join(armorCommon, e("swift_sneak", 5));
            case HELLSTRIDERS -> join(armorCommon, e("feather_falling", 9), e("soul_speed", 5), e("depth_strider", 5));
            case OBLIVION -> join(e("sharpness", 10), e("smite", 10), e("impaling", 9), e("breach", 10),
                    e("sweeping_edge", 7), e("fire_aspect", 5), e("knockback", 1), e("looting", 7),
                    e("unbreaking", 9), e("mending", 1));
            case LEVIATHAN -> join(e("channeling", 1), e("sharpness", 10), e("smite", 10), e("impaling", 9),
                    e("breach", 10), e("piercing", 7), e("fire_aspect", 5), e("loyalty", 10),
                    e("unbreaking", 9), e("mending", 1));
            case THE_GUARDIAN -> join(e("thorns", 7), e("unbreaking", 9), e("mending", 1));
            case ETERNITY -> ""; // original tooltip stats unavailable - deliberately not invented
        };
    }

    private static String slot(Relic r) {
        if (r.armorSlot == null) return "mainhand";
        return switch (r.armorSlot) {
            case HEAD -> "head";
            case CHEST -> "chest";
            case LEGS -> "legs";
            case FEET -> "feet";
            default -> "mainhand";
        };
    }

    private static String a(Relic r, String attr, double amount, String op) {
        return a(r, attr, amount, op, "eternalset:" + r.id + "/" + attr);
    }

    private static String a(Relic r, String attr, double amount, String op, String id) {
        return "{type:\"minecraft:" + attr + "\",id:\"" + id + "\",amount:" + amount + "d,operation:\"" + op
                + "\",slot:\"" + slot(r) + "\"}";
    }

    private static final String ADD = "add_value";
    private static final String MULT = "add_multiplied_base";

    private static String attributes(Relic r) {
        return switch (r) {
            case THE_END_OF_ALL_THINGS -> join(
                    a(r, "armor", 3, ADD), a(r, "armor_toughness", 3, ADD), a(r, "max_health", 10, ADD),
                    a(r, "attack_damage", 3, ADD), a(r, "oxygen_bonus", 7, ADD),
                    a(r, "submerged_mining_speed", 28, MULT),
                    a(r, "luck", 2, ADD) /* kept from the earlier agreed spec */);
            case VARDARIYAS_HEART -> join(
                    a(r, "armor", 8, ADD), a(r, "armor_toughness", 3, ADD), a(r, "knockback_resistance", 1, ADD),
                    a(r, "max_health", 10, ADD), a(r, "attack_damage", 3, ADD),
                    a(r, "entity_interaction_range", 1.5, ADD), a(r, "block_interaction_range", 2, ADD),
                    a(r, "mining_efficiency", 5, ADD), a(r, "luck", 2, ADD), a(r, "attack_speed", 1.5, ADD),
                    a(r, "block_break_speed", 1, ADD) /* kept from the earlier agreed spec */);
            case THE_UNSPOKEN -> join(
                    a(r, "armor", 6, ADD), a(r, "armor_toughness", 3, ADD), a(r, "knockback_resistance", 1, ADD),
                    a(r, "max_health", 10, ADD), a(r, "attack_damage", 3, ADD), a(r, "luck", 2, ADD),
                    a(r, "jump_strength", 0.14, ADD), a(r, "sneaking_speed", 0.75, ADD));
            case HELLSTRIDERS -> join(
                    a(r, "armor", 3, ADD), a(r, "armor_toughness", 3, ADD), a(r, "knockback_resistance", 1, ADD),
                    a(r, "movement_speed", 9, MULT), a(r, "max_health", 10, ADD),
                    a(r, "safe_fall_distance", 10, ADD), a(r, "fall_damage_multiplier", -0.5, MULT),
                    a(r, "luck", 2, ADD), a(r, "attack_damage", 3, ADD),
                    a(r, "water_movement_efficiency", 1.67, ADD));
            case OBLIVION -> join(
                    a(r, "attack_damage", 7, ADD, "minecraft:base_attack_damage"),
                    a(r, "attack_speed", -2.4, ADD, "minecraft:base_attack_speed"),
                    a(r, "movement_speed", 0.1, MULT), // kept from the earlier agreed spec
                    a(r, "attack_speed", 2, ADD));      // kept from the earlier agreed spec
            case LEVIATHAN -> join(
                    a(r, "attack_damage", 8, ADD, "minecraft:base_attack_damage"),
                    a(r, "attack_speed", -2.9, ADD, "minecraft:base_attack_speed"),
                    a(r, "movement_speed", 0.1, MULT)); // kept from the earlier agreed spec
            case THE_GUARDIAN, ETERNITY -> "";
        };
    }

    private static String trim(Relic r) {
        String mat = switch (r) {
            case THE_END_OF_ALL_THINGS -> "amethyst";
            case VARDARIYAS_HEART -> "emerald";
            case THE_UNSPOKEN -> "diamond";
            case HELLSTRIDERS -> "redstone";
            default -> null;
        };
        if (mat == null) return null;
        return "trim={material:\"minecraft:" + mat + "\",pattern:\"minecraft:silence\"}";
    }
}
