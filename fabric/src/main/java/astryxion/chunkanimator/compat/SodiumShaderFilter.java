package astryxion.chunkanimator.compat;

import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.VanillaPackResources;
import net.minecraft.server.packs.resources.IoSupplier;

import java.io.InputStream;

/**
 * Vanilla animation needs float chunk positions, which requires terrain shader
 * overrides. Those overrides must stay hidden while Sodium is rendering terrain.
 */
public final class SodiumShaderFilter {

    private SodiumShaderFilter() {
    }

    public static boolean shouldHide(PackResources pack, PackType type, Identifier id) {
        if (type != PackType.CLIENT_RESOURCES || id == null || pack == null) {
            return false;
        }
        if (!ChunkAnimatorMixinPlugin.isSodiumLoaded()) {
            return false;
        }
        if (!"minecraft".equals(id.getNamespace())) {
            return false;
        }
        if (!isTerrainShader(id.getPath())) {
            return false;
        }
        return !isVanillaPack(pack);
    }

    public static IoSupplier<InputStream> filterResource(
            PackResources pack,
            PackType type,
            Identifier id,
            IoSupplier<InputStream> resource
    ) {
        return shouldHide(pack, type, id) ? null : resource;
    }

    public static PackResources.ResourceOutput filterOutput(PackResources pack, PackType type, PackResources.ResourceOutput output) {
        return (id, resource) -> {
            if (!shouldHide(pack, type, id)) {
                output.accept(id, resource);
            }
        };
    }

    public static boolean isLoaderOrAnimatorPack(PackResources pack) {
        if (pack == null) {
            return false;
        }
        final String id = pack.packId();
        if (id == null) {
            return false;
        }
        return id.contains("chunkanimator")
                || id.contains("neoforge")
                || id.equals("mod_resources")
                || id.startsWith("mod/");
    }

    private static boolean isTerrainShader(String path) {
        return path.equals("shaders/core/terrain.vsh")
                || path.equals("shaders/core/terrain.fsh")
                || path.equals("shaders/include/chunksection.glsl");
    }

    private static boolean isVanillaPack(PackResources pack) {
        if (pack instanceof VanillaPackResources) {
            return true;
        }
        final String id = pack.packId();
        return id != null && (id.equals("vanilla") || id.startsWith("vanilla"));
    }
}
