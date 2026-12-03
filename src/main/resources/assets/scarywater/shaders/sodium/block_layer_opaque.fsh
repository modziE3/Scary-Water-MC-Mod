#version 330 core

#ifndef MAX_TEXTURE_LOD_BIAS
#error "MAX_TEXTURE_LOD_BIAS constant not specified"
#endif

#import <sodium:include/fog.glsl>
#import <sodium:include/chunk_material.glsl>
#import <sodium:include/chunk_matrices.glsl>

in vec4 v_Color;
in vec2 v_TexCoord;
in float v_FragDistance;
in vec4 v_SWTint;
in vec4 v_SWLight;
in vec3 v_SWViewPos;
in vec3 v_SWRelPos;

flat in uint v_Material;

uniform sampler2D u_BlockTex;

uniform vec4 u_FogColor;
uniform float u_FogStart;
uniform float u_FogEnd;

uniform sampler2D u_SWSceneDepth;
uniform sampler2D u_SWSceneColor;
uniform sampler2D u_SWShoreField;
uniform sampler2D u_SWGrid;
uniform vec4 u_SWParams;
uniform float u_SWTextureOpacity;
uniform float u_SWDebug;
uniform vec4 u_SWFoamParams;
uniform vec4 u_SWShoreParams;
uniform vec4 u_SWGridParams;
uniform float u_SWTime;
uniform vec3 u_SWCameraMod;
uniform float u_SWDepthZeroToOne;
uniform vec3 u_SWShallowColour;
uniform vec3 u_SWDeepColour;
uniform vec4 u_SWWaterStillUV;
uniform vec4 u_SWWaterFlowUV;
uniform vec4 u_SWWaterOverlayUV;
uniform mat4 u_SWInvProjMat;

out vec4 fragColor;

vec3 swUnproject(float depth) {
    vec2 screen = gl_FragCoord.xy / vec2(textureSize(u_SWSceneDepth, 0));
    float ndcDepth = u_SWDepthZeroToOne > 0.5 ? depth : depth * 2.0 - 1.0;
    vec4 view = u_SWInvProjMat * vec4(screen * 2.0 - 1.0, ndcDepth, 1.0);
    return view.xyz / view.w;
}

bool swInRect(vec2 uv, vec4 rect) {
    return uv.x >= rect.x && uv.x <= rect.z && uv.y >= rect.y && uv.y <= rect.w;
}

vec3 swAdjustSaturation(vec3 colour, float amount) {
    float luma = dot(colour, vec3(0.2126, 0.7152, 0.0722));
    return mix(vec3(luma), colour, amount);
}

const float SW_WRAP = 1024.0;

uint swHashBits(ivec2 p) {
    uvec2 q = uvec2(p);
    uint h = q.x * 1597334677u ^ q.y * 3812015801u;
    h = (h ^ (h >> 16)) * 2246822519u;
    h ^= h >> 13;
    return h;
}

float swHash(ivec2 p) {
    return float(swHashBits(p) & 0xFFFFu) / 65535.0;
}

float swHashWrapped(vec2 cell, vec2 period) {
    return swHash(ivec2(mod(cell, period)));
}

float swPixelHash(vec2 worldPixel, ivec2 salt) {
    return swHash(ivec2(mod(worldPixel, SW_WRAP * 16.0)) + salt);
}

