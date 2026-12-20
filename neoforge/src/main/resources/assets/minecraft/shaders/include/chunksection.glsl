#ifndef MINECRAFT_CHUNKSECTION_GLSL
#define MINECRAFT_CHUNKSECTION_GLSL

layout(std140) uniform ChunkSection {
    vec3 ChunkPosition;
    float ChunkVisibility;
    ivec2 BufferStartOffsets;
};

#endif
