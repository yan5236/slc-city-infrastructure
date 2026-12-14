//? if <1.21.11 {
/*package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import static org.lwjgl.opengl.GL32C.*;

// 旧版双灯共用新版的场景、光源参数和着色器，单独适配深度目标与矩阵传递。
final class LegacyLights {
    private static LegacyDepth left,right;
    private static int colorTarget;

    // 每侧灯在自己的深度图上投射地形和实体，转到相对坐标后才使用单精度。
    private static void shadow(LegacyGpu gpu,LegacyDepth depth,LampScene scene,Matrix4f light,Vec3 center,Vec3 eye){
        depth.begin();
        int id=gpu.use("s7_shadow");
        var terrain=scene.blockOrigin().subtract(center);
        gpu.matrix(id,"ModelViewMat",new Matrix4f(light).translate((float)terrain.x,(float)terrain.y,(float)terrain.z));
        scene.blocks.draw();
        var actors=eye.subtract(center);
        gpu.matrix(id,"ModelViewMat",new Matrix4f(light).translate((float)actors.x,(float)actors.y,(float)actors.z));
        scene.actors.draw();
    }

    // 只附加主目标的颜色纹理，保证读取观察者深度时不会同时向它写入。每车复用同一对左右灯深度图。
    static void draw(LampScene scene,Vec3 center,Vec3 eye,float yaw,Vector3f lamp,Matrix4f projection,Matrix4f model,Vector4f params){
        var target=Minecraft.getInstance().getMainRenderTarget();
        if(target.getDepthTextureId()<=0)return;
        try(var gpu=new LegacyGpu()){
            if(left==null){
                left=new LegacyDepth(768,768);right=new LegacyDepth(768,768);
                colorTarget=glGenFramebuffers();
            }
            glDisable(GL_BLEND);glEnable(GL_POLYGON_OFFSET_FILL);glPolygonOffset(1.65f,2);
            float angle=(yaw-180)*Mth.DEG_TO_RAD;
            shadow(gpu,left,scene,new Matrix4f(projection).translate(lamp.x,-lamp.y,-lamp.z).rotateY(angle),center,eye);
            shadow(gpu,right,scene,new Matrix4f(projection).translate(-lamp.x,-lamp.y,-lamp.z).rotateY(angle),center,eye);
            glDisable(GL_POLYGON_OFFSET_FILL);gpu.restoreTarget();
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,colorTarget);
            glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,target.getColorTextureId(),0);
            int id=gpu.use("s7_road");
            gpu.matrix(id,"ModelViewMat",model);gpu.matrix(id,"TextureMat",projection);
            glUniform3f(glGetUniformLocation(id,"ModelOffset"),lamp.x,lamp.y,lamp.z);
            glUniform4f(glGetUniformLocation(id,"ColorModulator"),params.x,params.y,params.z,params.w);
            gpu.texture(id,"SceneDepth",0,target.getDepthTextureId());
            gpu.texture(id,"LeftDepth",1,left.texture);gpu.texture(id,"RightDepth",2,right.texture);
            glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE);
            gpu.fullscreen();
            glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,0,0);
        }
    }
    // 渲染上下文仍有效时销毁共享深度图和仅用于合成的颜色目标。
    static void release(){
        if(left!=null){left.close();left=null;}
        if(right!=null){right.close();right=null;}
        if(colorTarget!=0){glDeleteFramebuffers(colorTarget);colorTarget=0;}
    }
}
*///?}