float swNoiseP(vec2 p, vec2 period) {
    vec2 cell = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    ivec2 ip = ivec2(period);
    ivec2 p0 = ((ivec2(cell) % ip) + ip) % ip;
    ivec2 p1 = ivec2(p0.x + 1 < ip.x ? p0.x + 1 : 0, p0.y + 1 < ip.y ? p0.y + 1 : 0);
    float a = swHash(p0);
    float b = swHash(ivec2(p1.x, p0.y));
    float c = swHash(ivec2(p0.x, p1.y));
    float d = swHash(p1);
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

vec2 swPeriod(vec2 blocksPerCell) {
    return max(floor(SW_WRAP / blocksPerCell + 0.5), vec2(1.0));
}

float swNoise(vec2 world, vec2 blocksPerCell, vec2 offset) {
    vec2 period = swPeriod(blocksPerCell);
    return swNoiseP(world * period / SW_WRAP + offset, period);
}

float swNoise(vec2 world, float blocksPerCell, vec2 offset) {
    return swNoise(world, vec2(blocksPerCell), offset);
}

float swNoise(vec2 world, float blocksPerCell) {
    return swNoise(world, vec2(blocksPerCell), vec2(0.0));
}

float swCellEdge(vec2 world, float blocksPerCell, vec2 offset) {
    vec2 period = swPeriod(vec2(blocksPerCell));
    vec2 p = world * period / SW_WRAP + offset;
    vec2 cell = floor(p);
    vec2 f = fract(p);
    float f1 = 8.0;
    float f2 = 8.0;

    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            vec2 c = cell + vec2(float(x), float(y));
            vec2 jitter = vec2(swHashWrapped(c, period), swHash(ivec2(mod(c, period)) + ivec2(57, 113)));
            vec2 dv = vec2(float(x), float(y)) + jitter - f;
            float dd = dot(dv, dv);

            if (dd < f1) {
                f2 = f1;
                f1 = dd;
            } else if (dd < f2) {
                f2 = dd;
            }
        }
    }

    return sqrt(f2) - sqrt(f1);
}

float swChannel(vec4 texel) {
    return texel.r;
}

int swLevel(vec4 texel) {
    return int(texel.g * 255.0 + 0.5);
}

bool swIsShoreFor(vec4 neighbour, int homeLevel) {
    if (swChannel(neighbour) < 0.02) {
        return true;
    }

    int level = swLevel(neighbour);
    return level != homeLevel && level != 255 && homeLevel != 255;
}

bool swInShoreMap(vec2 relXZ) {
    if (u_SWShoreParams.w < 0.5) {
        return false;
    }

    vec2 local = relXZ - u_SWShoreParams.xy;
    float size = 1.0 / u_SWShoreParams.z;
    return !(any(lessThan(local, vec2(1.0))) || any(greaterThan(local, vec2(size - 1.0))));
}

float swShoreDistance(vec2 relXZ) {
    if (!swInShoreMap(relXZ)) {
        return 99.0;
    }

    vec2 local = relXZ - u_SWShoreParams.xy;

    ivec2 home = ivec2(floor(local));

    vec4 homeTexel = texelFetch(u_SWShoreField, home, 0);
    float homeDist = swChannel(homeTexel);

    if (homeDist < 0.02) {
        return -1.0;
    }

    float raw = swChannel(texture(u_SWShoreField, local * u_SWShoreParams.z)) * 16.0;
    float smoothed = raw > 15.9 ? 99.0 : max(raw - 0.5, 0.0);

    if (homeDist > 0.11) {
        return smoothed;
    }

    int homeLevel = swLevel(homeTexel);

    float nearest = 99.0;

    for (int dz = -1; dz <= 1; dz++) {
        for (int dx = -1; dx <= 1; dx++) {
            if (dx == 0 && dz == 0) {
                continue;
            }

            ivec2 neighbour = home + ivec2(dx, dz);

            if (swIsShoreFor(texelFetch(u_SWShoreField, neighbour, 0), homeLevel)) {
                vec2 low = vec2(neighbour);
                vec2 gap = max(max(low - local, local - (low + 1.0)), vec2(0.0));
                nearest = min(nearest, length(gap));
            }
        }
    }

    return min(nearest, smoothed);
}

