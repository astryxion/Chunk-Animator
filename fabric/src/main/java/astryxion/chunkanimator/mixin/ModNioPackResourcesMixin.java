package astryxion.chunkanimator.mixin;

import astryxion.chunkanimator.compat.SodiumShaderFilter;
import net.fabricmc.fabric.impl.resource.pack.ModNioPackResources;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.InputStream;

@Mixin(value = ModNioPackResources.class, remap = false)
public abstract class ModNioPackResourcesMixin {

    @Inject(method = "getResource", at = @At("RETURN"), cancellable = true)
    private void chunkanimator$hideTerrainShaders(
            PackType type,
            Identifier id,
            CallbackInfoReturnable<IoSupplier<InputStream>> cir
    ) {
        cir.setReturnValue(SodiumShaderFilter.filterResource((PackResources) (Object) this, type, id, cir.getReturnValue()));
    }

    @ModifyVariable(method = "listResources", at = @At("HEAD"), argsOnly = true)
    private PackResources.ResourceOutput chunkanimator$hideTerrainShadersFromList(
            PackResources.ResourceOutput output,
            PackType type
    ) {
        return SodiumShaderFilter.filterOutput((PackResources) (Object) this, type, output);
    }
}
