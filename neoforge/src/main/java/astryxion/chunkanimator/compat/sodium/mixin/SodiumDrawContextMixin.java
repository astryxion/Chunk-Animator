package astryxion.chunkanimator.compat.sodium.mixin;

import astryxion.chunkanimator.compat.sodium.ChunkAnimatorRegionOffset;
import net.caffeinemc.mods.sodium.client.gpu.device.context.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = DrawContext.class, remap = false)
public abstract class SodiumDrawContextMixin implements ChunkAnimatorRegionOffset {

    @Unique
    private boolean chunkanimator$hasRegionOffset;

    @Unique
    private float chunkanimator$regionOffsetX;

    @Unique
    private float chunkanimator$regionOffsetY;

    @Unique
    private float chunkanimator$regionOffsetZ;

    @Override
    public void chunkanimator$setRegionOffset(float x, float y, float z) {
        this.chunkanimator$hasRegionOffset = true;
        this.chunkanimator$regionOffsetX = x;
        this.chunkanimator$regionOffsetY = y;
        this.chunkanimator$regionOffsetZ = z;
    }

    @Override
    public void chunkanimator$clearRegionOffset() {
        this.chunkanimator$hasRegionOffset = false;
    }

    @Override
    public boolean chunkanimator$hasRegionOffset() {
        return this.chunkanimator$hasRegionOffset;
    }

    @Override
    public float chunkanimator$regionOffsetX() {
        return this.chunkanimator$regionOffsetX;
    }

    @Override
    public float chunkanimator$regionOffsetY() {
        return this.chunkanimator$regionOffsetY;
    }

    @Override
    public float chunkanimator$regionOffsetZ() {
        return this.chunkanimator$regionOffsetZ;
    }
}
