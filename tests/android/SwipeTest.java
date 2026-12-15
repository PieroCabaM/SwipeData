package app.desliza.local;

import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.File;
import java.util.concurrent.TimeUnit;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=35,qualifiers="es-rES-w360dp-h800dp-xhdpi")
public class SwipeTest {
    // Keep the real view hierarchy and event handling, without opening media or storage.
    public static class TestActivity extends Main {
        Item played,opened;
        int openCount;
        @Override void openPhoto(Item item,ImageView preview) {
            assertNotNull("The viewer needs the current card preview",preview);
            opened=item;
            openCount++;
        }
        int ticks;
        @Override void tick(View surface) { ticks++; }
        @Override void play(Item item) { played=item; }
        @Override void preview(Item item,ImageView pic,TextView info,TextView retry) {}
        @Override void record(Item item,boolean seen,boolean marked) {}
    }

    private TestActivity app;
    private Main.Item first;
    private FrameLayout zone;
    private long downTime, eventTime;

    private void open(String name) {
        app=Robolectric.buildActivity(TestActivity.class).create().get();
        app.started=true;
        first=new Main.Item(new File("/storage/emulated/0/Download/"+name){
            @Override public long length(){return 8192;}
        });
        app.deck=first.kind.media()?app.gallery:app.files;
        app.deck.all.add(first);
        app.deck.rebuild();
        app.show();
        app.screen.measure(View.MeasureSpec.makeMeasureSpec(app.dp(360),View.MeasureSpec.EXACTLY),
                           View.MeasureSpec.makeMeasureSpec(app.dp(744),View.MeasureSpec.EXACTLY));
        app.screen.layout(0,0,app.dp(360),app.dp(744));
        zone=app.screen.findViewWithTag("swipe-zone");
        assertNotNull("The review needs an interactive swipe zone",zone);
        assertTrue(zone.getWidth()>0);
        assertTrue(zone.getHeight()>0);
        TextView size=app.screen.findViewWithTag("file-size");
        assertNotNull("Expected a size label for the current file",size);
        assertEquals(View.VISIBLE,size.getVisibility());
        assertTrue(size.getText().toString().contains(app.amount(first.size)));
        downTime=eventTime=SystemClock.uptimeMillis();
    }

    private static TextView find(View root,String label) {
        if(root instanceof TextView && label.contentEquals(((TextView)root).getText()))return (TextView)root;
        if(root instanceof ViewGroup){
            ViewGroup parent=(ViewGroup)root;
            for(int n=0;n<parent.getChildCount();n++){
                TextView found=find(parent.getChildAt(n),label);
                if(found!=null)return found;
            }
        }
        return null;
    }

    private float alpha(String label) {
        TextView text=find(zone,label);
        assertNotNull(label,text);
        return text.getAlpha();
    }

    // Horizontal positions are fractions of the measured zone width, vertical ones are dp.
    private void send(int action,float horizontal,int vertical) {
        MotionEvent event=MotionEvent.obtain(downTime,eventTime+=16,action,
                zone.getWidth()*(0.5f+horizontal),zone.getHeight()/2f+app.dp(vertical),0);
        try {
            assertTrue("Unconsumed event "+action,zone.dispatchTouchEvent(event));
        }finally {
            event.recycle();
        }
    }

    private void settle() {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(500,TimeUnit.MILLISECONDS);
    }

    private void untouched() {
        assertEquals(0,app.deck.index);
        assertTrue(app.pending.isEmpty());
        assertNull(app.played);
        assertEquals(0,app.openCount);
    }

    private void onlyCurrentPhotoOpened() {
        assertSame(first,app.opened);
        assertEquals(1,app.openCount);
        assertNull(app.played);
        assertEquals(0,app.deck.index);
        assertTrue(app.pending.isEmpty());
    }

