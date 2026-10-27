package top.nanhaiblog.slcatcityfacilities.roadsign;

import com.google.gson.*;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.util.function.Function;
import javax.imageio.ImageIO;

/** 预览与世界共用的平滑版面合成器；只在图层变化时栅格化，不每帧绘制字库。 */
public final class SignRaster {
    private final Function<String,InputStream> resources;
    private final Map<String,BufferedImage> images=new HashMap<>();
    private Font font;
    /** 资源入口由客户端或测试提供；运行时只允许经过目录验证的包内资源。 */
    public SignRaster(Function<String,InputStream> resources){this.resources=resources;}
    /** 加载并缓存图片；无法解码时明确报错，避免把素材缺失当作透明成功。 */
    private BufferedImage image(String path){
        return images.computeIfAbsent(path,key->{try(var input=resources.apply("road_signs/"+key+".png")){
            BufferedImage result=ImageIO.read(input);if(result==null)throw new IOException("Invalid image");return result;
        }catch(IOException e){throw new IllegalStateException("Missing sign image: "+key,e);}});
    }
    /** 按透明轮廓裁去制作图片的留白；牌面和底板图层使用相同可见边界，避免把留白压进物理尺寸。 */
    private BufferedImage board(String id){
        var source=image("boards/"+id);
        return images.computeIfAbsent("cropped/"+id,key->{
            int left=source.getWidth(),top=source.getHeight(),right=-1,bottom=-1;
            for(int y=0;y<source.getHeight();y++)for(int x=0;x<source.getWidth();x++)if((source.getRGB(x,y)>>>24)!=0){left=Math.min(left,x);right=Math.max(right,x);top=Math.min(top,y);bottom=Math.max(bottom,y);}
            if(right<left)throw new IllegalStateException("Empty sign board: "+id);
            return source.getSubimage(left,top,right-left+1,bottom-top+1);
        });
    }
    /** 复用模组已有许可字体，不调用系统交通字库，也不复制一份字体文件。 */
    private Font font(){
        if(font==null)try(var input=resources.apply("font/road_sans_sc_regular.ttf")){font=Font.createFont(Font.TRUETYPE_FONT,input);}
        catch(IOException|FontFormatException e){throw new IllegalStateException("Missing road font",e);}return font;
    }
    /** 矩形底板按九切片绘制，四角与边框使用同一等比缩放，宽高变化只延长中段；其他形状保持原图映射。 */
    private void drawBoard(Graphics2D g,String id,double width,double height){
        var source=SignCatalog.BOARDS.get(id).get("kind").getAsString().equals("overlay")?image("boards/"+id):board(id);int sw=source.getWidth(),sh=source.getHeight();
        if(!id.endsWith("_rectangle")&&!id.startsWith("panel_")){
            g.drawImage(source,AffineTransform.getScaleInstance(width/sw,height/sh),null);return;
        }
        int corner=Math.min(sw,sh)/4;double scale=Math.min(width/sw,height/sh),edge=corner*scale;
        int[] sx={0,corner,sw-corner,sw},sy={0,corner,sh-corner,sh};
        double[] dx={0,edge,width-edge,width},dy={0,edge,height-edge,height};
        for(int y=0;y<3;y++)for(int x=0;x<3;x++){
            var part=source.getSubimage(sx[x],sy[y],sx[x+1]-sx[x],sy[y+1]-sy[y]);
            var transform=AffineTransform.getTranslateInstance(dx[x],dy[y]);
            transform.scale((dx[x+1]-dx[x])/part.getWidth(),(dy[y+1]-dy[y])/part.getHeight());g.drawImage(part,transform,null);
        }
    }
    /** 根据牌面最长边限制像素预算；底板与裁剪共用同一九切片蒙版，预览及世界边框粗细一致。 */
    public BufferedImage render(JsonObject scene,String board,int maximum){
        double width=scene.get("width").getAsDouble(),height=scene.get("height").getAsDouble();
        double scale=Math.min(1,maximum/Math.max(width,height));
        var result=new BufferedImage(Math.max(1,(int)Math.ceil(width*scale)),Math.max(1,(int)Math.ceil(height*scale)),BufferedImage.TYPE_INT_ARGB);
        var g=result.createGraphics();quality(g);g.scale(result.getWidth()/width,result.getHeight()/height);
        BufferedImage mask=null;
        if(!board.isEmpty()){
            String base=board.matches("(blue|green|white)_(top|middle|bottom)_(left|center|right)")?board.substring(0,board.indexOf('_'))+"_rectangle":board;
            mask=new BufferedImage(result.getWidth(),result.getHeight(),BufferedImage.TYPE_INT_ARGB);
            var background=mask.createGraphics();quality(background);background.scale(result.getWidth()/width,result.getHeight()/height);
            drawBoard(background,base,width,height);background.dispose();
            g.drawImage(mask,AffineTransform.getScaleInstance(width/mask.getWidth(),height/mask.getHeight()),null);
        }
        for(var item:scene.getAsJsonArray("layers")){
            var layer=item.getAsJsonObject();if(!layer.get("visible").getAsBoolean())continue;
            var child=(Graphics2D)g.create();draw(child,layer);child.dispose();
        }
        if(mask!=null){g.setTransform(new AffineTransform());g.setComposite(AlphaComposite.DstIn);g.drawImage(mask,0,0,null);}
        g.dispose();return result;
    }
    /** 图形、文字和路径共用中心变换；矩形与椭圆的描边收在尺寸内，底板保留原色和等粗边框，单色图标按颜色字段着色。 */
    private void draw(Graphics2D g,JsonObject l){
        double width=l.get("width").getAsDouble(),height=l.get("height").getAsDouble();
        g.translate(l.get("x").getAsDouble(),l.get("y").getAsDouble());g.rotate(Math.toRadians(l.get("rotation").getAsDouble()));
        g.setColor(Color.decode(l.get("color").getAsString()));String type=l.get("type").getAsString();
        if(type.equals("symbol")||type.equals("board")){
            if(type.equals("board")){g.translate(-width/2,-height/2);drawBoard(g,l.get("asset").getAsString(),width,height);return;}
            var source=image("symbols/"+l.get("asset").getAsString());
            var painted=new BufferedImage(source.getWidth(),source.getHeight(),BufferedImage.TYPE_INT_ARGB);
            var tint=painted.createGraphics();tint.drawImage(source,0,0,null);tint.setComposite(AlphaComposite.SrcIn);tint.setColor(g.getColor());tint.fillRect(0,0,painted.getWidth(),painted.getHeight());tint.dispose();
            var transform=new AffineTransform();transform.translate(-width/2,-height/2);transform.scale(width/source.getWidth(),height/source.getHeight());g.drawImage(painted,transform,null);
        }else if(type.equals("text")){
            String value=l.get("text").getAsString();if(value.isEmpty())return;
            var glyph=font().deriveFont(100F).createGlyphVector(g.getFontRenderContext(),value).getOutline();var bounds=glyph.getBounds2D();
            if(bounds.isEmpty())return;
            g.scale(width/bounds.getWidth(),height/bounds.getHeight());g.translate(-bounds.getCenterX(),-bounds.getCenterY());
            g.fill(glyph);float stroke=(float)(l.get("stroke").getAsDouble()*bounds.getHeight()*2);
            if(stroke>0){g.setStroke(new BasicStroke(stroke,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.draw(glyph);}
        }else if(type.equals("rect")||type.equals("ellipse")){
            float stroke=(float)(l.get("stroke").getAsDouble()*Math.min(width,height));
            boolean filled=l.get("filled").getAsBoolean();double inset=filled?0:stroke;
            Shape shape=type.equals("ellipse")?new Ellipse2D.Double((-width+inset)/2,(-height+inset)/2,width-inset,height-inset)
                    :new Rectangle2D.Double((-width+inset)/2,(-height+inset)/2,width-inset,height-inset);
            if(filled)g.fill(shape);else{g.setStroke(new BasicStroke(stroke));g.draw(shape);}
        }else{
            g.translate(-width/2,-height/2);var points=l.getAsJsonArray("points");var path=new Path2D.Double();
            double x=points.get(0).getAsJsonArray().get(0).getAsDouble()*width,y=points.get(0).getAsJsonArray().get(1).getAsDouble()*height;path.moveTo(x,y);
            for(int i=1;i<points.size();i++){
                var p=points.get(i).getAsJsonArray();double nx=p.get(0).getAsDouble()*width,ny=p.get(1).getAsDouble()*height;
                if(type.equals("curve")&&i<points.size()-1){var next=points.get(i+1).getAsJsonArray();path.quadTo(nx,ny,(nx+next.get(0).getAsDouble()*width)/2,(ny+next.get(1).getAsDouble()*height)/2);}
                else path.lineTo(nx,ny);x=nx;y=ny;
            }
            float stroke=(float)(l.get("stroke").getAsDouble()*Math.min(width,height));
            boolean dashed=l.has("dashed")&&l.get("dashed").getAsBoolean();
            g.setStroke(dashed?new BasicStroke(stroke,BasicStroke.CAP_BUTT,BasicStroke.JOIN_ROUND,10,new float[]{stroke*3,stroke*2},0):new BasicStroke(stroke,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.draw(path);
            if(l.get("arrow").getAsBoolean()){
                var previous=points.get(points.size()-2).getAsJsonArray();double angle=Math.atan2(y-previous.get(1).getAsDouble()*height,x-previous.get(0).getAsDouble()*width);
                var arrow=new Path2D.Double();double size=stroke*3;arrow.moveTo(x+Math.cos(angle)*size,y+Math.sin(angle)*size);
                arrow.lineTo(x-Math.cos(angle)*size+Math.sin(angle)*size,y-Math.sin(angle)*size-Math.cos(angle)*size);
                arrow.lineTo(x-Math.cos(angle)*size-Math.sin(angle)*size,y-Math.sin(angle)*size+Math.cos(angle)*size);arrow.closePath();g.fill(arrow);
            }
        }
    }
    /** 平滑边缘、文字和缩放统一设置，测试与实际动态纹理不分叉。 */
    private static void quality(Graphics2D g){g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);g.setRenderingHint(RenderingHints.KEY_RENDERING,RenderingHints.VALUE_RENDER_QUALITY);}
}
