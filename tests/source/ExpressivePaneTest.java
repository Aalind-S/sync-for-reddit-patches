import java.util.HashMap;
import java.util.List;
import java.util.Map;

class ExpressivePaneTest {
    public static void main(String[] args) {
        View content = new View();
        android.view.ViewGroup root = new android.view.ViewGroup(content);
        android.view.ViewOutlineProvider replacement = new android.view.ViewOutlineProvider();
        secondPane(root, true, 2);
        content.setOutlineProvider(replacement);
        int writes = content.outlineWrites + content.clipWrites;
        secondPane(root, false, 2);
        secondPane(root, false, 2);
        assert content.getOutlineProvider() == replacement && content.getClipToOutline()
                : "turning Expressive off must leave a newer outline and its clipping alone";
        assert content.outlineWrites + content.clipWrites == writes;

        content = new View();
        root = new android.view.ViewGroup(content);
        android.view.ViewOutlineProvider original = new android.view.ViewOutlineProvider();
        content.setOutlineProvider(original);
        content.setClipToOutline(true);
        int previousClipWrites = content.clipWrites;
        secondPane(root, true, 2);
        android.view.ViewOutlineProvider shaped = content.getOutlineProvider();
        assert shaped != original;
        secondPane(root, true, 2);
        assert content.getOutlineProvider() == shaped;
        secondPane(root, false, 2);
        assert content.getOutlineProvider() == original && content.getClipToOutline();
        assert content.clipWrites == previousClipWrites : "the pane was already clipped";

        content = new View();
        root = new android.view.ViewGroup(content);
        secondPane(root, true, 2);
        android.graphics.Outline outline = new android.graphics.Outline();
        content.getOutlineProvider().getOutline(content, outline);
        assert outline.right == 148 && outline.bottom == 200 && outline.radius == 48;
        assert content.getClipToOutline();
        secondPane(root, false, 2);
        assert content.getOutlineProvider() == null && !content.getClipToOutline();
        assert content.outlineWrites == 2 && content.clipWrites == 2;
        System.out.println("Expressive pane cleanup restores its own outline and preserves newer clipping");
    }

    static final class ExpressiveLook {
        static List<View> all(View root, String id) { return List.of(root); }
    }

    static class View {
        private android.view.ViewOutlineProvider outline;
        private boolean clip;
        int outlineWrites;
        int clipWrites;
        int getWidth() { return 100; }
        int getHeight() { return 200; }
        android.view.ViewOutlineProvider getOutlineProvider() { return outline; }
        void setOutlineProvider(android.view.ViewOutlineProvider value) {
            outline = value;
            outlineWrites++;
        }
        boolean getClipToOutline() { return clip; }
        void setClipToOutline(boolean value) {
            clip = value;
            clipWrites++;
        }
    }

    static final class android {
        static final class view {
            static class ViewOutlineProvider {
                public void getOutline(View view, graphics.Outline outline) {}
            }
            static final class ViewGroup extends View {
                private final View child;
                ViewGroup(View child) { this.child = child; }
                int getChildCount() { return 1; }
                View getChildAt(int index) { return child; }
            }
        }
        static final class graphics {
            static final class Outline {
                int right;
                int bottom;
                float radius;
                void setRoundRect(int left, int top, int right, int bottom, float radius) {
                    this.right = right;
                    this.bottom = bottom;
                    this.radius = radius;
                }
            }
        }
    }

    static final class app {
        static final class morphe {
            static final class extension {
                static final class syncforreddit {
                    static final class ui {
                        static class ScreenMap<K, V> extends HashMap<K, V> {}
                    }
                }
            }
        }
    }

// include ui/expressive/AppBars.java|    /** The second pane's own outline|    static boolean nothingWorn
// include ui/expressive/AppBars.java|    private static void secondPane|    /**
}
