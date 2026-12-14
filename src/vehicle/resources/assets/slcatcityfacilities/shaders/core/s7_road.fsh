#version 330

#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D SceneDepth;
uniform sampler2D LeftDepth;
uniform sampler2D RightDepth;
flat in mat4 clipToCar;
out vec4 fragColor;

// 从单侧灯观察着色点。先分别比较相邻四个深度，再平滑可见度，避免把墙和远地面的距离插值成虚假斜坡。
float visibility(sampler2D shadowMap, vec3 ray) {
    vec4 clip = TextureMat * vec4(ray, 1.0);
    vec3 q = clip.xyz / clip.w;
    if (max(abs(q.x), abs(q.y)) >= 1.0) return 0.0;
    ivec2 size = textureSize(shadowMap, 0);
    vec2 pixel = (q.xy * .5 + .5) * vec2(size) - .5;
    ivec2 a = clamp(ivec2(floor(pixel)), ivec2(0), size - 2);
    vec2 f = fract(pixel);
    float ref = q.z * .5 + .5 - .00006 / clip.w;
    vec4 depth = vec4(texelFetch(shadowMap, a, 0).r,
                      texelFetch(shadowMap, a + ivec2(1, 0), 0).r,
                      texelFetch(shadowMap, a + ivec2(0, 1), 0).r,
                      texelFetch(shadowMap, a + ivec2(1, 1), 0).r);
    vec4 visible = step(vec4(ref), depth);
    float coverage = mix(mix(visible.x, visible.y, f.x), mix(visible.z, visible.w, f.x), f.y);
    return coverage * (1.0 - smoothstep(.92, 1.0, max(abs(q.x), abs(q.y))));
}

// 还原观察者看到的表面，按左右光源分别遮挡。近光按横向光强分摊，远光中心由两侧等量贡献。
void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    float depth = texelFetch(SceneDepth, pixel, 0).r;
    if (depth >= 1.0) discard;
    vec2 uv = gl_FragCoord.xy / vec2(textureSize(SceneDepth, 0));
    vec4 h = clipToCar * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec3 p = h.xyz / h.w;
    float d = -p.z - 3.55;
    if (d < 0.0 || d > 34.0 || p.y < -4.0 || p.y > 4.0) discard;
    float lateral = p.x - ColorModulator.y * d;
    float lane = lateral / (1.42 + .5 * d);
    if (abs(lane) >= 1.0) discard;
    float left = visibility(LeftDepth, p - ModelOffset * vec3(-1.0, 1.0, 1.0));
    float right = visibility(RightDepth, p - ModelOffset);
    float axis = abs(lateral);
    float edge = 1.0 - smoothstep(.76, 1.0, abs(lane));
    vec2 cones = (lateral + vec2(1.06, -1.06)) / (.69 + .26 * d);
    vec2 beams = exp(-cones * cones);
    float shadow = dot(beams, vec2(left, right)) / max(beams.x + beams.y, .00001);
    float low = max(beams.x, beams.y) * shadow * (1.0 - smoothstep(5.0, 19.0, d))
        * (1.0 - smoothstep(.77 - .024 * d, 1.14 - .015 * d, p.y));
    float center = axis / (1.0 + .14 * d);
    float high = ColorModulator.x * exp(-center * center) * (1.0 - smoothstep(9.0, 34.0, d))
        * (1.0 - smoothstep(1.2, 1.85 + .038 * d, p.y)) * smoothstep(.3, 8.0, d);
    float fade = smoothstep(0.0, 2.65, d) * smoothstep(-3.3, -.25, p.y);
    float light = (.40 * low + .35 * high * .5 * (left + right)) * fade * edge * ColorModulator.z;
    fragColor = vec4(.83, .925, 1.0, light);
}
