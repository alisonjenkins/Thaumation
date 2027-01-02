#version 150
// Moves each item once per frame: one input point and one output record per item.
// Lengths are half blocks, measured from the bottom centre of the storm block.
in vec4 seed;
in vec4 life; // appears, vanishes, scale, unused

uniform float t;
// How far the storm has turned: like t, but slower in one that sleeps.
uniform float turned;
uniform float deep; // 0 for an Eddy, 1 for a Gyre
uniform float lean; // how far a lopsided Gyre wobbles for each block of height
uniform float grow;
uniform float tall;
uniform float roof;
uniform float hoop;
uniform float itemScale;
uniform float roomMix;
uniform float lightStep;
uniform vec2 light[12];
uniform samplerBuffer room; // two maps of 64 directions by 32 heights, in half blocks

out vec4 place; // centre in blocks, scale
out vec4 facing; // cos, sin, block light, sky light

const float TAU = 6.2831853;
const vec3 MIDDLE = vec3(0., 5.2, 0.);
const float HOLLOW = 2.3;
const float GLOOM = 11.;

float cell(int a, int y, int map) {
    return texelFetch(room, map * 2048 + clamp(y, 0, 31) * 64 + (a & 63)).r;
}

float wall(float angle, float y) {
    vec2 k = vec2(fract(angle / TAU) * 64., y / 40. * 32.) - .5;
    ivec2 i = ivec2(floor(k));
    vec2 f = fract(k);
    vec2 both[2];
    for (int m = 0; m < 2; m++) {
        both[m] = mix(vec2(cell(i.x, i.y, m), cell(i.x, i.y + 1, m)),
                vec2(cell(i.x + 1, i.y, m), cell(i.x + 1, i.y + 1, m)), f.x);
    }
    vec2 near = mix(both[0], both[1], roomMix);
    return mix(near.x, near.y, f.y);
}

vec3 fit(vec3 p) {
    float r = length(p.xz);
    p.xz *= min(1., wall(atan(p.z, p.x), p.y) / max(r, .01));
    p.y = clamp(p.y, .4, roof - .7);
    return p;
}

vec2 sway(float y) {
    float h = clamp(y / tall, 0., 1.2);
    return vec2(sin(turned * .55 + y * .16) + .5 * sin(turned * .9 + y * .07), cos(turned * .43 + y * .13))
            * h * h * min(grow, hoop * .5) * .2;
}

// side: +1 rising in the core, -1 sinking outside
vec3 funnel(float a0, float h, float side, float spread) {
    float y = 1.2 + h * tall;
    float a = a0 - turned * .42 + h * (4.4 + 2.2 * deep) + side * .35;
    float b = 1.9 + (.35 * h + h * h) * grow * 1.25;
    b *= 1. - deep * .42 * (1. - h * h);
    b *= min(1., wall(a, y) / (b * 1.3));
    float r = b * (.8 - .3 * side + .3 * (spread - .5));
    r *= 1. + .1 * sin(y * .55 - turned * 2.4) + .07 * sin(a * 2. + turned * .8);
    y += sin(a * 2. - turned * 1.1) * h * min(1.3, tall * .09);
    return vec3(cos(a) * r, y, sin(a) * r);
}

// Leaves an empty place around the seed.
vec3 part(vec3 p) {
    vec3 d = p - MIDDLE;
    float r = max(length(d), .01);
    return MIDDLE + d / r * mix(r, pow(r * r * r + HOLLOW * HOLLOW * HOLLOW, 1. / 3.), deep);
}

void main() {
    gl_Position = vec4(0.);
    place = vec4(0.);
    facing = vec4(1., 0., 0., 0.);
    float here = smoothstep(0., 1.6, t - life.x) * smoothstep(0., 1.6, life.y - t);
    if (life.z == 0. || here == 0.) {
        return;
    }
    float w = seed.x / TAU;
    float ph = TAU * fract(seed.y + turned * (.022 + .02 * seed.w));
    float h = .5 - .5 * cos(ph);
    float a0 = fract(w * 7.) < .86
            ? floor(w * 5.) * 1.2566 + (fract(w * 91.) + fract(w * 57.) - 1.) * .42
            : seed.x + turned * (seed.z - .5) * .35;
    vec3 c = funnel(a0, h, sin(ph), seed.z);
    float stray = step(.975, seed.w) * pow(max(0., sin(turned * .35 + seed.x * 3.)), 6.);
    c.xz *= 1. + stray * .75;
    c.y += stray * 3.;
    c.xz += sway(c.y);
    c = fit(part(c));
    float gloom = 1. - deep * .6 * (1. - smoothstep(HOLLOW, GLOOM, distance(c, MIDDLE)));
    c *= .5;
    c.xz += lean * c.y * vec2(sin(t * 1.9), cos(t * 1.43));
    place = vec4(c, here * life.z * itemScale * (.75 + .5 * seed.w * seed.w));

    float spin = turned * (.5 + 2. * seed.w) + seed.x * 7.;
    float l = clamp(c.y / lightStep, 0., 10.999);
    int i = int(l);
    facing = vec4(cos(spin), sin(spin), mix(light[i], light[i + 1], fract(l)) * gloom);
}
