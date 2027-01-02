#version 150
// Winds ribbons of light around the path of a stream, and trails sparks behind what travels on it.
// Writes finished vertices in the layout of thaumation.client.Layout.
in vec4 centre;  // place, and how far along the line it is
in vec4 along;   // direction, and the number of the line
in vec4 across;  // direction across, and what it is: 0 a soft tube, 1 to 3 wound ribbons, 4 a speck, 5 a spark behind an item
in vec4 spot;    // which corner, a number of its own, and which way it drifts

uniform vec3 base;
uniform float t;
// For each line: colour and how busy; length, strength and light. Then for each item: place, facing; then heading and colour.
uniform samplerBuffer data;
uniform int items;
// The pack cannot blend: only what still looks right as a solid thing is shown.
uniform bool solid;
uniform int wakes;
uniform uvec2 ids;

out vec3 outPos;
flat out uint outColor;
out vec2 outUv;
flat out uint outOverlay;
flat out uint outLight;
flat out uint outNormal;
flat out uvec2 outIds;
out vec2 outMid;
flat out uint outTangent;

const float TURN = 6.2831853;

uint snorm(vec4 v) {
    uvec4 b = uvec4(ivec4(round(clamp(v, -1., 1.) * 127.)) & 255);
    return b.x | b.y << 8 | b.z << 16 | b.w << 24;
}

uint paint(vec3 colour, float alpha) {
    uvec4 c = uvec4(round(clamp(vec4(colour, alpha), 0., 1.) * 255.));
    return c.r | c.g << 8 | c.b << 16 | c.a << 24;
}

// A small quad that faces the viewer.
vec3 facing(vec3 at, float size) {
    vec3 look = normalize(at);
    vec3 right = normalize(cross(look, abs(look.y) > .98 ? vec3(1., 0., 0.) : vec3(0., 1., 0.)));
    return at + (right * spot.x + cross(right, look) * spot.y) * size;
}

vec2 dotUv() {
    return vec2(.125 + spot.x * .11, .875 + spot.y * .11);
}

void spark() {
    vec4 place = texelFetch(data, items + gl_InstanceID * 2);
    vec4 heading = texelFetch(data, wakes + gl_InstanceID);
    int rgb = int(heading.w);
    vec3 colour = vec3(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255) / 255.;
    float n = spot.z;
    float grown = smoothstep(.2, .6, place.w);
    vec3 at = base + place.xyz + vec3(0., .12, 0.);
    float size = .42;
    float alpha = .34;
    if (n > 0.) {
        float old = fract(n / 8. + t * .9 + float(gl_InstanceID) * .37);
        float angle = n * 2.4 + t * 3.;
        at += -heading.xyz * (.1 + old * .95) + vec3(cos(angle), sin(angle * 1.3), sin(angle)) * (.04 + .09 * old);
        size = .085 * (1. - old * .7);
        alpha = 1. - old;
    }
    outPos = facing(at, solid && n == 0. ? 0. : size * grown);
    outColor = paint(mix(colour, vec3(1.), n > 0. ? .35 : .1), alpha * grown);
    outUv = dotUv();
    outLight = 15728880u;
    outTangent = snorm(vec4(1., 0., 0., 1.));
}

void main() {
    gl_Position = vec4(0.);
    outOverlay = 10u << 16;
    outNormal = snorm(vec4(0., 1., 0., 0.));
    outIds = ids;
    outMid = vec2(.5, .25);
    int kind = int(across.w);
    if (kind == 5) {
        spark();
        return;
    }
    int line = int(along.w) * 2;
    vec4 tint = texelFetch(data, line);
    vec4 more = texelFetch(data, line + 1);
    float busy = tint.w;
    // A solid ribbon as wide and strong as a busy one is a white band with dark edges.
    float bold = solid ? busy * .15 : busy;
    float far = centre.w;
    float ends = smoothstep(0., .5, min(far, more.x - far));
    vec3 at = base + centre.xyz;
    vec3 colour = tint.rgb;
    vec3 third = cross(along.xyz, across.xyz);
    if (kind == 0) {
        float r = (.1 + .26 * busy) * (1. + .16 * sin(far * 3. - t * 5.)) * (.45 + .55 * ends);
        outPos = at + normalize(cross(along.xyz, at)) * spot.x * (solid ? 0. : r);
        outUv = vec2(far * .22 - t * (.12 + .3 * busy), .25 + spot.x * .24);
        outColor = paint(colour, more.y * (.4 + .6 * busy));
    } else if (kind <= 3) {
        float way = kind == 3 ? -1. : 1.;
        float angle = far * 1.5 * way + TURN * float(kind) / 3. - t * (.8 + 1.6 * busy);
        float r = (.035 + .24 * busy) * (.25 + .75 * ends);
        vec3 on = at + (across.xyz * cos(angle) + third * sin(angle)) * r;
        outPos = on + normalize(cross(along.xyz, on)) * spot.x * (.018 + .045 * bold);
        outUv = vec2(far * .3 - t * .5 * way, .625 + spot.x * .11);
        outColor = paint(mix(colour, vec3(1.), .3), more.y * (.55 + .45 * bold));
    } else {
        float way = spot.w > 1.5 ? -1. : 1.;
        float life = fract(spot.z + t * (.25 + .35 * busy));
        float angle = spot.z * 40. + life * 3.;
        float r = (.05 + .3 * busy) * (.4 + .6 * fract(spot.z * 7.3));
        vec3 on = at + along.xyz * (life - .5) * 1.6 * way * ends + (across.xyz * cos(angle) + third * sin(angle)) * r;
        outPos = facing(on, (.022 + .04 * bold) * sin(life * 3.14159));
        outUv = dotUv();
        outColor = paint(mix(colour, vec3(1.), .6), more.y * (.35 + .65 * bold));
    }
    outLight = uint(more.z) | uint(more.w) << 16;
    outTangent = snorm(vec4(along.xyz, 1.));
}
