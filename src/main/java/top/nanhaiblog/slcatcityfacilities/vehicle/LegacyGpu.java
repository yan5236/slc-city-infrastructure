//? if <1.21.11 {
/*package top.nanhaiblog.slcatcityfacilities.vehicle;

import com.mojang.blaze3d.systems.RenderSystem;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.joml.Matrix4f;
import static org.lwjgl.opengl.GL32C.*;

// 1.20 至 1.21.1 的原生 OpenGL 绘制边界。只在渲染线程使用，离开批次时恢复游戏绑定与深度、混合状态。
final class LegacyGpu implements AutoCloseable {
    private static final Map<String,Integer> programs=new HashMap<>();
    private static int vao,screen,display;
    private final int program=glGetInteger(GL_CURRENT_PROGRAM),array=glGetInteger(GL_VERTEX_ARRAY_BINDING);
    private final int buffer=glGetInteger(GL_ARRAY_BUFFER_BINDING),active=glGetInteger(GL_ACTIVE_TEXTURE);
    private final int read=glGetInteger(GL_READ_FRAMEBUFFER_BINDING),draw=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
    private final int depth=glGetInteger(GL_DEPTH_FUNC),src=glGetInteger(GL_BLEND_SRC_RGB),dst=glGetInteger(GL_BLEND_DST_RGB);
    private final int srcAlpha=glGetInteger(GL_BLEND_SRC_ALPHA),dstAlpha=glGetInteger(GL_BLEND_DST_ALPHA);
    private final boolean depthMask=glGetBoolean(GL_DEPTH_WRITEMASK),blend=glIsEnabled(GL_BLEND);
    private final boolean cull=glIsEnabled(GL_CULL_FACE),test=glIsEnabled(GL_DEPTH_TEST),offset=glIsEnabled(GL_POLYGON_OFFSET_FILL);
    private final float factor=glGetFloat(GL_POLYGON_OFFSET_FACTOR),units=glGetFloat(GL_POLYGON_OFFSET_UNITS);
    private final int[] viewport=new int[4],textures=new int[3];
    private final float[] matrix=new float[16];

    // 借用独立 VAO，避免改写游戏缓冲布局；固定位置、颜色、纹理坐标三个通道。
    LegacyGpu(){
        glGetIntegerv(GL_VIEWPORT,viewport);
        for(int i=0;i<3;i++){
            glActiveTexture(GL_TEXTURE0+i);textures[i]=glGetInteger(GL_TEXTURE_BINDING_2D);
        }
        glActiveTexture(GL_TEXTURE0);
        if(vao==0)vao=glGenVertexArrays();
        glBindVertexArray(vao);
        glEnableVertexAttribArray(0);
        glDisableVertexAttribArray(1);glDisableVertexAttribArray(2);
        glDisable(GL_CULL_FACE);glEnable(GL_DEPTH_TEST);glDepthFunc(GL_LEQUAL);
        glDisable(GL_POLYGON_OFFSET_FILL);
    }

    // 重用当前客户端装入的车辆着色器，旧版用普通 uniform 传入与新版完全一致的矩阵和灯光参数。
    private static String source(String path){
        try(var stream=LegacyGpu.class.getResourceAsStream("/assets/slcatcityfacilities/shaders/core/"+path)){
            return new String(Objects.requireNonNull(stream,path).readAllBytes(),StandardCharsets.UTF_8)
                .replace("#version 330","#version 150")
                .replace("#moj_import <minecraft:dynamictransforms.glsl>",
                    "uniform mat4 ModelViewMat, TextureMat;\nuniform vec4 ColorModulator;\nuniform vec3 ModelOffset;")
                .replace("#moj_import <minecraft:projection.glsl>","uniform mat4 ProjMat;");
        }catch(IOException e){throw new UncheckedIOException(e);}
    }

    // 编译当前上下文的着色器，打印原始驱动诊断，不静默跳过灯光或车辆。
    private static int compile(int type,String code){
        int shader=glCreateShader(type);
        glShaderSource(shader,code);glCompileShader(shader);
        if(glGetShaderi(shader,GL_COMPILE_STATUS)==GL_FALSE){
            String reason=glGetShaderInfoLog(shader);glDeleteShader(shader);throw new IllegalStateException(reason);
        }
        return shader;
    }

    // 旧版车身与中控使用基础位置颜色和纹理着色器，光晕与路面直接复用随包源文件。
    private static int link(String name){
        String vs,fs;
        if(name.equals("body")||name.equals("panel")){
            vs="#version 150\nin vec3 Position; in vec4 Color; in vec2 UV; uniform mat4 ProjMat, ModelViewMat; "+
                "out vec4 tint; out vec2 tex; void main(){gl_Position=ProjMat*ModelViewMat*vec4(Position,1);tint=Color;tex=UV;}";
            fs="#version 150\nin vec4 tint; in vec2 tex; uniform vec4 ColorModulator; uniform sampler2D Panel; out vec4 fragColor;"+
                "void main(){fragColor="+(name.equals("body")?"tint*ColorModulator":"texture(Panel,tex)")+";}";
        }else if(name.equals("edge")){
            vs="#version 150\nin vec3 Position; void main(){gl_Position=vec4(Position,1);}";
            fs="#version 150\nuniform sampler2D Mask; out vec4 fragColor; void main(){ivec2 p=ivec2(gl_FragCoord.xy);"+
                "if(texelFetch(Mask,p,0).r<1.)discard; ivec2 size=textureSize(Mask,0);"+
                "for(int y=-2;y<=2;y++)for(int x=-2;x<=2;x++)if(texelFetch(Mask,clamp(p+ivec2(x,y),ivec2(0),size-1),0).r<1.)"+
                "{fragColor=vec4(1,.125,.125,1);return;}discard;}";
        }else{vs=source(name+".vsh");fs=source(name+".fsh");}
        int vertex=compile(GL_VERTEX_SHADER,vs),fragment=compile(GL_FRAGMENT_SHADER,fs);
        int id=glCreateProgram();
        glAttachShader(id,vertex);glAttachShader(id,fragment);
        glBindAttribLocation(id,0,"Position");glBindAttribLocation(id,1,"Color");glBindAttribLocation(id,2,"UV");
        glLinkProgram(id);glDeleteShader(vertex);glDeleteShader(fragment);
        if(glGetProgrami(id,GL_LINK_STATUS)==GL_FALSE){
            String error=glGetProgramInfoLog(id);glDeleteProgram(id);throw new IllegalStateException(name+" "+error);
        }
        return id;
    }
    // 按需绑定着色器并传入当前视口的观察投影，车灯深度专用程序不读取此参数。
    int use(String name){
        int id=programs.computeIfAbsent(name,LegacyGpu::link);
        glUseProgram(id);matrix(id,"ProjMat",RenderSystem.getProjectionMatrix());
        return id;
    }
    // JOML 与 GLSL 均按列存储，重用暂存数组以减少车轮等小批次分配。
    void matrix(int id,String key,Matrix4f value){
        glUniformMatrix4fv(glGetUniformLocation(id,key),false,value.get(matrix));
    }
    // 指定一个纹理单元，退出当前批次后恢复原有绑定。
    void texture(int id,String key,int slot,int handle){
        glActiveTexture(GL_TEXTURE0+slot);glBindTexture(GL_TEXTURE_2D,handle);
        glUniform1i(glGetUniformLocation(id,key),slot);
    }
    // 返回进入批次时的绘制目标和视口，供灯光或轮廓合成。
    void restoreTarget(){
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,draw);glBindFramebuffer(GL_READ_FRAMEBUFFER,read);
        glViewport(viewport[0],viewport[1],viewport[2],viewport[3]);
    }
    // 单个大三角形覆盖整个画面，避免两片三角形接缝处的重复加色。
    void fullscreen(){
        if(screen==0){
            screen=glGenBuffers();glBindBuffer(GL_ARRAY_BUFFER,screen);
            glBufferData(GL_ARRAY_BUFFER,new float[]{-1,-1,0,3,-1,0,-1,3,0},GL_STATIC_DRAW);
        }
        glBindBuffer(GL_ARRAY_BUFFER,screen);
        glDisableVertexAttribArray(1);glDisableVertexAttribArray(2);
        glVertexAttribPointer(0,3,GL_FLOAT,false,12,0L);
        glDepthMask(false);glDisable(GL_DEPTH_TEST);
        glDrawArrays(GL_TRIANGLES,0,3);
    }
    // 车内屏幕只读取本车私有纹理，用车体相同矩阵和深度测试贴到中控。
    static void display(Matrix4f root,int texture,ByteBuffer vertices){
        try(var gpu=new LegacyGpu()){
            int id=gpu.use("panel");
            gpu.matrix(id,"ModelViewMat",root);gpu.texture(id,"Panel",0,texture);
            glDisable(GL_BLEND);glDepthMask(true);
            if(display==0)display=glGenBuffers();
            glBindBuffer(GL_ARRAY_BUFFER,display);glBufferData(GL_ARRAY_BUFFER,vertices,GL_DYNAMIC_DRAW);
            glVertexAttribPointer(0,3,GL_FLOAT,false,24,0L);
            glEnableVertexAttribArray(2);glVertexAttribPointer(2,2,GL_FLOAT,false,24,12L);
            glDrawArrays(GL_TRIANGLES,0,6);
        }
    }
    // 恢复进入时记录的功能开关。
    private static void toggle(int option,boolean enabled){if(enabled)glEnable(option);else glDisable(option);}
    // 还原全部修改过的原生状态，防止干扰原版后续透明方块、文字和其他模组的绘制。
    public void close(){
        restoreTarget();glUseProgram(program);glBindVertexArray(array);glBindBuffer(GL_ARRAY_BUFFER,buffer);
        for(int i=0;i<3;i++){glActiveTexture(GL_TEXTURE0+i);glBindTexture(GL_TEXTURE_2D,textures[i]);}
        glActiveTexture(active);
        glDepthMask(depthMask);glDepthFunc(depth);glBlendFuncSeparate(src,dst,srcAlpha,dstAlpha);
        glPolygonOffset(factor,units);toggle(GL_POLYGON_OFFSET_FILL,offset);
        toggle(GL_DEPTH_TEST,test);toggle(GL_BLEND,blend);toggle(GL_CULL_FACE,cull);
    }
    // 客户端关闭时统一释放全部着色器和常驻几何缓冲。
    static void release(){
        programs.values().forEach(org.lwjgl.opengl.GL32C::glDeleteProgram);programs.clear();
        if(vao!=0)glDeleteVertexArrays(vao);
        if(screen!=0)glDeleteBuffers(screen);
        if(display!=0)glDeleteBuffers(display);
        vao=screen=display=0;
    }
}
*///?}
