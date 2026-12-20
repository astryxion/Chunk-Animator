package astryxion.chunkanimator.handler;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;

/**
 * Holds context gathered from the {@link LevelRenderer} required for pre-rendering
 * the chunk.
 *
 * @author Harley O'Connor
 */
public record PreRenderContext(
		ChunkRenderDispatcher.RenderChunk renderChunk,
		Float3Setter uniform,
		float x,
		float y,
		float z
) { }
