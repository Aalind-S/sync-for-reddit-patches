package app.unified.credits

import app.morphe.patcher.patch.resourcePatch

internal const val CREDITS_KEY = "sync_unified_credits"

// Main-settings fallback when the user does not select the gathered settings patch.
internal val attributionPatch = resourcePatch(
    description = "Adds source acknowledgements to the settings.",
) {
    execute {
        document("res/xml/cat_root.xml").use { doc ->
            val screen = doc.documentElement
            val category = doc.createElement("PreferenceCategory")
            category.setAttribute("android:key", CREDITS_KEY)
            category.setAttribute("android:title", "Sync Unified Credits")
            screen.appendChild(category)

            fun credit(title: String, message: String, url: String) {
                val row = doc.createElement("Preference")
                row.setAttribute("android:title", title)
                row.setAttribute("android:summary", message)
                val intent = doc.createElement("intent")
                intent.setAttribute("android:action", "android.intent.action.VIEW")
                intent.setAttribute("android:data", url)
                row.appendChild(intent)
                category.appendChild(row)
            }
            credit(
                "Morphe",
                "This app uses code from Morphe. To learn more, visit http://morphe.software",
                "http://morphe.software",
            )
            credit(
                "Patcheddit",
                "This app uses code from Patcheddit. To learn more, visit https://reddit.com/r/patcheddit",
                "https://reddit.com/r/patcheddit",
            )
            credit(
                "All contributors and licenses",
                "View the original projects and their contributors on GitHub.",
                "https://github.com/Siddanthh/sync-for-reddit-patches/blob/main/CREDITS.md",
            )
        }
    }
}
