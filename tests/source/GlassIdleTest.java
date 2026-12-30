class GlassIdleTest {
    public static void main(String[] args) {
        MorphIcon icon = new MorphIcon();
        icon.setColor(0x80445566);
        icon.setColor(0x80445566);
        assert icon.invalidations == 1 && icon.line.writes == 1 && icon.fill.writes == 1;
        icon.setColor(0xFF112233);
        assert icon.invalidations == 2;
        assert icon.line.getColor() == 0xFF112233 && icon.fill.getColor() == 0xFF112233;

        View media = new View();
        ViewOutlineProvider original = media.provider;
        unround(media);
        media.clipped = true;
        round(media, 24);
        unround(media);
        assert media.clipped && media.provider == original && media.writes == 0
                : "Glass must leave native clipping alone";

        media.clipped = false;
        round(media, 24);
        round(media, 24);
        assert media.clipped && media.writes == 2;
        assert media.provider instanceof MediaOutline;
        unround(media);
        unround(media);
        assert !media.clipped && media.provider == original && media.writes == 4;

        round(media, 24);
        media.provider = original;
        unround(media);
        assert media.clipped && media.writes == 6
                : "restoring Glass must leave a replacement provider and its clip alone";

        View sheet = new View();
        SheetOutline floating = new SheetOutline(false, 24, 10);
        sheet.provider = floating;
        floating.getOutline(sheet, sheet.outline);
        floating.refresh(sheet);
        assert sheet.invalidations == 0 : "an idle sheet must not post another redraw";

        sheet.y = 40;
        floating.refresh(sheet);
        floating.refresh(sheet);
        assert sheet.outline.bottom == 150 && sheet.invalidations == 1;
        sheet.windowBottom = 170;
        floating.refresh(sheet);
        assert sheet.outline.bottom == 120 && sheet.invalidations == 2
                : "keyboard/window changes must update the visible clip";
        sheet.side = 12;
        floating.refresh(sheet);
        assert sheet.outline.left == 12 && sheet.invalidations == 3;

        sheet.windowBottom = 400;
        sheet.foot = 30;
        floating.refresh(sheet);
        assert sheet.outline.bottom == 170 && sheet.invalidations == 4;
        sheet.y = 0;
        floating.refresh(sheet);
        assert sheet.invalidations == 4 : "moving an already fully visible sheet changes no clip";

        SheetOutline docked = new SheetOutline(true, 24, 10);
        sheet.provider = docked;
        docked.getOutline(sheet, sheet.outline);
        sheet.y = 70;
        docked.refresh(sheet);
        assert sheet.outline.bottom == 224 && sheet.invalidations == 4;
        sheet.height = 210;
        docked.refresh(sheet);
        assert sheet.outline.bottom == 234 && sheet.invalidations == 5;

        System.out.println("Glass tint and clipping stay idle until the appearance changes");
    }

    static class Paint {
        int color = 0xFF000000;
        int writes;
        int getColor() { return color; }
        void setColor(int color) { this.color = color; writes++; }
    }

    static class MorphIcon {
        final Paint line = new Paint();
        final Paint fill = new Paint();
        int invalidations;
        void invalidateSelf() { invalidations++; }
// include ui/glass/MorphIcon.java|    void setColor(int color)|    /** @return The state
    }

    static class Rect {
        int left, top, right, bottom;
        void set(int left, int top, int right, int bottom) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }
        void set(Rect other) { set(other.left, other.top, other.right, other.bottom); }
        @Override public boolean equals(Object other) {
            return other instanceof Rect rect && left == rect.left && top == rect.top
                    && right == rect.right && bottom == rect.bottom;
        }
    }

    static class Outline extends Rect {
        void setRoundRect(int left, int top, int right, int bottom, float radius) {
            set(left, top, right, bottom);
        }
    }

    static class ViewOutlineProvider {
        public void getOutline(View view, Outline outline) {}
    }

    static class View {
        final Outline outline = new Outline();
        ViewOutlineProvider provider = new ViewOutlineProvider();
        boolean clipped;
        int writes, invalidations;
        int y, height = 200, windowBottom = 200, side, foot;
        int getWidth() { return 300; }
        int getHeight() { return height; }
        boolean getClipToOutline() { return clipped; }
        void setClipToOutline(boolean clip) { clipped = clip; writes++; }
        ViewOutlineProvider getOutlineProvider() { return provider; }
        void setOutlineProvider(ViewOutlineProvider value) { provider = value; writes++; }
        void invalidateOutline() { invalidations++; provider.getOutline(this, outline); }
        void getLocationOnScreen(int[] location) { location[1] = y; }
        void getWindowVisibleDisplayFrame(Rect frame) { frame.bottom = windowBottom; }
    }

    private static int paddedFoot(View view) { return view.foot; }
    private static int paddedSide(View view) { return view.side; }

// include ui/glass/GlassMedia.java|    private static void round(View view, float radius)|    /** The fill each details pane
// include ui/glass/GlassSheets.java|    private static final class SheetOutline|    private static int paddedSide
}
