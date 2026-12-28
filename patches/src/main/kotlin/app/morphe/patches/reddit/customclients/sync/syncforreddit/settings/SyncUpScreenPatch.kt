package app.morphe.patches.reddit.customclients.sync.syncforreddit.settings

import app.mix.patches.reddit.sync.settings.EXTRAS_ID
import app.mix.patches.reddit.sync.settings.ExtrasPage
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.decode
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patches.reddit.customclients.sync.SyncForRedditCompatible
import app.morphe.patches.reddit.customclients.sync.syncforreddit.extension.sharedExtensionPatch
import app.morphe.patches.util.drawableNamed
import app.unified.credits.CREDITS_KEY
import app.unified.credits.attributionPatch
import org.w3c.dom.Element

private const val PREFERENCES = "com.laurencedawson.reddit_sync.ui.preferences"

private const val CATEGORY = "$PREFERENCES.defaults.CategoryHeaderPreference"
private const val HEADER = "$PREFERENCES.HeaderPreference"
private const val ROOT_ROW = "$PREFERENCES.custom.RootPreference"

private const val SCREEN_CLASS_DESCRIPTOR =
    "Lapp/morphe/extension/syncforreddit/settings/SyncUpScreen;"

/** The screen's own number, which has to match the one the extension answers to. */
private const val SCREEN_ID = "SYNC_UP_ALL"

private const val SCREEN_NUMBER = 8000

private const val THE_XML = "sync_up_all"

private const val TITLE = "Morphe Settings"

/** Keep the first twelve slots for detailed groups and seven more for the main menu pages. */
private const val MOST_DETAIL_PAGES = 12

/** What marks a row as one of this bundle's, which is the whole of how this screen is built. */
private const val OURS = "sync_up_"

private const val KEY = "android:key"

private const val LEADS_TO = "app:preference_ref"

private enum class MenuSection(val title: String, val summary: String, val icon: String) {
    APPEARANCE("Appearance", "Themes, fonts, icons and layout", "outline_settings_24"),
    NAVIGATION("Navigation & gestures", "Bars, menus, swipe actions and feedback", "outline_menu_24"),
    CONTENT("Posts, comments & media", "Filters, previews, AI labels and video", "outline_view_agenda_24"),
    ARCHIVES("Archives & feeds", "Restore removed content and manage custom feeds", "outline_restore_24"),
    ACCOUNTS("Accounts & backups", "Sign-in, privacy, backups and connections", "outline_perm_identity_24"),
    SUPPORT("Support", "Diagnostics and problem reports", "outline_report_24"),
}

private fun menuFor(title: String): MenuSection = when (title) {
    "Appearance and activity", "Fonts", "Icons", "Painted and tagged users", "Resizable panes",
    "Style", "Subreddit banner", "Theme management" -> MenuSection.APPEARANCE
    "Comment navigation bar", "Floating button", "Haptic feedback", "Navigation bar",
    "Navigation pill", "Post menu", "Predictive back", "Swipe actions" -> MenuSection.NAVIGATION
    "AI pictures", "Comment filters", "Hidden previews", "Link styles", "Links in search",
    "Mature content", "Media badges", "Media in comments", "Peeking at a gallery", "Picture viewer",
    "Picture-in-picture", "Translation", "Video gestures" -> MenuSection.CONTENT
    "Custom feed", "Random subreddit", "Restore content" -> MenuSection.ARCHIVES
    "Diagnostics", "Record a problem", "Reporting a problem" -> MenuSection.SUPPORT
    else -> MenuSection.ACCOUNTS
}

/**
 * What this bundle's own generated screens are called, so they are never read as settings to
 * gather: they are the gathered screens.
 */
private const val GENERATED = "sync_up_all"

