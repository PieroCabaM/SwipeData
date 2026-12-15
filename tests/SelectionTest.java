package app.desliza.local;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;

class SelectionTest {
 static Main.Item item(String path, long bytes) {
  return new Main.Item(new File(path) {
   private static final long serialVersionUID = 1L;
   @Override public long length() { return bytes; }
   @Override public long lastModified() { return 1; }
  });
 }

 public static void main(String[] args) {
  Main.Item movie = item("video.mp4", 4_500_000_000L);
  Main.Item pdf = item("document.pdf", 351L);
  Main.Item empty = item("empty.txt", 0);
  Selection s = new Selection();
  assert s.isEmpty() && s.bytes() == 0;
  assert s.add(movie) && !s.add(movie);
  assert s.addAll(Arrays.asList(pdf, movie, empty));
  assert s.size() == 3 && s.bytes() == 4_500_000_351L;
  assert new ArrayList<>(s).equals(Arrays.asList(movie, pdf, empty));
  assert s.remove(pdf) && !s.remove(pdf);
  assert !s.remove(null) && s.bytes() == movie.size;
  s.add(pdf);
  assert s.removeAll(Collections.singleton(movie)) && s.bytes() == pdf.size;
  assert s.removeAll(Arrays.asList(movie, empty, empty)) && s.bytes() == pdf.size;
  Iterator<Main.Item> it = s.iterator();
  assert it.next() == pdf;
  it.remove();
  try { it.remove(); throw new AssertionError(); } catch (IllegalStateException expected) {}
  assert s.isEmpty() && s.bytes() == 0;
  s.addAll(Arrays.asList(pdf, movie));
  s.clear();
  assert s.isEmpty() && s.bytes() == 0;
  System.out.println("Selection OK");
 }
}
