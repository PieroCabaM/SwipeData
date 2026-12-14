package app.desliza.local;
import java.io.File;
import java.util.Arrays;
class FilterTest {
 static Main.Item item(String path){return new Main.Item(new File(path));}
 public static void main(String[] args){
  Main.Deck d=new Main.Deck();
  Main.Item a=item("/Pictures/photo.JPG"), b=item("/Pictures/art.webp"), c=item("/Movies/demo.mp4");
  d.all.addAll(Arrays.asList(a,b,c,item("/WhatsApp/Media/WhatsApp Stickers/test.webp"),item("/Download/STK-20260101-WA0001.WEBP")));
  d.hideStickers=true; d.rebuild();
  assert d.list.equals(Arrays.asList(a,b,c));
  d.advance();
  d.allowed.add("webp"); d.rebuild();
  assert d.index==0 && d.list.equals(Arrays.asList(b));
  d.advance(); d.allowed.add("jpg"); d.rebuild();
  assert d.index==2 && d.undo()==b;
  d.hideStickers=false; d.allowed.clear(); d.rebuild();
  assert d.index==1 && d.list.size()==5;
  Main.Deck docs=new Main.Deck();
  docs.all.addAll(Arrays.asList(item("file.PDF"),item("file.zip"),item("file.rar")));
  docs.allowed.addAll(Arrays.asList("pdf","rar"));docs.rebuild();
  assert docs.list.size()==2 && docs.list.get(1).ext.equals("rar");
  String hash="ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789abcdefg=.webp";
  String wa="/Android/media/com.whatsapp/WhatsApp/";
  Main.Item guess=item(wa+hash);
  assert guess.sticker && !guess.stickerFolder;
  assert item(wa+"Media/WhatsApp Stickers/"+hash).stickerFolder;
  assert !item(wa+"vacaciones.webp").sticker;
  assert !item("/Download/"+hash).sticker;
  d.hideStickers=true;
  assert !d.matches(guess);
  d.hideStickers=false;
  assert d.matches(guess);
  System.out.println("OK");
 }
}
