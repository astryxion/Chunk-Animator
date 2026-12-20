package astryxion.chunkanimator.mixin;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.GpuFormat;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DefaultVertexFormat.class)
public abstract class DefaultVertexFormatMixin {

	@Mutable
	@Shadow
	@Final
	public static VertexFormat CHUNK_DATA_INSTANCED;

	@Inject(method = "<clinit>", at = @At("TAIL"))
	private static void chunkanimator$useFloatChunkPositions(CallbackInfo ci) {
		CHUNK_DATA_INSTANCED = VertexFormat.builder(1)
				.addAttribute("ChunkPosition", GpuFormat.RGB32_FLOAT)
				.addAttribute("ChunkVisibility", GpuFormat.R32_FLOAT)
				.addAttribute("BufferStartOffsets", GpuFormat.RG32_SINT)
				.build();
	}
}
