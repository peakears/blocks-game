package android.graphics;
import java.awt.*; import java.awt.geom.*;
public class Canvas{ public Graphics2D g;
 java.awt.geom.AffineTransform sv; public void save(){sv=g.getTransform();} public void restore(){g.setTransform(sv);} public void translate(float x,float y){g.translate(x,y);}
 void c(Paint p){g.setColor(new Color(p.c,true));}
 public void drawColor(int v){g.setColor(new Color(v,true));g.fillRect(0,0,540,1140);}
 public void drawRect(RectF r,Paint p){c(p);g.fill(new Rectangle2D.Float(r.left,r.top,r.right-r.left,r.bottom-r.top));}
 public void drawRoundRect(RectF r,float a,float b,Paint p){c(p);g.fill(new RoundRectangle2D.Float(r.left,r.top,r.right-r.left,r.bottom-r.top,a*2,b*2));}
 public void drawCircle(float x,float y,float R,Paint p){c(p);g.fill(new Ellipse2D.Float(x-R,y-R,R*2,R*2));}
 public void drawText(String s,float x,float y,Paint p){int cp=s.length()>0?s.codePointAt(0):0; java.io.File ef=new java.io.File("/tmp/emoji/"+cp+".png");
  if(ef.exists()){try{int sz=(int)p.s; String rest=s.replaceFirst("^\\S+\\s*",""); g.drawImage(javax.imageio.ImageIO.read(ef),(int)(x-sz*.55-(rest.length()>0?sz*.5:0)),(int)(y-sz*.88),(int)(sz*1.1),(int)(sz*1.03),null); if(rest.length()>0){c(p);g.setFont(new Font("SansSerif",Font.BOLD,sz));g.drawString(rest,x+sz*.25f,y);} }catch(Exception e){} return;}c(p);g.setFont(new Font("SansSerif",Font.BOLD,(int)p.s));g.drawString(s,x-g.getFontMetrics().stringWidth(s)*(p.al==Paint.Align.LEFT?0f:p.al==Paint.Align.RIGHT?1f:.5f),y);}
}