/**
 * Gathers every setting this bundle adds onto one screen of its own.
 *
 * <p><b>Gathered, not moved.</b> Each row stays where a reader would look for it; this is a
 * second way in for somebody who wants to see what the patches changed, which issue #65 asked
 * for because the rows are otherwise indistinguishable from Sync's own.
 *
 * <p><b>Built from what was actually injected, in a finalize block.</b> Every other patch has
 * run by then, so the screen is a reading of the settings as they ended up rather than a list
 * written down beside them — a row added, renamed or dropped elsewhere turns up here, or stops
 * turning up here, with nobody remembering to say so. A hand-kept list would have been wrong
 * within a release.
 *
 * <p>The same key in two places is one setting, since a preference is backed by its key rather
 * than by the row drawn for it. It costs nothing in a backup either: Sync's Backup walks
 * `SharedPreferences.getAll()` rather than the preference tree.
 */
internal val syncUpSettingsPatch = resourcePatch(
    description = "Writes the screen this bundle's settings are gathered on.",
) {
    compatibleWith(*SyncForRedditCompatible)
    dependsOn(attributionPatch)

    execute {
        // An id of its own, which is how Sync tells its screens apart.
        document("res/values/integers.xml").use { document ->
            val resources = document.getElementsByTagName("resources").item(0) as Element
            val id = document.createElement("integer")
            id.setAttribute("name", SCREEN_ID)
            id.appendChild(document.createTextNode(SCREEN_NUMBER.toString()))
            resources.appendChild(id)
        }
    }

    finalize {
        // What the patches themselves asked for, which is only ever read here: a finalize block
        // runs once every patch's execute has, so a patch that was applied has had its say and
        // one that was not has asked for nothing.
        val groups = GatheredSettings.asked()
        val wanted = GatheredSettings.theirRows()

        // Every row this bundle is responsible for, read off the settings as they ended up
        // rather than from a list written beside them.
        val rows = linkedMapOf<String, MutableList<Element>>()
        val loose = mutableListOf<Element>()

        // **Sync's own, kept apart from ours.** A reader opening this screen is asking what the
        // patches changed, and a row Sync wrote and a row this bundle wrote are different
        // answers to that: one is a setting that was always there and is now reachable, the
        // other is a setting that did not exist. Mixing them in among ours would claim the
        // first as ours.
        val unlocked = linkedMapOf<String, MutableList<Element>>()
        val unlockGroup = groups.flatMap { group -> group.unlocks.map { it to group.title } }.toMap()

        // **Except where a row of ours is meaningless without one of Sync's.** A group may name
        // one of its own `unlocks` or `theirs` as leading it, and that row is then drawn at the
        // head of the group rather than away among the rest of Sync's. *Website preview size*
        // is the case: it is greyed out until *Show website previews* is on, so the two in
        // different categories read as a setting that does nothing.
        val leads = linkedMapOf<String, MutableList<Element>>()
        val whatLeads = groups.flatMap { group -> group.leads.map { it to group.title } }.toMap()
        groups.forEach { group ->
            val stray = group.leads - (group.unlocks + group.theirs).toSet()
            if (stray.isNotEmpty()) {
                throw PatchException(
                    "${group.title} asks to be led by settings it did not ask for: " +
                        stray.joinToString(),
                )
            }
        }

        // Rows a page is the home of, wherever they are written: the gathered screen leads to
        // the page instead of listing them away from everything they govern.
        val beforeThePage = linkedMapOf<String, MutableList<Element>>()
        val found = mutableSetOf<String>()
        val copied = mutableSetOf<String>()

        // **Every settings resource there is, rather than a list of them.** A hand-written
        // list is the same drift this screen exists to avoid, one level up: it had `cat_links`
        // missing, which is where both mirrors keep their switch, and `cat_root`, which is
        // where the alerts are — so those rows were simply absent and nothing said so.
        val ours = GatheredSettings.ourPages()
        val theirOwn = ours.flatMap { it.files }.toSet()
        val directories = listOf("res/xml", "res/xml-v26", "res/xml-v31")
        // On-demand decoding leaves the workspace listing incomplete until resources are decoded.
        decode(*directories.map { "$it/*.xml" }.toTypedArray())
        val toRead = directories.asSequence()
            .flatMap { directory ->
                get(directory).listFiles().orEmpty().asSequence()
                    .filter { it.isFile && it.name.endsWith(".xml") }
                    .map { "$directory/${it.name}" }
            }
            .filterNot { it.substringAfterLast('/').startsWith(GENERATED) }
            .filterNot { it in theirOwn || "res/xml/${it.substringAfterLast('/')}" in theirOwn }
            // Prefer the base XML and read a qualified-only file at its real path.
            .distinctBy { it.substringAfterLast('/') }
            .sorted()
            .toList()

        toRead.forEach { file ->
            document(file).use { document ->
                val all = document.getElementsByTagName("*")
                (0 until all.length)
                    .map { all.item(it) as Element }
                    .filter { row ->
                        val key = row.getAttribute(KEY)
                        // **Only rows.** A category carries a key too — the alerts are wrapped
                        // in one — and copying a category into another category is not a thing
                        // a screen can draw.
                        if (row.tagName.endsWith("PreferenceCategory") ||
                            row.tagName.endsWith("PreferenceScreen")
                        ) {
                            return@filter false
                        }
                        if (GatheredSettings.isNeverGathered(key)) {
                            return@filter false
                        }
                        // A row the page is the home of is drawn just above the row that
                        // leads to it, rather than in a group of its own at the other end of
                        // the screen — see below.
                        val home = GatheredSettings.ourPages().firstOrNull { page ->
                            page.ours.any { key.startsWith(it) }
                        }
                        if (home != null) {
                            if (copied.add(key)) beforeThePage.getOrPut(home.title) { mutableListOf() } += row
                            if (key in wanted) found += key
                            return@filter false
                        }
                        // **Whether it is hidden is not asked.** This bundle writes several of
                        // its own rows hidden and reveals them in code once it knows they are
                        // worth offering — the report switch and both mirror switches are
                        // written that way — so skipping a hidden row skipped exactly those.
                        key.startsWith(OURS) || key in wanted
                    }
                    .forEach { row ->
                        val key = row.getAttribute(KEY)
                        found += key
                        if (!copied.add(key)) return@forEach
                        val leading = whatLeads[key]
                        if (leading != null) {
                            leads.getOrPut(leading) { mutableListOf() } += row
                            return@forEach
                        }
                        val unlockedBy = unlockGroup[key]
                        if (unlockedBy != null) {
                            unlocked.getOrPut(unlockedBy) { mutableListOf() } += row
                            return@forEach
                        }
                        val group = groups.firstOrNull { group ->
                            key in group.theirs || group.ours.any { key.startsWith(it) }
                        }
                        if (group == null) {
                            loose += row
                        } else {
                            rows.getOrPut(group.title) { mutableListOf() } += row
                        }
                    }
            }
        }

        // A row a patch asked for and Sync no longer has is a patch failure naming it, rather
        // than a screen quietly missing the row that made its neighbours make sense.
        val missing = wanted - found
        if (missing.isNotEmpty()) {
            throw PatchException(
                "Sync no longer has the settings asked to be gathered: ${missing.joinToString()}",
            )
        }

        val root = StringBuilder()
        val sections = MenuSection.entries.associateWith { StringBuilder() }
        val titles = mutableListOf<String>()

        fun link(title: String, summary: String, icon: String, reference: String): String {
            val drawable = icon.takeIf { it.isNotEmpty() }?.let { drawableNamed(it) }
            return "<$ROOT_ROW\n    android:title=\"${escaped(title)}\"" +
                (if (summary.isEmpty()) "" else "\n    android:summary=\"${escaped(summary)}\"") +
                (if (drawable == null) "" else "\n    app:custom_icon=\"$drawable\"") +
                "\n    $LEADS_TO=\"$reference\" />\n"
        }

        fun submenu(title: String, summary: String, icon: String, contents: String): String {
            titles += title
            val which = titles.size
            screenOf("${THE_XML}_group_$which", title, contents.trimEnd())
            return link(title, summary, icon, "@integer/${SCREEN_ID}_GROUP_$which")
        }

        // Keep detailed settings pages where a patch requested one. Smaller groups become
        // headings inside their topic submenu, with dependencies next to the rows they govern.
        val inlineByName = sortedMapOf<String, String>()
        groups.forEach { group ->
            val settings = leads[group.title].orEmpty() + rows[group.title].orEmpty()
            if (settings.isEmpty()) return@forEach
            val asScreen = group.asScreen ?: (settings.size > GatheredSettings.ENOUGH_FOR_A_SCREEN)
            if (!asScreen || titles.size >= MOST_DETAIL_PAGES) {
                inlineByName[group.title] =
                    categoryOf(group.title, settings.joinToString("\n") { asWritten(it) })
                return@forEach
            }

            val bySection = settings.groupBy { group.sectionOf(it.getAttribute(KEY)) }
            val contents = buildList {
                bySection[null]?.let { add(it.joinToString("\n") { row -> asWritten(row) }) }
                group.sections.values.distinct().forEach { heading ->
                    bySection[heading]?.let {
                        add(categoryOf(heading, it.joinToString("\n", transform = ::asWritten)))
                    }
                }
            }
            sections.getValue(menuFor(group.title)).append(
                submenu(group.title, group.summary, group.icon, contents.joinToString("\n")),
            )
        }

        // Existing pages keep their native handlers. Keep a page's governing switch with its link.
        ours.groupBy { menuFor(it.title) to it.section }.forEach { (destination, pages) ->
            val (menu, heading) = destination
            val contents = buildString {
                pages.forEach { page ->
                    beforeThePage[page.title]?.forEach { appendLine(asWritten(it)) }
                    append(link(page.title, page.summary, page.icon, "@integer/${page.reference}"))
                }
            }
            sections.getValue(menu).append(
                if (heading == GatheredSettings.PAGES) contents else categoryOf(heading, contents.trimEnd()),
            )
        }

        val extras = get("res/xml/morphe_settings.xml")
        if (extras.isFile) {
            document("res/xml/morphe_settings.xml").use { document ->
                val entries = document.getElementsByTagName(ROOT_ROW)
                for (index in 0 until entries.length) {
                    val row = entries.item(index) as Element
                    val destination = if (row.getAttribute(LEADS_TO) == ExtrasPage.FEATURES.id) {
                        root
                    } else {
                        sections.getValue(menuFor(row.getAttribute("android:title")))
                    }
                    destination.appendLine(asWritten(row))
                }
            }
        }

        document("res/xml/cat_root.xml").use { document ->
            val all = document.getElementsByTagName("*")
            val help = (0 until all.length).map { all.item(it) as Element }.filter { row ->
                row.getAttribute(KEY) == "sync_up_report_problem" ||
                    (row.tagName == ROOT_ROW && row.getAttribute(LEADS_TO) == "@integer/SYNC_UP_RECORD")
            }
            val registeredRecording = ours.any { it.reference == "SYNC_UP_RECORD" }
            val support = sections.getValue(MenuSection.SUPPORT)
            help.forEach {
                if (it.getAttribute(LEADS_TO) != "@integer/SYNC_UP_RECORD" || !registeredRecording) {
                    support.appendLine(asWritten(it))
                }
                it.parentNode.removeChild(it)
            }
        }

        inlineByName.forEach { (title, contents) ->
            sections.getValue(menuFor(title)).append(contents)
        }
        unlocked.forEach { (title, settings) ->
            sections.getValue(menuFor(title)).append(
                categoryOf(title, settings.joinToString("\n", transform = ::asWritten)),
            )
        }
        if (loose.isNotEmpty()) {
            sections.getValue(MenuSection.ACCOUNTS).append(
                categoryOf("Other settings", loose.joinToString("\n", transform = ::asWritten)),
            )
        }

        sections.forEach { (menu, contents) ->
            if (contents.isNotEmpty()) {
                root.append(submenu(menu.title, menu.summary, menu.icon, contents.toString()))
            }
        }

        document("res/xml/cat_root.xml").use { document ->
            val categories = document.getElementsByTagName("PreferenceCategory")
            val credits = (0 until categories.length).map { categories.item(it) as Element }
                .firstOrNull { it.getAttribute(KEY) == CREDITS_KEY }
                ?: throw PatchException("The Sync Unified credits are missing")
            val children = credits.childNodes
            val contents = (0 until children.length).mapNotNull { children.item(it) as? Element }
                .joinToString("\n", transform = ::asWritten)
            root.append(submenu("Sync Unified Credits", "Contributors and licenses", "", contents))
            credits.parentNode.removeChild(credits)
        }

        screenOf(THE_XML, TITLE, root.toString().trimEnd())

        // An id for each sub-screen, and their names where the extension can read them back.
        document("res/values/integers.xml").use { document ->
            val resources = document.getElementsByTagName("resources").item(0) as Element
            titles.indices.forEach { at ->
                val id = document.createElement("integer")
                id.setAttribute("name", "${SCREEN_ID}_GROUP_${at + 1}")
                id.appendChild(document.createTextNode((SCREEN_NUMBER + 1 + at).toString()))
                resources.appendChild(id)
            }
        }
        document("res/values/arrays.xml").use { document ->
            val resources = document.getElementsByTagName("resources").item(0) as Element
            val array = document.createElement("string-array")
            array.setAttribute("name", "sync_up_group_titles")
            titles.forEach {
                val item = document.createElement("item")
                item.appendChild(document.createTextNode(it))
                array.appendChild(item)
            }
            resources.appendChild(array)
        }

        // **A category of its own at the very top**, rather than a row inside one of Sync's:
        // `PreferencesGeneralFragment.C3` hides whole categories of Sync's in tablet mode, and
        // a row of ours inside one would go with it.
        document("res/xml/cat_root.xml").use { document ->
            val screen = document.getElementsByTagName("PreferenceScreen").item(0) as? Element
                ?: throw PatchException("The main settings screen is not a screen")

            val category = document.createElement("PreferenceCategory")
            val header = document.createElement(CATEGORY)
            header.setAttribute("app:categoryTitle", "Sync Unified")
            category.appendChild(header)

            val row = document.createElement(ROOT_ROW)
            row.setAttribute("android:title", TITLE)
            row.setAttribute(
                "android:summary",
                "Configure installed patches",
            )
            drawableNamed("outline_settings_24")?.let { row.setAttribute("app:custom_icon", it) }
            row.setAttribute(LEADS_TO, "@integer/$SCREEN_ID")
            category.appendChild(row)

            val rootRows = screen.getElementsByTagName(ROOT_ROW)
            // Style replaces Sync's own theme entry. Keep that native entry point available.
            val movedPages = ours.map { "@integer/${it.reference}" }.toSet()
                .intersect(setOf("@integer/SYNC_UP_TRANSLATION", "@integer/SYNC_UP_REDIRECTS"))
            (0 until rootRows.length).map { rootRows.item(it) as Element }
                .filter { it.getAttribute(LEADS_TO) == EXTRAS_ID || it.getAttribute(LEADS_TO) in movedPages }
                .forEach { it.parentNode.removeChild(it) }

            // **Before the first of Sync's categories, not before everything.** The screen
            // opens with a `HeaderPreference` carrying the word *Settings*, and a category put
            // in front of that is drawn above the screen's own title — measured on a device,
            // where it reads as a row that escaped the page.
            // And after the alerts, which sit under Sync's own callout at the top.
            val sections = screen.getElementsByTagName("PreferenceCategory")
            val first = (0 until sections.length)
                .map { sections.item(it) as org.w3c.dom.Element }
                .firstOrNull { it.getAttribute("android:key") != "sync_up_alerts" }
                ?: throw PatchException("The main settings screen has no categories")
            screen.insertBefore(category, first)
        }
    }
}

