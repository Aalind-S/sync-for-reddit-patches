class SingleBackTest {
    public static void main(String[] args) {
        Activity drawer = new Activity(true);
        OnBackAnimationCallback back = register(drawer);
        back.onBackStarted(new BackEvent());
        drawer.drawerOpen = false; // A native dismissal occurs before the gesture commits.
        back.onBackInvoked();
        assert !drawer.finished && drawer.backPresses == 0
                : "a gesture that started on a drawer must not exit after the drawer closes";

        Activity replaced = new Activity(true);
        back = register(replaced);
        back.onBackStarted(new BackEvent());
        unregisterAny();
        replaced.drawerOpen = false;
        back.onBackInvoked();
        assert !replaced.finished : "an unregistered callback must not replay Back";

        Activity open = new Activity(true);
        back = register(open);
        back.onBackStarted(new BackEvent());
        back.onBackInvoked();
        assert !open.drawerOpen && !open.finished && open.backPresses == 1;

        Activity root = new Activity(false);
        back = register(root);
        back.onBackStarted(new BackEvent());
        back.onBackInvoked();
        assert root.finished && root.backPresses == 1 : "a gesture starting at home still exits";
        unregisterAny();

        Activity keyRoot = new Activity(false);
        back = register(keyRoot);
        back.onBackInvoked();
        assert keyRoot.finished && keyRoot.backPresses == 1 : "a Back commit without animation still exits";
        unregisterAny();
        System.out.println("Drawer back commits preserve native dismissal and a fresh root exit");
    }

    private static OnBackAnimationCallback register(Activity activity) {
        BackCallbackHelper.register(activity);
        return (OnBackAnimationCallback) activity.dispatcher.callback;
    }

    static class MainActivityState {
        static boolean isRootState(Activity activity) { return !activity.drawerOpen; }
        static boolean swapsInside(Activity activity) { return false; }
    }

    static class PredictiveBackFix {
        static void updateRegistration(Activity activity) {
            if (MainActivityState.isRootState(activity)) unregisterAny();
        }
    }

    static class Activity {
        final OnBackInvokedDispatcher dispatcher = new OnBackInvokedDispatcher();
        boolean drawerOpen;
        boolean finished;
        int backPresses;
        Activity(boolean drawerOpen) { this.drawerOpen = drawerOpen; }
        OnBackInvokedDispatcher getOnBackInvokedDispatcher() { return dispatcher; }
        View findViewById(int id) { return null; }
        boolean onKeyUp(int key, KeyEvent event) {
            backPresses++;
            if (drawerOpen) drawerOpen = false;
            else finished = true;
            return true;
        }
    }

    static class OnBackInvokedDispatcher {
        static final int PRIORITY_DEFAULT = 0;
        OnBackInvokedCallback callback;
        void registerOnBackInvokedCallback(int priority, OnBackInvokedCallback next) { callback = next; }
        void unregisterOnBackInvokedCallback(OnBackInvokedCallback old) {
            if (callback == old) callback = null;
        }
    }
    interface OnBackInvokedCallback { void onBackInvoked(); }
    interface OnBackAnimationCallback extends OnBackInvokedCallback {
        void onBackStarted(BackEvent event);
        void onBackProgressed(BackEvent event);
        void onBackCancelled();
    }
    static class KeyEvent {
        static final int KEYCODE_BACK = 4, ACTION_UP = 1;
        KeyEvent(int action, int key) {}
    }
    static class BackEvent { float getProgress() { return 0; } }
    static class android {
        static class R { static class id { static final int content = 1; } }
    }
    static class View {
        int getWidth() { return 0; }
        int getHeight() { return 0; }
        float getScaleX() { return 1; }
        float getScaleY() { return 1; }
        float getAlpha() { return 1; }
        float getPivotX() { return 0; }
        float getPivotY() { return 0; }
        void setScaleX(float scale) {}
        void setScaleY(float scale) {}
        void setAlpha(float alpha) {}
        void setPivotX(float pivot) {}
        void setPivotY(float pivot) {}
    }

    static class BackCallbackHelper {
        static boolean insideAnimationEnabled() { return false; }
// include extensions/syncit/src/main/java/app/syncpatches/predictiveback/BackCallbackHelper.java|    private static Activity registeredActivity|    private static boolean insideAnimationEnabled
// include extensions/syncit/src/main/java/app/syncpatches/predictiveback/BackCallbackHelper.java|    static void unregisterAny|
    }

    private static void unregisterAny() { BackCallbackHelper.unregisterAny(); }
}
