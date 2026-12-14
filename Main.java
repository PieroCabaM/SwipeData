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
 static class Item {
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
   video=mime.startsWith("video/")||ext.matches("mkv|mov|m4v|avi|webm|mp4|3gp");
   image=mime.startsWith("image/")||ext.matches("heif|heic|avif|dng|webp");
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
  boolean hideStickers;
  int index;
  boolean matches(Item i){
   return (!hideStickers||!i.sticker)&&(allowed.isEmpty()||allowed.contains(i.ext));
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
 LinkedHashSet<Item> pending=new LinkedHashSet<>();
 ExecutorService worker=Executors.newSingleThreadExecutor();
 volatile int generation;
 boolean started;
 Dialog activeDialog;
 LinearLayout root;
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
  {4064,2096,2088,2108,2052,2532,2052,2532,2052,2052,4092,0}
 };
 Drawable glyph(int id,int size,int tint){
  Bitmap b=Bitmap.createBitmap(12,12,Bitmap.Config.ARGB_8888);
  for(int y=0;y<12;y++)for(int x=0;x<12;x++)
   if((GLYPHS[id][y]&(2048>>x))!=0)b.setPixel(x,y,tint);
  BitmapDrawable d=new BitmapDrawable(getResources(),b);d.setFilterBitmap(false);
  d.setBounds(0,0,dp(size),dp(size));return d;
 }
 void meter(int pos,int total){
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
  bar.setBackground(edge(BG,true));root.addView(bar,-1,dp(14));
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
  stopAnimation();
  generation++;
  root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackground(edge(BG,false));
  int p=dp(10); root.setPadding(p,p,p,p); ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); root.setMinimumHeight(dp(580)); scroll.addView(root); setContentView(scroll);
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
  }else if(!started){started=true; scan();}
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
  LinkedHashSet<Item> batch=new LinkedHashSet<>();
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
   pending=batch;gallery=g;files=f;deck=prefs.getBoolean("documents",false)?f:g;show();
  });
 }

 protected void onStop(){
  if(activeDialog!=null){activeDialog.dismiss();activeDialog=null;}
  super.onStop();
  started=false;
 }
 void scan(){
  reset(); center("Buscando archivos…"); int token=generation;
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
   g.hideStickers=prefs.getBoolean("hideStickers",true);
   g.allowed.addAll(prefs.getStringSet("gallery",Collections.emptySet()));
   f.allowed.addAll(prefs.getStringSet("files",Collections.emptySet()));
   storage.execute(()->resumeQueue(g,f,token));
  });
 }
 void tab(LinearLayout r,Deck d,String title){
  action(r,title,deck==d?WINE:PANEL,WHITE,d==gallery?0:1,()->{deck=d;show();});
 }
 String extension(String ext){return ext.isEmpty()?"Sin extensión":"."+ext;}
 TextView caption(String text){
  TextView title=label(text,25,WHITE);title.setTypeface(pixel);title.setBackground(edge(WINE,false));
  title.setPadding(dp(12),dp(10),dp(12),dp(10));return title;
 }
 void filters(){
  Deck d=deck;
  TreeMap<String,Integer> counts=new TreeMap<>();
  for(Item i:d.all)counts.merge(i.ext,1,Integer::sum);
  for(String ext:d.allowed)counts.putIfAbsent(ext,0);
  ArrayList<String> types=new ArrayList<>(counts.keySet());
  int offset=d==gallery?1:0;
  String[] labels=new String[types.size()+offset];
  boolean[] checked=new boolean[labels.length];
  if(offset==1){labels[0]="Ocultar stickers de WhatsApp";checked[0]=d.hideStickers;}
  for(int n=0;n<types.size();n++){
   String ext=types.get(n);
   labels[n+offset]=extension(ext)+"  ("+counts.get(ext)+")";
   checked[n+offset]=d.allowed.isEmpty()||d.allowed.contains(ext);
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
   SharedPreferences.Editor prefs=getPreferences(MODE_PRIVATE).edit();
   if(d==gallery){d.hideStickers=checked[0];prefs.putBoolean("hideStickers",d.hideStickers);}
   prefs.putStringSet(d==gallery?"gallery":"files",new HashSet<>(d.allowed)).apply();
   d.rebuild();dialog.dismiss();show();
   if(!pending.isEmpty())message("Revisar conserva todos los archivos marcados");
  });
 }
 void show(){
  remember();reset();
  LinearLayout top=row();
  top.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xff630d2a,0xffa62344,0xff431124}));
  TextView title=headline("SwipeData",32,WHITE);
  Drawable disk=getApplicationInfo().loadIcon(getPackageManager());disk.setBounds(0,0,dp(34),dp(34));
  title.setCompoundDrawables(disk,null,null,null);title.setCompoundDrawablePadding(dp(6));title.setPadding(dp(8),0,0,0); title.setGravity(Gravity.CENTER_VERTICAL);
  top.addView(title,new LinearLayout.LayoutParams(0,-1,1.45f));
  action(top,"Revisar · "+pending.size(),PANEL,pending.isEmpty()?WHITE:RED,3,this::review);
  LinearLayout tabs=row(); tab(tabs,gallery,"Fotos y videos"); tab(tabs,files,"Archivos");
  int count=deck.allowed.size();
  String summary=count==0?"Todas":count==1?extension(deck.allowed.iterator().next()):count+" extensiones";
  action(row(),"Filtro · "+summary+(deck.hideStickers?" · Sin stickers":""),BG,DIM,2,this::filters);
  int pos=deck.index,total=deck.list.size();
  root.addView(label((deck==gallery?"Más recientes":"Mayor tamaño")+"   ·   "+pos+" de "+total+" revisados",13,DIM),-1,dp(34));
  meter(pos,total);
  if(pos==total){
   center(total==0?"Sin resultados. Revisa el filtro.":"✓  Terminaste esta sección");
   if(pending.isEmpty()){
    action(row(),"Buscar nuevos",WINE,WHITE,this::scan);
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
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(175),1); p.setMargins(0,dp(10),0,dp(10)); root.addView(card,p);
   String type=i.ext.isEmpty()?"ARCHIVO":i.ext.toUpperCase(Locale.ROOT);
   TextView info=headline(type,40,LIGHT);
   info.setPadding(dp(12),dp(12),dp(12),dp(12)); if(!i.image&&!i.video&&!i.ext.equals("pdf")){
    LinearLayout filePanel=new LinearLayout(this);filePanel.setOrientation(LinearLayout.VERTICAL);
    filePanel.setGravity(Gravity.CENTER);ImageView fileIcon=new ImageView(this);
    fileIcon.setImageDrawable(glyph(7,60,LIGHT));filePanel.addView(fileIcon,dp(60),dp(60));
    filePanel.addView(info,-1,dp(76));card.addView(filePanel,-1,-1);
   }else card.addView(info,-1,-1);
   ImageView pic=new ImageView(this); pic.setScaleType(ImageView.ScaleType.FIT_CENTER); card.addView(pic,-1,-1);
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
   if(i.video){
    TextView play=label("▶   Desliza abajo para reproducir",14,WHITE); play.setBackground(button(WINE));
    play.setOnClickListener(v->play(i)); card.addView(play,new FrameLayout.LayoutParams(-1,dp(48),Gravity.BOTTOM));
   }
   TextView name=label(i.file.getName(),16,WHITE); name.setMaxLines(2); name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE); root.addView(name);
   TextView meta=label(Formatter.formatFileSize(this,i.size)+"   ·   "+i.file.getParent(),13,DIM);
   meta.setTypeface(Typeface.MONOSPACE);meta.setTextSize(12);meta.setMaxLines(2); meta.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE); root.addView(meta,-1,dp(44));
   card.setOnTouchListener(new View.OnTouchListener(){
    float x,y;
    public boolean onTouch(View v,MotionEvent e){
     float dx=e.getRawX()-x,dy=e.getRawY()-y;
     boolean horizontal=Math.abs(dx)>Math.abs(dy);
     switch(e.getActionMasked()){
      case MotionEvent.ACTION_DOWN:v.getParent().requestDisallowInterceptTouchEvent(true);x=e.getRawX();y=e.getRawY();break;
      case MotionEvent.ACTION_MOVE:
       v.setTranslationX(horizontal?dx:0); v.setRotation(horizontal?dx/Math.max(1,v.getWidth())*13:0);
       v.setTranslationY(!horizontal&&i.video?Math.max(0,dy/3):0);break;
      case MotionEvent.ACTION_UP:
       if(horizontal&&Math.abs(dx)>v.getWidth()*.23f){decide(i,dx<0);return true;}
       if(!horizontal&&dy>dp(60)&&i.video)play(i);
       // Return the card to its starting position.
      case MotionEvent.ACTION_CANCEL:v.animate().translationX(0).translationY(0).rotation(0).setDuration(150);break;
     }
     return true;
    }
   });
   LinearLayout buttons=row();
   action(buttons,"Eliminar",WINE,WHITE,4,()->decide(i,true));
   action(buttons,"Mantener",PANEL,WHITE,5,()->decide(i,false));
  }
  if(pos>0)action(row(),"Deshacer",BG,DIM,6,()->{Item last=deck.undo();pending.remove(last);record(last,false,false);show();});
  else root.addView(label("Revisa tu selección antes de borrar",13,DIM),-1,dp(48));
 }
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
   BitmapFactory.Options opts=new BitmapFactory.Options();
   opts.inJustDecodeBounds=true;
   BitmapFactory.decodeFile(file.getPath(),opts);
   opts.inJustDecodeBounds=false;opts.inSampleSize=1;
   while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>1200)opts.inSampleSize*=2;
   Bitmap frame=BitmapFactory.decodeFile(file.getPath(),opts);
   if(frame!=null)return new BitmapDrawable(getResources(),frame);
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
    try(PdfRenderer pdf=new PdfRenderer(ParcelFileDescriptor.open(i.file,ParcelFileDescriptor.MODE_READ_ONLY));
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
  for(int n=0;n<items.size();n++)names[n]=items.get(n).file.getPath();
  activeDialog=new AlertDialog.Builder(this).setCustomTitle(caption("Archivos para eliminar"))
   .setMultiChoiceItems(names,selected,(d,n,checked)->selected[n]=checked)
   .setNegativeButton("Cancelar",null).setNeutralButton("Guardar selección",(d,w)->{apply(items,selected);show();})
   .setPositiveButton("Continuar",(d,w)->{
    apply(items,selected);show();if(pending.isEmpty())return;
    activeDialog=new AlertDialog.Builder(this).setCustomTitle(caption("¿Eliminar "+pending.size()+" definitivamente?"))
     .setMessage("Se borrarán del celular sin pasar por la papelera. No podrás deshacerlo.")
     .setNegativeButton("Cancelar",null).setPositiveButton("Eliminar",(a,b)->erase()).show();
   }).show();
 }
 void apply(List<Item> items,boolean[] selected){
  for(int n=0;n<items.size();n++)if(!selected[n]){Item item=items.get(n);pending.remove(item);
   storage.execute(()->{try{if(db!=null)db.execSQL("UPDATE queue SET marked=0 WHERE id=?",new Object[]{item.key});}catch(android.database.SQLException e){saveError();}});}
 }
 void erase(){
  reset(); center("Eliminando selección…");
  Deck original=gallery; Set<Item> batch=new HashSet<>(pending);
  worker.execute(()->{
   Set<Item> deleted=new HashSet<>();
   for(Item i:batch)try{if(i.delete())deleted.add(i);}catch(SecurityException ignored){}
   runOnUiThread(()->{
    if(isDestroyed())return;
    for(Deck d:new Deck[]{gallery,files}){
     d.all.removeAll(deleted);d.seen.removeAll(deleted);d.rebuild();
    }
    pending.removeAll(deleted);
    if(started&&gallery==original)show();
    message("Eliminados: "+deleted.size()+" · Sin borrar: "+(batch.size()-deleted.size()));
   });
  });
 }
 protected void onDestroy(){stopAnimation();generation++;worker.shutdownNow();storage.execute(()->{if(db!=null)db.close();});super.onDestroy();}
}
