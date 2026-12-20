package astryxion.chunkanimator.compat.sodium.mixin;

import astryxion.chunkanimator.compat.sodium.ChunkAnimatorRegionOffset;
import net.caffeinemc.mods.sodium.client.gpu.device.context.DrawContext;
import net.caffeinemc.mods.sodium.client.gpu.device.context.GLDrawContext;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform;
import org.lwjgl.opengl.GL46C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GLDrawContext.class, remap = false)
public abstract class SodiumGLDrawContextMixin {

    @Shadow
    private int regionUniform;

    @Inject(method = "updateData", at = @At("RETURN"), remap = false)
    private void chunkanimator$applyRegionOffset(RenderRegion region, CameraTransform camera, CallbackInfo ci) {
        ChunkAnimatorRegionOffset access = (ChunkAnimatorRegionOffset) (DrawContext) (Object) this;
        if (!access.chunkanimator$hasRegionOffset()) {
            return;
        }
        GL46C.glUniform3f(
                this.regionUniform,
                access.chunkanimator$regionOffsetX(),
                access.chunkanimator$regionOffsetY(),
                access.chunkanimator$regionOffsetZ()
        );
    }
}
