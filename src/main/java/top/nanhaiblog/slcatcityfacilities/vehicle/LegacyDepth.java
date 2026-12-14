//? if <1.21.11 {
/*package top.nanhaiblog.slcatcityfacilities.vehicle;

import static org.lwjgl.opengl.GL32C.*;

// 仅包含深度纹理的离屏目标，供车灯与回收轮廓使用，创建和使用期间由 LegacyGpu 保护游戏状态。
final class LegacyDepth implements AutoCloseable {
    final int texture=glGenTextures(),target=glGenFramebuffers(),width,height;
    // 纹理按实际像素尺寸分配，不依赖屏幕的 GUI 缩放。
    LegacyDepth(int width,int height){
        this.width=width;this.height=height;
        glBindTexture(GL_TEXTURE_2D,texture);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
        glTexImage2D(GL_TEXTURE_2D,0,GL_DEPTH_COMPONENT24,width,height,0,GL_DEPTH_COMPONENT,GL_FLOAT,0L);
        glBindFramebuffer(GL_FRAMEBUFFER,target);
        glFramebufferTexture2D(GL_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_TEXTURE_2D,texture,0);
        glDrawBuffer(GL_NONE);glReadBuffer(GL_NONE);
        if(glCheckFramebufferStatus(GL_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE){
            close();throw new IllegalStateException("Vehicle depth framebuffer incomplete");
        }
    }
    // 为一个独立投影清空上次深度，保留驱动原先的清除值。
    void begin(){
        glBindFramebuffer(GL_FRAMEBUFFER,target);glViewport(0,0,width,height);
        glEnable(GL_DEPTH_TEST);glDepthMask(true);glClearBufferfv(GL_DEPTH,0,new float[]{1});
    }
    // 在分辨率变化或退出游戏时一起归还纹理和帧缓冲。
    public void close(){glDeleteFramebuffers(target);glDeleteTextures(texture);}
}
*///?}
