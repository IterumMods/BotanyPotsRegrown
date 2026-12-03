package net.darkhax.botanypots.common.impl.addons.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.darkhax.botanypots.common.impl.addons.jei.crop.CropCategory;
import net.darkhax.botanypots.common.impl.addons.jei.crop.CropInfo;
import net.darkhax.botanypots.common.impl.addons.jei.interaction.InteractionCategory;
import net.darkhax.botanypots.common.impl.addons.jei.interaction.InteractionInfo;
import net.darkhax.botanypots.common.api.data.recipes.crop.Crop;
import net.darkhax.botanypots.common.api.data.recipes.interaction.PotInteraction;
import net.darkhax.botanypots.common.impl.BotanyPotsMod;
import net.darkhax.botanypots.common.impl.data.recipe.crop.BasicCrop;
import net.darkhax.botanypots.common.impl.data.recipe.interaction.BasicPotInteraction;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@JeiPlugin
public class BotanyPotsJeiPlugin implements IModPlugin {

    public static final Identifier PLUGIN_ID = BotanyPotsMod.id("jei_plugin");
    public static final RecipeType<CropInfo> CROP = RecipeType.create(BotanyPotsMod.MOD_ID, "crop", CropInfo.class);
    public static final RecipeType<InteractionInfo> INTERACTION = RecipeType.create(BotanyPotsMod.MOD_ID, "interaction", InteractionInfo.class);

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        final IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new CropCategory(gui));
        registration.addRecipeCategories(new InteractionCategory(gui));
    }

    @Override
    public void registerRecipes(@NotNull IRecipeRegistration registration) {
        final Level level = Minecraft.getInstance().level;
        if (level != null) {
            final List<CropInfo> basicCrops = new ArrayList<>();
            for (RecipeHolder<Crop> crop : Objects.requireNonNull(Crop.RECIPES.apply(level)).values()) {
                if (crop.value() instanceof BasicCrop basic) {
                    final BasicCrop.Properties properties = basic.getBasicProperties();
                    basicCrops.add(new CropInfo(crop.id().identifier(), properties.input(), properties.soil(), properties.growTime(), properties.drops()));
                }
            }
            registration.addRecipes(CROP, basicCrops);

            final List<InteractionInfo> interactions = new ArrayList<>();
            for (RecipeHolder<PotInteraction> interaction : Objects.requireNonNull(PotInteraction.RECIPES.apply(level)).values()) {
                if (interaction.value() instanceof BasicPotInteraction basic) {
                    interactions.add(new InteractionInfo(basic));
                }
            }
            registration.addRecipes(INTERACTION, interactions);
        }
    }

    @Override
    public void registerRecipeCatalysts(@NotNull IRecipeCatalystRegistration registration) {
        // Upstream #476: looking up the uses of a pot should show what it can grow. Only the plain terracotta pots are
        // registered, because listing all 66 coloured pots would bury every recipe page under catalysts.
        BuiltInRegistries.ITEM.getOptional(BotanyPotsMod.id("terracotta_botany_pot")).ifPresent(pot -> registration.addRecipeCatalysts(CROP, pot));
        BuiltInRegistries.ITEM.getOptional(BotanyPotsMod.id("terracotta_hopper_botany_pot")).ifPresent(pot -> registration.addRecipeCatalysts(CROP, pot));
        BuiltInRegistries.ITEM.getOptional(BotanyPotsMod.id("terracotta_botany_pot")).ifPresent(pot -> registration.addRecipeCatalysts(INTERACTION, pot));
    }

    @NotNull
    @Override
    public Identifier getPluginUid() {
        return PLUGIN_ID;
    }
}