/** @return The rows wrapped in a category of the gathered screen. */
private fun categoryOf(title: String, rows: String): String =
    "<PreferenceCategory>\n" +
        "    <$CATEGORY app:categoryTitle=\"${escaped(title)}\" />\n" +
        rows.prependIndent("    ") + "\n" +
        "</PreferenceCategory>\n"

/**
 * Writes a screen out whole.
 *
 * <p>Line by line rather than one indented block: trimming the indent off a template happens
 * after what is interpolated has been put in, so the rows would decide how far the declaration
 * is indented — and four spaces in front of it is not an XML document.
 */
private fun app.morphe.patcher.patch.ResourcePatchContext.screenOf(
    name: String,
    title: String,
    body: String,
) {
    get("res/xml/$name.xml").writeText(
        "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
            "<PreferenceScreen xmlns:android=\"http://schemas.android.com/apk/res/android\"\n" +
            "    xmlns:app=\"http://schemas.android.com/apk/res-auto\">\n" +
            "    <$HEADER app:title=\"${escaped(title)}\" />\n" +
            body.prependIndent("    ") + "\n" +
            "</PreferenceScreen>\n",
    )
}

/**
 * @return The row written out as it stands, so that a copy is the same row.
 *
 *         <p>Every attribute is carried across rather than a chosen few: a list row's entries,
 *         a switch's default and whatever else Sync reads are all attributes, and a copy missing
 *         one is a row that behaves differently from the original it is meant to be.
 */
