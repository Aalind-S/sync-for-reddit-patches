package app.morphe.extension.syncforreddit.ui.onboarding;

import java.util.ArrayList;

import app.morphe.extension.shared.Logger;

/**
 * Sync's onboarding is a pager of pages, each a class in {@code OnboardingActivity.c0} built by
 * reflection from a {@code (ViewGroup)} constructor. Sync fills the list in {@code onCreate}, and
 * this is called once it has, so changing the list is the whole of adding, removing, or replacing
 * a page.
 *
 * @noinspection unused
 */
public final class OnboardingPages {
    private OnboardingPages() {}

    private static final String PAGES =
            "com.laurencedawson.reddit_sync.ui.viewholders.onboarding.pages.";

    /** Whether the floating bar is in the build, which the Navigation type page offers. */
    public static boolean floatingBarIncluded() {
        return app.mix.extension.syncforreddit.shared.SyncHooks.useFloatingBar();
    }

    public static void arrange(ArrayList<Class<?>> pages) {
        try {
            ArrayList<Class<?>> original = pages;
            pages = new ArrayList<>(pages);
            if (pages.contains(CreditsPage.class) || indexOf(pages, "FinallyViewHolder") < 0) return;
            // Restoring purchases asks a store and servers that no longer sell anything.
            // Not removeIf, which is API 24.
            int purchases = indexOf(pages, "PurchasesViewHolder");
            if (purchases >= 0) {
                pages.remove(purchases);
            }

            if (floatingBarIncluded()) {
                replace(pages, "NavigationModeViewHolder", NavigationPage.class);
            }

            // The style first among the looks, since it changes how every view type is drawn.
            int viewType = indexOf(pages, "ViewTypeViewHolder");
            if (StylePage.available()) {
                pages.add(viewType >= 0 ? viewType : indexOf(pages, "FinallyViewHolder"), StylePage.class);
            }

            // Choices with a picture of their own, after the view type they are drawn in.
            int after = indexOf(pages, "ViewTypeViewHolder");
            after = after >= 0 ? after + 1 : indexOf(pages, "FinallyViewHolder");
            if (ChoicePage.offered(MenusPage.KEY)) {
                pages.add(after++, MenusPage.class);
            }
            if (ChoicePage.offered(BadgesPage.KEY)) {
                pages.add(after, BadgesPage.class);
            }

            // Keep Sync's native Settings page and fragment; its XML is extended by the patch.
            int settings = indexOf(pages, "SettingsViewHolder");
            if (app.morphe.extension.syncforreddit.ui.mature.MatureContentDialog.isPatchIncluded()) {
                pages.add(settings >= 0 ? settings + 1 : indexOf(pages, "FinallyViewHolder"), MatureContentPage.class);
            }

            int last = indexOf(pages, "FinallyViewHolder");
            pages.add(last >= 0 ? last : pages.size(), CreditsPage.class);
            original.clear();
            original.addAll(pages);
            int count = pages.size();
            Logger.printInfo(() -> "onboarding: " + count + " pages");
        } catch (Throwable ex) {
            Logger.printInfo(() -> "onboarding: could not arrange the pages: " + ex);
        }
    }

    private static void replace(ArrayList<Class<?>> pages, String simpleName, Class<?> ours) {
        int at = indexOf(pages, simpleName);
        if (at >= 0) {
            pages.set(at, ours);
        }
    }

    private static int indexOf(ArrayList<Class<?>> pages, String simpleName) {
        for (int i = 0; i < pages.size(); i++) {
            if (pages.get(i).getName().equals(PAGES + simpleName)) {
                return i;
            }
        }
        return -1;
    }
}
