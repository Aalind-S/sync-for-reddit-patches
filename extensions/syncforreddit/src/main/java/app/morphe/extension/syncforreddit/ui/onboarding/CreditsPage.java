package app.morphe.extension.syncforreddit.ui.onboarding;

import android.content.Intent;
import android.net.Uri;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import com.laurencedawson.reddit_sync.ui.viewholders.onboarding.AbstractOnboardingViewHolder;
import app.morphe.extension.shared.Logger;

/** Credit the merged project and its independent upstreams, without a fragment transaction. */
public class CreditsPage extends AbstractOnboardingViewHolder {
    public CreditsPage(ViewGroup parent) { super(parent); }
    @Override public int getIconRes() {
        return Pages.icon(itemView.getContext(), "sync_up_ic_heart", "outline_info_24");
    }
    @Override public String getTitle() { return "Credits"; }
    @Override public String getDescription() {
        return "Sync Unified combines patches from independent projects. Thanks to the original "
                + "authors and contributors, including Sync Up, Mix, Patcheddit and Morphe.";
    }
    @Override protected void setup() {
        try {
            ViewGroup content = Pages.content(itemView);
            if (content == null) return;
            LinearLayout links = new LinearLayout(itemView.getContext());
            links.setOrientation(LinearLayout.VERTICAL);
            add(links, "Project, authors and licenses",
                    "https://github.com/Siddanthh/sync-for-reddit-patches/blob/main/CREDITS.md");
            add(links, "Sync Up (original setup implementation)", "https://github.com/RashKash103/sync-up");
            add(links, "Support Sync Up on Ko-fi", "https://ko-fi.com/rkashem");
            content.addView(links);
        } catch (Throwable ex) { Logger.printInfo(() -> "onboarding: could not build credits"); }
    }
    private void add(LinearLayout links, String text, String url) {
        Button button = new Button(links.getContext());
        button.setText(text);
        button.setOnClickListener(view -> {
            try { view.getContext().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
            catch (Throwable ex) { Logger.printInfo(() -> "onboarding: could not open credit link"); }
        });
        links.addView(button);
    }
}
