#version 330

#moj_import <minecraft:dynamictransforms.glsl>

in vec2 local;
in float strength;
out vec4 fragColor;

// 双层衰减让小灯芯在追车镜头下仍可辨识，外围平滑回落，不覆盖灯具自身的几何细节。
void main() {
    float d = dot(local, local);
    float halo = .72 * exp(-22.0 * d) + .28 * exp(-5.6 * d);
    fragColor = vec4(ColorModulator.rgb, ColorModulator.a * strength * halo);
}
