package astryxion.chunkanimator.compat.sodium.mixin;

import astryxion.chunkanimator.compat.indigo.IndigoSectionAnimation;
import astryxion.chunkanimator.compat.sodium.ChunkAnimatorRegionOffset;
import com.mojang.blaze3d.IndexType;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.textures.GpuSampler;
import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.gpu.device.batch.MultiDrawBatch;
import net.caffeinemc.mods.sodium.client.gpu.device.context.DrawContext;
import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.LocalSectionIndex;
import net.caffeinemc.mods.sodium.client.render.chunk.SharedQuadIndexBuffer;
import net.caffeinemc.mods.sodium.client.render.chunk.data.SectionRenderDataStorage;
import net.caffeinemc.mods.sodium.client.render.chunk.data.SectionRenderDataUnsafe;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderList;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderListIterable;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform;
import net.caffeinemc.mods.sodium.client.util.FogParameters;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Iterator;

@Mixin(value = DefaultChunkRenderer.class, remap = false)
public abstract class SodiumDefaultChunkRendererMixin {

    @Shadow
    @Final
    private SharedQuadIndexBuffer sharedIndexBuffer;

    @Shadow
    @Final
    private DrawContext drawContext;

    @Unique
    private ChunkRenderList chunkanimator$currentRenderList;

    @Unique
    private MultiDrawBatch chunkanimator$animatingBatch;

    @Unique
    private final byte[] chunkanimator$savedGeometry = new byte[RenderRegion.REGION_SIZE];

    @Unique
    private int chunkanimator$savedCount = -1;

    @Unique
    private boolean chunkanimator$compactThisList;

    @Unique
    private boolean chunkanimator$drawingAnimating;

    @Invoker("addLocalIndexedDrawCommands")
    private static void chunkanimator$addLocalIndexedDrawCommands(MultiDrawBatch batch, long pMeshData, int mask) {
        throw new AssertionError();
    }

    @Invoker("addSharedIndexedDrawCommands")
    private static void chunkanimator$addSharedIndexedDrawCommands(MultiDrawBatch batch, long pMeshData, int mask) {
        throw new AssertionError();
    }

