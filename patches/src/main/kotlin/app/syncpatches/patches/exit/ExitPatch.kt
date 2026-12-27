package app.syncpatches.patches.exit

import app.mix.patches.reddit.sync.settings.featureSwitch
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.syncpatches.patches.shared.Constants
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference

private const val SETTINGS_CLASS = "Lcom/laurencedawson/reddit_sync/singleton/SettingsSingleton\$Settings;"
private const val MORPHE_SETTINGS = "Lapp/mix/extension/syncforreddit/settings/MorpheSettings;"

/**
 * The MainActivity method that handles BACK key presses and gestures. Contains
 * the drawer-close handling and the "Press BACK again to exit" double press
 * exit confirmation.
 */
object MainKeyUpFingerprint : Fingerprint(
    definingClass = "Lcom/laurencedawson/reddit_sync/ui/activities/MainActivity;",
    name = "onKeyUp",
    parameters = listOf(
        "I",
        "Landroid/view/KeyEvent;",
    ),
    returnType = "Z",
    strings = listOf("Press BACK again to exit"),
)

/**
 * Makes Sync exit on the first BACK press / swipe instead of requiring a
 * second one to confirm.
 *
 * `MainActivity.onKeyUp` reads the `exitConfirmation` setting (preference key
 * "exit_preference"); there is no UI for it, it always defaults to true, and
 * while it is on the first BACK press only shows a "Press BACK again to exit"
 * toast and sets a one second window (`c0`) for the second press to finish()
 * the app.
 *
 * Pass Sync's existing confirmation flag through the in-app preference.
 */

@Suppress("unused")
val exitOnSingleBackPatch = bytecodePatch(
    name = "Exit on single back press",
    description = "Makes the app exit on the first back press.",
    default = true,
) {
    dependsOn(featureSwitch(
        "morphe_feature_single_back", "interface", "Exit on a single back press",
        "Close Sync on the first back press. Turn off to use the original exit confirmation.",
    ))
    dependsOn(app.unified.credits.attributionPatch)
    compatibleWith(
        Constants.SYNC_FREE,
        Constants.SYNC_PRO,
        Constants.SYNC_DEV,
    )

    execute {
        val method = MainKeyUpFingerprint.method
        val implementation = method.implementation!!

        val reads = implementation.instructions.withIndex().filter { (_, instruction) ->
            instruction.opcode == Opcode.IGET_BOOLEAN &&
                ((instruction as ReferenceInstruction).reference as FieldReference).let {
                    it.definingClass == SETTINGS_CLASS && it.name == "exitConfirmation"
                }
        }
        val read = reads.singleOrNull()
            ?: throw PatchException("Expected one read of Sync's exit confirmation setting")
        val register = (read.value as TwoRegisterInstruction).registerA
        method.addInstructions(read.index + 1, """
            invoke-static/range {v$register .. v$register}, $MORPHE_SETTINGS->confirmExit(Z)Z
            move-result v$register
        """.trimIndent())
    }
}
