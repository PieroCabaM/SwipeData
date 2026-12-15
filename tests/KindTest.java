package app.desliza.local;
import java.io.File;
import java.util.Arrays;
import static app.desliza.local.Main.Kind.*;

class KindTest {
 public static void main(String[] args) {
  assert identify("heic","null")==PHOTO;
  assert identify("webp","image/webp")==PHOTO;
  assert identify("mov","null")==VIDEO;
  assert identify("note","audio/ogg")==AUDIO;
  assert identify("pdf","application/pdf")==DOCUMENT;
  assert identify("rar","null")==ARCHIVE && identify("zip","application/zip")==ARCHIVE;
  assert identify("apk","null")==OTHER;
  assert read("PHOTO")==PHOTO && read("Unknown")==null && read(null)==null;
  Main.Item one=new Main.Item(new File("/photos/image.JPG"));
  Main.Item two=new Main.Item(new File("/photos/clip.mp4"));
  Main.Item sticker=new Main.Item(new File("/WhatsApp/Media/WhatsApp Stickers/test.webp"));
  Main.Deck d=new Main.Deck();
  d.all.addAll(Arrays.asList(one,two,sticker));
  d.hideStickers=true;d.kind=PHOTO;d.rebuild();
  assert d.list.size()==1 && d.list.get(0)==one;
  d.advance();d.kind=VIDEO;d.rebuild();
  assert d.index==0 && d.list.size()==1 && d.list.get(0)==two;
  d.kind=PHOTO;d.rebuild();
  assert d.index==1 && d.seen.contains(one);
  d.hideStickers=false;d.rebuild();
  assert d.list.get(d.index)==sticker;
  d.kind=null;d.allowed.add("mp4");d.rebuild();
  assert d.list.size()==1 && d.list.get(0)==two;
  System.out.println("Types OK");
 }
}
