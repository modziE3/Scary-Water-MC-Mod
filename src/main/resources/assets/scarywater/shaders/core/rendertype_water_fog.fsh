#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform sampler2D SceneDepthSampler;
uniform sampler2D SceneColorSampler;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

uniform vec4 WaterStillUV;
uniform vec4 WaterFlowUV;

uniform vec2 DepthRange;

uniform vec4 SurfaceFogParams;

uniform float TextureOpacity;

uniform vec3 ShallowColour;
uniform vec3 DeepColour;

in float vertexDistance;
in vec4 vertexColor;
in vec4 tintColor;
in vec4 lightColor;
in vec3 viewPosition;
in vec2 texCoord0;

out vec4 fragColor;

float linearDepth(float depth) {
    float near = DepthRange.x;
    float far = DepthRange.y;
    float ndc = depth * 2.0 - 1.0;
    return (2.0 * near * far) / (far + near - ndc * (far - near));
}

bool inRect(vec2 uv, vec4 rect) {
    return uv.x >= rect.x && uv.x <= rect.z && uv.y >= rect.y && uv.y <= rect.w;
}

vec3 adjustSaturation(vec3 colour, float amount) {
    float luma = dot(colour, vec3(0.2126, 0.7152, 0.0722));
    return mix(vec3(luma), colour, amount);
}

void main() {
    vec4 texel = texture(Sampler0, texCoord0);

    bool isWater = SurfaceFogParams.w > 0.5
            && (inRect(texCoord0, WaterStillUV) || inRect(texCoord0, WaterFlowUV));

    if (!isWater) {
        vec4 color = texel * vertexColor * ColorModulator;
        fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
        return;
    }

    vec3 tint = adjustSaturation(tintColor.rgb, SurfaceFogParams.z);

    if (SurfaceFogParams.w > 1.5) {
        vec4 underside = vec4(texel.rgb * tint * lightColor.rgb, texel.a * tintColor.a) * ColorModulator;
        fragColor = linear_fog(underside, vertexDistance, FogStart, FogEnd, FogColor);
        return;
    }

    ivec2 pixel = ivec2(gl_FragCoord.xy);
    float behind = linearDepth(texelFetch(SceneDepthSampler, pixel, 0).r);
    float here = linearDepth(gl_FragCoord.z);

    float rayScale = length(viewPosition) / max(-viewPosition.z, 0.001);
    float thickness = max(behind - here, 0.0) * rayScale;

    vec3 shallow = clamp(ShallowColour, vec3(0.01), vec3(1.0));
    vec3 absorption = SurfaceFogParams.x - SurfaceFogParams.y * log(shallow);
    vec3 transmittance = exp(-absorption * thickness);

    vec3 scene = texelFetch(SceneColorSampler, pixel, 0).rgb;
    vec3 deep = DeepColour * lightColor.rgb * ColorModulator.rgb;
    vec3 underwater = scene * transmittance + deep * (1.0 - transmittance);

    vec3 surfaceColour = texel.rgb * tint * lightColor.rgb * ColorModulator.rgb;
    float surfaceAlpha = clamp(texel.a * tintColor.a * TextureOpacity, 0.0, 1.0);
    vec3 outColour = mix(underwater, surfaceColour, surfaceAlpha);

    float outAlpha = 1.0;

    fragColor = linear_fog(vec4(outColour, outAlpha), vertexDistance, FogStart, FogEnd, FogColor);
}
