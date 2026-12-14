#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
flat out mat4 clipToCar;

// 将逆投影留给三个顶点计算，片元复用同一矩阵，坐标单位为游戏方块。
void main() {
    gl_Position = vec4(Position, 1.0);
    clipToCar = inverse(ProjMat * ModelViewMat);
}
