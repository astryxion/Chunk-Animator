package astryxion.chunkanimator.compat.sodium.mixin;

import astryxion.chunkanimator.compat.indigo.IndigoSectionAnimation;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.textures.GpuSampler;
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
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform;
import net.caffeinemc.mods.sodium.client.util.FogParameters;
import net.minecraft.client.renderer.oit.OitStage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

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
    private TerrainRenderPass chunkanimator$currentPass;

    @Unique
    private MultiDrawBatch chunkanimator$animatingBatch;

    @Unique
    private byte[] chunkanimator$savedGeometry;

    @Unique
    private int chunkanimator$savedCount = -1;

    @Unique
    private boolean chunkanimator$compactThisList;

    @Unique
    private boolean chunkanimator$drawingAnimating;

    @Unique
    private final Map<Long, byte[]> chunkanimator$excludedByPass = new HashMap<>();

    @Invoker("addLocalIndexedDrawCommands")
    private static void chunkanimator$addLocalIndexedDrawCommands(MultiDrawBatch batch, long pMeshData, int mask) {
        throw new AssertionError();
    }

    @Invoker("addSharedIndexedDrawCommands")
    private static void chunkanimator$addSharedIndexedDrawCommands(MultiDrawBatch batch, long pMeshData, int mask) {
        throw new AssertionError();
    }

    @Redirect(
            method = {"prepare", "render"},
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

    @Inject(method = "prepare", at = @At("HEAD"))
    private void chunkanimator$clearExcludedSections(CallbackInfo ci) {
        this.chunkanimator$excludedByPass.clear();
    }

    @Redirect(
            method = "prepare",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/region/RenderRegion;getCachedBatch(Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;)Lnet/caffeinemc/mods/sodium/client/gpu/device/batch/MultiDrawBatch;"
            )
    )
    private MultiDrawBatch chunkanimator$invalidateCacheIfAnimating(RenderRegion region, TerrainRenderPass pass) {
        this.chunkanimator$currentPass = pass;
        MultiDrawBatch batch = region.getCachedBatch(pass);
        boolean animating = this.chunkanimator$currentRenderList != null
                && chunkanimator$hasAnimating(this.chunkanimator$currentRenderList, region);
        this.chunkanimator$compactThisList = animating;
        if (animating) {
            batch.clear();
        }
        return batch;
    }

    @Redirect(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/region/RenderRegion;getCachedBatch(Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;)Lnet/caffeinemc/mods/sodium/client/gpu/device/batch/MultiDrawBatch;"
            )
    )
    private MultiDrawBatch chunkanimator$keepFilledBatch(RenderRegion region, TerrainRenderPass pass) {
        this.chunkanimator$currentPass = pass;
        return region.getCachedBatch(pass);
    }

    @Inject(
            method = "prepare",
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
            method = "prepare",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/DefaultChunkRenderer;fillCommandBuffer(Lnet/caffeinemc/mods/sodium/client/gpu/device/batch/MultiDrawBatch;Lnet/caffeinemc/mods/sodium/client/render/chunk/region/RenderRegion;Lnet/caffeinemc/mods/sodium/client/render/chunk/data/SectionRenderDataStorage;Lnet/caffeinemc/mods/sodium/client/render/chunk/lists/ChunkRenderList;Lnet/caffeinemc/mods/sodium/client/render/viewport/CameraTransform;Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;ZZ)V",
                    shift = At.Shift.AFTER
            )
    )
    private void chunkanimator$restoreAfterFill(
            ChunkRenderListIterable renderLists,
            CameraTransform camera,
            boolean indexedRenderingEnabled,
            CallbackInfo ci
    ) {
        chunkanimator$restoreGeometryList();
        if (this.chunkanimator$currentPass != null) {
            this.chunkanimator$ensureAnimatingIndexCapacity(this.chunkanimator$currentPass, indexedRenderingEnabled);
        }
    }

    @Redirect(
            method = {"prepare", "render"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/caffeinemc/mods/sodium/client/gpu/device/batch/MultiDrawBatch;isEmpty()Z"
            )
    )
    private boolean chunkanimator$keepRegionIfAnimating(MultiDrawBatch batch) {
        ChunkRenderList list = this.chunkanimator$currentRenderList;
        boolean animating = list != null && chunkanimator$hasAnimating(list, list.getRegion());
        boolean pending = list != null && chunkanimator$hasExcluded(list.getRegion(), this.chunkanimator$currentPass);
        return batch.isEmpty() && !animating && !pending;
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
            RenderPass pass,
            GpuSampler terrainSampler,
            GpuBufferSlice uniformData,
            GpuBuffer sectionTimeInfo,
            OitStage stage
    ) {
        if (!batch.isEmpty()) {
            batch.draw(context);
        }
        this.chunkanimator$drawAnimatingSections(renderPass, camera, indexedRenderingEnabled);
    }

    @Unique
    private void chunkanimator$drawAnimatingSections(
            TerrainRenderPass renderPass,
            CameraTransform camera,
            boolean indexedRenderingEnabled
    ) {
        if (this.chunkanimator$drawingAnimating) {
            return;
        }

        ChunkRenderList renderList = this.chunkanimator$currentRenderList;
        if (renderList == null) {
            return;
        }

        RenderRegion region = renderList.getRegion();
        byte[] excluded = chunkanimator$getExcluded(region, renderPass);
        boolean drawingExcluded = excluded != null && excluded.length > 0;
        if (!drawingExcluded && !chunkanimator$hasAnimating(renderList, region)) {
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
        boolean drewAny = false;
        RenderPass pass = this.drawContext.getPass();

        SodiumChunkRenderListAccessor access = (SodiumChunkRenderListAccessor) renderList;
        int count = drawingExcluded ? excluded.length : access.chunkanimator$getSectionsWithGeometryCount();
        byte[] sections = drawingExcluded ? excluded : access.chunkanimator$getSectionsWithGeometry();

        for (int i = 0; i < count; i++) {
            int sectionIndex = sections[i] & 0xFF;
            int cx = regionChunkX + LocalSectionIndex.unpackX(sectionIndex);
            int cy = regionChunkY + LocalSectionIndex.unpackY(sectionIndex);
            int cz = regionChunkZ + LocalSectionIndex.unpackZ(sectionIndex);

            if (!drawingExcluded && !IndigoSectionAnimation.isAnimating(cx, cy, cz)) {
                continue;
            }

            float[] delta = IndigoSectionAnimation.getRegionOffsetDelta(cx, cy, cz);
            float dx = delta == null ? 0.0f : delta[0];
            float dy = delta == null ? 0.0f : delta[1];
            float dz = delta == null ? 0.0f : delta[2];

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
                    pass.setIndexBuffer(currentIndexBuffer, IndexType.INT);
                }
            }

            chunkanimator$pushRegionConstants(pass, region, baseX + dx, baseY + dy, baseZ + dz);
            animatingBatch.prepare(this.drawContext);
            this.chunkanimator$drawingAnimating = true;
            try {
                animatingBatch.draw(this.drawContext);
            } finally {
                this.chunkanimator$drawingAnimating = false;
            }
            drewAny = true;
        }

        if (drewAny) {
            chunkanimator$pushRegionConstants(pass, region, baseX, baseY, baseZ);
        }

        region.getCachedBatch(renderPass).clear();
    }

    @Unique
    private static void chunkanimator$pushRegionConstants(RenderPass pass, RenderRegion region, float x, float y, float z) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer memory = stack.malloc(DefaultChunkRenderer.PUSH_CONSTANT_RANGE);
            var addr = MemoryUtil.memAddress(memory);
            MemoryUtil.memPutFloat(addr, x);
            MemoryUtil.memPutFloat(addr + 4, y);
            MemoryUtil.memPutFloat(addr + 8, z);
            MemoryUtil.memPutInt(addr + 12, Math.toIntExact(System.currentTimeMillis() - region.getCreationTime()));
            MemoryUtil.memPutInt(addr + 16, region.getId());
            pass.pushConstants(memory);
        }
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
        if (!chunkanimator$hasAnimating(list, region) && !chunkanimator$hasExcluded(region, renderPass)) {
            return;
        }

        SectionRenderDataStorage storage = region.getStorage(renderPass);
        if (storage == null) {
            return;
        }

        int maxElements = Math.max(6, chunkanimator$maxAnimatingElementCount(list, region, renderPass, storage));
        this.sharedIndexBuffer.ensureCapacity(maxElements);
    }

    @Unique
    private int chunkanimator$maxAnimatingElementCount(
            ChunkRenderList list,
            RenderRegion region,
            TerrainRenderPass renderPass,
            SectionRenderDataStorage storage
    ) {
        byte[] excluded = chunkanimator$getExcluded(region, renderPass);
        boolean drawingExcluded = excluded != null && excluded.length > 0;
        SodiumChunkRenderListAccessor access = (SodiumChunkRenderListAccessor) list;
        int count = drawingExcluded ? excluded.length : access.chunkanimator$getSectionsWithGeometryCount();
        byte[] sections = drawingExcluded ? excluded : access.chunkanimator$getSectionsWithGeometry();
        int originX = region.getChunkX();
        int originY = region.getChunkY();
        int originZ = region.getChunkZ();
        int maxElements = 0;

        for (int i = 0; i < count; i++) {
            int idx = sections[i] & 0xFF;
            if (!drawingExcluded && !IndigoSectionAnimation.isAnimating(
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
        if (this.chunkanimator$savedGeometry == null || this.chunkanimator$savedGeometry.length < count) {
            this.chunkanimator$savedGeometry = new byte[Math.max(count, RenderRegion.REGION_SIZE)];
        }
        System.arraycopy(sections, 0, this.chunkanimator$savedGeometry, 0, count);
        this.chunkanimator$savedCount = count;

        int originX = region.getChunkX();
        int originY = region.getChunkY();
        int originZ = region.getChunkZ();
        int write = 0;
        int excludedCount = 0;
        byte[] excluded = new byte[count];
        for (int i = 0; i < count; i++) {
            int idx = sections[i] & 0xFF;
            if (!IndigoSectionAnimation.isAnimating(
                    originX + LocalSectionIndex.unpackX(idx),
                    originY + LocalSectionIndex.unpackY(idx),
                    originZ + LocalSectionIndex.unpackZ(idx))) {
                sections[write++] = (byte) idx;
            } else {
                excluded[excludedCount++] = (byte) idx;
            }
        }
        access.chunkanimator$setSectionsWithGeometryCount(write);
        long key = chunkanimator$excludeKey(region, this.chunkanimator$currentPass);
        if (excludedCount > 0) {
            this.chunkanimator$excludedByPass.put(key, Arrays.copyOf(excluded, excludedCount));
        } else {
            this.chunkanimator$excludedByPass.remove(key);
        }
    }

    @Unique
    private static long chunkanimator$excludeKey(RenderRegion region, TerrainRenderPass pass) {
        int passIndex = pass == null ? 0 : DefaultTerrainRenderPasses.getPassIndex(pass);
        return ((long) region.getId() << 32) | (passIndex & 0xFFFFFFFFL);
    }

    @Unique
    private byte[] chunkanimator$getExcluded(RenderRegion region, TerrainRenderPass pass) {
        return this.chunkanimator$excludedByPass.get(chunkanimator$excludeKey(region, pass));
    }

    @Unique
    private boolean chunkanimator$hasExcluded(RenderRegion region, TerrainRenderPass pass) {
        byte[] excluded = chunkanimator$getExcluded(region, pass);
        return excluded != null && excluded.length > 0;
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