float swShoreBands(float d, vec2 centre, float grain) {
    float reach = u_SWFoamParams.y;

    if (d > reach + 2.0) {
        return 0.0;
    }

    float interval = u_SWFoamParams.z;
    float clock = u_SWTime / interval;

    float lineNoise = swNoise(centre, 4.0);
    float wobble = swNoise(centre, 11.0) * 0.7 + lineNoise * 0.3;

    if (d < 1.5) {
        float arrival = fract(clock + wobble);
        float wash = max(1.0 - arrival / 0.35, 0.0);
        float surge = swNoise(centre, 2.0, vec2(floor(clock + wobble) * 7.13, 0.0));
        float ragged = (swNoise(centre, 1.0 / 1.5) - 0.5) * 0.22;
        float fringe = 0.06 + 0.1 * grain + 1.2 * wash * wash * (0.35 + 0.65 * surge) + ragged;

        if (d < fringe && lineNoise > 0.15 + 0.2 * grain) {
            return d > fringe - 0.2 && wash > 0.05 ? 0.75 : 1.0;
        }
    }

    vec2 flow = vec2(0.07, -0.05) * u_SWTime;
    float warp = (swNoise(centre, 7.0, flow) - 0.5) * 2.6
            + (swNoise(centre, 2.6, -flow * 1.7) - 0.5) * 0.9;
    float dw = max(d + warp * smoothstep(0.3, 2.5, d), 0.0);

    if (dw > reach) {
        return 0.0;
    }

    float closeness = 1.0 - dw / reach;

    float spacing = reach / 3.0 * mix(0.8, 1.25, swNoise(centre, 19.0));
    float travelled = reach * pow(dw / reach, 0.75);
    float wave = travelled / spacing + clock + wobble;

    float firstId = floor(wave);
    wave += (swNoise(centre, 4.5, vec2(firstId * 17.31, firstId * 9.17)) - 0.5) * 0.4;

    float phase = fract(wave);
    float band = floor(wave);

    float thickness = mix(0.55, 1.45, swNoise(centre, 3.0, vec2(band * 5.3, band * 2.1)));
    float width = mix(0.05, 0.26, closeness) * thickness;
    float into = phase - (1.0 - width);
    float trail = mix(0.22, 0.55, closeness);
    float id = 0.0;
    bool crest = into >= 0.0;
    float age = 0.0;

    if (crest) {
        id = band;
    } else if (phase < trail) {
        id = band - 1.0;
        age = phase / trail;
    } else {
        return 0.0;
    }

    float crestNoise = swNoise(centre, 6.0, vec2(id * 17.31, id * 9.17)) * 0.75
            + swNoise(centre, 2.0, vec2(id * 3.7, id * 11.9)) * 0.25;
    float gapLevel = mix(0.6, 0.3, closeness);
    float ends = smoothstep(gapLevel - 0.08, gapLevel + 0.2, crestNoise);

    float strength = mix(0.55, 1.0, swHash(ivec2(int(id), 7)));
    float fadeIn = smoothstep(0.0, 0.25, closeness);
    float density = mix(0.3, 0.9, closeness) * strength * fadeIn * ends;

    if (crest) {
        float clump = swHashWrapped(floor(centre * 4.0), vec2(SW_WRAP * 4.0));

        if (clump * 0.6 + grain * 0.4 > density) {
            return 0.0;
        }

        return into < width * 0.5 ? 1.0 : 0.85;
    }

    if (density <= 0.001) {
        return 0.0;
    }

    float lineWidth = mix(0.32, 0.03, age) * density;

    if ((grain - 0.5) * 0.08 > lineWidth) {
        return 0.0;
    }

    vec2 laceWarp = vec2(swNoise(centre, 1.0 / 0.7, vec2(31.0, 0.0)), swNoise(centre, 1.0 / 0.7, vec2(0.0, 57.0))) - 0.5;
    float lace = swCellEdge(centre + laceWarp * (0.9 / 0.95), 1.0 / 0.95, vec2(id * 3.1, id * 7.7));

    if (lace + (grain - 0.5) * 0.08 > lineWidth) {
        return 0.0;
    }

    return mix(0.7, 0.45, age);
}

float swOffshoreFoam(vec2 cell, vec2 centre, float d, float distanceToCamera) {
    float amount = u_SWFoamParams.w;
    float reach = u_SWFoamParams.y;

    if (amount <= 0.0) {
        return 0.0;
    }

    float clearOfSurf = clamp((d - reach * 0.6) / (reach * 0.8), 0.0, 1.0);

    if (clearOfSurf <= 0.0) {
        return 0.0;
    }

    float grain = swPixelHash(cell, ivec2(4099, 7919));

    if (grain < smoothstep(110.0, 170.0, distanceToCamera)) {
        return 0.0;
    }

    vec2 drift = vec2(0.21, 0.13) * u_SWTime;

    float patches = swNoise(centre + drift, 14.0) * 0.65
            + swNoise(centre - drift * 0.6, 6.0) * 0.35;

    float threshold = mix(0.8, 0.55, amount) + (1.0 - clearOfSurf) * 0.3;
    float edge = (grain - 0.5) * 0.06;
    float foam = 0.0;

    if (patches + edge > threshold) {
        foam = patches + edge > threshold + 0.06 ? 0.5 : 0.32;
    }

    if (foam < 0.38) {
        vec2 crossDrift = vec2(-0.11, 0.34) * u_SWTime;
        float streaks = swNoise(centre + crossDrift, vec2(2.5, 7.0), vec2(0.0)) * 0.6
                + swNoise(centre + crossDrift * 1.3, 3.0) * 0.4;

        if (streaks + edge > threshold + 0.05) {
            foam = max(foam, 0.38);
        }
    }

    return foam;
}

