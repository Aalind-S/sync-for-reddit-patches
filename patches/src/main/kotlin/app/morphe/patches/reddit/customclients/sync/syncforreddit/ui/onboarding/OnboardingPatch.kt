package app.morphe.patches.reddit.customclients.sync.syncforreddit.ui.onboarding

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.util.getReference
import app.morphe.patches.reddit.customclients.sync.SyncForRedditCompatible
import app.morphe.patches.reddit.customclients.sync.syncforreddit.extension.sharedExtensionPatch
import app.morphe.patches.util.requireExtensionMethods
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import org.w3c.dom.Element

private const val EXTENSION_CLASS_DESCRIPTOR =
    "Lapp/morphe/extension/syncforreddit/ui/onboarding/OnboardingPages;"
private const val ARRANGE_METHOD = "arrange(Ljava/util/ArrayList;)V"

private val ROWS = listOf("sync_up_inline_comment_media", "ultra_website_previews", "sync_up_picture_in_picture")
private val CHOICES = listOf("sync_up_menus_dropdowns", "sync_up_media_badge")
private val SOURCES = listOf("cat_comments", "cat_images", "cat_links", "cat_sync_up_style", "cat_other", "cat_general")
private const val CATEGORY_HEADER =
    "com.laurencedawson.reddit_sync.ui.preferences.defaults.CategoryHeaderPreference"

/**
 * Icons for the pages, from Material's outlined set (Apache 2.0). Sync's own of these were left as
 * stubs by its resource shrinker, which take a screen down when drawn, so they are drawn here.
 * Tinted as Sync tints its own row icons, so they follow the theme on a row as well as on a page.
 */
private val ICONS = mapOf(
    "sync_up_ic_heart" to "M16.5,3c-1.74,0 -3.41,0.81 -4.5,2.09C10.91,3.81 9.24,3 7.5,3 " +
        "4.42,3 2,5.42 2,8.5c0,3.78 3.4,6.86 8.55,11.54L12,21.35l1.45,-1.32C18.6,15.36 22," +
        "12.28 22,8.5 22,5.42 19.58,3 16.5,3zM12.1,18.55l-0.1,0.1 -0.1,-0.1C7.14,14.24 4," +
        "11.39 4,8.5 4,6.5 5.5,5 7.5,5c1.54,0 3.04,0.99 3.57,2.36h1.87C13.46,5.99 14.96,5 " +
        "16.5,5c2,0 3.5,1.5 3.5,3.5 0,2.89 -3.14,5.74 -7.9,10.05z",
    "sync_up_ic_menu" to "M3,18h18v-2H3v2zM3,13h18v-2H3v2zM3,6v2h18V6H3z",
    "sync_up_ic_badge" to "M10,16.5l6,-4.5 -6,-4.5v9zM12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 " +
        "10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8 8,3.59 8,8 " +
        "-3.59,8 -8,8z",

)

/** Writes these of the icons above as drawables. */
private fun writeIcons(context: app.morphe.patcher.patch.ResourcePatchContext, names: Collection<String>) {
    names.forEach { name ->
        val path = ICONS[name] ?: return@forEach
        context.get("res/drawable/$name.xml").writeText(
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                "<vector xmlns:android=\"http://schemas.android.com/apk/res/android\"\n" +
                "    android:width=\"24dp\" android:height=\"24dp\"\n" +
                "    android:viewportWidth=\"24\" android:viewportHeight=\"24\"\n" +
                "    android:tint=\"?attr/colorControlNormal\">\n" +
                "    <path android:fillColor=\"@android:color/white\"\n" +
                "        android:pathData=\"$path\" />\n" +
                "</vector>\n",
        )
    }
}

