package com.locatorheads.mixin;

import com.locatorheads.HeadsBar;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.contextualbar.LocatorBar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The bar itself stays, only the dots on it are drawn by this mod. */
@Mixin(LocatorBar.class)
abstract class LocatorBarMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void locatorheads$drawHeads(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo info) {
        if (HeadsBar.draw(g, delta)) info.cancel();
    }
}
