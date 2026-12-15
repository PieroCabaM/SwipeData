package app.desliza.local;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.HashMap;

// Original sprites drawn on an integer grid. Render once per process at native resolution.
final class PixelArt {
 static final int COMPUTER=6, BIN=7, DISK=8;
 private static final HashMap<Integer,Bitmap> cache=new HashMap<>();
 private static final int K=0xff100e15, D=0xff403443, S=0xff827580, L=0xffd1c1bc,
   W=0xfffff3e3, R=0xffd62a52, P=0xffff8391, B=0xff811737, T=0xfffab467;
 private final Bitmap image;
 private final Canvas c;
 private final Paint p=new Paint();

 static Bitmap get(int icon){
  Bitmap result=cache.get(icon);
  if(result==null){
   PixelArt art=new PixelArt(icon==COMPUTER?48:20);
   art.draw(icon);
   result=art.image;
   cache.put(icon,result);
  }
  return result;
 }
 private PixelArt(int size){
  image=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
  c=new Canvas(image);
 }
 private void rect(int x,int y,int w,int h,int color){
  p.setColor(color);c.drawRect(x,y,x+w,y+h,p);
 }
 private void bevel(int x,int y,int w,int h,int face,int hi,int lo){
  rect(x,y,w,h,lo);rect(x,y,w-1,h-1,hi);rect(x+1,y+1,w-2,h-2,face);
 }
 private void star(int x,int y){
  rect(x-1,y,3,1,P);rect(x,y-2,1,5,P);rect(x,y,1,1,W);
 }
 private void draw(int icon){
  switch(icon){
   case COMPUTER:
    // CRT cabinet, glass, phosphor lines and a small heart.
    rect(5,41,39,3,K);rect(10,43,30,2,K);
    rect(6,4,35,29,K);bevel(7,5,33,26,L,W,S);
    bevel(10,8,27,19,D,S,W);rect(11,9,25,17,K);
    for(int y=10;y<26;y+=2)rect(12,y,23,1,0xff2b1825);
    rect(13,10,6,1,S);rect(12,11,1,3,S);
    rect(17,13,5,1,P);rect(25,13,5,1,P);
    rect(16,14,7,2,R);rect(24,14,7,2,R);
    rect(16,16,15,2,R);rect(17,14,3,1,W);rect(17,15,1,1,P);
    for(int i=0;i<7;i++){rect(17+i,18+i,13-2*i,1,R);rect(29-i,18+i,1,1,B);}
    rect(10,28,6,1,S);rect(34,28,2,1,R);
    bevel(16,31,15,3,S,L,D);
    bevel(6,34,35,6,L,W,S);
    rect(26,36,11,2,K);rect(9,36,3,2,B);rect(9,36,2,1,P);
    for(int i=0;i<4;i++)rect(15+i*2,36,1,2,S);
    bevel(4,40,29,5,S,W,D);
    for(int i=0;i<12;i++)rect(6+i*2,41,1,1,W);
    rect(12,43,12,1,L);bevel(36,41,6,4,L,W,S);
    star(3,15);star(43,7);star(44,27);break;
   case 0: // Photograph
    bevel(4,2,15,13,R,P,K);bevel(1,5,16,13,W,W,S);
    rect(3,7,12,8,0xff633657);rect(11,8,2,2,T);
    for(int i=0;i<5;i++)rect(3+i,14-i,9-2*i,1,P);
    for(int i=0;i<4;i++)rect(8+i,14-i,7-2*i,1,R);
    break;
   case 1:
    bevel(1,2,18,16,D,L,K);rect(4,4,12,12,B);
    for(int i=4;i<17;i+=3){rect(2,i,1,2,W);rect(17,i,1,2,W);}
    for(int i=0;i<5;i++)rect(8+i,6+i,1,9-i*2,W);
    break;
   case 2:
    bevel(4,1,13,18,L,W,S);rect(13,1,4,4,D);rect(13,2,3,3,W);
    for(int y=6;y<=10;y+=2)rect(6,y,8,1,S);
    bevel(1,12,11,5,R,P,B);rect(3,14,7,1,W);break;
   case 3:
    bevel(1,4,8,5,T,W,B);bevel(1,6,18,12,0xffc76f42,T,B);
    bevel(1,8,18,10,T,W,B);
    for(int i=0;i<8;i++)rect(9+i%2,6+i,2,1,D);
    bevel(9,13,4,4,S,W,D);rect(10,14,2,1,K);break;
   case 4:
    rect(6,4,2,11,P);rect(15,2,2,11,R);
    for(int i=0;i<3;i++)bevel(6+4*i,4-i,5,4,R,P,B);
    rect(2,13,6,4,R);rect(1,14,6,3,P);rect(2,17,4,1,B);
    rect(11,11,6,4,R);rect(10,12,6,3,P);rect(11,15,4,1,B);break;
   case 5:
    bevel(2,2,8,6,L,W,S);bevel(2,5,16,12,S,L,D);
    bevel(1,7,18,11,L,W,S);rect(5,12,2,2,B);rect(9,12,2,2,B);rect(13,12,2,2,B);break;
   case BIN:
    bevel(4,7,12,12,L,W,S);bevel(7,1,6,4,P,W,B);bevel(2,4,16,3,R,P,B);
    for(int x=6;x<15;x+=3)rect(x,9,1,7,D);
    break;
   case DISK:
    bevel(1,1,18,18,R,P,B);bevel(5,1,10,7,L,W,S);rect(11,2,2,5,D);
    rect(4,11,12,7,W);rect(6,13,8,1,S);rect(6,15,6,1,S);break;
  }
 }
}
