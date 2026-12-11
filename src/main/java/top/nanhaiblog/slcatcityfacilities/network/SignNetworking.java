package top.nanhaiblog.slcatcityfacilities.network;

import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;
import top.nanhaiblog.slcatcityfacilities.roadsign.*;

/** 道路标志复用设备令牌、请求预算、续期和幂等缓存，只增加独立业务分支。 */
public final class SignNetworking {
    /** 协议编排无跨服务器静态状态。 */
    private SignNetworking(){}
    /** 当前令牌必须仍指向相同实体，所有保存再校验完整拼装成员权限。 */
    public static JsonObject execute(ServerPlayer player,ConfigSessions.Session session,String action,JsonObject data){
        if(!(player.level().getBlockEntity(session.pos) instanceof SignEntity sign)||!sign.identity.equals(session.identity))throw SignScene.invalid();
        switch(action){
            case "refresh","abort" -> {return sign.snapshot();}
            case "sign" -> {SignAssembly.save(sign,player,data);return sign.snapshot();}
            default -> throw SignScene.invalid();
        }
    }
}