private val onboardingResourcesPatch = resourcePatch(
    description = "Adds onboarding illustrations and available settings.",
) {
    execute {
        writeIcons(this, ICONS.keys)
        OnboardingPictures.write(this)
    }

    // Keep the native Settings fragment and callbacks; only import independent switches
    // from the real screens after the selected patches have written them.
    finalize {
        val found = linkedMapOf<String, Element>()
        val offered = linkedSetOf<String>()
        for (source in SOURCES) {
            runCatching { document("res/xml/$source.xml") }.getOrNull()?.use { doc ->
                val all = doc.getElementsByTagName("*")
                for (i in 0 until all.length) {
                    val element = all.item(i) as Element
                    val key = element.getAttribute("android:key")
                    if (element.getAttribute("app:isPreferenceVisible") == "false") continue
                    if (key in CHOICES) offered.add(key)
                    if (key in ROWS && key !in found &&
                        element.tagName.endsWith("SyncCheckBoxPreference") &&
                        !element.hasAttribute("android:dependency")) {
                        found[key] = element.cloneNode(true) as Element
                    }
                }
            }
        }
        if (found.isNotEmpty()) {
            document("res/xml/cat_onboarding_settings.xml").use { doc ->
                val root = doc.documentElement
                val sections = doc.getElementsByTagName("PreferenceCategory")
                val footer = (0 until sections.length).map { sections.item(it) as Element }
                    .lastOrNull { it.getElementsByTagName(
                        "com.laurencedawson.reddit_sync.ui.preferences.CategoryInfoHeaderPreference"
                    ).length > 0 }
                val section = doc.createElement("PreferenceCategory")
                val header = doc.createElement(CATEGORY_HEADER)
                header.setAttribute("app:categoryTitle", "Sync Unified")
                section.appendChild(header)
                ROWS.mapNotNull { found[it] }.forEach { section.appendChild(doc.importNode(it, true)) }
                if (footer != null && footer.parentNode == root) root.insertBefore(section, footer)
                else root.appendChild(section)
            }
        }
        document("res/values/arrays.xml").use { doc ->
            val array = doc.createElement("string-array")
            array.setAttribute("name", "sync_up_onboarding_offered")
            CHOICES.filter { it in offered }.forEach {
                val item = doc.createElement("item")
                item.appendChild(doc.createTextNode(it))
                array.appendChild(item)
            }
            doc.documentElement.appendChild(array)
        }
    }
}

@Suppress("unused")
val onboardingPatch = bytecodePatch(
    name = "Customize Sync setup",
    description = "Adds pages to Sync's own setup for the style, menus, media badges, " +
            "mature content, and credits, extends the native Settings page, " +
            "adds the floating bar to Navigation type, and removes the retired Restore purchases page.",
    default = true,
) {
    category("5. Interface")

    dependsOn(app.unified.credits.attributionPatch, sharedExtensionPatch, onboardingResourcesPatch)

    compatibleWith(*SyncForRedditCompatible)

    execute {
        requireExtensionMethods("$EXTENSION_CLASS_DESCRIPTOR->$ARRANGE_METHOD")

        // Just after Sync adds its last page, when the list is whole and not yet handed over.
        onboardingCreateFingerprint.method.apply {
            val finallyIndex = instructions.indexOfFirst {
                it.opcode == Opcode.CONST_CLASS &&
                    (it as? com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction)
                        ?.reference?.toString() == FINALLY_PAGE
            }
            if (finallyIndex < 0) throw PatchException("Onboarding adds no last page")
            val addIndex = (finallyIndex until instructions.size).firstOrNull {
                instructions[it].opcode == Opcode.INVOKE_VIRTUAL &&
                    getInstruction(it).getReference<MethodReference>()?.let { reference ->
                        reference.definingClass == "Ljava/util/ArrayList;" && reference.name == "add"
                    } == true
            } ?: throw PatchException("Onboarding's last page is never added")
            val list = getInstruction<FiveRegisterInstruction>(addIndex).registerC
            addInstruction(
                addIndex + 1,
                "invoke-static/range { v$list .. v$list }, $EXTENSION_CLASS_DESCRIPTOR->$ARRANGE_METHOD",
            )
        }
    }

}
