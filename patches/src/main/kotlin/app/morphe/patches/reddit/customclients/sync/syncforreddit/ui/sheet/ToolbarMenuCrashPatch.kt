package app.morphe.patches.reddit.customclients.sync.syncforreddit.ui.sheet

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patches.reddit.customclients.sync.SyncForRedditCompatible
import io.github.sazap10.patches.sync.targetsdk.sheetInsetsHook

@Suppress("unused")
val toolbarMenuCrashPatch = bytecodePatch(
    name = "Stop the toolbar menus closing the app",
    description = "Keeps Sync open when the sort or overflow button in the toolbar is tapped, " +
            "which closes it on some devices.",
    default = true
) {
    dependsOn(app.unified.credits.attributionPatch)
    category("1. Essentials")

    dependsOn(sheetInsetsHook)
    compatibleWith(*SyncForRedditCompatible)
}
