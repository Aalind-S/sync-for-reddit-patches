package app.morphe.extension.syncforreddit.ui.aipatterns;

import android.graphics.Rect;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;

import androidx.viewpager.widget.ViewPager;

/**
 * Album badge touch support adapted from Sync Up, RashKash103, commit 4314731 (GPL-3.0).
 * Leave the toolbar and pager's touch handlers intact by avoiding the toolbar's touch area.
 */
final class AlbumBadgeView extends TextView {
    private static final int NO_PAGE = -1;

    private final ViewPager pager;
    private final View page;
    private final int toolbarId;
    private final int[] here = new int[2];
    private final int[] there = new int[2];
    private final Rect visible = new Rect();
    private int centeredPage = NO_PAGE;
    private int touchPage = NO_PAGE;

    private AlbumBadgeView(ViewPager pager, View page) {
        super(page.getContext());
        this.pager = pager;
        this.page = page;
        toolbarId = getResources().getIdentifier("toolbar", "id", getContext().getPackageName());
    }

    static TextView forPage(View content) {
        // Identify the pager's actual page even when image_content is nested inside it.
        for (View child = content; child.getParent() instanceof View; ) {
            View parent = (View) child.getParent();
            if (parent instanceof ViewPager) return new AlbumBadgeView((ViewPager) parent, child);
            child = parent;
        }
        return new TextView(content.getContext());
    }

    /** Put the badge below the toolbar only if their normal bounds would overlap. */
    float clearToolbar(float top, int gap) {
        View bar = toolbarId == 0 ? null : getRootView().findViewById(toolbarId);
        if (bar == null || !bar.isShown() || getWidth() == 0 || getHeight() == 0) return top;
        getLocationInWindow(here);
        bar.getLocationInWindow(there);
        int badgeTop = here[1] + Math.round(top - getTranslationY());
        int barBottom = there[1] + bar.getHeight();
        if (badgeTop < barBottom && badgeTop + getHeight() > there[1]
                && here[0] < there[0] + bar.getWidth() && here[0] + getWidth() > there[0]) {
            return top + barBottom - badgeTop + gap;
        }
        return top;
    }

    private boolean centered() {
        if (!isAttachedToWindow() || page.getParent() != pager
                || !page.isShown() || !page.getGlobalVisibleRect(visible)) return false;
        page.getLocationInWindow(here);
        pager.getLocationInWindow(there);
        // Adjacent pages remain attached. A page must be centered before its badge can open.
        int pageCenter = 2 * here[0] + page.getWidth();
        int pagerCenter = 2 * there[0] + pager.getWidth() + pager.getPaddingLeft() - pager.getPaddingRight();
        return Math.abs(pageCenter - pagerCenter) <= 2;
    }

    private boolean visiblePage() {
        return centeredPage == pager.t() && centered() && isShown() && isClickable()
                && getAlpha() > 0.05f && getGlobalVisibleRect(visible);
    }

    private boolean samePage() {
        return visiblePage() && touchPage == pager.t();
    }

    void checkGesture() {
        // Selection may update before the old page starts moving. Do not claim the new
        // index for an old page that has stayed centered through that selection change.
        if (!centered()) centeredPage = NO_PAGE;
        else if (centeredPage == NO_PAGE) centeredPage = pager.t();
        if (touchPage != NO_PAGE && !samePage()) cancelGesture();
    }

    void cancelGesture() {
        if (touchPage == NO_PAGE) return;
        touchPage = NO_PAGE;
        long now = SystemClock.uptimeMillis();
        MotionEvent cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0, 0, 0);
        try {
            super.onTouchEvent(cancel);
            cancelPendingInputEvents();
        } finally {
            cancel.recycle();
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                cancelGesture();
                if (!visiblePage()) return false;
                touchPage = pager.t();
                break;
            case MotionEvent.ACTION_CANCEL:
                touchPage = NO_PAGE;
                break;
            default:
                if (!samePage()) {
                    cancelGesture();
                    return true;
                }
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        // TextView may deliver its click after the last touch event. Recheck then as well.
        if (!visiblePage() || (touchPage != NO_PAGE && touchPage != pager.t())) {
            cancelGesture();
            return false;
        }
        touchPage = NO_PAGE;
        return super.performClick();
    }

    @Override
    protected void onDetachedFromWindow() {
        centeredPage = NO_PAGE;
        cancelGesture();
        super.onDetachedFromWindow();
    }
}