    @Test public void leftFadesInAndMarksOnlyOnRelease() {
        open("sample.jpg");
        assertEquals(0,alpha("ELIMINAR"),.001);
        assertEquals(0,alpha("MANTENER"),.001);
        send(MotionEvent.ACTION_DOWN,0,0);
        send(MotionEvent.ACTION_MOVE,-.15f,0);
        float partial=alpha("ELIMINAR");
        assertTrue("Expected a gradual fade",partial>0 && partial<1);
        send(MotionEvent.ACTION_MOVE,-.24f,0);
        assertTrue(alpha("ELIMINAR")>partial);
        assertEquals(0,alpha("MANTENER"),.001);
        untouched();
        send(MotionEvent.ACTION_UP,-.24f,0);
        settle();
        assertEquals(1,app.deck.index);
        assertEquals(0,app.openCount);
        assertTrue(app.pending.contains(first));
        assertEquals(8192,app.pending.bytes());
    }

    @Test public void reversingFromLeftToRightKeepsTheFile() {
        open("archive.zip");
        send(MotionEvent.ACTION_DOWN,0,0);
        send(MotionEvent.ACTION_MOVE,-.3f,0);
        send(MotionEvent.ACTION_MOVE,.25f,0);
        assertEquals(0,alpha("ELIMINAR"),.001);
        assertTrue(alpha("MANTENER")>0);
        untouched();
        send(MotionEvent.ACTION_UP,.25f,0);
        settle();
        assertEquals(1,app.deck.index);
        assertEquals(0,app.openCount);
        assertTrue(app.pending.isEmpty());
    }

    @Test public void retreatBelowThresholdCancelsTheDecision() {
        open("sample.jpg");
        send(MotionEvent.ACTION_DOWN,0,0);
        send(MotionEvent.ACTION_MOVE,-.33f,0);
        float peak=alpha("ELIMINAR");
        send(MotionEvent.ACTION_MOVE,-.12f,0);
        assertTrue(alpha("ELIMINAR")<peak);
        send(MotionEvent.ACTION_MOVE,0,0);
        assertEquals(0,alpha("ELIMINAR"),.001);
        send(MotionEvent.ACTION_UP,0,0);
        settle();
        untouched();
    }

    @Test public void justBelowWidthThresholdDoesNotCommit() {
        open("archive.zip");
        send(MotionEvent.ACTION_DOWN,0,0);
        send(MotionEvent.ACTION_MOVE,.22f,0);
        send(MotionEvent.ACTION_UP,.22f,0);
        settle();
        untouched();
        assertEquals(0,alpha("MANTENER"),.001);
    }

    @Test public void androidCancellationClearsOverlaysWithoutDeciding() {
        open("video.mp4");
        send(MotionEvent.ACTION_DOWN,0,0);
        send(MotionEvent.ACTION_MOVE,.3f,0);
        send(MotionEvent.ACTION_CANCEL,.3f,0);
        settle();
        untouched();
        assertEquals(0,alpha("MANTENER"),.001);
        assertEquals(0,alpha("ELIMINAR"),.001);
        assertEquals(0,alpha("REPRODUCIR"),.001);
    }

    @Test public void downwardSwipePlaysOnlyTheCurrentVideo() {
        open("video.mp4");
        send(MotionEvent.ACTION_DOWN,0,0);
        send(MotionEvent.ACTION_MOVE,0,35);
        float partial=alpha("REPRODUCIR");
        assertTrue(partial>0 && partial<1);
        send(MotionEvent.ACTION_MOVE,.02f,61);
        assertTrue(alpha("REPRODUCIR")>partial);
        assertEquals(0,alpha("MANTENER"),.001);
        assertEquals(0,alpha("ELIMINAR"),.001);
        untouched();
        send(MotionEvent.ACTION_UP,.02f,61);
        settle();
        assertSame(first,app.played);
        assertEquals(0,app.openCount);
        assertEquals(0,app.deck.index);
        assertTrue(app.pending.isEmpty());
    }

    @Test public void shortVideoSwipeDoesNotStartPlayback() {
        open("video.mp4");
        send(MotionEvent.ACTION_DOWN,0,0);
        send(MotionEvent.ACTION_MOVE,0,59);
        send(MotionEvent.ACTION_UP,0,59);
        settle();
        untouched();
    }

