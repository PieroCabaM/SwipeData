package app.desliza.local;
import java.io.File;
import java.util.*;
class ResumeTest {
 static Main.Item item(String path){return new Main.Item(new File(path));}
 static Main.Deck deck(Main.Item... items){
  Main.Deck d=new Main.Deck();d.all.addAll(Arrays.asList(items));return d;
 }
 public static void main(String[] args){
  Main.Item a=item("a.jpg"),b=item("b.jpg"),c=item("c.jpg"),n=item("new.jpg"),x=item("other.jpg");
  Main.History h=new Main.History();
  h.order.put(a.key,0);h.order.put(b.key,1);h.order.put(c.key,2);
  h.reviewed.add(a.key);h.marked.add(a.key);
  Set<Main.Item> batch=new HashSet<>();
  Main.Deck d=deck(c,a,b,n,x);
  h.restore(d,b.key,batch);
  assert d.index==1 && d.list.equals(Arrays.asList(a,b,n,x,c));
  assert batch.contains(a) && batch.size()==1;
  assert d.undo()==a;
  d=deck(c,n);
  batch.clear();h.restore(d,b.key,batch);
  assert batch.isEmpty() && d.index==0 && d.list.get(0)==n;
  h.reviewed.add(b.key);h.reviewed.add(c.key);
  d=deck(a,b,c,x);h.restore(d,"",batch);
  assert d.index==3 && d.list.get(3)==x;
  d=deck(a,b,c,x);d.allowed.add("png");h.restore(d,"",batch);
  assert d.list.isEmpty();
  System.out.println("Resume OK");
 }
}
