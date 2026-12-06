package dev.omkar.eternalset;

import net.minecraft.world.entity.EquipmentSlot;

/** The eight Eternal Set items. {@code id} is the exact value stored in custom_data. */
public enum Relic {
    THE_END_OF_ALL_THINGS("the_end_of_all_things", "netherite_helmet", EquipmentSlot.HEAD),
    VARDARIYAS_HEART("vardariyas_heart", "netherite_chestplate", EquipmentSlot.CHEST),
    THE_UNSPOKEN("the_unspoken", "netherite_leggings", EquipmentSlot.LEGS),
    HELLSTRIDERS("hellstriders", "netherite_boots", EquipmentSlot.FEET),
    OBLIVION("oblivion", "netherite_sword", null),
    LEVIATHAN("leviathan", "trident", null),
    THE_GUARDIAN("the_guardian", "shield", null),
    ETERNITY("eternity", "mace", null);

    public final String id;
    public final String baseItem;
    public final EquipmentSlot armorSlot;

    Relic(String id, String baseItem, EquipmentSlot armorSlot) {
        this.id = id;
        this.baseItem = baseItem;
        this.armorSlot = armorSlot;
    }

    public static Relic byId(String id) {
        for (Relic r : values()) {
            if (r.id.equals(id)) return r;
        }
        // legacy ids from the earlier vanilla-only version of the project
        if (id.equals("end_of_all_things")) return THE_END_OF_ALL_THINGS;
        if (id.equals("eternal_trident")) return LEVIATHAN;
        return null;
    }
}
