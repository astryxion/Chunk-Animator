package astryxion.chunkanimator.mixin;

import astryxion.chunkanimator.ChunkAnimator;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.function.Consumer;

/**
 * @author Harley O'Connor
 */
@Mixin(LevelRenderer.class)
public final class LevelRendererMixin {

    @ModifyArg(
            method = "invalidateCompiledGeometry",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher;<init>(Lnet/minecraft/TracingExecutor;Lnet/minecraft/client/renderer/RenderBuffers;Lnet/minecraft/client/renderer/chunk/SectionCompiler;Ljava/util/function/Consumer;)V"
            ),
            index = 3
    )
    private Consumer<SectionRenderDispatcher.RenderSection> chunkAnimator$onSectionCompiled(
            Consumer<SectionRenderDispatcher.RenderSection> onSectionMeshUpdate
    ) {
        return renderSection -> {
            onSectionMeshUpdate.accept(renderSection);
            if (ChunkAnimator.instance == null || ChunkAnimator.instance.animationHandler == null) {
                return;
            }
            ChunkAnimator.instance.animationHandler.setOrigin(renderSection.getRenderOrigin());
        };
    }
}