const int SW_GRID_XZ = 64;
const int SW_GRID_Y = 32;
const int SW_GRID_TILES_X = 8;
const int SW_OPEN = 0;
const int SW_OCCLUDES = 2;
const int SW_UNKNOWN = 3;
const int SW_SOLID_OPEN = 4;
const int SW_WATER_BASE = 16;
const int SW_WATER_ABOVE_BIT = 64;
const int SW_MARCH_STEPS = 48;
const ivec3 SW_UP = ivec3(0, 1, 0);

int swGridAt(ivec3 g) {
    if (g.x < 0 || g.y < 0 || g.z < 0 || g.x >= SW_GRID_XZ || g.y >= SW_GRID_Y || g.z >= SW_GRID_XZ) {
        return SW_UNKNOWN;
    }

    ivec2 texel = ivec2(((g.y & 7) << 6) + g.x, ((g.y >> 3) << 6) + g.z);
    return int(texelFetch(u_SWGrid, texel, 0).r * 255.0 + 0.5);
}

bool swIsWater(int value) {
    return value >= SW_WATER_BASE;
}

bool swShowsFaceAgainst(int value) {
    return value == SW_OPEN || value == SW_SOLID_OPEN;
}

float swFluidHeight(ivec3 g) {
    int value = swGridAt(g);

    if (swIsWater(value)) {
        return (value & SW_WATER_ABOVE_BIT) != 0 ? 1.0 : float(value - SW_WATER_BASE) / 9.0;
    }

    return value == SW_OPEN ? 0.0 : -1.0;
}

void swAddWeightedHeight(inout vec2 sum, float height) {
    if (height >= 0.8) {
        sum += vec2(height * 10.0, 10.0);
    } else if (height >= 0.0) {
        sum += vec2(height, 1.0);
    }
}

float swCornerHeight(float own, float side1, float side2, ivec3 diagonal) {
    if (side1 >= 1.0 || side2 >= 1.0) {
        return 1.0;
    }

    vec2 sum = vec2(0.0);

    if (side1 > 0.0 || side2 > 0.0) {
        float corner = swFluidHeight(diagonal);

        if (corner >= 1.0) {
            return 1.0;
        }

        swAddWeightedHeight(sum, corner);
    }

    swAddWeightedHeight(sum, own);
    swAddWeightedHeight(sum, side2);
    swAddWeightedHeight(sum, side1);
    return sum.x / max(sum.y, 1.0e-4);
}

bool swFaceCarriesOn(ivec3 g, ivec3 n) {
    int here = swGridAt(g);
    int front = swGridAt(g + n);

    if (here == SW_UNKNOWN || front == SW_UNKNOWN) {
        return true;
    }

    return swIsWater(here) && swShowsFaceAgainst(front);
}

vec3 swFaceNormal = vec3(0.0, 1.0, 0.0);
float swFaceUp = 1.0;

float swEdgeFoam(float toEdge, float grain) {
    if (toEdge < 1.0) {
        return 0.75;
    }

    if (toEdge < 2.0 && grain > 0.55) {
        return 0.55;
    }

    return 0.0;
}

