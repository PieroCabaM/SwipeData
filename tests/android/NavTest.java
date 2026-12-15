package app.desliza.local;
import android.view.*;
import android.widget.*;
import android.app.*;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=35,qualifiers="es-rES-w360dp-h800dp-xhdpi")
public class NavTest {
 static View find(View r,String s){
  if(r instanceof TextView && s.contentEquals(((TextView)r).getText()))return r;
  if(r instanceof ViewGroup){
   ViewGroup group=(ViewGroup) r;
   for(int i=0;i<group.getChildCount();i++){
    View result=find(group.getChildAt(i),s);
    if(result!=null)return result;
   }
  }
  return null;
 }
 static void click(Main m,String name){
  View v=find(m.screen,name);
  assertNotNull(name,v);
  while(!v.isClickable())v=(View)v.getParent();
  assertTrue(v.performClick());
 }
 static Main.Item item(String name,long size){
  return new Main.Item(new File("/storage/emulated/0/Download/"+name){
    public long length(){return size;}
    public long lastModified(){return 1;}
  });
 }
 static Main.Deck media(){
  Main.Deck d=new Main.Deck(); d.all.add(item("A.png",500));
  d.all.add(item("B.mp4",999));d.all.add(item("C.png",345));
  return d;
 }
 static Main.Deck docs(){
  Main.Deck d=new Main.Deck(); d.all.add(item("A.rar",2000000));d.all.add(item("B.zip",150000));
  d.all.add(item("C.pdf",500000));d.all.add(item("D.opus",800));return d;
 }
 static void idle(){Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();}
 @Test public void navigate()throws Exception{
  Main m=Robolectric.buildActivity(Main.class).create().get();
  m.started=true;
  m.resumeQueue(media(),docs(),m.generation);idle();
  assertFalse(m.reviewing);
  click(m,"Empezar");assertTrue(m.reviewing);
  click(m,"Inicio");click(m,"Comprimidos");
  assertEquals(2,m.deck.list.size());
  click(m,"Eliminar");assertEquals(2000000,m.pending.bytes());
  assertNotNull(find(m.screen,m.amount(2000000)+" por borrar"));
  click(m,"Deshacer");assertEquals(0,m.pending.bytes());
  click(m,"Eliminar");m.onBackPressed();click(m,"Continuar");
  assertEquals("B.zip",m.deck.list.get(m.deck.index).file.getName());
  click(m,"Inicio");click(m,"Fotos");assertEquals(2,m.deck.list.size());
  click(m,"Eliminar");assertEquals(2000500,m.pending.bytes());
  Main.storage.submit(()->{}).get();
  Main.Deck g=media(); g.kind=Main.Kind.PHOTO;
  m.resumeQueue(g,docs(),m.generation);idle();
  assertEquals(2000500,m.pending.bytes());
  click(m,"Continuar");assertEquals("C.png",m.deck.list.get(m.deck.index).file.getName());
  click(m,"Inicio");click(m,"Revisar");idle();
  AlertDialog review=(AlertDialog)m.activeDialog;
  ListView list=review.getListView();
  assertEquals(2,list.getCount());
  list.performItemClick(list.getChildAt(0),0,0);idle();
  review.getButton(AlertDialog.BUTTON_NEUTRAL).performClick();idle();
  assertEquals(1,m.pending.size());
  assertFalse(m.reviewing);
  click(m,"Filtrar por extensión");idle();
  AlertDialog choose=(AlertDialog)m.activeDialog;
  ListView types=choose.getListView();
  types.performItemClick(types.getChildAt(1),1,1);idle();
  AlertDialog filters=(AlertDialog)m.activeDialog;
  assertNotSame(choose,filters);
  filters.getButton(AlertDialog.BUTTON_NEUTRAL).performClick();idle();
  ListView extensions=filters.getListView();
  extensions.performItemClick(extensions.getChildAt(1),1,1);
  filters.getButton(AlertDialog.BUTTON_POSITIVE).performClick();idle();
  assertTrue(m.reviewing);assertSame(m.files,m.deck);assertEquals(1,m.deck.list.size());
  assertEquals("pdf",m.deck.list.get(0).ext);
  assertEquals(1,m.pending.size());
 }
}
