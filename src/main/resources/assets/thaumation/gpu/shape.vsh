#version 150
// Writes finished vertices in the layout of thaumation.client.Layout.
in vec3 pos;
in uint color;
in vec2 uv;
in vec2 mid;
in vec4 normal;
in vec4 tangent;
in uint kind;
in uint glow;
in uvec2 ids;

uniform vec3 base;
uniform samplerBuffer motion;
// The first row of a kind drawn many times over, or -1 where each kind has a row of its own.
uniform int slot;

out vec3 outPos;
flat out uint outColor;
out vec2 outUv;
flat out uint outOverlay;
flat out uint outLight;
flat out uint outNormal;
flat out uvec2 outIds;
out vec2 outMid;
flat out uint outTangent;

uint snorm(vec4 v) {
    uvec4 b = uvec4(ivec4(round(clamp(v, -1., 1.) * 127.)) & 255);
    return b.x | b.y << 8 | b.z << 16 | b.w << 24;
}

void main() {
    gl_Position = vec4(0.);
    int row = slot < 0 ? int(kind) : slot + gl_InstanceID;
    vec4 place = texelFetch(motion, row * 2);
    vec4 facing = texelFetch(motion, row * 2 + 1);
    mat3 turn = mat3(facing.x, 0., -facing.y, 0., 1., 0., facing.y, 0., facing.x);
    outPos = base + place.xyz + turn * pos * place.w;
    outColor = color;
    outUv = uv;
    outOverlay = 10u << 16;
    outLight = max(uint(facing.z), glow & 0xFFFFu) | max(uint(facing.w), glow >> 16) << 16;
    outNormal = snorm(vec4(turn * normal.xyz, 0.));
    outIds = ids;
    outMid = mid;
    outTangent = snorm(vec4(turn * tangent.xyz, tangent.w));
}
