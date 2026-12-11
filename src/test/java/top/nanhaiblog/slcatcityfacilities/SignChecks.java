package top.nanhaiblog.slcatcityfacilities;

import com.google.gson.*;
import top.nanhaiblog.slcatcityfacilities.roadsign.*;
import java.util.*;

/** 标牌协议、模板、手势和实际像素的针对性断言，失败退出非零。 */
public final class SignChecks {
    private static int assertions;
    /** 测试入口不创建共享状态。 */
    private SignChecks(){}
    /** 覆盖模板、杆段整格尺寸、独立副本、手势与恶意输入；失败抛出断言。 */
    public static void main(String[] args) throws Exception{
        check(SignCatalog.MODELS.size()==66,"All 66 physical parts including blue and yellow small boards packaged");check(SignCatalog.SYMBOLS.size()==230,"All 230 symbols packaged");
        composition();
        shapes();
        SignLayoutChecks.verify();
        supportGeometry();
        for(var entry:SignCatalog.MODELS.entrySet())if(entry.getKey().startsWith("base_")||entry.getKey().startsWith("post_")){
            var bounds=entry.getValue().getAsJsonArray("bounds");check(Math.abs(bounds.get(1).getAsDouble())<1e-8&&Math.abs(bounds.get(4).getAsDouble()-1)<1e-8,"One-block pole bounds: "+entry.getKey());
            var ports=entry.getValue().getAsJsonArray("ports_m");check(ports.get(ports.size()-1).getAsJsonArray().get(1).getAsDouble()==1,"One-block upper connection: "+entry.getKey());
        }
        var raster=new SignRaster(path->SignChecks.class.getResourceAsStream("/assets/slcatcityfacilities/"+path));
        minimumSpeed(raster);
        exitBoards(raster);
        for(String board:List.of("auxiliary_rectangle","warning_triangle","mandatory_circle","prohibition_circle","stop_octagon","yield_triangle")){
            var model=SignCatalog.MODELS.get("board_"+board);var scene=SignScene.blank(model.get("width_m").getAsDouble()*512,model.get("height_m").getAsDouble()*512);
            var image=raster.render(scene,board,1024);int x=image.getWidth()/2;
            check((image.getRGB(x,1)>>>24)>0&&(image.getRGB(x,image.getHeight()-2)>>>24)>0,"Board fills physical height without source padding: "+board);
            if(board.equals("auxiliary_rectangle"))for(double fraction:new double[]{.25,.5,.75}){int y=(int)(image.getHeight()*fraction);check((image.getRGB(x,y)&0xffffff)>0xaaaaaa,"Blank auxiliary board has no horizontal line at "+fraction);}
        }
        for(var entry:SignCatalog.DATA.getAsJsonArray("templates")){
            String path=entry.getAsJsonObject().get("path").getAsString();var scene=SignScene.template(SignCatalog.read(path));
            var copy=SignScene.fit(scene,1024,512);check(scene!=copy&&!scene.getAsJsonArray("layers").isEmpty(),"Independent template "+path);
            var image=raster.render(scene,"",256);boolean visible=false;for(int y=0;y<image.getHeight()&&!visible;y++)for(int x=0;x<image.getWidth();x++)if((image.getRGB(x,y)>>>24)>0){visible=true;break;}
            check(visible,"Visible template "+path);
        }
        var original=SignScene.blank(512,512);original.getAsJsonArray("layers").add(SignScene.layer("text","测试",100,100,80,40));var draft=new SignDraft(original);
        draft.select(0,false);draft.checkpoint();draft.transform(original,100,100,50,20,2,90);
        check(draft.active().get("x").getAsDouble()==150&&draft.active().get("y").getAsDouble()==120,"Drag updates real position");
        check(draft.active().get("width").getAsDouble()==160&&draft.active().get("rotation").getAsDouble()==90,"Corner scale and rotation are independent fields");
        check(draft.active().get("scale").getAsDouble()==2&&SignScene.checked(draft.scene).getAsJsonArray("layers").get(0).getAsJsonObject().get("scale").getAsDouble()==2,"Scale percentage survives document round trip");
        check(draft.hit(150,170)==0&&draft.hit(200,120)==-1,"Inverse rotation hit test");
        draft.history(false);check(draft.scene.equals(original),"Undo entire gesture");draft.history(true);check(draft.layers().get(0).getAsJsonObject().get("x").getAsDouble()==150,"Redo gesture");
        draft.select(0,false);draft.duplicate();draft.active().addProperty("text","副本");check(!draft.layers().get(0).getAsJsonObject().get("text").getAsString().equals("副本"),"Copy does not alias original");
        var bad=original.deepCopy();bad.getAsJsonArray("layers").get(0).getAsJsonObject().addProperty("x",Double.NaN);reject(()->SignScene.checked(bad));
        var fractional=original.deepCopy();fractional.addProperty("schema",1.5);reject(()->SignScene.checked(fractional));
        var badText=original.deepCopy();badText.getAsJsonArray("layers").get(0).getAsJsonObject().addProperty("text","bad\u0000");reject(()->SignScene.checked(badText));
        var badAsset=SignScene.blank(512,512);badAsset.getAsJsonArray("layers").add(SignScene.layer("symbol","../../private",100,100,100,100));reject(()->SignScene.checked(badAsset));
        var small=SignScene.blank(512,512);var red=SignScene.layer("symbol","arrow_straight",256,256,300,300);red.addProperty("color","#ff0000");small.getAsJsonArray("layers").add(red);
        var painted=raster.render(small,"prohibition_circle",512);check((painted.getRGB(0,0)>>>24)==0,"Small board clips corners");
        var pixels=painted.getRGB(0,0,512,512,null,0,512);check(Arrays.stream(pixels).filter(c->((c>>>16)&255)>200&&(c&65535)<10000).count()>1000,"Symbol tint visible in actual pixels");
        System.out.println("Road sign checks passed: "+assertions);
    }
    /** 最低限速保留蓝圆、独立白色下圆弧及可改数字，像素检查底部为白、上部为蓝，圆外无矩形白角。 */
    private static void minimumSpeed(SignRaster raster){
        for(int value:new int[]{60,70}){
            var scene=SignScene.template(SignCatalog.read("templates/minimum_speed_"+value+".json"));var layers=scene.getAsJsonArray("layers");
            check(layers.size()==3&&layers.get(1).getAsJsonObject().get("asset").getAsString().equals("minimum_speed_cap")&&layers.get(2).getAsJsonObject().get("text").getAsString().equals(Integer.toString(value)),"Minimum speed has three independent editable layers");
            var digits=layers.get(2).getAsJsonObject();check(digits.get("width").getAsDouble()<digits.get("height").getAsDouble()*1.6,"Minimum speed digits preserve measured natural aspect instead of count-based stretching");
            var image=raster.render(scene,"",512);check((image.getRGB(256,460)&0xffffff)==0xffffff,"Minimum speed lower circular segment is white");
            int blue=image.getRGB(256,75);check((blue&255)>((blue>>>16)&255)*2,"Minimum speed upper field remains blue");
            check((image.getRGB(30,460)>>>24)==0&&(image.getRGB(480,460)>>>24)==0,"White lower segment follows circle without rectangular corners");
        }
    }
    /** 加高悬臂时检查各部件真实网格：管径、法线、原数组保持不变，顶端和斜撑端点按新高度移动。 */
    private static void supportGeometry()throws Exception{
        for(String finish:List.of("silver","black"))try(var input=SignChecks.class.getResourceAsStream("/assets/slcatcityfacilities/road_signs/meshes/cantilever_"+finish+".json")){
            var parts=JsonParser.parseReader(new java.io.InputStreamReader(input,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonArray();check(parts.size()==6,"Articulated cantilever parts: "+finish);
            for(var entry:parts){var p=entry.getAsJsonObject();String role=p.get("part").getAsString();var values=p.getAsJsonArray("vertices");float[] source=new float[values.size()];for(int i=0;i<source.length;i++)source[i]=values.get(i).getAsFloat();var original=source.clone();
                for(double height:new double[]{1,3,8}){
                    var result=SignCantilever.deform(source,role,height);boolean valid=true;
                    for(int i=0;i<result.length;i+=8){
                        if(role.equals("upper"))valid&=Math.abs(result[i+1]-source[i+1]-height+1)<1e-5&&result[i]==source[i]&&result[i+2]==source[i+2];
                        else if(role.equals("shaft"))valid&=Math.abs(result[i+1]-source[i+1]*height)<1e-5&&result[i]==source[i]&&result[i+2]==source[i+2];
                        else if(role.equals("lower"))valid&=result[i]==source[i]&&result[i+1]==source[i+1]&&result[i+2]==source[i+2];
                        else{
                            double oldLength=Math.hypot(.7,.55),newLength=Math.hypot(.7,height-.45);
                            double oldRadius=(-(source[i]-.15)*.55+(source[i+1]-.25)*.7)/oldLength,newRadius=(-(result[i]-.15)*(height-.45)+(result[i+1]-.25)*.7)/newLength;
                            valid&=Math.abs(oldRadius-newRadius)<1e-5&&source[i+2]==result[i+2];
                        }
                        double normal=result[i+5]*result[i+5]+result[i+6]*result[i+6]+result[i+7]*result[i+7];valid&=Math.abs(normal-1)<1e-4;
                    }
                    check(valid,"Constant tube profile and unit normals: "+finish+" / "+role+" / "+height);
                    check(Arrays.equals(source,original),"Height mesh does not mutate source: "+finish+" / "+role);
                }
            }
        }
        check(SignCantilever.portY(.2,3)==.2&&SignCantilever.portY(.8,3)==2.8&&SignCantilever.portY(1,3)==3,"Height ports follow rigid upper and lower arms");
    }
    /** 基础形状通过实际像素验证方向、虚实间隔、矩形及圆形填充；缩放极限仍保持原基础宽高，旧路径不需增加字段。 */
    private static void shapes(){
        var raster=new SignRaster(path->SignChecks.class.getResourceAsStream("/assets/slcatcityfacilities/"+path));
        for(String id:SignScene.SHAPES){
            var scene=SignScene.blank(512,512);var shape=SignScene.shape(id,256,256,300,300);scene.getAsJsonArray("layers").add(shape);
            var image=raster.render(SignScene.checked(scene),"",512);
            if(id.startsWith("rectangle")){
                check((image.getRGB(256,256)>>>24)==(id.equals("rectangle")?255:0),"Rectangle fill versus outline: "+id);
                check((image.getRGB(108,256)>>>24)>0,"Rectangle vertical edge: "+id);
            }else if(id.startsWith("ellipse")){
                check((image.getRGB(256,256)>>>24)==(id.equals("ellipse")?255:0),"Circle fill versus outline: "+id);
                check((image.getRGB(108,256)>>>24)>0&&(image.getRGB(110,110)>>>24)==0,"Circle has curved edge without rectangular corners: "+id);
                shape.addProperty("height",150);image=raster.render(SignScene.checked(scene),"",512);
                check((image.getRGB(108,256)>>>24)>0&&(image.getRGB(256,150)>>>24)==0,"Non-square ellipse uses independent width and height: "+id);
                shape.addProperty("filled","true");reject(()->SignScene.checked(scene));
            }else{
                boolean vertical=id.endsWith("vertical");int visible=0,gaps=0;
                for(int i=112;i<400;i++){int alpha=image.getRGB(vertical?256:i,vertical?i:256)>>>24;if(alpha>128)visible++;else gaps++;}
                check(visible>50&&(id.startsWith("dash_")?gaps>50:gaps==0),"Line direction and dash intervals: "+id);
                check((image.getRGB(vertical?180:256,vertical?256:180)>>>24)==0,"Line does not contain diagonal segments: "+id);
            }
        }
        var old=SignScene.layer("path","old",256,256,200,100);old.remove("dashed");var legacy=SignScene.blank(512,512);legacy.getAsJsonArray("layers").add(old);check(SignScene.checked(legacy).equals(legacy),"Legacy paths remain valid without dash flag");
        var bad=legacy.deepCopy();bad.getAsJsonArray("layers").get(0).getAsJsonObject().addProperty("dashed","true");reject(()->SignScene.checked(bad));
        var badRect=SignScene.blank(512,512);var rectangle=SignScene.shape("rectangle",256,256,200,100);rectangle.addProperty("filled","true");badRect.getAsJsonArray("layers").add(rectangle);reject(()->SignScene.checked(badRect));
        var scene=SignScene.blank(512,512);scene.getAsJsonArray("layers").add(SignScene.layer("text","base",256,256,200,100));var draft=new SignDraft(scene);draft.select(0,false);
        draft.transform(scene,256,256,0,0,2,0);var l=draft.active();check(l.get("width").getAsDouble()/l.get("scale").getAsDouble()==200&&l.get("height").getAsDouble()/l.get("scale").getAsDouble()==100,"Scaling preserves base width and height");
        draft.transform(scene,256,256,0,0,.00001,0);l=draft.active();check(l.get("width").getAsDouble()/l.get("scale").getAsDouble()==200&&l.get("height").getAsDouble()/l.get("scale").getAsDouble()==100,"Smallest allowed scale preserves base dimensions");
    }
    /** 复现两格绿牌套用普通、分支和左出口，验证白椭圆像素、可改编号、组合插入及独立蓝黄小牌；可选输出仅用于本轮目视核对。 */
    private static void exitBoards(SignRaster raster)throws Exception{
        for(String suffix:List.of("number","split","left")){
            var scene=SignScene.template(SignCatalog.read("templates/expressway_exit_"+suffix+".json"));
            var fitted=SignScene.fit(scene,1024,512);var layers=fitted.getAsJsonArray("layers");var ellipse=layers.get(1).getAsJsonObject();
            check(ellipse.get("type").getAsString().equals("ellipse")&&ellipse.get("filled").getAsBoolean(),"Exit white oval is an independent editable shape: "+suffix);
            var image=raster.render(fitted,"green_middle_center",1024);
            check((image.getRGB(680,100)&0xffffff)==0xffffff&&(image.getRGB(100,100)&0xffffff)==0x168844,"Two-block exit board retains white oval and green field: "+suffix);
            check((image.getRGB(400,65)&0xffffff)==0x168844,"Oval corner stays green instead of becoming a rectangle: "+suffix);
            String output=System.getenv("SLCAT_SIGN_FEEDBACK_PREVIEW");
            if(output!=null){var directory=java.nio.file.Path.of(output);java.nio.file.Files.createDirectories(directory);javax.imageio.ImageIO.write(image,"png",directory.resolve("exit-"+suffix+".png").toFile());}
            var number=layers.get(layers.size()-1).getAsJsonObject();number.addProperty("text","42");
            var restored=SignScene.checked(JsonParser.parseString(fitted.toString()).getAsJsonObject());
            check(restored.getAsJsonArray("layers").get(layers.size()-1).getAsJsonObject().get("text").getAsString().equals("42"),"Edited exit number survives JSON round trip: "+suffix);
            var draft=new SignDraft(SignScene.blank(1024,512));draft.add(SignScene.layer("text","保留",100,450,100,40));draft.insert(scene);
            check(draft.layers().size()==layers.size()+1&&draft.layers().get(0).getAsJsonObject().get("text").getAsString().equals("保留"),"Exit composition inserts without replacing existing sign: "+suffix);
        }
        for(String color:List.of("blue","yellow")){
            String model="board_"+color+"_rectangle";var definition=SignCatalog.MODELS.get(model);
            check(SignCatalog.listed(model)&&SignCatalog.family(model).isEmpty(),"Small colored board is visible and never joins large panels: "+color);
            check(definition.get("width_m").getAsDouble()==.8&&definition.get("height_m").getAsDouble()==.4,"Small colored board reuses auxiliary dimensions: "+color);
            var image=raster.render(SignScene.blank(410,205),color+"_rectangle",512);int center=image.getRGB(205,102)&0xffffff;
            check(color.equals("blue")?(center&255)>((center>>>16)&255)*2:((center>>>16)&255)>200&&(center&255)<100,"Small board has expected field color: "+color);
        }
    }
    /** 复现横长与竖长牌的边框、彩色组合插入、示例路名默认值、预算拒绝及旧边角兼容；像素检查走生产合成器。 */
    private static void composition() throws Exception{
        var raster=new SignRaster(path->SignChecks.class.getResourceAsStream("/assets/slcatcityfacilities/"+path));
        for(String color:List.of("blue","green","white")){
            check(SignCatalog.MODELS.containsKey("board_"+color+"_middle_center")&&SignCatalog.family("board_"+color+"_middle_center").equals(color),"Universal tile family: "+color);
            check(SignCatalog.MODELS.keySet().stream().filter(SignCatalog::listed).filter(id->SignCatalog.family(id).equals(color)).count()==1,"One creative tile per color: "+color);
            for(int[] size:new int[][]{{1600,800},{600,1800},{512,512}}){
                var image=raster.render(SignScene.blank(size[0],size[1]),color+"_middle_center",1024);
                int left=border(image,true,color.equals("white")),top=border(image,false,color.equals("white"));
                check(left>0&&Math.abs(left-top)<=1,"Uniform border in "+color+" "+size[0]+"x"+size[1]+": "+left+" / "+top);
            }
        }
        check(SignCatalog.MODELS.containsKey("board_blue_top_left")&&!SignCatalog.listed("board_blue_top_left"),"Old corner remains registered but hidden");
        var source=SignScene.template(SignCatalog.read("templates/no_stopping.json"));var original=source.deepCopy();
        var draft=new SignDraft(SignScene.blank(1024,1536));draft.add(SignScene.layer("text","保留文字",500,1400,300,60));var before=draft.scene.deepCopy();
        draft.insert(source);check(draft.layers().size()==3&&draft.layers().get(0).equals(before.getAsJsonArray("layers").get(0)),"Insert does not replace existing content");
        var circle=draft.layers().get(1).getAsJsonObject();check(circle.get("width").equals(circle.get("height")),"Inserted circle preserves aspect ratio");
        check(draft.selected.size()==2&&!circle.get("locked").getAsBoolean()&&!circle.get("group").getAsString().isEmpty(),"Inserted parts form movable unlocked group");
        check(source.equals(original),"Template remains independent");
        var image=raster.render(draft.scene,"white_middle_center",1024);int cx=image.getWidth()/2,cy=image.getHeight()/2;
        check((image.getRGB(cx,cy)&0xffffff)==0xe52220,"No-stopping cross remains red");
        check((image.getRGB(cx,cy+50)&0xffffff)==0x1555a2,"No-stopping disk remains blue");
        check((image.getRGB(cx+165,cy+165)&0xffffff)>0xeeeeee,"Red cross does not protrude into white panel corners");
        draft.history(false);check(draft.scene.equals(before),"Undo removes entire inserted composition");draft.history(true);check(draft.layers().size()==3,"Redo restores entire composition");
        var green=SignScene.template(SignCatalog.read("templates/green_road_name.json"));
        check(green.getAsJsonArray("layers").get(1).getAsJsonObject().get("text").getAsString().equals("示例路名")&&green.getAsJsonArray("layers").get(2).getAsJsonObject().get("text").getAsString().equals("EXAMPLE ROAD"),"Green panel defaults to example text instead of a real road name");
        draft.insert(green);check(draft.layers().size()==6,"Green road name inserts independent board and bilingual text");
        var full=new SignDraft(SignScene.blank(512,512));for(int i=0;i<63;i++)full.layers().add(SignScene.layer("text","x",100,100,20,20));var unchanged=full.scene.deepCopy();
        reject(()->full.insert(source));check(full.scene.equals(unchanged),"Layer-budget rejection leaves draft unchanged");
    }
    /** 沿中心扫描边框颜色并返回像素厚度，忽略透明圆角及插值过渡，白底检测黑框。 */
    private static int border(java.awt.image.BufferedImage image,boolean horizontal,boolean dark){
        int count=0,limit=(horizontal?image.getWidth():image.getHeight())/4;
        for(int i=0;i<limit;i++){int rgb=image.getRGB(horizontal?i:image.getWidth()/2,horizontal?image.getHeight()/2:i);int r=(rgb>>>16)&255,g=(rgb>>>8)&255,b=rgb&255;
            if((rgb>>>24)>128&&(dark?r<80&&g<80&&b<80:r>220&&g>220&&b>220))count++;}
        return count;
    }
    /** 业务断言附带具体失败用途。 */
    private static void check(boolean success,String message){assertions++;if(!success)throw new AssertionError(message);}
    /** 无效输入必须明确拒绝，不允许成功返回部分文档。 */
    private static void reject(Runnable operation){try{operation.run();}catch(RuntimeException expected){assertions++;return;}throw new AssertionError("Invalid document accepted");}
}
