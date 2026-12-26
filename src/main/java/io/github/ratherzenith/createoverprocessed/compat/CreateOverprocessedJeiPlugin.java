package io.github.ratherzenith.createoverprocessed.compat;

import java.util.List;

import io.github.ratherzenith.createoverprocessed.CreateOverprocessed;
import io.github.ratherzenith.createoverprocessed.content.HydraulicPressContent;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.registration.IRecipeRegistration;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Optional JEI integration: the hydraulic press is abandoned and hidden from the item manager.
 *
 * <p>This class is only ever loaded by JEI itself (through the {@link JeiPlugin} annotation), so the
 * mod still works when JEI is not installed.
 */
@JeiPlugin
public class CreateOverprocessedJeiPlugin implements IModPlugin {

    @Override
    public ResourceLocation getPluginUid() {
        return CreateOverprocessed.asResource("jei");
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.getIngredientManager()
            .removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK,
                List.of(new ItemStack(HydraulicPressContent.HYDRAULIC_PRESS.get())));
    }
}
