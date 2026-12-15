package app.desliza.local;

import java.util.AbstractSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Objects;

/** Pending items in review order. Totals use the sizes captured at scan time. */
final class Selection extends AbstractSet<Main.Item> {
 private final LinkedHashSet<Main.Item> items = new LinkedHashSet<>();
 private long total;

 long bytes() { return total; }
 @Override public int size() { return items.size(); }
 @Override public boolean contains(Object item) { return items.contains(item); }

 @Override public boolean add(Main.Item item) {
  if (!items.add(Objects.requireNonNull(item))) return false;
  total += item.size;
  return true;
 }

 @Override public boolean remove(Object item) {
  if (!(item instanceof Main.Item) || !items.remove(item)) return false;
  total -= ((Main.Item)item).size;
  return true;
 }

 @Override public void clear() {
  items.clear();
  total = 0;
 }

 // AbstractSet also uses this iterator for bulk removal and retention.
 @Override public Iterator<Main.Item> iterator() {
  Iterator<Main.Item> source = items.iterator();
  return new Iterator<Main.Item>() {
   private Main.Item current;
   @Override public boolean hasNext() { return source.hasNext(); }
   @Override public Main.Item next() { return current = source.next(); }
   @Override public void remove() {
    source.remove();
    total -= current.size;
   }
  };
 }
}
