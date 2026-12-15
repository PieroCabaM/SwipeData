package app.desliza.local;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.widget.ImageView;
import android.widget.TextView;

/** A separate touch surface so inspecting a photo can never mark the file. */
final class ZoomPhoto extends ImageView {
 private final Matrix transform=new Matrix();
 private final ScaleGestureDetector pinch;
 private final GestureDetector taps;
 private final TextView indicator;
 private float zoom=1, dx,dy,lastX,lastY;
 private boolean dragging;

 ZoomPhoto(Context context,TextView indicator){
  super(context);
  this.indicator=indicator;
  setScaleType(ScaleType.MATRIX);
  pinch=new ScaleGestureDetector(context,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
   @Override public boolean onScale(ScaleGestureDetector d){
    scale(zoom*d.getScaleFactor(),d.getFocusX(),d.getFocusY());
    return true;
   }
  });
  pinch.setQuickScaleEnabled(false);
  taps=new GestureDetector(context,new GestureDetector.SimpleOnGestureListener(){
   @Override public boolean onDown(MotionEvent e){return true;}
   @Override public boolean onDoubleTap(MotionEvent e){
    scale(zoom>1.01f?1:3,e.getX(),e.getY());return true;
   }
  });
  taps.setIsLongpressEnabled(false);
 }

 void display(Drawable next){
  Drawable old=getDrawable();
  if(old instanceof Animatable)((Animatable)old).stop();
  setImageDrawable(next);
  if(next instanceof Animatable)((Animatable)next).start();
  updateMatrix();
 }
 void step(float factor){scale(zoom*factor,getWidth()/2f,getHeight()/2f);}
 void fit(){scale(1,0,0);}
 private void scale(float value,float x,float y){
  if(getDrawable()==null||!Float.isFinite(value))return;
  float next=Math.max(1,Math.min(8,value));
  float ratio=next/zoom;
  // Hold the image point beneath the pinch or double tap in place.
  dx=dx*ratio+(x-getWidth()/2f)*(1-ratio);
  dy=dy*ratio+(y-getHeight()/2f)*(1-ratio);
  zoom=next;
  updateMatrix();
 }
 @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
  super.onSizeChanged(w,h,oldW,oldH);
  if(oldW>0&&oldH>0){dx*=w/(float)oldW;dy*=h/(float)oldH;}
  updateMatrix();
 }
 private void updateMatrix(){
  Drawable image=getDrawable();
  if(image==null||getWidth()==0||getHeight()==0)return;
  int w=image.getIntrinsicWidth(),h=image.getIntrinsicHeight();
  if(w<=0||h<=0)return;
  float s=zoom*Math.min(getWidth()/(float)w,getHeight()/(float)h);
  float x=(getWidth()-w*s)/2f,y=(getHeight()-h*s)/2f;
  dx=x>=0?0:Math.max(x,Math.min(-x,dx));
  dy=y>=0?0:Math.max(y,Math.min(-y,dy));
  transform.setScale(s,s);
  transform.postTranslate(x+dx,y+dy);
  setImageMatrix(transform);
  String text=Math.round(zoom*100)+" %";
  if(!text.contentEquals(indicator.getText()))indicator.setText(text);
 }
 @Override public boolean onTouchEvent(MotionEvent event){
  taps.onTouchEvent(event);
  pinch.onTouchEvent(event);
  switch(event.getActionMasked()){
   case MotionEvent.ACTION_DOWN:
    lastX=event.getX();lastY=event.getY();dragging=true;break;
   case MotionEvent.ACTION_POINTER_DOWN:dragging=false;break;
   case MotionEvent.ACTION_POINTER_UP:
    if(event.getPointerCount()==2){
     int remaining=1-event.getActionIndex();
     lastX=event.getX(remaining);lastY=event.getY(remaining);dragging=true;
    }
    break;
   case MotionEvent.ACTION_MOVE:
    if(dragging&&event.getPointerCount()==1&&zoom>1){
     dx+=event.getX()-lastX;dy+=event.getY()-lastY;updateMatrix();
    }
    lastX=event.getX();lastY=event.getY();break;
   case MotionEvent.ACTION_UP:
   case MotionEvent.ACTION_CANCEL:dragging=false;break;
  }
  return true;
 }
}
