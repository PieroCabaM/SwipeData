package app.desliza.local;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.graphics.pdf.PdfRenderer;
import android.media.ThumbnailUtils;
import android.net.Uri;
import android.os.*;
import android.os.storage.*;
import android.provider.Settings;
import android.text.format.Formatter;
import android.util.Size;
import android.view.*;
import android.webkit.MimeTypeMap;
import android.widget.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;

public class Main extends Activity {
 static final int BG=0xff19171b, PANEL=0xff343136, RED=0xffff889b, WHITE=0xfffff5f4, DIM=0xffcfc5cb;
 enum Kind {
  PHOTO("Fotos"), VIDEO("Videos"), DOCUMENT("Documentos"), ARCHIVE("Comprimidos"),
  AUDIO("Audio"), OTHER("Otros");
  final String label;
  Kind(String label){this.label=label;}
  boolean media(){return this==PHOTO||this==VIDEO;}
  static Kind read(String name){
   for(Kind k:values())if(k.name().equals(name))return k;
   return null;
  }
  private static final Map<String,Kind> FORMATS=new HashMap<>();
  static {
   register(VIDEO,"mkv mov m4v avi webm mp4 3gp");
   register(PHOTO,"jpg jpeg png gif bmp heif heic avif dng webp");
   register(AUDIO,"mp3 wav flac m4a aac ogg opus wma amr");
   register(ARCHIVE,"zip rar 7z gz bz2 xz tar tgz zst lz4 cab");
   register(DOCUMENT,"pdf doc docx docm xls xlsx xlsm ppt pptx pptm odt ods odp txt rtf csv epub md pages numbers key");
  }
  private static void register(Kind kind,String suffixes){
   for(String ext:suffixes.split(" "))FORMATS.put(ext,kind);
  }
  static Kind identify(String ext,String mime){
   if(mime.startsWith("video/"))return VIDEO;
   if(mime.startsWith("image/"))return PHOTO;
   if(mime.startsWith("audio/"))return AUDIO;
   return FORMATS.getOrDefault(ext,mime.startsWith("text/")?DOCUMENT:OTHER);
  }
 }
 static class Item {
  final Kind kind;
  final File file;
  final long size,date;
  final String ext,key;
  final boolean video,image,sticker,stickerFolder;
  Item(File f){
   file=f; size=f.length(); date=f.lastModified();
   key=size+":"+date+":"+f.getAbsolutePath();
   String n=f.getName();
   ext=n.contains(".")?n.substring(n.lastIndexOf('.')+1).toLowerCase(Locale.ROOT):"";
   String path=f.getPath().toLowerCase(Locale.ROOT);
   boolean whatsapp=path.contains("/com.whatsapp/")||path.contains("/com.whatsapp.w4b/")
     ||path.contains("/whatsapp/")||path.contains("/whatsapp business/");
   stickerFolder=path.contains("/whatsapp stickers/")||path.contains("/whatsapp business stickers/")
     ||(whatsapp&&path.contains("/stickers/"));
   sticker=stickerFolder||(ext.equals("webp")&&(n.toLowerCase(Locale.ROOT).startsWith("stk-")
     ||(whatsapp&&n.matches("(?i)[a-z0-9+_-]{43}=\\.webp"))));
   String mime=String.valueOf(MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext));
   kind=Kind.identify(ext,mime);
   video=kind==Kind.VIDEO;image=kind==Kind.PHOTO;
  }
  boolean delete(){
   return file.isFile()&&!Files.isSymbolicLink(file.toPath())&&file.length()==size&&file.lastModified()==date&&file.delete();
  }
 }
 static class Deck {
  ArrayList<Item> list=new ArrayList<>();
  ArrayList<Item> all=new ArrayList<>();
  LinkedHashSet<Item> seen=new LinkedHashSet<>();
  Set<String> allowed=new HashSet<>();
  Kind kind;
  boolean hideStickers;
  int index;
  boolean matches(Item i){
   return (kind==null||kind==i.kind)&&(!hideStickers||!i.sticker)&&(allowed.isEmpty()||allowed.contains(i.ext));
  }
  void rebuild(){
   list.clear();
   for(Item i:seen)if(matches(i))list.add(i);
   index=list.size();
   for(Item i:all)if(!seen.contains(i)&&matches(i))list.add(i);
  }
  void advance(){seen.add(list.get(index++));}
  Item undo(){Item i=list.get(--index);seen.remove(i);return i;}
 }
 Deck gallery=new Deck(), files=new Deck(), deck=gallery;
 Selection pending=new Selection();
 ExecutorService worker=Executors.newSingleThreadExecutor();
 volatile int generation;
 boolean started;
 Dialog activeDialog;
 LinearLayout root,screen;
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 Typeface pixel;
 static final int WINE=0xff841b38, LIGHT=0xffff8799, INK=0xff100e12;
 // Two stepped edges, reversed for pressed buttons and recessed panels.
 Drawable edge(int fill,boolean inset){
  return new Drawable(){
   Paint paint=new Paint();
   public void draw(Canvas c){
    Rect b=getBounds(); int u=dp(1);
    int hi=fill==WINE?0xffe4617c:0xff79747c, lo=0xff070609;
    paint.setColor(inset?hi:lo);c.drawRect(b,paint);
    paint.setColor(inset?lo:hi);c.drawRect(b.left,b.top,b.right-u,b.bottom-u,paint);
    paint.setColor(inset?0xff08070a:0xff211e24);c.drawRect(b.left+u,b.top+u,b.right-u,b.bottom-u,paint);
    paint.setColor(fill);c.drawRect(b.left+2*u,b.top+2*u,b.right-2*u,b.bottom-2*u,paint);
    if(fill==INK){
     paint.setColor(0xff30282f);
     for(int y=dp(8);y<b.height()-u;y+=dp(12))
      for(int x=dp(8);x<b.width()-u;x+=dp(12))c.drawRect(x,y,x+u,y+u,paint);
    }
   }
   public void setAlpha(int a){}
   public void setColorFilter(ColorFilter f){}
   public int getOpacity(){return PixelFormat.OPAQUE;}
  };
 }
 Drawable button(int bg){
  StateListDrawable states=new StateListDrawable();
  states.addState(new int[]{android.R.attr.state_pressed},edge(0xff501528,true));
  states.addState(new int[]{},edge(bg,false));return states;
 }
 TextView headline(String s,int size,int color){
  TextView v=label(s,size,color);v.setTypeface(pixel);v.setMaxLines(1);v.setEllipsize(android.text.TextUtils.TruncateAt.END);
  v.setAutoSizeTextTypeUniformWithConfiguration(13,size,1,android.util.TypedValue.COMPLEX_UNIT_SP);
  return v;
 }
 // Twelve-bit rows keep the glyph edges aligned with the pixel grid.
 static final int[][] GLYPHS={
  {0,4095,2049,2305,2049,2065,2617,3445,4067,2049,4095,0},
  {0,3840,2304,2558,2050,4095,2049,2049,2049,4095,0,0},
  {4095,2049,1026,516,264,144,144,144,144,160,192,0},
  {240,144,4095,0,1026,1170,1170,1170,1170,1026,1026,1022},
  {0,0,256,768,1792,4095,4095,1792,768,256,0,0},
  {0,0,32,48,56,4095,4095,56,48,32,0,0},
  {0,0,256,768,2046,4095,1795,771,259,126,0,0},
  {4064,2096,2088,2108,2052,2532,2052,2532,2052,2052,4092,0},
  {0,1024,1536,1920,2016,2040,2040,2016,1920,1536,1024,0},
  {1008,1544,2116,2340,2548,2340,2116,1544,1020,14,7,3}
 };
 Drawable glyph(int id,int size,int tint){
  Bitmap b=Bitmap.createBitmap(12,12,Bitmap.Config.ARGB_8888);
  for(int y=0;y<12;y++)for(int x=0;x<12;x++)
   if((GLYPHS[id][y]&(2048>>x))!=0)b.setPixel(x,y,tint);
  BitmapDrawable d=new BitmapDrawable(getResources(),b);d.setFilterBitmap(false);
  d.setBounds(0,0,dp(size),dp(size));return d;
 }
 void meter(LinearLayout parent,int pos,int total){
  View bar=new View(this){
   Paint paint=new Paint();
   protected void onDraw(Canvas c){
    int u=dp(1),w=getWidth()-6*u,n=Math.max(1,w/dp(10));
    for(int k=0;k<n;k++){
     paint.setColor(total>0&&(long)k*total<(long)n*pos?0xffe34b69:0xff393239);
     c.drawRect(3*u+k*w/n,3*u,3*u+(k+1)*w/n-u,getHeight()-3*u,paint);
    }
   }
  };
  bar.setBackground(edge(BG,true));parent.addView(bar,-1,dp(14));
 }
 TextView label(String s,int size,int color){
  TextView v=new TextView(this); v.setText(s); v.setTextSize(size); v.setTextColor(color);
  v.setGravity(Gravity.CENTER); v.setTypeface(Typeface.create("sans-serif-medium",0)); return v;
 }
 LinearLayout row(){
  LinearLayout r=new LinearLayout(this); root.addView(r,-1,dp(56)); return r;
 }
 void action(LinearLayout r,String s,int bg,int fg,Runnable fn){action(r,s,bg,fg,-1,fn);}
 void action(LinearLayout r,String s,int bg,int fg,int icon,Runnable fn){
  TextView t=headline(s,icon==2?21:24,fg); t.setBackground(button(bg));
  t.setPadding(dp(10),0,dp(10),0);
  if(icon>=0){
   Drawable g=glyph(icon,18,fg);t.setCompoundDrawablePadding(dp(5));
   t.setCompoundDrawables(icon==5?null:g,null,icon==5?g:null,null);
  }
   t.setOnClickListener(v->fn.run());
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1); p.setMargins(dp(3),dp(4),dp(3),dp(4)); r.addView(t,p);
 }
 Animatable animation;
 void stopAnimation(){
  if(animation!=null){animation.stop();animation=null;}
 }
 void reset(){
  reviewing=false;
  stopAnimation();
  generation++;
  screen=column();screen.setBackground(edge(BG,false));
  int p=dp(10);screen.setPadding(p,p,p,p);
  root=column();root.setGravity(Gravity.TOP);
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
  scroll.setVerticalScrollBarEnabled(false);scroll.addView(root);
  screen.addView(scroll,slot(0,1));
  setContentView(screen);
 }
 void center(String s){root.addView(label(s,18,WHITE),new LinearLayout.LayoutParams(-1,0,1));}
 protected void onCreate(Bundle b){
  super.onCreate(b); pixel=Typeface.createFromAsset(getAssets(),"Jersey10.ttf"); getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
 }
 protected void onResume(){
  super.onResume();
  if(!Environment.isExternalStorageManager()){
   started=false; reset(); root.addView(caption("SwipeData"));
   ImageView logo=new ImageView(this);logo.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));
   root.addView(logo,-1,dp(128));
   center("Revisa tus fotos, videos y archivos.\n\nPara verlos y eliminar los que elijas, activa el acceso a todos los archivos y vuelve aquí.\n\nTodo se procesa en tu celular.");
   action(row(),"Permitir acceso",WINE,WHITE,()->{
    try{startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:"+getPackageName())));}
    catch(ActivityNotFoundException e){startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));}
   });
  }else if(!started){started=true; scan(false);}
 }
 // Store the queue separately from individual decisions so a swipe only updates one row.
 static class History {
  final Map<String,Integer> order=new HashMap<>();
  final LinkedHashSet<String> reviewed=new LinkedHashSet<>();
  final Set<String> marked=new HashSet<>();
  void restore(Deck d,String cursor,Set<Item> batch){
   Map<String,Item> present=new HashMap<>();
   for(Item i:d.all)present.put(i.key,i);
   for(String id:reviewed){
    Item i=present.get(id);
    if(i!=null){d.seen.add(i);if(marked.contains(id))batch.add(i);}
   }
   // Stable sort keeps newly discovered files in the original date/size order.
   d.all.sort(Comparator.comparingInt(i->i.key.equals(cursor)?-2:order.getOrDefault(i.key,-1)));
   d.rebuild();
  }
 }
 static final ExecutorService storage=Executors.newSingleThreadExecutor();
 android.database.sqlite.SQLiteDatabase db;
 long sequence;
 String current(Deck d){return d.index<d.list.size()?d.list.get(d.index).key:"";}
 void remember(){
  getPreferences(MODE_PRIVATE).edit().putBoolean("documents",deck==files)
   .putString("photoCursor",current(gallery)).putString("fileCursor",current(files)).apply();
 }
 void record(Item i,boolean seen,boolean marked){
  if(db==null){saveError();return;}
  long rank=seen?++sequence:0;
  storage.execute(()->{
   try{
    db.execSQL("UPDATE queue SET reviewed=?,marked=? WHERE id=?",new Object[]{rank,marked?1:0,i.key});
   }catch(android.database.SQLException e){saveError();}
  });
 }
 void saveError(){
  runOnUiThread(()->{if(!isDestroyed())message("No se pudo guardar el progreso. Comprueba el espacio disponible.");});
 }
 void resumeQueue(Deck g,Deck f,int token){
  if(generation!=token)return;
  SharedPreferences prefs=getPreferences(MODE_PRIVATE);
  Selection batch=new Selection();
  History h=new History();
  try{
   if(db==null)db=getApplicationContext().openOrCreateDatabase("review.db",MODE_PRIVATE,null);
   db.execSQL("CREATE TABLE IF NOT EXISTS queue(id TEXT PRIMARY KEY,position INTEGER,reviewed INTEGER,marked INTEGER)");
   try(android.database.Cursor rows=db.rawQuery("SELECT id,position,reviewed,marked FROM queue ORDER BY reviewed",null)){
    while(rows.moveToNext()){
     String id=rows.getString(0);
     h.order.put(id,rows.getInt(1));
     if(rows.getLong(2)>0)h.reviewed.add(id);
     sequence=Math.max(sequence,rows.getLong(2));
     if(rows.getInt(3)!=0)h.marked.add(id);
    }
   }
   g.all.sort((a,b)->Long.compare(b.date,a.date));
   f.all.sort((a,b)->Long.compare(b.size,a.size));
   h.restore(g,prefs.getString("photoCursor",""),batch);
   h.restore(f,prefs.getString("fileCursor",""),batch);
   if(token!=generation)return;
   db.beginTransaction();
   try(android.database.sqlite.SQLiteStatement put=db.compileStatement("INSERT OR IGNORE INTO queue VALUES(?,?,0,0)");
       android.database.sqlite.SQLiteStatement move=db.compileStatement("UPDATE queue SET position=? WHERE id=?")){
     for(Deck d:new Deck[]{g,f}){
      int pos=0;
      for(Item i:d.all){
       Integer old=h.order.remove(i.key);
       if(old==null){put.bindString(1,i.key);put.bindLong(2,pos);put.execute();}
       else if(old!=pos){move.bindLong(1,pos);move.bindString(2,i.key);move.execute();}
       pos++;
      }
     }
    for(String missing:h.order.keySet())db.execSQL("DELETE FROM queue WHERE id=?",new Object[]{missing});
    db.setTransactionSuccessful();
   }finally{db.endTransaction();}
  }catch(android.database.SQLException e){
   saveError();g.rebuild();f.rebuild();
  }
  runOnUiThread(()->{
   if(token!=generation||isDestroyed())return;
   pending=batch;gallery=g;files=f;deck=prefs.getBoolean("documents",false)?f:g;
   if(returnToReview)show();else home();
  });
 }

 protected void onStop(){
  if(activeDialog!=null){activeDialog.dismiss();activeDialog=null;}
  super.onStop();
  started=false;
 }
 void scan(boolean keepReview){
  returnToReview=keepReview;reset();brand();
  LinearLayout loading=column();loading.setGravity(Gravity.CENTER);
  loading.addView(art(PixelArt.COMPUTER,110));
  loading.addView(headline("Buscando archivos…",26,WHITE),-1,dp(52));
  ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  progress.setIndeterminate(true);loading.addView(progress,dp(180),dp(16));
  root.addView(loading,slot(0,1)); int token=generation;
  worker.execute(()->{
   Deck g=new Deck(), f=new Deck();
   ArrayDeque<File> dirs=new ArrayDeque<>();
   for(StorageVolume v:getSystemService(StorageManager.class).getStorageVolumes()){
    File dir=v.getDirectory(); if(dir!=null)dirs.add(dir);
   }
   while(!dirs.isEmpty()){
    if(token!=generation)return;
    File dir=dirs.remove();
    File[] children=dir.listFiles(); if(children==null)continue;
    for(File child:children){
     if(child.isHidden()||Files.isSymbolicLink(child.toPath()))continue;
     if(child.isDirectory()){dirs.add(child);continue;}
     if(!child.isFile()||!child.canRead())continue;
     Item i=new Item(child); (i.image||i.video?g:f).all.add(i);
    }
   }
   SharedPreferences prefs=getPreferences(MODE_PRIVATE);
   g.kind=Kind.read(prefs.getString("galleryKind",""));f.kind=Kind.read(prefs.getString("filesKind",""));
   g.hideStickers=prefs.getBoolean("hideStickers",true);
   g.allowed.addAll(prefs.getStringSet("gallery",Collections.emptySet()));
   f.allowed.addAll(prefs.getStringSet("files",Collections.emptySet()));
   storage.execute(()->resumeQueue(g,f,token));
  });
 }
 // Home and review share a status bar. Reviewing the selection never changes the queue.
 boolean reviewing;
 boolean returnToReview;
 @SuppressWarnings("deprecation")
 @Override public void onBackPressed(){
  if(reviewing){home();return;}
  super.onBackPressed();
 }
 String titleFor(Deck d){
  if(d.kind!=null)return d.kind.label;
  if(d.allowed.size()==1)return extension(d.allowed.iterator().next());
  if(!d.allowed.isEmpty())return d.allowed.size()+" extensiones";
  return d==gallery?"Fotos y videos":"Archivos";
 }
 String number(int value){return java.text.NumberFormat.getIntegerInstance().format(value);}
 String amount(long bytes){return Formatter.formatFileSize(this,bytes);}
 String marked(int count){return number(count)+(count==1?" marcado":" marcados");}
 LinearLayout.LayoutParams slot(int height,float weight){
  return new LinearLayout.LayoutParams(-1,dp(height),weight);
 }
 LinearLayout.LayoutParams flexible(){return new LinearLayout.LayoutParams(0,-1,1);}
 LinearLayout column(){
  LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);v.setGravity(Gravity.CENTER_VERTICAL);return v;
 }
 TextView left(TextView v){
  v.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);v.setMaxLines(1);v.setEllipsize(android.text.TextUtils.TruncateAt.END);return v;
 }
 TextView small(String text,int color){
  TextView v=left(label(text,12,color));v.setTypeface(Typeface.MONOSPACE);
  v.setAutoSizeTextTypeUniformWithConfiguration(10,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
  return v;
 }
 ImageView art(int icon,int size){
  ImageView v=new ImageView(this);
  BitmapDrawable sprite=new BitmapDrawable(getResources(),PixelArt.get(icon));
  sprite.setFilterBitmap(false);v.setImageDrawable(sprite);
  v.setLayoutParams(new LinearLayout.LayoutParams(dp(size),dp(size)));
  v.setScaleType(ImageView.ScaleType.FIT_CENTER);
  return v;
 }
 LinearLayout ribbon(){
  LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);
  bar.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xff811631,0xffab2546,0xff52102c}));
  bar.setPadding(dp(7),dp(3),dp(7),dp(3));root.addView(bar,-1,dp(54));return bar;
 }
 void brand(){
  LinearLayout bar=ribbon();
  bar.addView(art(PixelArt.DISK,32));
  TextView title=left(headline("SwipeData",34,WHITE));title.setPadding(dp(9),0,0,0);
  bar.addView(title,flexible());
  TextView version=small("v1.7.0",0xffffd6dc);
  version.setGravity(Gravity.CENTER);version.setBackground(edge(0xff400f21,true));
  bar.addView(version,dp(62),dp(26));
 }
 void selectionBar(){
  LinearLayout status=new LinearLayout(this);
  status.setGravity(Gravity.CENTER_VERTICAL);
  status.setPadding(dp(12),dp(6),dp(7),dp(6));
  status.setBackground(edge(0xff27232a,true));
  status.addView(art(PixelArt.BIN,28));
  LinearLayout words=column();words.setPadding(dp(10),0,dp(6),0);
  words.addView(small(marked(pending.size()),DIM),-1,dp(19));
  words.addView(left(headline(amount(pending.bytes())+" por borrar",23,LIGHT)),-1,dp(27));
  status.addView(words,flexible());
  TextView review=headline("Revisar",22,WHITE);
  review.setBackground(button(PANEL));
  status.addView(review,dp(90),dp(48));
  status.setOnClickListener(v->review());
  status.setContentDescription(marked(pending.size())+", "+amount(pending.bytes())+" por borrar. Revisar selección");
  screen.addView(status,-1,dp(62));
 }
 void openKind(Kind kind){
  deck=kind.media()?gallery:files;
  deck.kind=kind;deck.allowed.clear();
  saveFilter(deck);deck.rebuild();show();
 }
 void saveFilter(Deck d){
  String section=d==gallery?"gallery":"files";
  SharedPreferences.Editor edit=getPreferences(MODE_PRIVATE).edit();
  if(d==gallery)edit.putBoolean("hideStickers",d.hideStickers);
  edit.putStringSet(section,new HashSet<>(d.allowed))
      .putString(section+"Kind",d.kind==null?"":d.kind.name()).apply();
 }
 void chooseExtensions(){
  activeDialog=new AlertDialog.Builder(this).setCustomTitle(caption("Filtrar por extensión"))
   .setItems(new String[]{"Fotos y videos","Archivos"},(dialog,index)->filters(index==0?gallery:files))
   .setNegativeButton("Cancelar",null).show();
 }
 void tile(LinearLayout row,Kind type,int count){
  LinearLayout tile=new LinearLayout(this);tile.setGravity(Gravity.CENTER_VERTICAL);
  tile.setBackground(button(PANEL));tile.setPadding(dp(9),dp(5),dp(8),dp(5));
  tile.addView(art(type.ordinal(),36));
  LinearLayout words=column();words.setPadding(dp(8),0,0,0);
  words.addView(left(headline(type.label,23,WHITE)),-1,dp(29));
  words.addView(small(number(count)+" por ver",DIM),-1,dp(18));
  tile.addView(words,flexible());tile.setOnClickListener(v->openKind(type));
  tile.setContentDescription(type.label+", "+number(count)+" por revisar");
  LinearLayout.LayoutParams slot=flexible();
  if(row.getChildCount()==0)slot.rightMargin=dp(4);else slot.leftMargin=dp(4);
  slot.setMargins(slot.leftMargin,dp(4),slot.rightMargin,dp(4));
  row.addView(tile,slot);
 }
 void home(){
  reset();brand();
  boolean compact=getResources().getConfiguration().screenHeightDp<664;
  root.addView(new Space(this),-1,dp(compact?4:10));
  LinearLayout panel=column();panel.setBackground(edge(INK,true));
  panel.setPadding(dp(14),dp(compact?3:9),dp(14),dp(compact?5:12));
  root.addView(panel,slot(compact?159:198,2));
  LinearLayout summary=new LinearLayout(this);summary.setGravity(Gravity.CENTER_VERTICAL);
  panel.addView(summary,slot(compact?82:90,1));
  LinearLayout copy=column();
  boolean first=gallery.seen.isEmpty()&&files.seen.isEmpty()&&!getPreferences(MODE_PRIVATE).contains("documents");
  copy.addView(small(first?"PRIMERA REVISIÓN":"ÚLTIMA SESIÓN",LIGHT),-1,dp(20));
  copy.addView(left(headline(titleFor(deck),34,WHITE)),-1,dp(40));
  copy.addView(small(progress(),DIM),-1,dp(22));summary.addView(copy,flexible());
  summary.addView(art(PixelArt.COMPUTER,compact?72:90));
  meter(panel,deck.index,deck.list.size());
  TextView go=headline(first?"Empezar":"Continuar",27,WHITE);
  go.setBackground(button(WINE));go.setPadding(dp(16),0,dp(16),0);
  go.setCompoundDrawables(null,null,glyph(5,20,WHITE),null);
  go.setOnClickListener(v->show());
  LinearLayout.LayoutParams lp=slot(50,0);lp.topMargin=dp(compact?5:11);panel.addView(go,lp);
  TextView section=left(headline("Explorar por tipo",26,WHITE));
  section.setPadding(dp(3),dp(6),0,0);root.addView(section,-1,dp(compact?34:44));
  int[] counts=new int[Kind.values().length];
  for(Deck d:new Deck[]{gallery,files})for(Item i:d.all){
   if(!d.seen.contains(i)&&!(i.sticker&&d.hideStickers))counts[i.kind.ordinal()]++;
  }
  LinearLayout line=null;
  for(Kind type:Kind.values()){
   if(type.ordinal()%2==0){line=new LinearLayout(this);root.addView(line,slot(compact?58:69,1));}
   tile(line,type,counts[type.ordinal()]);
  }
  action(row(),"Filtrar por extensión",BG,LIGHT,2,this::chooseExtensions);
  root.addView(new Space(this),-1,dp(compact?2:8));
  selectionBar();
 }
 String progress(){return number(deck.index)+" de "+number(deck.list.size())+" revisados";}
 void refresh(){if(reviewing)show();else home();}
 void reviewHeader(){
  LinearLayout bar=ribbon();
  TextView back=headline("Inicio",20,WHITE);back.setBackground(button(PANEL));
  back.setOnClickListener(v->home());bar.addView(back,dp(67),dp(48));
  TextView title=headline(titleFor(deck),26,WHITE);
  title.setPadding(dp(6),0,dp(6),0);bar.addView(title,flexible());
  TextView filter=headline("Filtro",20,WHITE);filter.setBackground(button(PANEL));
  filter.setOnClickListener(v->filters(deck));bar.addView(filter,dp(67),dp(48));
  LinearLayout counter=new LinearLayout(this);counter.setGravity(Gravity.CENTER_VERTICAL);
  counter.setPadding(dp(4),0,dp(4),0);root.addView(counter,-1,dp(32));
  counter.addView(small(progress(),DIM),flexible());
  int percent=deck.list.isEmpty()?0:(int)(100L*deck.index/deck.list.size());
  counter.addView(headline(percent+" %",20,LIGHT),dp(55),-1);
  meter(root,deck.index,deck.list.size());
 }
 String extension(String ext){return ext.isEmpty()?"Sin extensión":"."+ext;}
 TextView caption(String text){
  TextView title=label(text,25,WHITE);title.setTypeface(pixel);title.setBackground(edge(WINE,false));
  title.setPadding(dp(12),dp(10),dp(12),dp(10));return title;
 }
 void filters(Deck d){
  TreeMap<String,Integer> counts=new TreeMap<>();
  Set<String> selectedExtensions=new HashSet<>(d.allowed);
  for(Item i:d.all){
   counts.merge(i.ext,1,Integer::sum);
   if(reviewing&&d.kind==i.kind)selectedExtensions.add(i.ext);
  }
  for(String ext:d.allowed)counts.putIfAbsent(ext,0);
  ArrayList<String> types=new ArrayList<>(counts.keySet());
  int offset=d==gallery?1:0;
  String[] labels=new String[types.size()+offset];
  boolean[] checked=new boolean[labels.length];
  if(offset==1){labels[0]="Ocultar stickers de WhatsApp";checked[0]=d.hideStickers;}
  for(int n=0;n<types.size();n++){
   String ext=types.get(n);
   labels[n+offset]=extension(ext)+"  ("+counts.get(ext)+")";
   checked[n+offset]=selectedExtensions.isEmpty()||selectedExtensions.contains(ext);
  }
  AlertDialog dialog=new AlertDialog.Builder(this).setCustomTitle(caption("Filtrar por extensión"))
   .setMultiChoiceItems(labels,checked,(a,n,value)->checked[n]=value)
   .setNeutralButton("Ninguna",null).setNegativeButton("Cancelar",null)
   .setPositiveButton("Aplicar",null).create();
  activeDialog=dialog;dialog.show();
  Button toggle=dialog.getButton(DialogInterface.BUTTON_NEUTRAL);
  Runnable update=()->{
   boolean any=false;
   for(int n=offset;n<checked.length;n++)any|=checked[n];
   toggle.setText(any?"Ninguna":"Todas");
   dialog.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(any||types.isEmpty());
  };
  update.run();
  dialog.getListView().setOnItemClickListener((parent,v,n,id)->{
   checked[n]=dialog.getListView().isItemChecked(n);update.run();
  });
  toggle.setOnClickListener(v->{
   boolean select=toggle.getText().toString().equals("Todas");
   for(int n=offset;n<checked.length;n++){
    checked[n]=select;dialog.getListView().setItemChecked(n,select);
   }
   update.run();
  });
  dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
   d.allowed.clear();
   for(int n=0;n<types.size();n++)if(checked[n+offset])d.allowed.add(types.get(n));
   if(d.allowed.size()==types.size())d.allowed.clear();
   deck=d;d.kind=null;
   if(d==gallery)d.hideStickers=checked[0];
   saveFilter(d);
   d.rebuild();dialog.dismiss();show();
  });
 }
 void show(){
  remember();reset();reviewing=true;reviewHeader();
  int pos=deck.index,total=deck.list.size();
  SwipeZone zone=null;
  if(pos==total){
   center(total==0?"Sin resultados. Revisa el filtro.":"✓  Terminaste esta sección");
   if(pending.isEmpty()){
    action(row(),"Buscar nuevos",WINE,WHITE,()->scan(true));
    if(pos>0)action(row(),"Revisar de nuevo",PANEL,WHITE,()->{
     ArrayList<Item> resetItems=new ArrayList<>(deck.list);
     storage.execute(()->{
      if(db==null)return;
      try{
       db.beginTransaction();
       try{
        for(Item i:resetItems)db.execSQL("UPDATE queue SET reviewed=0,marked=0 WHERE id=?",new Object[]{i.key});
        db.setTransactionSuccessful();
       }finally{db.endTransaction();}
      }catch(android.database.SQLException e){saveError();}
     });
     deck.seen.removeAll(resetItems);deck.rebuild();show();
    });
   }
   else action(row(),"Revisar selección",WINE,WHITE,this::review);
  }else{
   Item i=deck.list.get(pos);
   FrameLayout card=new FrameLayout(this); card.setMinimumHeight(dp(175)); card.setBackground(edge(INK,true));card.setPadding(dp(4),dp(4),dp(4),dp(4));
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(175),1); p.setMargins(0,dp(10),0,dp(10)); ImageView pic=new ImageView(this);
   zone=new SwipeZone(i,card,pic);root.addView(zone,p);
   String type=i.ext.isEmpty()?"ARCHIVO":i.ext.toUpperCase(Locale.ROOT);
   TextView info=headline(type,40,LIGHT);
   info.setPadding(dp(12),dp(12),dp(12),dp(12)); if(!i.image&&!i.video&&!i.ext.equals("pdf")){
    LinearLayout filePanel=new LinearLayout(this);filePanel.setOrientation(LinearLayout.VERTICAL);
    filePanel.setGravity(Gravity.CENTER);filePanel.addView(art(i.kind.ordinal(),76));
    filePanel.addView(info,-1,dp(76));card.addView(filePanel,-1,-1);
   }else card.addView(info,-1,-1);
   pic.setScaleType(ImageView.ScaleType.FIT_CENTER); card.addView(pic,-1,-1);
   if(i.video||i.image||i.ext.equals("pdf")){
    TextView retry=headline("Reintentar",21,WHITE);retry.setBackground(button(WINE));
    retry.setVisibility(View.GONE);
    FrameLayout.LayoutParams rp=new FrameLayout.LayoutParams(dp(142),dp(44),Gravity.CENTER);
    rp.topMargin=dp(i.video?10:34);card.addView(retry,rp);
    retry.setOnClickListener(v->preview(i,pic,info,retry));
    preview(i,pic,info,retry);
   }
   if(i.sticker){
    TextView badge=headline(i.stickerFolder?"Sticker de WhatsApp":"Posible sticker de WhatsApp",20,WHITE);
    badge.setPadding(dp(9),0,dp(9),0);badge.setBackground(edge(WINE,false));
    card.addView(badge,new FrameLayout.LayoutParams(-2,dp(32),Gravity.TOP|Gravity.START));
   }
   LinearLayout details=new LinearLayout(this);details.setGravity(Gravity.CENTER_VERTICAL);
   TextView name=left(label(i.file.getName(),16,WHITE));
   name.setPadding(dp(4),0,dp(8),0);name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
   details.addView(name,flexible());
   TextView weight=headline(amount(i.size),22,LIGHT);weight.setTag("file-size");
   weight.setContentDescription("Tamaño del archivo: "+amount(i.size));
   weight.setBackground(edge(0xff321924,true));weight.setPadding(dp(6),0,dp(6),0);
   details.addView(weight,dp(110),dp(34));
   root.addView(details,-1,dp(38));
   TextView meta=small(i.file.getParent(),DIM);
   meta.setPadding(dp(4),0,dp(4),0);meta.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
   root.addView(meta,-1,dp(28));
   LinearLayout buttons=row();
   action(buttons,"Eliminar",WINE,WHITE,4,()->decide(i,true));
   action(buttons,"Mantener",PANEL,WHITE,5,()->decide(i,false));
  }
  LinearLayout footer=new LinearLayout(this);
  footer.setGravity(Gravity.CENTER_VERTICAL);
  TextView undo=headline("Deshacer",20,DIM);
  undo.setBackground(button(BG));undo.setEnabled(pos>0);undo.setAlpha(pos>0?1f:.45f);
  undo.setOnClickListener(v->{Item last=deck.undo();pending.remove(last);record(last,false,false);show();});
  footer.addView(undo,dp(90),dp(48));
  if(zone!=null&&zone.item.image){
   SwipeZone current=zone;
   action(footer,"Ampliar foto",PANEL,WHITE,9,()->openPhoto(current.item,current.pic));
  }else{
  String hint=deck.hideStickers?"Sin stickers":deck.kind==null?"Todas las extensiones":deck.kind.label;
  if(!deck.allowed.isEmpty()){
   ArrayList<String> extensions=new ArrayList<>();
   for(String ext:new TreeSet<>(deck.allowed))extensions.add(extension(ext));
   hint=extensions.size()>3?titleFor(deck):String.join(" · ",extensions);
  }
  TextView tip=small(hint,DIM);
  tip.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);tip.setPadding(dp(8),0,dp(5),0);footer.addView(tip,flexible());
  }
  root.addView(footer,-1,dp(55));
  selectionBar();
 }
 // Keep the touch surface and stamps fixed while the media card moves underneath.
 final class SwipeZone extends FrameLayout {
  final Item item;
  final FrameLayout card;
  final ImageView pic;
  boolean tapCandidate;
  final TextView remove,keep,watch,playHint;
  final int slop;
  float x,y;
  boolean active;
  TextView lastPulse;

  SwipeZone(Item item,FrameLayout card,ImageView pic){
   super(Main.this);
   this.item=item;this.card=card;this.pic=pic;
   setTag("swipe-zone");
   slop=ViewConfiguration.get(getContext()).getScaledTouchSlop();
   addView(card,-1,-1);
   if(item.video){
    playHint=label("▶   Desliza abajo para reproducir",14,WHITE);
    playHint.setBackground(button(WINE));
    playHint.setOnClickListener(v->play(item));
    addView(playHint,new FrameLayout.LayoutParams(-1,dp(48),Gravity.BOTTOM));
   }else playHint=null;
   remove=stamp("ELIMINAR",0xffff6379,4,Gravity.LEFT,-7);
   keep=stamp("MANTENER",0xff65efad,5,Gravity.RIGHT,7);
   watch=item.image?stamp("AMPLIAR",0xff85dfff,9,Gravity.CENTER_HORIZONTAL,0):
     item.video?stamp("REPRODUCIR",0xff85dfff,8,Gravity.CENTER_HORIZONTAL,0):null;
  }
  TextView stamp(String name,int color,int icon,int side,int angle){
   TextView v=headline(name,32,color);
   v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
   v.setAlpha(0);v.setRotation(angle);
   v.setPadding(dp(12),0,dp(12),0);
   boolean right=side==Gravity.RIGHT;
   Drawable arrow=glyph(icon,20,color);
   v.setCompoundDrawables(right?null:arrow,null,right?arrow:null,null);
   v.setCompoundDrawablePadding(dp(6));
   GradientDrawable face=new GradientDrawable();
   face.setColor(0xf2100e15);face.setStroke(dp(3),color);
   v.setBackground(face);
   FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(angle==0?204:184),dp(54),Gravity.TOP|side);
   lp.setMargins(dp(17),dp(item.sticker?51:25),dp(17),0);
   addView(v,lp);
   return v;
  }
  @Override public boolean onInterceptTouchEvent(MotionEvent e){
   // A tap still reaches Play or Retry. A drag starting there belongs to the card.
   switch(e.getActionMasked()){
    case MotionEvent.ACTION_DOWN:
     getParent().requestDisallowInterceptTouchEvent(true);
     card.animate().cancel();
     x=e.getX();y=e.getY();active=true;lastPulse=null;tapCandidate=item.image;
     feedback(null,0);move(0,0);
     break;
    case MotionEvent.ACTION_MOVE:
     if(Math.max(Math.abs(e.getX()-x),Math.abs(e.getY()-y))>slop){
      update(e);return true;
     }
     break;
    case MotionEvent.ACTION_POINTER_DOWN:
     cancel();return true;
   }
   return false;
  }
  void move(float dx,float dy){
   card.setTranslationX(dx);card.setTranslationY(dy);
   card.setRotation(dx/Math.max(1,getWidth())*13);
  }
  void feedback(TextView target,float fraction){
   remove.setAlpha(target==remove?fraction:0);
   keep.setAlpha(target==keep?fraction:0);
   if(watch!=null){
    watch.setAlpha(target==watch?fraction:0);
    if(playHint!=null)playHint.setAlpha(1-fraction);
   }
   if(target!=null){
    float scale=.85f+.15f*fraction;
    target.setScaleX(scale);target.setScaleY(scale);
   }
   // Re-arm away from the threshold so tiny hand movements don't repeat the tick.
   if(fraction<.75f)lastPulse=null;
   if(target!=null&&fraction>=1&&lastPulse!=target){
    tick(this);
    lastPulse=target;
   }
  }
  TextView update(MotionEvent e){
   float dx=e.getX()-x,dy=e.getY()-y;
   if(Math.hypot(dx,dy)>slop)tapCandidate=false;
   boolean horizontal=Math.abs(dx)>Math.abs(dy);
   float distance=horizontal?Math.abs(dx):dy;
   float threshold=horizontal?getWidth()*.23f:dp(60);
   TextView target=horizontal?(dx<0?remove:keep):watch;
   if(distance<=slop||target==null){
    move(0,0);feedback(null,0);return null;
   }
   move(horizontal?dx:0,horizontal?0:dy/3);
   feedback(target,Math.min(1,(distance-slop)/Math.max(1,threshold-slop)));
   return distance>=threshold?target:null;
  }
  void cancel(){
   active=false;
   feedback(null,0);
   card.animate().translationX(0).translationY(0).rotation(0).setDuration(150);
  }
  @Override public boolean onTouchEvent(MotionEvent e){
   if(!active)return true;
   switch(e.getActionMasked()){
    case MotionEvent.ACTION_MOVE:update(e);break;
    case MotionEvent.ACTION_UP:
     TextView choice=update(e);
     if(choice==remove||choice==keep){
      active=false;decide(item,choice==remove);
     }else{
      cancel();
      if(item.image&&(tapCandidate||choice==watch))openPhoto(item,pic);
      else if(item.video&&choice==watch)play(item);
     }
     break;
    case MotionEvent.ACTION_CANCEL:
    case MotionEvent.ACTION_POINTER_DOWN:cancel();break;
   }
   return true;
  }
 }
 void tick(View surface){surface.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);}
 void decide(Item i,boolean remove){
  if(remove)pending.add(i); deck.advance();record(i,true,remove); show();
 }
 Drawable imagePreview(File file) throws IOException {
  try{
   return ImageDecoder.decodeDrawable(ImageDecoder.createSource(file),(decoder,header,source)->{
    Size size=header.getSize();
    decoder.setTargetSampleSize(Math.max(1,(Math.max(size.getWidth(),size.getHeight())+1599)/1600));
   });
  }catch(IOException|RuntimeException failed){
   // Older decoders may still recover a static frame.
   try{
    Bitmap frame=decodeFrame(file,1200,1500000);
    if(frame!=null)return new BitmapDrawable(getResources(),frame);
   }catch(IOException|RuntimeException unavailable){
    // Try the system thumbnail below.
   }
   return new BitmapDrawable(getResources(),ThumbnailUtils.createImageThumbnail(file,new Size(640,640),null));
  }
 }
 Bitmap videoPreview(File file) throws IOException {
  try{return ThumbnailUtils.createVideoThumbnail(file,new Size(960,960),null);}
  catch(IOException|RuntimeException failed){
   try(android.media.MediaMetadataRetriever retriever=new android.media.MediaMetadataRetriever()){
    retriever.setDataSource(file.getPath());
    Bitmap frame=retriever.getScaledFrameAtTime(0,android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC,960,960);
    if(frame==null)throw new IOException();
    return frame;
   }
  }
 }
 Drawable mediaPreview(Item i) throws IOException {
  try{
   return i.video?new BitmapDrawable(getResources(),videoPreview(i.file)):imagePreview(i.file);
  }catch(IOException|RuntimeException failed){
   // Ask Android for an indexed thumbnail without importing or modifying the file.
   Uri collection=i.video?android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI:
     android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
   try(android.database.Cursor c=getContentResolver().query(collection,new String[]{"_id"},"_data=?",new String[]{i.file.getPath()},null)){
    if(c==null||!c.moveToFirst())throw failed;
    Uri uri=ContentUris.withAppendedId(collection,c.getLong(0));
    return new BitmapDrawable(getResources(),getContentResolver().loadThumbnail(uri,new Size(640,640),null));
   }
  }
 }
 void preview(Item i,ImageView pic,TextView info,TextView retry){
  int token=generation; info.setText("Cargando…");retry.setVisibility(View.GONE);
  worker.execute(()->{
   if(token!=generation)return;
   try{
    if(i.image||i.video){
     Drawable result=mediaPreview(i);
     runOnUiThread(()->{
      if(token!=generation)return;
      info.setText("");pic.setImageDrawable(result);
      if(result instanceof Animatable){animation=(Animatable)result;animation.start();}
     });
     return;
    }
    Bitmap b;
    try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(i.file,ParcelFileDescriptor.MODE_READ_ONLY);
             PdfRenderer pdf=new PdfRenderer(fd);
             PdfRenderer.Page page=pdf.openPage(0)){
     float scale=1200f/Math.max(page.getWidth(),page.getHeight());
     b=Bitmap.createBitmap(Math.max(1,(int)(page.getWidth()*scale)),Math.max(1,(int)(page.getHeight()*scale)),Bitmap.Config.ARGB_8888);
     b.eraseColor(Color.WHITE);page.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
    }
    runOnUiThread(()->{if(token==generation){info.setText("");pic.setImageBitmap(b);}});
   }catch(Exception err){
    String reason=!i.file.canRead()?"Archivo inaccesible":i.file.length()==0?"Archivo vacío":"No se pudo abrir";
    runOnUiThread(()->{
     if(token!=generation)return;
     info.setPadding(dp(8),0,dp(8),dp(i.video?78:50));
     info.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_NONE);
     info.setTextSize(21);info.setText(reason);retry.setVisibility(View.VISIBLE);
    });
   }
  });
 }
 // Some providers reject the direct file decoder but still support stream reads.
 Bitmap decodeFrame(File file,int maxSide,long pixels) throws IOException {
  BitmapFactory.Options opts=new BitmapFactory.Options();
  opts.inJustDecodeBounds=true;
  try(InputStream in=new BufferedInputStream(new FileInputStream(file))){
   BitmapFactory.decodeStream(in,null,opts);
  }
  int w=opts.outWidth,h=opts.outHeight;
  if(w<=0||h<=0)return null;
  opts.inJustDecodeBounds=false;opts.inSampleSize=1;
  while(Math.max(w,h)/opts.inSampleSize>maxSide||
        (long)(w/opts.inSampleSize)*(h/opts.inSampleSize)>pixels)opts.inSampleSize*=2;
  try(InputStream in=new BufferedInputStream(new FileInputStream(file))){
   return BitmapFactory.decodeStream(in,null,opts);
  }
 }
 Drawable detailImage(File file) throws IOException {
  // Limit memory use on large photos, especially animated stickers.
  long budget=Math.min(12000000L,Runtime.getRuntime().maxMemory()/20);
  try{
   return ImageDecoder.decodeDrawable(ImageDecoder.createSource(file),(decoder,header,source)->{
    Size size=header.getSize();
    int w=size.getWidth(),h=size.getHeight();
    long pixels=header.isAnimated()?Math.min(budget,2400000L):budget;
    double factor=Math.min(4096d/Math.max(w,h),Math.sqrt(pixels/((double)w*h)));
    if(factor<1)decoder.setTargetSize(Math.max(1,(int)(w*factor)),Math.max(1,(int)(h*factor)));
   });
  }catch(IOException|RuntimeException error){
   Bitmap frame=decodeFrame(file,4096,budget);
   if(frame==null)throw error;
   return new BitmapDrawable(getResources(),frame);
  }
 }
 void openPhoto(Item item,ImageView preview){
  if(!item.image||isFinishing()||isDestroyed()||(activeDialog!=null&&activeDialog.isShowing()))return;
  Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
  LinearLayout viewer=column();viewer.setBackgroundColor(INK);
  LinearLayout bar=new LinearLayout(this);
  bar.setBackground(edge(WINE,false));bar.setGravity(Gravity.CENTER_VERTICAL);
  bar.setPadding(dp(12),dp(4),dp(6),dp(4));
  TextView title=left(headline(item.file.getName(),22,WHITE));
  title.setPadding(0,0,dp(10),0);bar.addView(title,flexible());
  TextView close=headline("Cerrar",21,WHITE);close.setBackground(button(PANEL));
  close.setOnClickListener(v->dialog.dismiss());bar.addView(close,dp(76),dp(48));
  viewer.addView(bar,-1,dp(56));

  FrameLayout stage=new FrameLayout(this);viewer.addView(stage,slot(0,1));
  TextView status=label("Cargando foto…",16,DIM);
  stage.addView(status,-1,-1);
  TextView level=small("100 %",LIGHT);level.setGravity(Gravity.CENTER);
  ZoomPhoto photo=new ZoomPhoto(this,level);photo.setTag("photo-zoom");
  photo.setContentDescription(item.file.getName());
  stage.addView(photo,-1,-1);
  TextView tip=label("Pellizca para ampliar o reducir · Doble toque para alternar",12,DIM);
  tip.setPadding(dp(8),0,dp(8),0);viewer.addView(tip,-1,dp(38));
  LinearLayout controls=new LinearLayout(this);controls.setGravity(Gravity.CENTER_VERTICAL);
  controls.setBackgroundColor(BG);controls.setPadding(dp(4),0,dp(4),0);
  action(controls,"−",PANEL,WHITE,()->photo.step(.5f));
  controls.getChildAt(0).setContentDescription("Reducir");
  controls.addView(level,dp(64),dp(48));
  action(controls,"+",PANEL,WHITE,()->photo.step(2));
  controls.getChildAt(2).setContentDescription("Ampliar");
  action(controls,"Ajustar",WINE,WHITE,photo::fit);
  viewer.addView(controls,-1,dp(56));

  // Display a separate wrapper for the thumbnail until a larger decode is ready.
  if(preview.getDrawable() instanceof BitmapDrawable){
   Bitmap bitmap=((BitmapDrawable)preview.getDrawable()).getBitmap();
   photo.display(new BitmapDrawable(getResources(),bitmap));
   status.setText("");
  }
  dialog.setContentView(viewer);
  dialog.setOnDismissListener(d->{
   photo.display(null);
   if(activeDialog==dialog)activeDialog=null;
  });
  activeDialog=dialog;dialog.show();
  int token=generation;
  worker.execute(()->{
   if(token!=generation)return;
   try{
    Drawable image=detailImage(item.file);
    runOnUiThread(()->{
     if(token!=generation||!dialog.isShowing())return;
     status.setText("");photo.display(image);
    });
   }catch(IOException|RuntimeException error){
    runOnUiThread(()->{
     if(token!=generation||!dialog.isShowing())return;
     if(photo.getDrawable()==null&&preview.getDrawable() instanceof BitmapDrawable){
      photo.display(new BitmapDrawable(getResources(),((BitmapDrawable)preview.getDrawable()).getBitmap()));
     }
     if(photo.getDrawable()==null)status.setText("No se pudo abrir la foto");
     else{status.setText("");tip.setText("Vista previa · Resolución limitada");}
    });
   }
  });
 }
 void play(Item i){
  Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
  LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);
  FrameLayout frame=new FrameLayout(this);
  VideoView video=new VideoView(this);frame.addView(video,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
  layout.addView(frame,new LinearLayout.LayoutParams(-1,0,1));
  TextView close=headline("Cerrar vídeo",24,WHITE); close.setBackground(button(WINE)); close.setOnClickListener(v->dialog.dismiss());layout.addView(close,-1,dp(56));
  dialog.setContentView(layout);dialog.setOnDismissListener(d->video.stopPlayback());activeDialog=dialog;dialog.show();
  video.setMediaController(new MediaController(dialog.getContext()));
  video.setOnErrorListener((player,what,extra)->{dialog.dismiss();message("No se pudo reproducir este formato");return true;});
  video.setVideoPath(i.file.getPath());video.start();
 }
 void message(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 void review(){
  if(pending.isEmpty()){message("Desliza a la izquierda para marcar archivos");return;}
  ArrayList<Item> items=new ArrayList<>(pending);
  String[] names=new String[items.size()];boolean[] selected=new boolean[items.size()];
  Arrays.fill(selected,true);
  Selection draft=new Selection(); draft.addAll(pending);
  TextView totals=caption(marked(draft.size())+" · "+amount(draft.bytes()));
  for(int n=0;n<items.size();n++){
   Item file=items.get(n);
   names[n]=file.file.getName()+" · "+amount(file.size)+"\n"+file.file.getParent();
  }
  activeDialog=new AlertDialog.Builder(this).setCustomTitle(totals)
   .setMultiChoiceItems(names,selected,(d,n,checked)->{
    selected[n]=checked;
    if(checked)draft.add(items.get(n));else draft.remove(items.get(n));
    totals.setText(marked(draft.size())+" · "+amount(draft.bytes()));
   })
   .setNegativeButton("Cancelar",null).setNeutralButton("Guardar",(d,w)->{apply(items,selected);refresh();})
   .setPositiveButton("Continuar",(d,w)->{
    apply(items,selected);refresh();if(pending.isEmpty())return;
    activeDialog=new AlertDialog.Builder(this).setCustomTitle(caption("¿Eliminar "+pending.size()+" · "+amount(pending.bytes())+"?"))
     .setMessage("Se borrarán los archivos marcados en todas las categorías, sin pasar por la papelera. No podrás deshacerlo.")
     .setNegativeButton("Cancelar",null).setPositiveButton("Eliminar",(a,b)->erase()).show();
   }).show();
 }
 void apply(List<Item> items,boolean[] selected){
  for(int n=0;n<items.size();n++)if(!selected[n]){Item item=items.get(n);pending.remove(item);
   storage.execute(()->{try{if(db!=null)db.execSQL("UPDATE queue SET marked=0 WHERE id=?",new Object[]{item.key});}catch(android.database.SQLException e){saveError();}});}
 }
 void erase(){
  boolean fromReview=reviewing;reset();center("Eliminando selección…");
  Deck original=gallery; Set<Item> batch=new HashSet<>(pending);
  worker.execute(()->{
   Selection deleted=new Selection();
   for(Item i:batch)try{if(i.delete())deleted.add(i);}catch(SecurityException ignored){}
   runOnUiThread(()->{
    if(isDestroyed())return;
    for(Deck d:new Deck[]{gallery,files}){
     d.all.removeAll(deleted);d.seen.removeAll(deleted);d.rebuild();
    }
    pending.removeAll(deleted);
    if(started&&gallery==original){if(fromReview)show();else home();}
    message("Eliminados: "+deleted.size()+" · "+amount(deleted.bytes())+" · Sin borrar: "+(batch.size()-deleted.size()));
   });
  });
 }
 protected void onDestroy(){stopAnimation();generation++;worker.shutdownNow();storage.execute(()->{if(db!=null)db.close();});super.onDestroy();}
}
