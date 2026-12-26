package io.github.ratherzenith.createoverprocessed.content.tickermanual;

import net.minecraft.world.item.ItemStack;

import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

/**
 * Variant of the ticker manual that is only instantiated when Curios is installed.
 *
 * <p>Curios' official way of declaring a wearable item is to have the item class implement
 * {@link ICurioItem}; it then attaches the curio capability to every ItemStack automatically. This
 * class must never be loaded when Curios is absent (it is only referenced from
 * {@link TickerManualCuriosCompat#createItem}, which is guarded by {@code ModList.isLoaded}).
 *
 * <p>The default {@code canEquip} already accepts every slot; it is overridden here to make the
 * intent explicit.
 */
public class CurioTickerManualItem extends TickerManualItem implements ICurioItem {

    public CurioTickerManualItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canEquip(SlotContext slotContext, ItemStack stack) {
        return true;
    }
}
