import java.awt.*; import java.awt.image.BufferedImage; import javax.imageio.ImageIO; import java.io.File;
/** Cuts the white HK letters out of icon.png into a transparent glyph (font + nametag badge). Run: java tools/HkGlyphGen.java icon.png assets/hook/textures/font/hk.png 128 (and assets/hook/textures/gui/hk_badge.png 64) */
public class HkGlyphGen { public static void main(String[] a) throws Exception {
  BufferedImage src = ImageIO.read(new File(a[0]));
  int x0=9999,y0=9999,x1=-1,y1=-1;
  for (int y=0;y<src.getHeight();y++) for (int x=0;x<src.getWidth();x++){int c=src.getRGB(x,y);int l=((c>>16)&255)+((c>>8)&255)+(c&255);if(l>380){x0=Math.min(x0,x);y0=Math.min(y0,y);x1=Math.max(x1,x);y1=Math.max(y1,y);}}
  int W=Integer.parseInt(a.length>2?a[2]:"128"),H=64;
  BufferedImage alpha = new BufferedImage(x1-x0+1,y1-y0+1,BufferedImage.TYPE_INT_ARGB);
  for (int y=y0;y<=y1;y++) for (int x=x0;x<=x1;x++){int c=src.getRGB(x,y);int l=(((c>>16)&255)+((c>>8)&255)+(c&255))/3;alpha.setRGB(x-x0,y-y0,(l<<24)|0xFFFFFF);}
  BufferedImage out = new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);
  Graphics2D g = out.createGraphics();
  g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
  g.setRenderingHint(RenderingHints.KEY_RENDERING,RenderingHints.VALUE_RENDER_QUALITY);
  float s=Math.min((W-4f)/alpha.getWidth(),(H-4f)/alpha.getHeight());
  int w=Math.round(alpha.getWidth()*s),h=Math.round(alpha.getHeight()*s);
  g.drawImage(alpha,(W-w)/2,(H-h)/2,w,h,null); g.dispose();
  ImageIO.write(out,"png",new File(a[1]));
}}
