#version 150

#moj_import <light.glsl>
#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 ChunkOffset;
uniform int FogShape;

out float vertexDistance;
out vec4 vertexColor;
out vec4 tintColor;
out vec4 lightColor;
out vec3 viewPosition;
out vec2 texCoord0;
out vec3 swRelPos;

void main() {
    vec3 pos = Position + ChunkOffset;
    vec4 viewPos = ModelViewMat * vec4(pos, 1.0);
    gl_Position = ProjMat * viewPos;

    vertexDistance = fog_distance(pos, FogShape);
    tintColor = Color;
    lightColor = minecraft_sample_lightmap(Sampler2, UV2);
    vertexColor = Color * lightColor;
    viewPosition = viewPos.xyz;
    texCoord0 = UV0;
    swRelPos = pos;
}