    @Test public void swipeDownOpensPhotoOnlyAfterRelease() {
        open("sample.jpg");
        assertNull(find(zone,"REPRODUCIR"));
        assertEquals(0,alpha("AMPLIAR"),.001);
        send(MotionEvent.ACTION_DOWN,0,0);
        send(MotionEvent.ACTION_MOVE,0,35);
        float partial=alpha("AMPLIAR");
        assertTrue(partial>0 && partial<1);
        send(MotionEvent.ACTION_MOVE,0,61);
        assertTrue(alpha("AMPLIAR")>partial);
        untouched();
        send(MotionEvent.ACTION_UP,0,61);
        settle();
        onlyCurrentPhotoOpened();
    }

    @Test public void tapOnPhotoOpensViewer() {
        open("sample.webp");
        send(MotionEvent.ACTION_DOWN,0,0);
        untouched();
        send(MotionEvent.ACTION_UP,0,0);
        settle();
        onlyCurrentPhotoOpened();
    }

    @Test public void photoHintIsVisibleAndClickable() {
        open("sample.png");
        TextView hint=find(app.screen,"Ampliar foto");
        assertNotNull("Photo hint should be a visible button",hint);
        assertEquals(View.VISIBLE,hint.getVisibility());
        assertTrue(hint.getAlpha()>0 && hint.isClickable());
        assertTrue(hint.performClick());
        settle();
        onlyCurrentPhotoOpened();
    }

    @Test public void shortDownwardDragIsNotAPhotoTap() {
        open("sample.jpg");
        send(MotionEvent.ACTION_DOWN,0,0);
        send(MotionEvent.ACTION_MOVE,0,59);
        send(MotionEvent.ACTION_UP,0,59);
        settle();
        untouched();
    }

    @Test public void cancelledDownwardDragDoesNotOpenPhoto() {
        open("sample.jpg");
        send(MotionEvent.ACTION_DOWN,0,0);
        send(MotionEvent.ACTION_MOVE,0,75);
        assertTrue(alpha("AMPLIAR")>0);
        send(MotionEvent.ACTION_CANCEL,0,75);
        settle();
        untouched();
        assertEquals(0,alpha("AMPLIAR"),.001);
    }

    @Test public void photoSwipeRightKeepsInsteadOfOpening() {
        open("sample.jpg");
        send(MotionEvent.ACTION_DOWN,0,0);
        send(MotionEvent.ACTION_MOVE,.27f,0);
        send(MotionEvent.ACTION_UP,.27f,0);
        settle();
        assertEquals(1,app.deck.index);
        assertEquals(0,app.openCount);
        assertTrue(app.pending.isEmpty());
    }

    @Test public void documentSwipeDoesNotOpenPhotoOrPlayer() {
        open("contract.pdf");
        assertNull(find(app.screen,"Ampliar foto"));
        assertNull(find(zone,"AMPLIAR"));
        assertNull(find(zone,"REPRODUCIR"));
        send(MotionEvent.ACTION_DOWN,0,0);
        send(MotionEvent.ACTION_MOVE,0,90);
        send(MotionEvent.ACTION_UP,0,90);
        settle();
        untouched();
    }

    @Test public void documentTapDoesNotOpenPhotoOrPlayer() {
        open("contract.pdf");
        send(MotionEvent.ACTION_DOWN,0,0);
        send(MotionEvent.ACTION_UP,0,0);
        settle();
        untouched();
    }

    @Test public void thresholdJitterDoesNotRepeatTheHaptic() {
        open("sample.jpg");
        send(MotionEvent.ACTION_DOWN,0,0);
        send(MotionEvent.ACTION_MOVE,-.21f,0);
        assertEquals(0,app.ticks);
        send(MotionEvent.ACTION_MOVE,-.24f,0);
        send(MotionEvent.ACTION_MOVE,-.22f,0);
        send(MotionEvent.ACTION_MOVE,-.25f,0);
        assertEquals(1,app.ticks);
        send(MotionEvent.ACTION_MOVE,0,0);
        send(MotionEvent.ACTION_MOVE,.3f,0);
        assertEquals(2,app.ticks);
        send(MotionEvent.ACTION_CANCEL,.3f,0);
        untouched();
    }
}
