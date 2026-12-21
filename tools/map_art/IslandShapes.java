import mmorpg.core.field.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;
import java.util.*;

/** 섬마다 위에서 본 땅 (투명 바다) — 블록/픽셀 k, 섬 반지름 × 1.3 네모 */
public class IslandShapes {
  static int rgb(int r,int g,int b){return (Math.max(0,Math.min(255,r))<<16)|(Math.max(0,Math.min(255,g))<<8)|Math.max(0,Math.min(255,b));}
  static int mix(int a,int b,double t){return rgb((int)(((a>>16)&255)*(1-t)+((b>>16)&255)*t),(int)(((a>>8)&255)*(1-t)+((b>>8)&255)*t),(int)((a&255)*(1-t)+(b&255)*t));}
  static int col(FieldTerrain.Surface s,int y,String biome){
    switch(s){
      case GRASS: return biome.contains("frost")||biome.contains("glacier")||biome.contains("snow")? 0xe8eef2 : biome.contains("harvest")?0x9cc455: mix(0x5f9b3a,0x7fae4c,Math.max(0,Math.min(1,(y-64)/30.0)));
      case SAND: return 0xe3d59c; case SANDSTONE: return 0xd8c690; case RED_SAND: return 0xc56b34; case TERRACOTTA: return 0xb5734f;
      case GRAVEL: return 0x8f8a86; case STONE: return 0x878787; case SNOW: return 0xf3f7fb; case PACKED_ICE: return 0x9fc4ee; case BLUE_ICE: return 0x74a8f2;
      case PODZOL: return 0x6b5a2c; case MUD: return 0x4b4038; case COARSE: return 0x7a5a3e; case CLAY: return 0x9aa0ad; case VOID: return 0x5a5266; case VOID_DARK: return 0x3e3848;
      case SCULK: return 0x0f3b45; case OBSIDIAN: return 0x1d1428; case SOUL: return 0x5a4636; case BONE: return 0xd8d2b8; case BASALT: return 0x4a4a50; case BLACKSTONE: return 0x2e2a30;
      case MAGMA: return 0xd2561b; case PATH: return 0xb39463; case DIRT: return 0x86603e; case DEEPSLATE: return 0x48484f; case CALCITE: return 0xe6e4dc;
      default: return 0x888888;
    }
  }
  public static void main(String[] a) throws Exception {
    String out=a[0]; int k=Integer.parseInt(a[1]);
    FieldPlan plan=FieldPlan.get(); FieldTerrain t=new FieldTerrain(plan);
    StringBuilder meta=new StringBuilder("{");
    boolean first=true;
    for (FieldPlan.Island is: plan.islands){
      double r=is.radius()*1.3+40;
      int x0=(int)Math.floor((is.x()-r)/k)*k, z0=(int)Math.floor((is.z()-r)/k)*k;
      int w=(int)Math.ceil(2*r/k), h=w;
      BufferedImage img=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
      int[] hgt=new int[w*h];
      FieldTerrain.Column c=new FieldTerrain.Column();
      for(int pz=0;pz<h;pz++) for(int px=0;px<w;px++){
        int bx=x0+px*k+k/2, bz=z0+pz*k+k/2;
        t.sample(bx,bz,c);
        int top=c.ground;
        boolean wet=c.hasWater() && c.water>c.ground && top<=c.water;
        boolean mine = c.island!=null && c.island.id().equals(is.id());
        int argb=0;
        if(!wet){
          int cc=col(c.top,c.ground,c.biome==null?"":c.biome);
          if(c.floatTop>c.floatBottom){ top=c.floatTop; cc=mix(0x5a5266,0x9a7fd0,0.35);}
          argb=(mine?0xFF000000:0x80000000)|cc;
        } else if (c.lava) { argb=0xFF000000|0xe8601c; }
        else {
          int depth=c.water-c.ground;
          // 얕은 물 (강 · 호수 · 바닷가) 은 조금 보이게 (알파 = 깊이)
          boolean inland = c.island!=null && depth<6;
          if(inland) argb=((int)(200-depth*25)<<24)|0x4aa0dc;
        }
        hgt[pz*w+px]=top;
        img.setRGB(px,pz,argb);
      }
      // 언덕 그늘
      for(int pz=1;pz<h;pz++) for(int px=1;px<w;px++){
        int i=pz*w+px; int argb=img.getRGB(px,pz); if(((argb>>>24)&255)<250) continue;
        double slope=((hgt[i]-hgt[i-1])+(hgt[i]-hgt[i-w]))/(double)k;
        double light=Math.max(-0.4,Math.min(0.4,slope*0.3));
        int cc=argb&0xFFFFFF; int add=(int)(light*80);
        img.setRGB(px,pz,(argb&0xFF000000)|rgb(((cc>>16)&255)+add,((cc>>8)&255)+add,(cc&255)+add));
      }
      ImageIO.write(img,"png",new File(out+"/"+is.id()+".png"));
      if(!first) meta.append(","); first=false;
      meta.append(String.format(java.util.Locale.ROOT,"\"%s\":{\"x\":%.1f,\"z\":%.1f,\"r\":%.1f,\"x0\":%d,\"z0\":%d,\"k\":%d,\"w\":%d,\"name\":\"%s\",\"terrain\":\"%s\"}",is.id(),is.x(),is.z(),is.radius(),x0,z0,k,w,is.name(),is.terrain()));
      System.out.println(is.id()+" "+w);
    }
    meta.append("}");
    java.nio.file.Files.writeString(new File(out+"/meta.json").toPath(), meta.toString());
  }
}
