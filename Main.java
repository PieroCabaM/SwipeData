package app.desliza.local;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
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
 static final int BG=0xff101423, PANEL=0xff20273c, MINT=0xff83f6cb, RED=0xffff999a, WHITE=0xfff6f7ff, DIM=0xffb6bfd7;
 static class Item {
  final File file;
  final long size,date;
  final String ext;
  final boolean video,image,sticker;
  Item(File f){
   file=f; size=f.length(); date=f.lastModified();
   String n=f.getName();
   ext=n.contains(".")?n.substring(n.lastIndexOf('.')+1).toLowerCase(Locale.ROOT):"";
   String path=f.getPath().toLowerCase(Locale.ROOT);
   sticker=path.contains("/whatsapp stickers/")||path.contains("/whatsapp business stickers/")
     ||(ext.equals("webp")&&n.toLowerCase(Locale.ROOT).startsWith("stk-"));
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
 LinearLayout root;
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 GradientDrawable box(int color){
  GradientDrawable b=new GradientDrawable(); b.setColor(color); b.setCornerRadius(dp(20)); return b;
 }
 TextView label(String s,int size,int color){
  TextView v=new TextView(this); v.setText(s); v.setTextSize(size); v.setTextColor(color);
  v.setGravity(Gravity.CENTER); v.setTypeface(Typeface.create("sans-serif-medium",0)); return v;
 }
 LinearLayout row(){
  LinearLayout r=new LinearLayout(this); root.addView(r,-1,dp(56)); return r;
 }
 void action(LinearLayout r,String s,int bg,int fg,Runnable fn){
  TextView t=label(s,14,fg); t.setBackground(box(bg)); t.setOnClickListener(v->fn.run());
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1); p.setMargins(dp(3),dp(4),dp(3),dp(4)); r.addView(t,p);
 }
 void reset(){
  generation++;
  root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(BG);
  int p=dp(14); root.setPadding(p,p,p,p); ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); root.setMinimumHeight(dp(580)); scroll.addView(root); setContentView(scroll);
 }
 void center(String s){root.addView(label(s,18,WHITE),new LinearLayout.LayoutParams(-1,0,1));}
 protected void onCreate(Bundle b){
  super.onCreate(b); getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
 }
 protected void onResume(){
  super.onResume();
  if(!Environment.isExternalStorageManager()){
   started=false; reset(); root.addView(label("SwipeData",32,MINT));
   center("Revisa tus fotos, videos y archivos.\n\nPara verlos y eliminar los que elijas, activa el acceso a todos los archivos y vuelve aquí.\n\nTodo se procesa en tu celular.");
   action(row(),"Permitir acceso",MINT,BG,()->{
    try{startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:"+getPackageName())));}
    catch(ActivityNotFoundException e){startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));}
   });
  }else if(!started){started=true; scan();}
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
   g.all.sort((a,b)->Long.compare(b.date,a.date));
   f.all.sort((a,b)->Long.compare(b.size,a.size));
   SharedPreferences prefs=getPreferences(MODE_PRIVATE);
   g.hideStickers=prefs.getBoolean("hideStickers",true);
   g.allowed.addAll(prefs.getStringSet("gallery",Collections.emptySet()));
   f.allowed.addAll(prefs.getStringSet("files",Collections.emptySet()));
   g.rebuild(); f.rebuild();
   runOnUiThread(()->{if(token==generation){pending.clear(); gallery=g; files=f; deck=g; show();}});
  });
 }
 void tab(LinearLayout r,Deck d,String title){
  action(r,title,deck==d?MINT:PANEL,deck==d?BG:WHITE,()->{deck=d;show();});
 }
 String extension(String ext){return ext.isEmpty()?"Sin extensión":"."+ext;}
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
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Filtrar por extensión")
   .setMultiChoiceItems(labels,checked,(a,n,value)->checked[n]=value)
   .setNeutralButton("Ninguna",null).setNegativeButton("Cancelar",null)
   .setPositiveButton("Aplicar",null).create();
  dialog.show();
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
  reset();
  LinearLayout top=row();
  TextView title=label("SwipeData",26,WHITE); title.setGravity(Gravity.CENTER_VERTICAL);
  top.addView(title,new LinearLayout.LayoutParams(0,-1,1));
  action(top,"Revisar · "+pending.size(),PANEL,pending.isEmpty()?DIM:RED,this::review);
  LinearLayout tabs=row(); tab(tabs,gallery,"Fotos y videos"); tab(tabs,files,"Archivos");
  int count=deck.allowed.size();
  String summary=count==0?"Todas":count==1?extension(deck.allowed.iterator().next()):count+" extensiones";
  action(row(),"Filtro · "+summary+(deck.hideStickers?" · Sin stickers":"")+"  ▾",PANEL,MINT,this::filters);
  int pos=deck.index,total=deck.list.size();
  root.addView(label((deck==gallery?"Más recientes":"Mayor tamaño")+"   ·   "+pos+" de "+total+" revisados",13,DIM),-1,dp(34));
  ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  progress.setMax(Math.max(1,total)); progress.setProgress(pos); progress.setProgressTintList(android.content.res.ColorStateList.valueOf(MINT));
  root.addView(progress,-1,dp(8));
  if(pos==total){
   center(total==0?"Sin resultados. Revisa el filtro.":"✓  Terminaste esta sección");
   if(pending.isEmpty())action(row(),"Volver a buscar",MINT,BG,this::scan);
   else action(row(),"Revisar selección",RED,BG,this::review);
  }else{
   Item i=deck.list.get(pos);
   FrameLayout card=new FrameLayout(this); card.setMinimumHeight(dp(175)); card.setBackground(box(PANEL)); card.setClipToOutline(true);
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(175),1); p.setMargins(0,dp(10),0,dp(10)); root.addView(card,p);
   String type=i.ext.isEmpty()?"ARCHIVO":i.ext.toUpperCase(Locale.ROOT);
   TextView info=label(type,30,MINT); card.addView(info,-1,-1);
   ImageView pic=new ImageView(this); pic.setScaleType(ImageView.ScaleType.FIT_CENTER); card.addView(pic,-1,-1);
   if(i.video||i.image||i.ext.equals("pdf")) preview(i,pic,info);
   if(i.video){
    TextView play=label("▶   Desliza abajo para reproducir",14,WHITE); play.setBackground(box(0xcc101423));
    play.setOnClickListener(v->play(i)); card.addView(play,new FrameLayout.LayoutParams(-1,dp(48),Gravity.BOTTOM));
   }
   TextView name=label(i.file.getName(),18,WHITE); name.setMaxLines(2); name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE); root.addView(name);
   TextView meta=label(Formatter.formatFileSize(this,i.size)+"   ·   "+i.file.getParent(),13,DIM);
   meta.setMaxLines(2); meta.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE); root.addView(meta,-1,dp(44));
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
   action(buttons,"←   Eliminar",RED,BG,()->decide(i,true));
   action(buttons,"Mantener   →",MINT,BG,()->decide(i,false));
  }
  if(pos>0)action(row(),"↶   Deshacer",BG,DIM,()->{pending.remove(deck.undo());show();});
  else root.addView(label("Revisa tu selección antes de borrar",13,DIM),-1,dp(48));
 }
 void decide(Item i,boolean remove){
  if(remove)pending.add(i); deck.advance(); show();
 }
 void preview(Item i,ImageView pic,TextView info){
  int token=generation; info.setText("…");
  worker.execute(()->{
   if(token!=generation)return;
   try{
    Bitmap b;
    if(i.video)b=ThumbnailUtils.createVideoThumbnail(i.file,new Size(960,960),null);
    else if(i.image)b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(i.file),(decoder,header,source)->{
     Size size=header.getSize();
     decoder.setTargetSampleSize(Math.max(1,(Math.max(size.getWidth(),size.getHeight())+1599)/1600));
    });
    else try(PdfRenderer pdf=new PdfRenderer(ParcelFileDescriptor.open(i.file,ParcelFileDescriptor.MODE_READ_ONLY));
             PdfRenderer.Page page=pdf.openPage(0)){
     float scale=1200f/Math.max(page.getWidth(),page.getHeight());
     b=Bitmap.createBitmap(Math.max(1,(int)(page.getWidth()*scale)),Math.max(1,(int)(page.getHeight()*scale)),Bitmap.Config.ARGB_8888);
     b.eraseColor(Color.WHITE);page.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
    }
    runOnUiThread(()->{if(token==generation){info.setText("");pic.setImageBitmap(b);}});
   }catch(Exception err){runOnUiThread(()->{if(token==generation){info.setTextSize(16);info.setText("Sin vista previa");}});}
  });
 }
 void play(Item i){
  Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
  LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);
  FrameLayout frame=new FrameLayout(this);
  VideoView video=new VideoView(this);frame.addView(video,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
  layout.addView(frame,new LinearLayout.LayoutParams(-1,0,1));
  TextView close=label("Cerrar vídeo",16,MINT); close.setOnClickListener(v->dialog.dismiss());layout.addView(close,-1,dp(56));
  dialog.setContentView(layout);dialog.setOnDismissListener(d->video.stopPlayback());dialog.show();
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
  new AlertDialog.Builder(this).setTitle("Archivos para eliminar")
   .setMultiChoiceItems(names,selected,(d,n,checked)->selected[n]=checked)
   .setNegativeButton("Cancelar",null).setNeutralButton("Guardar selección",(d,w)->{apply(items,selected);show();})
   .setPositiveButton("Continuar",(d,w)->{
    apply(items,selected);show();if(pending.isEmpty())return;
    new AlertDialog.Builder(this).setTitle("¿Eliminar "+pending.size()+" definitivamente?")
     .setMessage("Se borrarán del celular sin pasar por la papelera. No podrás deshacerlo.")
     .setNegativeButton("Cancelar",null).setPositiveButton("Eliminar",(a,b)->erase()).show();
   }).show();
 }
 void apply(List<Item> items,boolean[] selected){
  for(int n=0;n<items.size();n++)if(!selected[n])pending.remove(items.get(n));
 }
 void erase(){
  reset(); center("Eliminando selección…");
  Set<Item> batch=new HashSet<>(pending);
  worker.execute(()->{
   Set<Item> deleted=new HashSet<>();
   for(Item i:batch)try{if(i.delete())deleted.add(i);}catch(SecurityException ignored){}
   runOnUiThread(()->{
    if(isDestroyed())return;
    for(Deck d:new Deck[]{gallery,files}){
     d.all.removeAll(deleted);d.seen.removeAll(deleted);d.rebuild();
    }
    pending.removeAll(deleted);
    if(started)show();
    message("Eliminados: "+deleted.size()+" · Sin borrar: "+(batch.size()-deleted.size()));
   });
  });
 }
 protected void onDestroy(){generation++;worker.shutdownNow();super.onDestroy();}
}
