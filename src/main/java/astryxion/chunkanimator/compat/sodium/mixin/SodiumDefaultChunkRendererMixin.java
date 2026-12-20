package astryxion.chunkanimator.compat.sodium.mixin;

import astryxion.chunkanimator.compat.indigo.IndigoSectionAnimation;
import astryxion.chunkanimator.compat.sodium.ChunkAnimatorShaderAccess;
import me.jellysquid.mods.sodium.client.SodiumClientMod;
import me.jellysquid.mods.sodium.client.gl.device.CommandList;
import me.jellysquid.mods.sodium.client.gl.device.DrawCommandList;
import me.jellysquid.mods.sodium.client.gl.device.MultiDrawBatch;
import me.jellysquid.mods.sodium.client.gl.tessellation.GlIndexType;
import me.jellysquid.mods.sodium.client.gl.tessellation.GlTessellation;
import me.jellysquid.mods.sodium.client.model.quad.properties.ModelQuadFacing;
import me.jellysquid.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import me.jellysquid.mods.sodium.client.render.chunk.DefaultChunkRenderer;
import me.jellysquid.mods.sodium.client.render.chunk.LocalSectionIndex;
import me.jellysquid.mods.sodium.client.render.chunk.SharedQuadIndexBuffer;
import me.jellysquid.mods.sodium.client.render.chunk.data.SectionRenderDataStorage;
import me.jellysquid.mods.sodium.client.render.chunk.data.SectionRenderDataUnsafe;
import me.jellysquid.mods.sodium.client.render.chunk.lists.ChunkRenderList;
import me.jellysquid.mods.sodium.client.render.chunk.lists.ChunkRenderListIterable;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegion;
import me.jellysquid.mods.sodium.client.render.chunk.shader.ChunkShaderInterface;
import me.jellysquid.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import me.jellysquid.mods.sodium.client.render.viewport.CameraTransform;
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

    @Unique
    private ChunkRenderList chunkanimator$currentRenderList;

    @Unique
    private MultiDrawBatch chunkanimator$animatingBatch;

    @Unique
    private final int[] chunkanimator$hidden = new int[RenderRegion.REGION_SIZE];

    @Unique
    private final byte[] chunkanimator$savedGeometry = new byte[RenderRegion.REGION_SIZE];

    @Unique
    private int chunkanimator$hiddenCount;

    @Unique
    private int chunkanimator$savedCount = -1;

    @Unique
    private boolean chunkanimator$compactThisList;

    @Shadow
    private GlTessellation prepareTessellation(CommandList commandList, RenderRegion region) {
        throw new AssertionError();
    }

    @Invoker("addDrawCommands")
    private static void chunkanimator$addDrawCommands(MultiDrawBatch batch, long pMeshData, int mask) {
        throw new AssertionError();
    }

    @Invoker("getVisibleFaces")
    private static int chunkanimator$getVisibleFaces(int camX, int camY, int camZ, int chunkX, int chunkY, int chunkZ) {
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
        this.chunkanimator$hiddenCount = 0;
        this.chunkanimator$compactThisList = false;
        Object next = iterator.next();
        if (next instanceof ChunkRenderList list) {
            this.chunkanimator$currentRenderList = list;
        }
        return next;
    }

    @Inject(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lme/jellysquid/mods/sodium/client/render/chunk/DefaultChunkRenderer;fillCommandBuffer(Lme/jellysquid/mods/sodium/client/gl/device/MultiDrawBatch;Lme/jellysquid/mods/sodium/client/render/chunk/region/RenderRegion;Lme/jellysquid/mods/sodium/client/render/chunk/data/SectionRenderDataStorage;Lme/jellysquid/mods/sodium/client/render/chunk/lists/ChunkRenderList;Lme/jellysquid/mods/sodium/client/render/viewport/CameraTransform;Lme/jellysquid/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;Z)V"
            )
    )
    private void chunkanimator$compactBeforeFill(CallbackInfo ci) {
        ChunkRenderList list = this.chunkanimator$currentRenderList;
        if (list == null) {
            return;
        }
        RenderRegion region = list.getRegion();
        boolean animating = chunkanimator$hasAnimating(list, region);
        this.chunkanimator$compactThisList = animating;
        if (animating) {
            chunkanimator$compactAnimating(list, region);
        }
    }

    @Inject(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lme/jellysquid/mods/sodium/client/render/chunk/DefaultChunkRenderer;fillCommandBuffer(Lme/jellysquid/mods/sodium/client/gl/device/MultiDrawBatch;Lme/jellysquid/mods/sodium/client/render/chunk/region/RenderRegion;Lme/jellysquid/mods/sodium/client/render/chunk/data/SectionRenderDataStorage;Lme/jellysquid/mods/sodium/client/render/chunk/lists/ChunkRenderList;Lme/jellysquid/mods/sodium/client/render/viewport/CameraTransform;Lme/jellysquid/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;Z)V",
                    shift = At.Shift.AFTER
            )
    )
    private void chunkanimator$restoreAfterFill(CallbackInfo ci) {
        chunkanimator$restoreGeometryList();
    }

    @Redirect(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lme/jellysquid/mods/sodium/client/gl/device/MultiDrawBatch;isEmpty()Z"
            )
    )
    private boolean chunkanimator$keepRegionIfAnimating(MultiDrawBatch batch) {
        return batch.isEmpty() && this.chunkanimator$hiddenCount == 0;
    }

    @Inject(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lme/jellysquid/mods/sodium/client/render/chunk/DefaultChunkRenderer;executeDrawBatch(Lme/jellysquid/mods/sodium/client/gl/device/CommandList;Lme/jellysquid/mods/sodium/client/gl/tessellation/GlTessellation;Lme/jellysquid/mods/sodium/client/gl/device/MultiDrawBatch;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void chunkanimator$drawAnimatingSections(
            ChunkRenderMatrices matrices,
            CommandList commandList,
            ChunkRenderListIterable renderLists,
            TerrainRenderPass renderPass,
            CameraTransform camera,
            CallbackInfo ci
    ) {
        int hiddenCount = this.chunkanimator$hiddenCount;
        if (hiddenCount == 0) {
            return;
        }

        ChunkRenderList renderList = this.chunkanimator$currentRenderList;
        if (renderList == null) {
            return;
        }

        RenderRegion region = renderList.getRegion();
        SectionRenderDataStorage storage = region.getStorage(renderPass);
        ChunkShaderInterface shader = ((ChunkAnimatorShaderAccess) this).chunkanimator$activeShader();
        if (storage == null || shader == null) {
            this.chunkanimator$hiddenCount = 0;
            return;
        }

        boolean useBlockFaceCulling = SodiumClientMod.options().performance.useBlockFaceCulling;

        int regionChunkX = region.getChunkX();
        int regionChunkY = region.getChunkY();
        int regionChunkZ = region.getChunkZ();

        float baseX = (region.getOriginX() - camera.intX) - camera.fracX;
        float baseY = (region.getOriginY() - camera.intY) - camera.fracY;
        float baseZ = (region.getOriginZ() - camera.intZ) - camera.fracZ;

        MultiDrawBatch animatingBatch = this.chunkanimator$getAnimatingBatch();
        GlTessellation tessellation = this.prepareTessellation(commandList, region);
        boolean drewAny = false;

        for (int i = 0; i < hiddenCount; i++) {
            int sectionIndex = this.chunkanimator$hidden[i];
            int cx = regionChunkX + LocalSectionIndex.unpackX(sectionIndex);
            int cy = regionChunkY + LocalSectionIndex.unpackY(sectionIndex);
            int cz = regionChunkZ + LocalSectionIndex.unpackZ(sectionIndex);

            float[] delta = IndigoSectionAnimation.getRegionOffsetDelta(cx, cy, cz, camera.x, camera.y, camera.z);
            if (delta == null) {
                delta = new float[]{0.0f, 0.0f, 0.0f};
            }

            long meshData = storage.getDataPointer(sectionIndex);
            int slices;
            if (useBlockFaceCulling) {
                slices = chunkanimator$getVisibleFaces(camera.intX, camera.intY, camera.intZ, cx, cy, cz);
            } else {
                slices = ModelQuadFacing.ALL;
            }
            slices &= SectionRenderDataUnsafe.getSliceMask(meshData);
            if (slices == 0) {
                continue;
            }

            animatingBatch.clear();
            chunkanimator$addDrawCommands(animatingBatch, meshData, slices);
            if (animatingBatch.isEmpty()) {
                continue;
            }

            this.sharedIndexBuffer.ensureCapacity(commandList, animatingBatch.getIndexBufferSize());
            shader.setRegionOffset(baseX + delta[0], baseY + delta[1], baseZ + delta[2]);

            try (DrawCommandList drawCmd = commandList.beginTessellating(tessellation)) {
                drawCmd.multiDrawElementsBaseVertex(animatingBatch, GlIndexType.UNSIGNED_INT);
            }

            drewAny = true;
        }

        if (drewAny) {
            shader.setRegionOffset(baseX, baseY, baseZ);
        }

        this.chunkanimator$hiddenCount = 0;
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
        this.chunkanimator$hiddenCount = 0;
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
            if (IndigoSectionAnimation.isAnimating(
                    originX + LocalSectionIndex.unpackX(idx),
                    originY + LocalSectionIndex.unpackY(idx),
                    originZ + LocalSectionIndex.unpackZ(idx))) {
                this.chunkanimator$hidden[this.chunkanimator$hiddenCount++] = idx;
            } else {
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
            this.chunkanimator$animatingBatch = new MultiDrawBatch((ModelQuadFacing.COUNT * RenderRegion.REGION_SIZE) + 1);
        }
        return this.chunkanimator$animatingBatch;
    }
}
