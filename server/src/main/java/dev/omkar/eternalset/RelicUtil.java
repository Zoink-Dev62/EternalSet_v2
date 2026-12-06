package dev.omkar.eternalset;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class RelicUtil {
    /** custom_data key: minecraft:custom_data={eternal_relic:"<id>"} */
    public static final String KEY = "eternal_relic";

    private RelicUtil() {}

    public static Relic identify(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        CompoundTag tag = data.copyTag();
        String id = tag.getString(KEY).orElse("");
        if (id.isEmpty()) return null;
        return Relic.byId(id);
    }

    public static boolean is(ItemStack stack, Relic relic) {
        return identify(stack) == relic;
    }
}
