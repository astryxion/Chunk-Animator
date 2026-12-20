package astryxion.chunkanimator.mixin;

import astryxion.chunkanimator.compat.SodiumShaderFilter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.FallbackResourceManager;
import net.minecraft.server.packs.resources.IoSupplier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.io.InputStream;

@Mixin(FallbackResourceManager.class)
public abstract class FallbackResourceManagerMixin {

    @Shadow
    @Final
    private PackType type;

    @Redirect(
            method = {"getResource", "getResourceStack", "listResourceStacks"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/packs/PackResources;getResource(Lnet/minecraft/server/packs/PackType;Lnet/minecraft/resources/Identifier;)Lnet/minecraft/server/packs/resources/IoSupplier;"
            )
    )
    private IoSupplier<InputStream> chunkanimator$hideSodiumIncompatibleShaders(
            PackResources pack,
            PackType packType,
            Identifier id
    ) {
        return SodiumShaderFilter.filterResource(pack, this.type, id, pack.getResource(packType, id));
    }

    @Redirect(
            method = {"listResources", "listPackResources"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/packs/PackResources;listResources(Lnet/minecraft/server/packs/PackType;Ljava/lang/String;Ljava/lang/String;Lnet/minecraft/server/packs/PackResources$ResourceOutput;)V"
            )
    )
    private void chunkanimator$hideSodiumIncompatibleListedShaders(
            PackResources pack,
            PackType packType,
            String namespace,
            String path,
            PackResources.ResourceOutput output
    ) {
        pack.listResources(packType, namespace, path, SodiumShaderFilter.filterOutput(pack, this.type, output));
    }
}
