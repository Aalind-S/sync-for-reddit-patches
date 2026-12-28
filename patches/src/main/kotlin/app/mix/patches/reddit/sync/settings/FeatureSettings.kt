package app.mix.patches.reddit.sync.settings

import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.resourcePatch
import org.w3c.dom.Element

private const val PREFERENCES = "com.laurencedawson.reddit_sync.ui.preferences.defaults"
private val featureSettingsPage = settingsXml("${ExtrasPage.FEATURES.xml}.xml")

/** Each selectable patch declares its own control. */
internal fun featureSwitch(
    key: String,
    group: String,
    title: String,
    summary: String,
    initialValue: () -> Boolean = { true },
) = resourcePatch {
    dependsOn(settingsPatch, featureSettingsPage)
    execute {
        document("res/xml/morphe_features.xml").use { document ->
            val screen = document.documentElement
            val groups = screen.getElementsByTagName("PreferenceCategory")
            val category = (0 until groups.length).map { groups.item(it) as Element }
                .firstOrNull { it.getAttribute("android:key") == "morphe_features_$group" }
                ?: document.createElement("PreferenceCategory").apply {
                    setAttribute("android:key", "morphe_features_$group")
                    appendChild(document.createElement("$PREFERENCES.CategoryHeaderPreference").apply {
                        setAttribute("app:categoryTitle", when (group) {
                            "media" -> "Media and uploads"
                            "feed" -> "Feeds and comments"
                            else -> "Interface"
                        })
                    })
                    screen.appendChild(this)
                }
            category.appendChild(document.createElement("$PREFERENCES.SyncCheckBoxPreference").apply {
                setAttribute("android:key", key)
                setAttribute("android:title", title)
                setAttribute("android:summary", summary)
                setAttribute("android:defaultValue", initialValue().toString())
            })
        }
        ExtrasPage.FEATURES.register()
    }
}
