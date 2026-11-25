#version 150

uniform sampler2D DiffuseSampler;
uniform sampler2D DiffuseDepthSampler;
uniform sampler2D WaterDepthSampler;

in vec2 texCoord;
out vec4 fragColor;

const float NEAR_PLANE = 0.05;
const float FAR_PLANE = 768.0;

const float ABSORPTION = 0.12;

// Approximate deep-water colour.
const vec3 WATER_COLOUR = vec3(0.015, 0.12, 0.16);

float linearizeDepth(float depth) {
    return (NEAR_PLANE * FAR_PLANE) /
    (FAR_PLANE - depth * (FAR_PLANE - NEAR_PLANE));
}

void main() {
    vec4 sceneColour = texture(DiffuseSampler, texCoord);

    float sceneDepth =
    texture(DiffuseDepthSampler, texCoord).r;

    float surfaceDepth =
    texture(WaterDepthSampler, texCoord).r;

    // No detected water surface: preserve the original pixel.
    if (surfaceDepth >= 0.99999) {
        fragColor = sceneColour;
        return;
    }

    float sceneDistance = linearizeDepth(sceneDepth);
    float surfaceDistance = linearizeDepth(surfaceDepth);

    float waterDistance = max(
            sceneDistance - surfaceDistance,
            0.0
    );

    // Only apply attenuation when the scene is behind the surface.
    float attenuation = exp(-ABSORPTION * waterDistance);

    vec3 result = mix(
            WATER_COLOUR,
            sceneColour.rgb,
            attenuation
    );

    fragColor = vec4(result, sceneColour.a);
}