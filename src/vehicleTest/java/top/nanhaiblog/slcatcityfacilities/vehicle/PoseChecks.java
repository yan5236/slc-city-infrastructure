package top.nanhaiblog.slcatcityfacilities.vehicle;

import net.minecraft.client.Minecraft;

/** 在专用回放中验证车轮里程、换挡动作和停车开门，使用游戏里的同一套姿态计算。 */
final class PoseChecks {
    private static final float[] stopped=new float[4];

    /** 将相差整圈的轮角视为同一姿态，其余偏差以弧度报告。 */
    private static void angle(float actual,double expected){
        if(!Double.isFinite(actual)||Math.abs(Math.IEEEremainder(actual-expected,2*Math.PI))>.0001)
            throw new AssertionError("S7 angle "+actual+" expected "+expected);
    }

    /** 连续两百刻跨周并倒车；检查行程、内外轮转向半径、左右对称和挡杆换挡回弹。 */
    static void verify(){
        var pose=new CarPose();
        double total=0;
        for(int i=0;i<200;i++){
            float travel=i<105?.979f:-.19f;
            pose.advance(travel,0,0,i<105?4:-1);
            for(int j=0;j<4;j++){
                double radius=j%2==0?.354:.365;
                angle(pose.roll(j,.5f),(total+travel*.5)/radius);
                angle(pose.roll(j,1),(total+travel)/radius);
            }
            total+=travel;
        }
        angle(pose.lever(1),-.31416);
        pose=new CarPose();
        pose.advance(1,.1f,1,1);
        angle(pose.roll(0,1),1.0852/.354);
        angle(pose.roll(2,1),.9148/.354);
        angle(pose.steer(.5f),.5);
        float inner=VehicleRig.wheelAngle(VehicleSpec.DEFAULT,-1,true),outer=VehicleRig.wheelAngle(VehicleSpec.DEFAULT,-1,false);
        angle(inner,Math.toRadians(23));
        angle(VehicleRig.wheelAngle(VehicleSpec.DEFAULT,1,false),-inner);
        angle(VehicleRig.wheelAngle(VehicleSpec.DEFAULT,1,true),-outer);
        if(Math.abs(2.72/Math.tan(outer)-2.72/Math.tan(inner)-1.704)>.0001)
            throw new AssertionError("S7 front steering radii");
        for(int i=0;i<4;i++)pose.advance(.2f,0,0,1);
        float drive=pose.lever(1);
        pose.advance(.3f,0,0,2);
        if(pose.lever(1)<=drive)throw new AssertionError("S7 selector did not upshift");
        for(int i=0;i<6;i++)pose.advance(.3f,0,0,2);
        angle(pose.lever(1),drive);
        if(CarPose.gear(0)!=0||CarPose.gear(-.31f)!=-1||CarPose.gear(.28f)!=1||
           CarPose.gear(.292f)!=2||CarPose.gear(120f/72)!=6)throw new AssertionError("S7 range");
        System.out.println("S7 POSE PASS");
    }

    /** 用原车回放记录转向、仪表和换挡的近照，并在停车后重新开关驾驶门检查四个实际轮角。 */
    static void frame(Minecraft mc,int tick){
        var p=mc.player;
        if(tick==1)verify();
        if(tick==325)DriveFilm.camera(mc,.5,-58.5,-5.3,0,45);
        if(tick==335)DriveFilm.camera(mc,.5,-60,-5.8,0,13);
        if(tick==594)mc.options.keyLeft.setDown(true);
        if(tick==602)mc.options.keyLeft.setDown(false);
        if(tick==595||tick==630||tick==739){p.setXRot(27);p.xRotO=27;}
        if(tick==610||tick==650||tick==758){p.setXRot(5);p.xRotO=5;}
        if(tick==617){p.setYRot(p.getYRot()+31);p.setXRot(40);}
        if(tick==629)p.setYRot(p.getYRot()-31);
        if(tick==664){p.setYRot(p.getYRot()+96);p.setXRot(-10);}
        if(tick==686){
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            p.setYRot(p.getYRot()-96);p.setXRot(20);
        }
        if(tick==735)mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        if(p.getVehicle() instanceof Car c&&tick>=595&&tick<=760&&tick%4==0){
            System.out.printf("S7 DIAL tick=%d speed=%d gear=%d rpm=%.3f steer=%.2f lever=%.3f left=%.3f right=%.3f%n",
                tick,CarPose.kmh(c.speed()),CarPose.gear(c.speed()),CarPose.rpm(c),c.pose.steer(1),c.pose.lever(1),c.pose.roll(0,1),c.pose.roll(2,1));
            if(tick==600&&c.pose.steer(1)>=0)throw new AssertionError("S7 steering");
            if(tick==696&&CarPose.gear(c.speed())!=6)throw new AssertionError("S7 top gear");
            if(tick==752&&(CarPose.gear(c.speed())!=-1||c.pose.lever(1)>=0))throw new AssertionError("S7 reverse");
        }
        if(tick<842||tick>888)return;
        var car=CarClient.cars.iterator().next();
        for(int i=0;i<4;i++){
            if(tick==842)stopped[i]=car.pose.roll(i,1);
            angle(car.pose.roll(i,1),stopped[i]);
        }
        if(tick==847||tick==867){
            var server=mc.getSingleplayerServer();
            int id=car.getId();
            server.execute(()->((Car)server.overworld().getEntity(id)).toggle(0));
        }
        if(tick==865&&car.opening[0]<.99f)throw new AssertionError("S7 reopen");
        if(tick==888){
            if(car.opening[0]!=0||Math.abs(stopped[0])<.001)throw new AssertionError("S7 parked wheel");
            System.out.println("S7 PARKED WHEELS PASS "+java.util.Arrays.toString(stopped));
        }
    }
}
