#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
out vec2 local;
out float strength;

// 按灯面与观察者夹角衰减，驾驶室和追尾视角不显示向前的灯晕。深度测试仍处理其他物体遮挡。
void main() {
    vec4 center = ModelViewMat * vec4(Position, 1.0);
    local = Color.rg * 2.0 - 1.0;
    float facing = dot(normalize(ModelViewMat[2].xyz), normalize(-center.xyz)) * ModelOffset.x;
    float falloff = ModelOffset.x == 0.0 ? 1.0 : smoothstep(.0, .55, facing);
    strength = Color.a * falloff * (Position.x < 0.0 ? ModelOffset.y : ModelOffset.z);
    center.xy += local * Color.b * length(ModelViewMat[0].xyz);
    center.z += .045;
    gl_Position = ProjMat * center;
}
