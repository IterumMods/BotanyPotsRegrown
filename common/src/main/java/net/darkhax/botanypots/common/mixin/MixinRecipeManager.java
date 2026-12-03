package net.darkhax.botanypots.common.mixin;

import net.darkhax.botanypots.common.api.function.ReloadableCache;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Invalidates the server-side recipe caches whenever recipes are reloaded.
 * <p>
 * In 26.3 the recipe manager is no longer a reload listener: a new one is built from the reloaded registries on every
 * reload, and {@code finalizeRecipeLoading} runs once its recipes are final.
 */
@Mixin(RecipeManager.class)
public class MixinRecipeManager {

    @Inject(method = "finalizeRecipeLoading", at = @At("TAIL"))
    private void onLoad(FeatureFlagSet enabledFeatures, CallbackInfo ci) {
        ReloadableCache.markServerReload();
    }
}