float swSideFoam(vec3 relPos) {
    if (u_SWFoamParams.x <= 0.0 || u_SWGridParams.w < 0.5) {
        return 0.0;
    }

    float distanceToCamera = length(relPos);

    if (distanceToCamera > 30.0) {
        return 0.0;
    }

    bool alongX = abs(swFaceNormal.x) > abs(swFaceNormal.z);
    ivec3 axis = alongX ? ivec3(1, 0, 0) : ivec3(0, 0, 1);
    ivec3 tangent = alongX ? ivec3(0, 0, 1) : ivec3(1, 0, 0);

    vec3 gridPos = relPos - u_SWGridParams.xyz;
    vec3 snapped = (floor(gridPos * 16.0) + 0.5) / 16.0;
    float plane = floor(dot(gridPos, vec3(axis)) + 0.5);

    ivec3 base = ivec3(floor(snapped));
    ivec3 low = base - axis * (base.x * axis.x + base.z * axis.z) + axis * int(plane - 1.0);
    ivec3 high = low + axis;

    int lowValue = swGridAt(low);
    int highValue = swGridAt(high);
    ivec3 block;
    ivec3 normal;
    int blockValue;

    if (swIsWater(lowValue) && !swIsWater(highValue)) {
        block = low;
        normal = axis;
        blockValue = lowValue;
    } else if (swIsWater(highValue) && !swIsWater(lowValue)) {
        block = high;
        normal = -axis;
        blockValue = highValue;
    } else {
        return 0.0;
    }

    vec3 local = snapped - vec3(block);
    float s = dot(local, vec3(tangent));
    float y = local.y;

    bool waterAbove = (blockValue & SW_WATER_ABOVE_BIT) != 0;
    float top = 1.0;

    if (!waterAbove) {
        float own = swFluidHeight(block);
        float front = swFluidHeight(block + normal);
        float lowSide = swFluidHeight(block - tangent);
        float highSide = swFluidHeight(block + tangent);
        float lowCorner = swCornerHeight(own, front, lowSide, block + normal - tangent);
        float highCorner = swCornerHeight(own, front, highSide, block + normal + tangent);
        top = mix(lowCorner, highCorner, s);
    }

    float toTop = max(top - y, 0.0) * 16.0;
    float toBottom = y * 16.0;
    float toLow = s * 16.0;
    float toHigh = (1.0 - s) * 16.0;

    vec3 worldPos = relPos + u_SWCameraMod;
    float acrossWorld = dot(worldPos, vec3(tangent));
    float grain = swPixelHash(vec2(floor(acrossWorld * 16.0), floor(worldPos.y * 16.0)), ivec2(0, 0));

    if (grain < smoothstep(20.0, 30.0, distanceToCamera)) {
        return 0.0;
    }

    float foam = 0.0;

    if (!waterAbove) {
        float along = floor(acrossWorld * 16.0 + 0.5) / 16.0;
        float broad = swPeriod(vec2(1.6)).x;
        float fine = swPeriod(vec2(1.0 / 1.3)).x;
        float slosh = swNoiseP(vec2(along * broad / SW_WRAP, u_SWTime * 0.35), vec2(broad, 65536.0)) * 0.7
                + swNoiseP(vec2(along * fine / SW_WRAP, u_SWTime * 0.8 + 40.0), vec2(fine, 65536.0)) * 0.3;
        float depth = 1.0 + 3.5 * slosh;

        if (toTop < depth) {
            return toTop < depth - 1.0 ? 0.9 : 0.65;
        }

        float bubbleZone = (toTop - depth) / 5.0;

        if (bubbleZone < 1.0 && grain > 0.9 + 0.08 * bubbleZone) {
            foam = 0.45;
        }
    } else if (!swFaceCarriesOn(block + SW_UP, normal)) {
        foam = max(foam, swEdgeFoam(toTop, grain));
    }

    if (!swFaceCarriesOn(block - SW_UP, normal)) {
        foam = max(foam, swEdgeFoam(toBottom, grain));
    }

    if (!swFaceCarriesOn(block - tangent, normal)) {
        foam = max(foam, swEdgeFoam(toLow, grain));
    }

    if (!swFaceCarriesOn(block + tangent, normal)) {
        foam = max(foam, swEdgeFoam(toHigh, grain));
    }

    return foam;
}