private fun asWritten(row: Element): String {
    val attributes = (0 until row.attributes.length)
        .map { row.attributes.item(it) }
        .joinToString("\n    ") { "${it.nodeName}=\"${escaped(it.nodeValue)}\"" }
    // Sync writes some of its lists' summaries from the screen's own code, which a copy here
    // does not run, so a list with none says what it is set to instead of nothing.
    val says = if (row.tagName.endsWith("ListPreference") && !row.hasAttribute("android:summary"))
        "\n    android:summary=\"%s\"" else ""
    val children = (0 until row.childNodes.length).mapNotNull { row.childNodes.item(it) as? Element }
    val opening = "<${row.tagName}\n    $attributes$says"
    if (children.isEmpty()) return "$opening />"
    val body = children.joinToString("\n", transform = ::asWritten).prependIndent("    ")
    return "$opening>\n$body\n</${row.tagName}>"
}

/** @return The value with the five characters an XML attribute cannot hold written as entities. */
private fun escaped(value: String): String = value
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")
    .replace("'", "&apos;")

/**
 * Has Sync ask this bundle's own screen about an id before it looks the id up itself.
 *
 * <p><b>This half carries the name, and the resource half is its dependency.</b> The two kinds
 * of patch cannot be one, and a named resource patch with an unnamed bytecode patch beside it
 * would leave the second with nothing to pull it in: the screen was written, the row was added,
 * and tapping it reached a lookup that had never been taught about it — measured on a device as
 * a row that does nothing at all.
 */
@Suppress("unused")
val syncUpScreenPatch = bytecodePatch(
    name = "Gather this bundle's settings in one place",
    description = "Collects installed patch controls and pages in Morphe Settings.",
    default = true,
) {
    category("5. Interface")

    compatibleWith(*SyncForRedditCompatible)

    dependsOn(sharedExtensionPatch, syncUpSettingsPatch)

    execute {
        answerTheScreenLookupWith(SCREEN_CLASS_DESCRIPTOR)
    }
}