    @Redirect(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/Iterator;next()Ljava/lang/Object;"
            )
    )
    private Object chunkanimator$captureRenderList(Iterator<?> iterator) {
        this.chunkanimator$compactThisList = false;
        Object next = iterator.next();
        if (next instanceof ChunkRenderList list) {
            this.chunkanimator$currentRenderList = list;
        }
        return next;
    }

    @Redirect(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/region/RenderRegion;getCachedBatch(Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;)Lnet/caffeinemc/mods/sodium/client/gpu/device/batch/MultiDrawBatch;"
            )
    )
    private MultiDrawBatch chunkanimator$invalidateCacheIfAnimating(RenderRegion region, TerrainRenderPass pass) {
        MultiDrawBatch batch = region.getCachedBatch(pass);
        boolean animating = this.chunkanimator$currentRenderList != null
                && chunkanimator$hasAnimating(this.chunkanimator$currentRenderList, region);
        this.chunkanimator$compactThisList = animating;
        // The second render loop reuses filled batches. Only rebuild during the fill pass.
        if (animating && !batch.isFilled) {
            batch.clear();
        }
        return batch;
    }

    @Inject(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/DefaultChunkRenderer;fillCommandBuffer(Lnet/caffeinemc/mods/sodium/client/gpu/device/batch/MultiDrawBatch;Lnet/caffeinemc/mods/sodium/client/render/chunk/region/RenderRegion;Lnet/caffeinemc/mods/sodium/client/render/chunk/data/SectionRenderDataStorage;Lnet/caffeinemc/mods/sodium/client/render/chunk/lists/ChunkRenderList;Lnet/caffeinemc/mods/sodium/client/render/viewport/CameraTransform;Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;ZZ)V"
            )
    )
    private void chunkanimator$compactBeforeFill(CallbackInfo ci) {
        ChunkRenderList list = this.chunkanimator$currentRenderList;
        if (!this.chunkanimator$compactThisList || list == null) {
            return;
        }
        chunkanimator$compactAnimating(list, list.getRegion());
    }

    @Inject(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/DefaultChunkRenderer;fillCommandBuffer(Lnet/caffeinemc/mods/sodium/client/gpu/device/batch/MultiDrawBatch;Lnet/caffeinemc/mods/sodium/client/render/chunk/region/RenderRegion;Lnet/caffeinemc/mods/sodium/client/render/chunk/data/SectionRenderDataStorage;Lnet/caffeinemc/mods/sodium/client/render/chunk/lists/ChunkRenderList;Lnet/caffeinemc/mods/sodium/client/render/viewport/CameraTransform;Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;ZZ)V",
                    shift = At.Shift.AFTER
            )
    )
    private void chunkanimator$restoreAfterFill(
            ChunkRenderMatrices matrices,
            ChunkRenderListIterable renderLists,
            TerrainRenderPass renderPass,
            CameraTransform camera,
            FogParameters parameters,
            boolean indexedRenderingEnabled,
            GpuSampler terrainSampler,
            GpuBufferSlice uniformData,
            GpuBuffer sectionTimeInfo,
            CallbackInfo ci
    ) {
        chunkanimator$restoreGeometryList();
        this.chunkanimator$ensureAnimatingIndexCapacity(renderPass, indexedRenderingEnabled);
    }

    @Redirect(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/caffeinemc/mods/sodium/client/gpu/device/batch/MultiDrawBatch;isEmpty()Z"
            )
    )
    private boolean chunkanimator$keepRegionIfAnimating(MultiDrawBatch batch) {
        ChunkRenderList list = this.chunkanimator$currentRenderList;
        boolean animating = list != null && chunkanimator$hasAnimating(list, list.getRegion());
        return batch.isEmpty() && !animating;
    }

    @Redirect(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/caffeinemc/mods/sodium/client/gpu/device/batch/MultiDrawBatch;draw(Lnet/caffeinemc/mods/sodium/client/gpu/device/context/DrawContext;)V"
            )
    )
    private void chunkanimator$drawStaticBatch(
            MultiDrawBatch batch,
            DrawContext context,
            ChunkRenderMatrices matrices,
            ChunkRenderListIterable renderLists,
            TerrainRenderPass renderPass,
            CameraTransform camera,
            FogParameters parameters,
            boolean indexedRenderingEnabled,
            GpuSampler terrainSampler,
            GpuBufferSlice uniformData,
            GpuBuffer sectionTimeInfo
    ) {
        if (!batch.isEmpty()) {
            batch.draw(context);
        }
        this.chunkanimator$drawAnimatingSections(
                matrices,
                renderLists,
                renderPass,
                camera,
                parameters,
                indexedRenderingEnabled,
                terrainSampler,
                uniformData,
                sectionTimeInfo
        );
    }

    private void chunkanimator$drawAnimatingSections(
            ChunkRenderMatrices matrices,
            ChunkRenderListIterable renderLists,
            TerrainRenderPass renderPass,
            CameraTransform camera,
            FogParameters parameters,
            boolean indexedRenderingEnabled,
            GpuSampler terrainSampler,
            GpuBufferSlice uniformData,
            GpuBuffer sectionTimeInfo
    ) {
        if (this.chunkanimator$drawingAnimating) {
            return;
        }

        ChunkRenderList renderList = this.chunkanimator$currentRenderList;
        if (renderList == null) {
            return;
        }

        RenderRegion region = renderList.getRegion();
        if (!chunkanimator$hasAnimating(renderList, region)) {
            return;
        }

        SectionRenderDataStorage storage = region.getStorage(renderPass);
        if (storage == null) {
            return;
        }

        boolean useIndexedTessellation = renderPass.isTranslucent() && indexedRenderingEnabled;
        boolean useBlockFaceCulling = SodiumClientMod.options().performance.useBlockFaceCulling;

        int regionChunkX = region.getChunkX();
        int regionChunkY = region.getChunkY();
        int regionChunkZ = region.getChunkZ();

        float baseX = region.getOriginX() - camera.intX;
        float baseY = region.getOriginY() - camera.intY;
        float baseZ = region.getOriginZ() - camera.intZ;

        MultiDrawBatch animatingBatch = this.chunkanimator$getAnimatingBatch();
        ChunkAnimatorRegionOffset regionOffset = (ChunkAnimatorRegionOffset) this.drawContext;
        boolean drewAny = false;

        SodiumChunkRenderListAccessor access = (SodiumChunkRenderListAccessor) renderList;
        int count = access.chunkanimator$getSectionsWithGeometryCount();
        byte[] sections = access.chunkanimator$getSectionsWithGeometry();

        for (int i = 0; i < count; i++) {
            int sectionIndex = sections[i] & 0xFF;
            int cx = regionChunkX + LocalSectionIndex.unpackX(sectionIndex);
            int cy = regionChunkY + LocalSectionIndex.unpackY(sectionIndex);
            int cz = regionChunkZ + LocalSectionIndex.unpackZ(sectionIndex);

            if (!IndigoSectionAnimation.isAnimating(cx, cy, cz)) {
                continue;
            }

            float[] delta = IndigoSectionAnimation.getRegionOffsetDelta(cx, cy, cz);
            if (delta == null) {
                continue;
            }

            long meshData = storage.getDataPointer(sectionIndex);
            int slices;
            if (useBlockFaceCulling) {
                slices = DefaultChunkRenderer.getVisibleFaces(camera.intX, camera.intY, camera.intZ, cx, cy, cz);
            } else {
                slices = ModelQuadFacing.ALL;
            }
            slices &= SectionRenderDataUnsafe.getSliceMask(meshData);
            if (slices == 0) {
                continue;
            }

            animatingBatch.clear();
            if (useIndexedTessellation && SectionRenderDataUnsafe.isLocalIndex(meshData)) {
                chunkanimator$addLocalIndexedDrawCommands(animatingBatch, meshData, slices);
            } else {
                chunkanimator$addSharedIndexedDrawCommands(animatingBatch, meshData, slices);
            }
            if (animatingBatch.isEmpty()) {
                continue;
            }

            if (!useIndexedTessellation) {
                GpuBuffer previousIndexBuffer = this.sharedIndexBuffer.getBufferObject();
                this.sharedIndexBuffer.ensureCapacity(animatingBatch.getMaxElementCount());
                GpuBuffer currentIndexBuffer = this.sharedIndexBuffer.getBufferObject();
                if (currentIndexBuffer != null && currentIndexBuffer != previousIndexBuffer) {
                    this.drawContext.getPass().setIndexBuffer(currentIndexBuffer, IndexType.INT);
                }
            }

            regionOffset.chunkanimator$setRegionOffset(baseX + delta[0], baseY + delta[1], baseZ + delta[2]);
            this.drawContext.updateData(region, camera);
            this.chunkanimator$drawingAnimating = true;
            try {
                animatingBatch.draw(this.drawContext);
            } finally {
                this.chunkanimator$drawingAnimating = false;
            }
            drewAny = true;
        }

        if (drewAny) {
            regionOffset.chunkanimator$clearRegionOffset();
            this.drawContext.updateData(region, camera);
        }

        region.getCachedBatch(renderPass).clear();
    }

    @Unique
    private void chunkanimator$ensureAnimatingIndexCapacity(TerrainRenderPass renderPass, boolean indexedRenderingEnabled) {
        boolean useIndexedTessellation = renderPass.isTranslucent() && indexedRenderingEnabled;
        if (useIndexedTessellation) {
            return;
        }

        ChunkRenderList list = this.chunkanimator$currentRenderList;
        if (list == null) {
            return;
        }

        RenderRegion region = list.getRegion();
        if (!chunkanimator$hasAnimating(list, region)) {
            return;
        }

        SectionRenderDataStorage storage = region.getStorage(renderPass);
        if (storage == null) {
            return;
        }

        // SharedQuadIndexBuffer.ensureCapacity(1) does not allocate; Sodium only
        // binds the buffer after a real non-empty batch grows it.
        int maxElements = Math.max(6, chunkanimator$maxAnimatingElementCount(list, region, storage));
        this.sharedIndexBuffer.ensureCapacity(maxElements);
    }

    @Unique
    private static int chunkanimator$maxAnimatingElementCount(
            ChunkRenderList list,
            RenderRegion region,
            SectionRenderDataStorage storage
    ) {
        SodiumChunkRenderListAccessor access = (SodiumChunkRenderListAccessor) list;
        int count = access.chunkanimator$getSectionsWithGeometryCount();
        byte[] sections = access.chunkanimator$getSectionsWithGeometry();
        int originX = region.getChunkX();
        int originY = region.getChunkY();
        int originZ = region.getChunkZ();
        int maxElements = 0;

        for (int i = 0; i < count; i++) {
            int idx = sections[i] & 0xFF;
            if (!IndigoSectionAnimation.isAnimating(
                    originX + LocalSectionIndex.unpackX(idx),
                    originY + LocalSectionIndex.unpackY(idx),
                    originZ + LocalSectionIndex.unpackZ(idx))) {
                continue;
            }

            long meshData = storage.getDataPointer(idx);
            long vertexCount = 0;
            for (int facing = 0; facing < ModelQuadFacing.COUNT; facing++) {
                vertexCount += SectionRenderDataUnsafe.getVertexCount(meshData, facing);
            }
            maxElements = Math.max(maxElements, (int) ((vertexCount >> 2) * 6));
        }

        return maxElements;
    }

    @Unique
    private static boolean chunkanimator$hasAnimating(ChunkRenderList list, RenderRegion region) {
        SodiumChunkRenderListAccessor access = (SodiumChunkRenderListAccessor) list;
        int count = access.chunkanimator$getSectionsWithGeometryCount();
        byte[] sections = access.chunkanimator$getSectionsWithGeometry();
        int originX = region.getChunkX();
        int originY = region.getChunkY();
        int originZ = region.getChunkZ();
        for (int i = 0; i < count; i++) {
            int idx = sections[i] & 0xFF;
            if (IndigoSectionAnimation.isAnimating(
                    originX + LocalSectionIndex.unpackX(idx),
                    originY + LocalSectionIndex.unpackY(idx),
                    originZ + LocalSectionIndex.unpackZ(idx))) {
                return true;
            }
        }
        return false;
    }

    @Unique
    private void chunkanimator$compactAnimating(ChunkRenderList list, RenderRegion region) {
        SodiumChunkRenderListAccessor access = (SodiumChunkRenderListAccessor) list;
        int count = access.chunkanimator$getSectionsWithGeometryCount();
        byte[] sections = access.chunkanimator$getSectionsWithGeometry();
        System.arraycopy(sections, 0, this.chunkanimator$savedGeometry, 0, count);
        this.chunkanimator$savedCount = count;

        int originX = region.getChunkX();
        int originY = region.getChunkY();
        int originZ = region.getChunkZ();
        int write = 0;
        for (int i = 0; i < count; i++) {
            int idx = sections[i] & 0xFF;
            if (!IndigoSectionAnimation.isAnimating(
                    originX + LocalSectionIndex.unpackX(idx),
                    originY + LocalSectionIndex.unpackY(idx),
                    originZ + LocalSectionIndex.unpackZ(idx))) {
                sections[write++] = (byte) idx;
            }
        }
        access.chunkanimator$setSectionsWithGeometryCount(write);
    }

    @Unique
    private void chunkanimator$restoreGeometryList() {
        ChunkRenderList list = this.chunkanimator$currentRenderList;
        if (list == null || this.chunkanimator$savedCount < 0) {
            return;
        }
        SodiumChunkRenderListAccessor access = (SodiumChunkRenderListAccessor) list;
        byte[] sections = access.chunkanimator$getSectionsWithGeometry();
        System.arraycopy(this.chunkanimator$savedGeometry, 0, sections, 0, this.chunkanimator$savedCount);
        access.chunkanimator$setSectionsWithGeometryCount(this.chunkanimator$savedCount);
        this.chunkanimator$savedCount = -1;
    }

    @Unique
    private MultiDrawBatch chunkanimator$getAnimatingBatch() {
        if (this.chunkanimator$animatingBatch == null) {
            this.chunkanimator$animatingBatch = MultiDrawBatch.newBatch((ModelQuadFacing.COUNT * RenderRegion.REGION_SIZE) + 1);
        }
        return this.chunkanimator$animatingBatch;
    }
}
