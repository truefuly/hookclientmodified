import java.awt.*; import java.awt.image.BufferedImage; import javax.imageio.ImageIO; import java.io.File;
public class HkGlyphGen { public static void main(String[] a) throws Exception {
  BufferedImage src = ImageIO.read(new File(a[0]));
  int x0=9999,y0=9999,x1=-1,y1=-1;
  for (int y=0;y<src.getHeight();y++) for (int x=0;x<src.getWidth();x++) if ((src.getRGB(x,y)>>>24)>40){x0=Math.min(x0,x);y0=Math.min(y0,y);x1=Math.max(x1,x);y1=Math.max(y1,y);}
  System.out.println(x0+","+y0+" "+x1+","+y1);
  BufferedImage hk = src.getSubimage(x0,y0,x1-x0+1,y1-y0+1);
  int H=64, W=64;
  BufferedImage out = new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);
  Graphics2D g = out.createGraphics();
  g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
  g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
  g.setColor(new Color(16,18,24,235)); g.fillRoundRect(0,0,W,H,22,22);
  g.setColor(new Color(77,225,176,255)); g.setStroke(new BasicStroke(3f)); g.drawRoundRect(2,2,W-5,H-5,20,20);
  float s = Math.min((W-16f)/hk.getWidth(), (H-22f)/hk.getHeight());
  int w=Math.round(hk.getWidth()*s), h=Math.round(hk.getHeight()*s);
  BufferedImage tint = new BufferedImage(hk.getWidth(),hk.getHeight(),BufferedImage.TYPE_INT_ARGB);
  for (int y=0;y<hk.getHeight();y++) for (int x=0;x<hk.getWidth();x++){int al=hk.getRGB(x,y)>>>24; al=Math.min(255,al*3); tint.setRGB(x,y,(al<<24)|0x4DE1B0);}
  g.drawImage(tint,(W-w)/2,(H-h)/2,w,h,null); g.dispose();
  new File(a[1]).getParentFile().mkdirs(); ImageIO.write(out,"png",new File(a[1]));
}}
