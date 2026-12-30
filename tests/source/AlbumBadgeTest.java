class AlbumBadgeTest {
    private static boolean touch(TextView badge, int action) {
        return badge.onTouchEvent(new MotionEvent(action));
    }

    public static void main(String[] args) {
        View root = new View(null, 0, 0, 300, 400);
        root.toolbar = new View(root, 0, 20, 300, 48);
        ViewPager pager = new ViewPager(root);
        View page = new View(pager, 0, 0, 300, 400);
        View content = new View(page, 0, 0, 300, 400);
        assert AlbumBadgeView.forPage(root).getClass() == TextView.class;
        TextView view = AlbumBadgeView.forPage(content);
        assert view instanceof AlbumBadgeView;
        AlbumBadgeView badge = (AlbumBadgeView) view;
        badge.parent = content;
        badge.x = 12;
        badge.width = 115;
        badge.height = 30;
        badge.translationY = 36;
        assert badge.clearToolbar(36, 12) == 80 : "badge should clear the toolbar";
        badge.translationY = 80;
        assert badge.clearToolbar(36, 12) == 80 : "clearance should not feed back into itself";
        root.toolbar.shown = false;
        assert badge.clearToolbar(36, 12) == 36 : "hidden toolbar should leave the badge in its corner";
        root.toolbar.shown = true;
        root.toolbar.x = 150;
        root.toolbar.width = 150;
        assert badge.clearToolbar(36, 12) == 36 : "unobstructed badge should stay at its normal height";

        badge.checkGesture();
        assert touch(badge, MotionEvent.ACTION_DOWN);
        assert touch(badge, MotionEvent.ACTION_UP);
        assert badge.deliverClick();
        assert badge.clicks == 1;

        page.x = 150;
        assert !touch(badge, MotionEvent.ACTION_DOWN) : "adjacent page cannot start a tap";
        assert !badge.performClick() : "adjacent page cannot open via accessibility either";
        page.x = 0;
        assert touch(badge, MotionEvent.ACTION_DOWN);
        page.x = 10;
        badge.checkGesture();
        assert badge.cancellations == 1 : "moving off the center cancels a tap";

        page.x = 0;
        badge.checkGesture();
        assert touch(badge, MotionEvent.ACTION_DOWN);
        assert touch(badge, MotionEvent.ACTION_UP);
        pager.current = 1; // Change selection before TextView's posted click runs.
        assert !badge.deliverClick() : "a posted click must not cross pages";
        assert badge.clicks == 1;
        badge.checkGesture();
        assert !touch(badge, MotionEvent.ACTION_DOWN) : "old centered page cannot claim new selection";

        page.x = 300;
        badge.checkGesture();
        page.x = 0;
        badge.checkGesture();
        assert touch(badge, MotionEvent.ACTION_DOWN);
        assert touch(badge, MotionEvent.ACTION_CANCEL);
        assert touch(badge, MotionEvent.ACTION_UP);
        assert !badge.deliverClick() : "native cancellation must reach the badge";

        assert touch(badge, MotionEvent.ACTION_DOWN);
        assert touch(badge, MotionEvent.ACTION_UP);
        badge.onDetachedFromWindow();
        assert !badge.deliverClick() : "detaching must clear the posted click";
        assert badge.clicks == 1;
        System.out.println("Album badges avoid toolbar overlap and cancel stale or detached taps");
    }
}

// include ui/aipatterns/AlbumBadgeView.java|final class AlbumBadgeView extends TextView|
}

class Context {
    String getPackageName() { return "test"; }
}

class Resources {
    int getIdentifier(String name, String type, String packageName) { return 1; }
}

class Rect {}

class SystemClock {
    static long uptimeMillis() { return 1; }
}

class MotionEvent {
    static final int ACTION_DOWN = 0, ACTION_UP = 1, ACTION_CANCEL = 3;
    private final int action;

    MotionEvent(int action) { this.action = action; }
    int getActionMasked() { return action; }
    static MotionEvent obtain(long down, long when, int action, float x, float y, int meta) {
        return new MotionEvent(action);
    }
    void recycle() {}
}

class View {
    View parent, toolbar;
    int x, y, width, height;
    boolean shown = true, attached = true;
    float translationY;

    View(View parent, int x, int y, int width, int height) {
        this.parent = parent;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }
    View getParent() { return parent; }
    Context getContext() { return new Context(); }
    Resources getResources() { return new Resources(); }
    View getRootView() { return parent == null ? this : parent.getRootView(); }
    View findViewById(int id) { return toolbar; }
    boolean isShown() { return shown; }
    boolean isAttachedToWindow() { return attached; }
    boolean isClickable() { return true; }
    float getAlpha() { return 1; }
    boolean getGlobalVisibleRect(Rect rect) { return shown && width > 0 && height > 0; }
    int getWidth() { return width; }
    int getHeight() { return height; }
    int getPaddingLeft() { return 0; }
    int getPaddingRight() { return 0; }
    float getTranslationY() { return translationY; }
    void getLocationInWindow(int[] point) {
        if (parent == null) point[0] = point[1] = 0;
        else parent.getLocationInWindow(point);
        point[0] += x;
        point[1] += y + Math.round(translationY);
    }
}

class ViewPager extends View {
    int current;
    ViewPager(View parent) { super(parent, 0, 0, 300, 400); }
    int t() { return current; }
}

class TextView extends View {
    int clicks, cancellations;
    private boolean pressed, pending;

    TextView(Context context) { super(null, 0, 0, 0, 0); }
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> pressed = true;
            case MotionEvent.ACTION_UP -> {
                pending = pressed;
                pressed = false;
            }
            case MotionEvent.ACTION_CANCEL -> {
                cancellations++;
                pressed = pending = false;
            }
        }
        return true;
    }
    void cancelPendingInputEvents() { pending = false; }
    public boolean performClick() { clicks++; return true; }
    boolean deliverClick() {
        if (!pending) return false;
        pending = false;
        return performClick();
    }
    protected void onDetachedFromWindow() { attached = false; }
}
