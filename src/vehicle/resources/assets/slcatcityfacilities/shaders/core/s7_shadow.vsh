#version 330

#moj_import <minecraft:dynamictransforms.glsl>

in vec3 Position;

// 这里的矩阵已包含车灯的透视投影，不能再乘观察者相机的投影。
void main() {
    gl_Position = ModelViewMat * vec4(Position, 1.0);
}
