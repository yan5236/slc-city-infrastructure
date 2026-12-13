package top.nanhaiblog.slcatcityfacilities.vehicle;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.network.chat.Component;

/** 随模组分发的车型表。存档和网络仅使用稳定标识，几何、座位、声音和原厂标定从本地可信资源取得。 */
record VehicleSpec(String id,String mesh,String rig,float[] lamp,String cockpit,String relay,int power,int mass,int limit,
                   float[] track,float[] radius,float wheelbase,float steer,float window,float axle,
                   float[] screen,float[] wing,Map<String,String> paints,double[][] seats,double[][] doors,double[][] profile) {
    static final List<VehicleSpec> ALL=load();
    static final VehicleSpec DEFAULT=ALL.getFirst();

    /** 启动时拒绝重复型号、无效色卡和当前关节格式无法表示的座位布局，避免两端解释出不同的座位编号。 */
    private static List<VehicleSpec> load(){
        try(var in=VehicleSpec.class.getResourceAsStream("/assets/slcatcityfacilities/vehicle/catalog.json")){
            var rows=new Gson().fromJson(new InputStreamReader(Objects.requireNonNull(in),StandardCharsets.UTF_8),VehicleSpec[].class);
            if(rows.length==0)throw new IllegalArgumentException("Empty vehicle catalog");
            var ids=new HashSet<String>();
            for(var row:rows){
                if(!ids.add(row.id)||!row.id.matches("[a-z0-9_]{1,64}")||!row.mesh.matches("[a-z0-9_]+")
                    ||row.paints.isEmpty()||row.paints.size()>6||!Set.of("S7R4","CAR5").contains(row.rig)
                    ||row.wing.length!=3||row.lamp.length!=3||row.screen.length!=4||row.track.length!=2||row.radius.length!=2
                    ||row.extended()!=(row.doors.length==2)||row.doors.length<1||row.doors.length>2
                    ||row.seats.length!=(row.doors.length==1?2:5)||row.profile.length==0||row.limit<1||row.mass<1||row.power<1)
                    throw new IllegalArgumentException("Invalid vehicle: "+row.id);
                for(var seat:row.seats)if(seat.length!=3)throw new IllegalArgumentException("Seat: "+row.id);
                for(var door:row.doors)if(door.length!=3||door[2]<=0)throw new IllegalArgumentException("Door: "+row.id);
                for(var box:row.profile)if(box.length!=4||box[0]>=box[1]||box[2]<=0||box[3]<=0)
                    throw new IllegalArgumentException("Collision: "+row.id);
                for(String key:row.paints.keySet())if(!key.matches("[a-z0-9_]{1,64}"))throw new IllegalArgumentException(key);
                for(String color:row.paints.values())if(!color.matches("[a-fA-F0-9]{6}"))throw new IllegalArgumentException(color);
            }
            return List.of(rows);
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    /** 根据持久标识查车，未知请求返回空，禁止客户端用任意资源路径部署。 */
    static VehicleSpec find(String id){
        for(var row:ALL)if(row.id.equals(id))return row;
        return null;
    }
    /** 从车型目录选取该车的网格资源，客户端实车和预览共用。 */
    String path(){return "/assets/slcatcityfacilities/vehicle/"+mesh+".bin";}
    /** 扩展网格携带副表针、拨杆、后门窗和本车箭头，读取时按网格版本解释节点。 */
    boolean extended(){return rig.equals("CAR5");}
    /** 返回门窗数量，同轴两侧分别独立。 */
    int windows(){return doors.length*2;}
    /** 返回含前后盖在内的活动面板数，编号 2 和 3 始终是前后盖。 */
    int panels(){return windows()+2;}
    /** 色卡顺序由随包 JSON 决定，车库和部署器共用该顺序。 */
    String paintKey(int index){return paints.keySet().stream().skip(index).findFirst().orElseThrow();}
    /** 返回可用于几何着色的 24 位 RGB 值。 */
    int rgb(int index){return Integer.parseInt(paints.get(paintKey(index)),16);}
    /** 以客户端当前语言解析车型名称。 */
    String title(){return Component.translatable("entity."+Vehicles.ID+"."+id).getString();}
    /** 按车型区分色名，避免相同数字索引导致两台车显示同一漆色。 */
    String color(int index){return Component.translatable("vehicle.paint."+paintKey(index)).getString();}
}
