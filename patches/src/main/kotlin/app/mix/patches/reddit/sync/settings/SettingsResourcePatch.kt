/*
 * Copyright 2026 IMXEren.
 * https://gitlab.com/IMXEren/mix-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */
package app.mix.patches.reddit.sync.settings

import app.morphe.patcher.patch.document
import app.morphe.patches.reddit.customclients.sync.syncforreddit.settings.GatheredSettings
import app.morphe.util.ResourceGroup
import app.morphe.util.copyResources

private const val ROOT_ROW = "com.laurencedawson.reddit_sync.ui.preferences.custom.RootPreference"
private const val CATEGORY_HEADER = "com.laurencedawson.reddit_sync.ui.preferences.defaults.CategoryHeaderPreference"
internal const val EXTRAS_ID = "-101"

// Each feature registers its page only when selected. These IDs match MorpheSettings.Screen.
internal enum class ExtrasPage(
    val id: String,
    val xml: String,
    val title: String,
    val summary: String,
    val icon: String,
    val group: String? = null,
) {
    RESTORE("-103", "morphe_restore", "Restore content", "Removed posts, comments and authors", "outline_restore_24"),
    WEB("-104", "morphe_web", "WebView", "Manage website sessions and automatic sign-in", "outline_perm_identity_24"),
    FEEDS("-105", "morphe_custom_feed", "Custom feed", "Feeds served from other sites", "outline_view_agenda_24"),
    DIAGNOSTICS("-106", "morphe_diagnostics", "Diagnostics", "Reports and detailed tracing", "outline_robot", "Help"),
    FONTS("-108", "morphe_fonts", "Fonts", "Add fonts to the typeface choices", "brush_variant", "Cosmetics"),
    APPEARANCE("-109", "morphe_appearance", "Appearance and activity", "Customize posts, comments and commenter activity", "outline_settings_24", "Cosmetics"),
    FEATURES("-110", "morphe_features", "Feature switches", "Enable or disable features from the patches you installed", "outline_settings_24", "Controls");

    fun register() {
        val added = document("res/xml/morphe_settings.xml").use { doc ->
            val entries = doc.getElementsByTagName(ROOT_ROW)
            if ((0 until entries.length).any {
                    (entries.item(it) as org.w3c.dom.Element).getAttribute("app:preference_ref") == id
                }) return@use false
            val parent = if (group == null) {
                doc.getElementsByTagName("PreferenceCategory").item(0)
            } else {
                val categories = doc.getElementsByTagName("PreferenceCategory")
                (0 until categories.length).map { categories.item(it) as org.w3c.dom.Element }
                    .firstOrNull { category ->
                        val headers = category.getElementsByTagName(CATEGORY_HEADER)
                        (0 until headers.length).any {
                            (headers.item(it) as org.w3c.dom.Element).getAttribute("app:categoryTitle") == group
                        }
                    } ?: doc.createElement("PreferenceCategory").apply {
                    val header = doc.createElement(CATEGORY_HEADER)
                    header.setAttribute("app:categoryTitle", group)
                    appendChild(header)
                    doc.documentElement.appendChild(this)
                }
            }
            val row = doc.createElement(ROOT_ROW)
            row.setAttribute("android:title", title)
            row.setAttribute("android:summary", summary)
            row.setAttribute("app:custom_icon", "@drawable/$icon")
            row.setAttribute("app:preference_ref", id)
            parent.appendChild(row)
            true
        }
        if (!added) return

        // Search uses the same native fragment mode as the visible navigation row.
        val reference = "MORPHE_SETTINGS_$name"
        document("res/values/integers.xml").use { doc ->
            doc.documentElement.appendChild(doc.createElement("integer").apply {
                setAttribute("name", reference)
                textContent = id
            })
        }
        GatheredSettings.searchOn(xml, title, icon, reference)

        // Install navigation only when at least one page has been registered.
        document("res/xml/cat_root.xml").use { document ->
            val rows = document.getElementsByTagName(ROOT_ROW)
            if ((0 until rows.length).any {
                    (rows.item(it) as org.w3c.dom.Element).getAttribute("app:preference_ref") == EXTRAS_ID
                }) return@use
            val categories = document.getElementsByTagName("PreferenceCategory")
            val category = (0 until categories.length).map { categories.item(it) as org.w3c.dom.Element }
                .first { it.getAttribute("android:key") != "sync_up_alerts" }
            val entry = document.createElement(ROOT_ROW)
            entry.setAttribute("android:title", "Morphe Settings")
            entry.setAttribute("android:summary", "Configure optional features")
            entry.setAttribute("app:custom_icon", "@drawable/outline_settings_24")
            entry.setAttribute("app:preference_ref", EXTRAS_ID)
            val children = category.childNodes
            val firstSetting = (0 until children.length).map { children.item(it) }
                .firstOrNull { it.nodeName == ROOT_ROW }
            category.insertBefore(entry, firstSetting)
        }
    }
}

internal fun settingsXml(file: String) = app.morphe.patcher.patch.resourcePatch {
    execute {
        copyResources("reddit/sync/settings", ResourceGroup("xml", file))
    }
}

internal val settingsResourcePatch = app.morphe.patcher.patch.resourcePatch {
    execute {
        copyResources(
            "reddit/sync/settings",
            ResourceGroup("xml", "morphe_settings.xml"),
        )

    }
}
