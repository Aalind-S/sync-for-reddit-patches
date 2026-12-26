package app.morphe.extension.syncforreddit.ui.onboarding;

import android.view.ViewGroup;
import android.widget.Button;
import com.laurencedawson.reddit_sync.ui.viewholders.onboarding.AbstractOnboardingViewHolder;
import app.morphe.extension.shared.Logger;
import app.morphe.extension.syncforreddit.ui.mature.MatureContentDialog;

/** Optional shortcut; this page never changes an account itself. */
public class MatureContentPage extends AbstractOnboardingViewHolder {
    public MatureContentPage(ViewGroup parent) { super(parent); }
    @Override public int getIconRes() {
        return Pages.icon(itemView.getContext(), "sync_up_ic_explicit", "outline_info_24");
    }
    @Override public String getTitle() { return "Mature content"; }
    @Override public String getDescription() {
        return "If you are 18 or older, you can review Reddit's mature-content settings. "
                + "This is optional and can be done later under Filters.";
    }
    @Override protected void setup() {
        try {
            ViewGroup content = Pages.content(itemView);
            if (content == null) return;
            Button open = new Button(itemView.getContext());
            open.setText("Review account settings");
            open.setOnClickListener(view -> {
                try { MatureContentDialog.show(view.getContext(), null); }
                catch (Throwable ex) { Logger.printInfo(() -> "onboarding: could not open mature content"); }
            });
            content.addView(open);
        } catch (Throwable ex) { Logger.printInfo(() -> "onboarding: could not add mature content"); }
    }
}
