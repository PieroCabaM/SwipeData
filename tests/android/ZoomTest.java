package app.desliza.local;

import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import java.io.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=35,qualifiers="es-rES-w360dp-h800dp-xhdpi")
public class ZoomTest {
 private static void layout(View view,int width,int height){
  view.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
               View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
  view.layout(0,0,width,height);
 }
 private float[] matrix(ZoomPhoto view){
  float[] values=new float[9];view.getImageMatrix().getValues(values);return values;
 }
 private void send(ZoomPhoto view,int action,long time,float... xs){
  int count=xs.length;
  MotionEvent.PointerProperties[] props=new MotionEvent.PointerProperties[count];
  MotionEvent.PointerCoords[] coords=new MotionEvent.PointerCoords[count];
  for(int i=0;i<count;i++){
   props[i]=new MotionEvent.PointerProperties();props[i].id=i;
   props[i].toolType=MotionEvent.TOOL_TYPE_FINGER;
   coords[i]=new MotionEvent.PointerCoords();coords[i].x=xs[i];coords[i].y=300;
   coords[i].pressure=1;coords[i].size=1;
  }
  MotionEvent e=MotionEvent.obtain(0,time,action,count,props,coords,0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);
  view.dispatchTouchEvent(e);e.recycle();
 }
 @Test public void pinchAndPanStayInsidePhoto(){
  Main m=Robolectric.buildActivity(Main.class).create().get();
  TextView indicator=new TextView(m);
  ZoomPhoto view=new ZoomPhoto(m,indicator);
  layout(view,600,600);
  view.display(new BitmapDrawable(m.getResources(),Bitmap.createBitmap(600,600,Bitmap.Config.ARGB_8888)));
  send(view,MotionEvent.ACTION_DOWN,10,180);
  send(view,MotionEvent.ACTION_POINTER_DOWN|256,30,180,420);
  send(view,MotionEvent.ACTION_MOVE,45,110,490);
  send(view,MotionEvent.ACTION_MOVE,65,20,580);
  float amount=matrix(view)[0];assertTrue(amount>1);
  send(view,MotionEvent.ACTION_MOVE,85,90,510);
  assertTrue(matrix(view)[0]<amount);
  send(view,MotionEvent.ACTION_POINTER_UP|256,95,90,510);
  send(view,MotionEvent.ACTION_UP,110,90);
  view.fit();view.step(2);assertEquals("200 %",indicator.getText().toString());
  assertEquals(-300,matrix(view)[2],.1);
  send(view,MotionEvent.ACTION_DOWN,1000,60);
  send(view,MotionEvent.ACTION_MOVE,1016,590);
  assertEquals(0,matrix(view)[2],.1);
  send(view,MotionEvent.ACTION_UP,1020,590);
  view.step(10);assertEquals(8,matrix(view)[0],.1);
  view.step(.01f);assertEquals(1,matrix(view)[0],.1);
  send(view,MotionEvent.ACTION_DOWN,2000,250);
  send(view,MotionEvent.ACTION_UP,2020,250);
  send(view,MotionEvent.ACTION_DOWN,2110,250);
  send(view,MotionEvent.ACTION_UP,2140,250);
  assertEquals(3,matrix(view)[0],.1);assertEquals(-500,matrix(view)[2],.1);
  view.fit();assertEquals(0,matrix(view)[2],.1);
 }
 @Test public void inspectAndCloseWithoutChangingSelection() throws Exception{
  Main m=Robolectric.buildActivity(Main.class).create().get();
  File file=new File(m.getCacheDir(),"imagen_de_prueba_con_un_nombre_muy_largo.png");
  try(FileOutputStream out=new FileOutputStream(file)){
   Bitmap.createBitmap(2200,1400,Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG,100,out);
  }
  Main.Item item=new Main.Item(file);
  m.gallery.all.add(item);m.gallery.rebuild();m.show();
  m.worker.submit(()->{}).get();
  Shadows.shadowOf(Looper.getMainLooper()).idle();
  Main.SwipeZone zone=m.screen.findViewWithTag("swipe-zone");
  m.openPhoto(item,zone.pic);
  m.worker.submit(()->{}).get();
  Shadows.shadowOf(Looper.getMainLooper()).idle();
  View content=m.activeDialog.findViewById(android.R.id.content);
  layout(content,720,1280);
  ZoomPhoto photo=content.findViewWithTag("photo-zoom");
  assertNotNull(photo);
  assertTrue(photo.getDrawable().getIntrinsicWidth()>1600);
  float original=matrix(photo)[0];
  button(content,"+").performClick();assertEquals(original*2,matrix(photo)[0],.001);
  button(content,"−").performClick();assertEquals(original,matrix(photo)[0],.001);
  button(content,"+").performClick();button(content,"Ajustar").performClick();
  assertEquals(original,matrix(photo)[0],.001);
  button(content,"Cerrar").performClick();Shadows.shadowOf(Looper.getMainLooper()).idle();
  assertNull(m.activeDialog);assertEquals(0,m.deck.index);assertTrue(m.pending.isEmpty());
  assertSame(zone,m.screen.findViewWithTag("swipe-zone"));
 }
 private View button(View view,String label){
  if(view instanceof TextView&&label.contentEquals(((TextView)view).getText()))return view;
  if(view instanceof ViewGroup){
   ViewGroup group=(ViewGroup)view;
   for(int i=0;i<group.getChildCount();i++){
    View child=button(group.getChildAt(i),label);if(child!=null)return child;
   }
  }
  return null;
 }
}
