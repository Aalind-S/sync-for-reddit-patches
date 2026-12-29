import java.util.*;
import java.lang.ref.WeakReference;

class PipTest {
    static class Activity {
        boolean pip, rotating, finishing, on = true;
        boolean isInPictureInPictureMode() { return pip; }
        boolean isChangingConfigurations() { return rotating; }
        boolean isFinishing() { return finishing; }
        void finish() { finishing = true; }
    }
    static class Build {
        static class VERSION { static int SDK_INT = 33; }
        static class VERSION_CODES { static int O = 26; }
    }
    static class Logger { static void printInfo(java.util.function.Supplier<String> s) {} }
    static Map<Activity, Boolean> justLeft = new HashMap<>();
    static Map<Activity, Object> buttons = new HashMap<>();
    static boolean screenOn(Activity a) { return a.on; }
// include ui/video/PictureInPicture.java|public void onActivityStopped|@Override public void onActivityCreated
    @interface Nullable {}
    public static class Paused { public boolean isPlaying() { return false; } }
// include ui/video/PictureInPicture.java|private static Boolean playbackState|private static Object exoIn
    private static Object exoIn() { return null; }
    public static void main(String[] args) {
        assert playbackState(new Object()) == null;
        assert Boolean.FALSE.equals(playbackState(new Paused()));
        PipTest test = new PipTest();
        Activity a = new Activity();
        a.pip = true;
        test.onActivityStopped(a);
        assert !a.finishing : "unrelated activity";
        buttons.put(a, new Object());
        a.rotating = true;
        test.onActivityStopped(a);
        assert !a.finishing : "rotation";
        a.rotating = false;
        a.pip = false;
        a.on = false;
        justLeft.put(a, true);
        test.onActivityStopped(a);
        assert !a.finishing : "screen off";
        a.on = true;
        a.pip = true;
        test.onActivityStopped(a);
        assert a.finishing : "close while small";
        Activity b = new Activity();
        justLeft.put(b, true);
        test.onActivityStopped(b);
        assert b.finishing : "close after exit";
        System.out.println("PiP stop ownership, rotation, screen-off and close ordering passed");
    }
}
