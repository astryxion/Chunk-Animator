package astryxion.chunkanimator.mixin;

import astryxion.chunkanimator.ChunkAnimator;
import astryxion.chunkanimator.handler.AnimationHandler;
import astryxion.chunkanimator.handler.PreRenderContext;
import com.mojang.blaze3d.buffers.Std140Builder;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.ByteBuffer;

@Mixin(DynamicGpuData.ChunkSectionInfo.class)
public abstract class ChunkSectionInfoMixin {

	@Shadow
	public abstract int x();

	@Shadow
	public abstract int y();

	@Shadow
	public abstract int z();

	@Shadow
	public abstract float visibility();

	@Shadow
	public abstract int bufferStartOffset();

	@Shadow
	public abstract int bakedBufferOffset();

	@Inject(method = "write", at = @At("HEAD"), cancellable = true)
	private void chunkanimator$writeAnimatedPosition(ByteBuffer buffer, CallbackInfo ci) {
		float offsetX = 0.0f;
		float offsetY = 0.0f;
		float offsetZ = 0.0f;
		if (ChunkAnimator.instance != null && ChunkAnimator.instance.animationHandler != null) {
			final AnimationHandler.Offset offset = ChunkAnimator.instance.animationHandler.preRender(
					new PreRenderContext(new BlockPos(this.x(), this.y(), this.z()))
			);
			offsetX = offset.x();
			offsetY = offset.y();
			offsetZ = offset.z();
		}

		Std140Builder.intoBuffer(buffer)
				.putVec3(this.x() + offsetX, this.y() + offsetY, this.z() + offsetZ)
				.putFloat(this.visibility())
				.putIVec2(this.bufferStartOffset(), this.bakedBufferOffset());
		ci.cancel();
	}
}
