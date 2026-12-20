package astryxion.chunkanimator.compat.sodium.mixin;

import astryxion.chunkanimator.compat.sodium.ChunkAnimatorRegionOffset;
import net.caffeinemc.mods.sodium.client.gpu.device.context.DrawContext;
import net.caffeinemc.mods.sodium.client.gpu.device.context.VKDrawContext;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.VK13;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = VKDrawContext.class, remap = false)
public abstract class SodiumVKDrawContextMixin {

    @Shadow
    protected org.lwjgl.vulkan.VkCommandBuffer cmdBuf;

    @Shadow
    protected long layout;

    @Inject(method = "updateData", at = @At("RETURN"), remap = false)
    private void chunkanimator$applyRegionOffset(RenderRegion region, CameraTransform camera, CallbackInfo ci) {
        ChunkAnimatorRegionOffset access = (ChunkAnimatorRegionOffset) (DrawContext) (Object) this;
        if (!access.chunkanimator$hasRegionOffset()) {
            return;
        }

        try (MemoryStack stack = MemoryStack.stackPush()) {
            long memory = stack.nmalloc(DrawContext.PUSH_CONSTANT_RANGE);
            MemoryUtil.memPutFloat(memory, access.chunkanimator$regionOffsetX());
            MemoryUtil.memPutFloat(memory + 4, access.chunkanimator$regionOffsetY());
            MemoryUtil.memPutFloat(memory + 8, access.chunkanimator$regionOffsetZ());
            MemoryUtil.memPutInt(memory + 12, Math.toIntExact(System.currentTimeMillis() - region.getCreationTime()));
            MemoryUtil.memPutInt(memory + 16, region.getId());
            VK13.nvkCmdPushConstants(this.cmdBuf, this.layout, VK13.VK_SHADER_STAGE_ALL, 0, DrawContext.PUSH_CONSTANT_RANGE, memory);
        }
    }
}