float swWaterThickness(vec3 relPos, float maxDist, float sceneThickness) {
    if (u_SWGridParams.w < 1.5) {
        return -1.0;
    }

    if (u_SWGridParams.w < 2.5 && swFaceUp >= 0.6) {
        return -1.0;
    }

    vec3 dir = normalize(relPos);
    vec3 origin = relPos - u_SWGridParams.xyz + dir * 0.002;
    vec3 cellCorner = floor(origin);
    ivec3 cell = ivec3(cellCorner);
    ivec3 stepDir = ivec3(sign(dir));
    vec3 invDir = 1.0 / max(abs(dir), vec3(1.0e-6));
    vec3 toBoundary = mix(origin - cellCorner, cellCorner + 1.0 - origin, step(0.0, dir));
    vec3 tMax = toBoundary * invDir;
    float t = 0.0;
    float total = 0.0;
    bool leftWater = false;
    bool inWater = true;

    for (int i = 0; i < SW_MARCH_STEPS; i++) {
        int value = swGridAt(cell);
        float tNext = min(tMax.x, min(tMax.y, tMax.z));

        if (value == SW_UNKNOWN) {
            return leftWater && !inWater ? total : -1.0;
        }

        if (!swIsWater(value)) {
            if (i == 0) {
                return -1.0;
            }

            if (!swShowsFaceAgainst(value)) {
                return leftWater ? total : -1.0;
            }

            leftWater = true;
            inWater = false;
        } else {
            float height = (value & SW_WATER_ABOVE_BIT) != 0 ? 1.0 : float(value - SW_WATER_BASE) / 9.0;
            float surface = float(cell.y) + height;

            float tSurface = dir.y > 0.0 ? (surface - origin.y) / dir.y : 1.0e9;

            if (i > 0 && origin.y + dir.y * t > surface + 0.05) {
                if (!leftWater) {
                    return -1.0;
                }

                float tEnter = dir.y < 0.0 ? (surface - origin.y) / dir.y : 1.0e9;

                if (tEnter < tNext) {
                    total += tNext - tEnter;
                    inWater = true;
                } else {
                    inWater = false;
                }
            } else if (tSurface < tNext) {
                total += max(tSurface - t, 0.0);
                leftWater = true;
                inWater = false;
            } else {
                total += tNext - t;
                inWater = true;
            }
        }

        if (total >= maxDist) {
            return -1.0;
        }

        t = tNext;

        if (t >= sceneThickness) {
            return leftWater && !inWater ? total : -1.0;
        }

        if (tMax.x <= tMax.y && tMax.x <= tMax.z) {
            cell.x += stepDir.x;
            tMax.x += invDir.x;
        } else if (tMax.y <= tMax.z) {
            cell.y += stepDir.y;
            tMax.y += invDir.y;
        } else {
            cell.z += stepDir.z;
            tMax.z += invDir.z;
        }
    }

    return leftWater && !inWater ? total : -1.0;
}

float swShoreFoam(vec3 relPos) {
    if (u_SWFoamParams.x <= 0.0) {
        return 0.0;
    }

    if (swFaceUp < 0.6) {
        return swSideFoam(relPos);
    }

    float distanceToCamera = length(relPos);
    bool hasOffshore = u_SWFoamParams.w > 0.0;

    if (distanceToCamera > (hasOffshore ? 170.0 : 72.0)) {
        return 0.0;
    }

    vec2 world = relPos.xz + u_SWCameraMod.xz;
    vec2 cell = floor(world * 16.0);
    vec2 centre = (cell + 0.5) / 16.0;
    vec2 relXZ = centre - u_SWCameraMod.xz;

    float d;
    float foam = 0.0;

    if (distanceToCamera <= 72.0) {
        d = swShoreDistance(relXZ);

        if (d < 0.0) {
            return 0.0;
        }

        float grain = swPixelHash(cell, ivec2(0, 0));

        if (d < 50.0 && grain >= smoothstep(40.0, 72.0, distanceToCamera)) {
            foam = swShoreBands(d, centre, grain);
        }
    } else if (swInShoreMap(relXZ)) {
        vec2 local = relXZ - u_SWShoreParams.xy;
        float raw = swChannel(texture(u_SWShoreField, local * u_SWShoreParams.z)) * 16.0;
        d = raw > 15.9 ? 99.0 : max(raw - 0.5, 0.0);
    } else {
        d = 99.0;
    }

    return max(foam, swOffshoreFoam(cell, centre, d, distanceToCamera));
}

