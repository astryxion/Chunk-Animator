package astryxion.chunkanimator.compat.sodium.mixin;

import astryxion.chunkanimator.compat.SodiumShaderFilter;
import net.caffeinemc.mods.sodium.client.checks.ResourcePackScanner;
import net.minecraft.server.packs.PackResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ResourcePackScanner.class, remap = false)
public abstract class SodiumResourcePackScannerMixin {

    @Inject(method = "isExternalResourcePack", at = @At("HEAD"), cancellable = true, remap = false)
    private static void chunkanimator$ignoreCompatPacks(PackResources pack, CallbackInfoReturnable<Boolean> cir) {
        if (SodiumShaderFilter.isLoaderOrAnimatorPack(pack)) {
            cir.setReturnValue(false);
        }
    }
}
