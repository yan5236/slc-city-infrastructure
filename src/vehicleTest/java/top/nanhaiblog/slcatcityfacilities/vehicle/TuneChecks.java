package top.nanhaiblog.slcatcityfacilities.vehicle;

/** 不依赖渲染器的整车验算，可用 JDK 21 单独运行。每一项结果必须由对应配件实际改变。 */
public final class TuneChecks {
    /** 条件为假时携带具体配置和不符合预期的性能名称退出。 */
    private static void expect(boolean ok,String check){if(!ok)throw new AssertionError(check);}

    /** 暴力遍历硬件组合确认编码无串位、合理的速度上限及红线，校验异常微调编码无法入档。 */
    private static void catalog(){
        for(int bits=0;bits<=65535;bits++){
            Tune t=Tune.load(bits);
            expect(t.bits()==bits&&t.top()>90&&t.top()<=400&&t.mass()>0,"catalog "+bits);
            expect(t.gear(t.top()/72f)==6&&t.rpm(t.top()/72f)>.98f,"redline "+bits);
            for(int i=0;i<8;i++)expect(t.with(i,t.part(i)).equals(t),"packing");
        }
        for(int invalid:new int[]{-1,0x1000000,0x90000,0x900000,Integer.MAX_VALUE})
            expect(!Tune.valid(invalid)&&Tune.load(invalid).equals(Tune.STOCK),"unsafe bits");
    }

    /** 比较原厂、长短传动与赛道配置，再用真实逐刻油门和刹车复算界面读数。 */
    private static void performance(){
        Tune s=Tune.STOCK,r=Tune.RACE;
        expect(s.top()==120&&r.top()>275&&r.sprint()<s.sprint()&&r.stopping()<s.stopping(),"race upgrade");
        expect(r.with(Tune.BOX,1).top()<r.with(Tune.BOX,2).top(),"final drive");
        expect(r.with(Tune.AERO,3).grip(3)>r.grip(3)&&r.with(Tune.AERO,3).top()<r.top(),"wing tradeoff");
        expect(r.with(Tune.BODY,0).mass()>r.mass()&&r.with(Tune.SPRING,0).response()<r.response(),"chassis");
        expect(r.adjust(1,1).lock()>r.lock()&&r.adjust(0,-1).ratio()<r.ratio(),"fine adjustment");
        for(Tune kit:new Tune[]{s,Tune.STREET,r,Tune.DRIFT}){
            var d=new Powertrain();
            int hundred=0,top=0;
            for(int i=1;i<=450;i++){
                d.step(kit,d.speed,1,0,false,true,false);
                if(top==0&&Math.round(d.speed*72)==kit.top())top=i;
                if(hundred==0&&d.speed*72>=100)hundred=i;
            }
            System.out.println("redline ticks="+top);
            expect(Math.round(d.speed*72)==kit.top()&&hundred/20f==kit.sprint(),"speed "+kit);
            float distance=0;d.speed=100/72f;
            while(d.speed>0){d.step(kit,d.speed,0,0,true,true,false);distance+=d.speed;}
            expect(Math.abs(distance-kit.stopping())<.001,"braking "+kit);
            System.out.printf("KIT %d top=%d 0-100=%.2f 100-0=%.2f%n",kit.bits(),kit.top(),kit.sprint(),distance);
        }
    }

    /** 比较低速、离地和有效起漂，要求能保持夹角、反打回正，并在松油直刹时完整停住。 */
    private static void drift(){
        var d=new Powertrain();
        d.step(Tune.DRIFT,.35f,1,1,true,true,false);
        expect(d.slip==0,"parking");
        d.step(Tune.DRIFT,1,1,1,true,false,false);
        expect(d.slip==0,"airborne");
        for(int i=0;i<6;i++)d.step(Tune.DRIFT,1,1,1,true,true,false);
        expect(d.slip>20&&d.rotation>0,"drift entry");
        d.step(Tune.DRIFT,d.speed,1,1,false,true,false);
        expect(d.slip>20,"throttle");
        for(int i=0;i<10;i++)d.step(Tune.DRIFT,d.speed,1,-1,false,true,false);
        expect(d.slip==0,"countersteer");
        for(int i=0;i<65;i++)d.step(Tune.DRIFT,d.speed,0,0,true,true,false);
        expect(d.speed==0&&d.slip==0,"stop");
    }

    /** 运行全部标定边界和机械行为检查，任一断言失败即返回非零退出码。 */
    public static void main(String[] args){catalog();performance();drift();System.out.println("S7 TUNE PASS");}
}
