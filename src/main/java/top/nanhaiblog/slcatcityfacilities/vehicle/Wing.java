package top.nanhaiblog.slcatcityfacilities.vehicle;

import java.nio.*;

/** 将尾翼生成在原尾盖铰链的局部空间。实车、蓝色部署虚影与展车复用相同的彩色三角网格。 */
final class Wing {
    final ByteBuffer vertices=ByteBuffer.allocateDirect(10*36*16).order(ByteOrder.LITTLE_ENDIAN);
    final ByteBuffer indices=ByteBuffer.allocateDirect(10*36*4).order(ByteOrder.LITTLE_ENDIAN);
    private static final int[][] FACES={{0,1,3,2},{4,5,7,6},{0,4,6,2},{1,5,7,3},{0,1,5,4},{2,3,7,6}};
    private static final int[] ORDER={0,1,2,2,3,0};

    /** 低阻鸭尾、单层 GT 翼和双层高下压力翼均随尾盖开合，端板保留亮色识别边。 */
    Wing(int level){
        float h=level==1?.055f:level==2?.245f:.325f;
        float span=level==1?.78f:level==2?.89f:.965f;
        for(int sign:new int[]{-1,1}){
            box(.50f*sign,-.074f,.61f,.046f,h+.08f,.14f,0x343944);
            if(level>1){
                box(span*sign,h-.066f,.64f,.022f,.168f,.33f,0x272c35);
                box(span*sign,h+.085f,.64f,.027f,.017f,.33f,0xcdff40);
            }
        }
        box(0,h-.032f,.612f,span*2,.045f,.23f,0x303541);
        box(0,h,.755f,span*2,.033f,.063f,0x171c23);
        if(level==3)box(0,h+.05f,.704f,span*2,.026f,.137f,0x373d49);
        vertices.flip();indices.flip();
    }

    /** 写入一个带分面光照的构件，位置为横向中心、底面高度及纵向中心，尺寸以模型米为单位。 */
    private void box(float x,float y,float z,float w,float height,float length,int rgb){
        for(int face=0;face<6;face++){
            float light=face==5?1.32f:face==4?.48f:face<2?.85f:1;
            for(int j:ORDER){
                int i=FACES[face][j];
                indices.putInt(vertices.position()/16);
                vertices.putFloat(x+((i&1)-.5f)*w).putFloat(y+(i>>1&1)*height).putFloat(z+((i>>2)-.5f)*length);
                for(int shift=16;shift>=0;shift-=8)vertices.put((byte)Math.min(255,(rgb>>shift&255)*light));
                vertices.put((byte)255);
            }
        }
    }
}