vec4 swWaterAboveSurface(vec4 texel, vec3 tint) {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    float sceneDepth = texelFetch(u_SWSceneDepth, pixel, 0).r;

    float thickness = sceneDepth > gl_FragCoord.z
            ? distance(swUnproject(sceneDepth), v_SWViewPos)
            : 0.0;

    vec3 shallow = clamp(u_SWShallowColour, vec3(0.01), vec3(1.0));
    vec3 absorption = u_SWParams.x - u_SWParams.y * log(shallow);
    float minAbs = max(min(absorption.r, min(absorption.g, absorption.b)), 0.01);
    float maxOpaqueDepth = 6.0 / minAbs;

    if (thickness > 0.01) {
        float waterThickness = swWaterThickness(v_SWRelPos, min(thickness, maxOpaqueDepth), thickness);

        if (waterThickness >= 0.0) {
            thickness = min(thickness, waterThickness);
        }
    }

    if (u_SWDebug > 0.5) {
        return thickness < 0.01 ? vec4(1.0, 0.0, 0.0, 1.0) : vec4(1.0, 0.0, 1.0, 1.0);
    }

    vec3 transmittance = exp(-absorption * thickness);
    vec3 deep = u_SWDeepColour * v_SWLight.rgb;
    vec3 underwater = deep;

    if (any(greaterThan(transmittance, vec3(0.003)))) {
        vec3 scene = texelFetch(u_SWSceneColor, pixel, 0).rgb;
        underwater = mix(deep, scene, transmittance);
    }

    vec3 surfaceColour = texel.rgb * tint * v_SWLight.rgb;
    float surfaceAlpha = clamp(texel.a * v_SWTint.a * u_SWTextureOpacity, 0.0, 1.0);

    vec3 result = mix(underwater, surfaceColour, surfaceAlpha);

    vec3 foamColour = vec3(0.93, 0.96, 0.97) * v_SWLight.rgb;
    result = mix(result, foamColour, swShoreFoam(v_SWRelPos) * u_SWFoamParams.x);

    return vec4(result, 1.0);
}

void main() {
    if (u_SWParams.w > 0.5 && (u_SWFoamParams.x > 0.0 || (u_SWGridParams.w > 1.5 && u_SWGridParams.w < 2.5))) {
        vec3 faceNormal = cross(dFdx(v_SWRelPos), dFdy(v_SWRelPos));
        swFaceNormal = faceNormal / max(length(faceNormal), 1.0e-6);
        swFaceUp = abs(swFaceNormal.y);
    }

    float lodBias = _material_use_mips(v_Material) ? 0.0 : float(-MAX_TEXTURE_LOD_BIAS);

    vec4 texel = texture(u_BlockTex, v_TexCoord, lodBias);
    vec4 color = texel * v_Color;

#ifdef USE_FRAGMENT_DISCARD
    if (color.a < _material_alpha_cutoff(v_Material)) {
        discard;
    }
#endif

    bool isWater = u_SWParams.w > 0.5
            && (swInRect(v_TexCoord, u_SWWaterStillUV) || swInRect(v_TexCoord, u_SWWaterFlowUV)
                    || swInRect(v_TexCoord, u_SWWaterOverlayUV));

    if (isWater) {
        vec3 tint = swAdjustSaturation(v_SWTint.rgb, u_SWParams.z);

        if (u_SWParams.w > 1.5) {
            color = vec4(texel.rgb * tint * v_SWLight.rgb, texel.a * v_SWTint.a);

            float foam = swShoreFoam(v_SWRelPos) * u_SWFoamParams.x;
            vec3 foamColour = vec3(0.8, 0.86, 0.86) * v_SWLight.rgb;
            color.rgb = mix(color.rgb, foamColour, foam * 0.85);
            color.a = max(color.a, foam * 0.9);
        } else {
            color = swWaterAboveSurface(texel, tint);
        }
    }

    fragColor = _linearFog(color, v_FragDistance, u_FogColor, u_FogStart, u_FogEnd);
}
