package app.morphe.patches.reddit.customclients.sync.syncforreddit.http.profile

import app.mix.patches.reddit.sync.shared.PostsRequestConstructorFingerprint
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.util.getReference
import app.morphe.patcher.util.smali.ExternalLabel
import app.morphe.patches.util.requireExtensionMethods
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patches.reddit.customclients.sync.SyncForRedditCompatible
import app.morphe.patches.reddit.customclients.sync.syncforreddit.extension.sharedExtensionPatch
import app.morphe.patches.reddit.customclients.sync.syncforreddit.http.interceptHttpRequests
import app.morphe.patcher.util.returnEarly

private const val EXTENSION_CLASS_DESCRIPTOR =
    "Lapp/morphe/extension/syncforreddit/http/profile/ArchivedProfilePatch;"

@Suppress("unused")
val archivedProfilePatch = bytecodePatch(
    name = "Show a hidden profile from the archive",
    description = "Fills in a profile from Project Arctic Shift when Reddit answers with nothing.",
    default = true
) {
    dependsOn(app.unified.credits.attributionPatch)
    category("3. Archives")

    dependsOn(sharedExtensionPatch, interceptHttpRequests)

    compatibleWith(*SyncForRedditCompatible)

    execute {
        requireExtensionMethods(
            "$EXTENSION_CLASS_DESCRIPTOR->captureRequest(Ljava/lang/Object;Ljava/lang/String;)V",
            "$EXTENSION_CLASS_DESCRIPTOR->staleRequest(Ljava/lang/Object;)Z",
        )

        // The supported Sync listing constructor calls x8/a with v0 as the initialized
        // request receiver and v3 as its final URL. Capture before Volley can queue it.
        val constructor = PostsRequestConstructorFingerprint.method
        val instructions = constructor.implementation!!.instructions
        val init = instructions.indices.singleOrNull { index ->
            val instruction = instructions[index]
            instruction.opcode == Opcode.INVOKE_DIRECT_RANGE &&
                instruction is RegisterRangeInstruction &&
                instruction.startRegister == 0 &&
                instruction.registerCount == 6 &&
                instruction.getReference<MethodReference>()?.toString() ==
                    "Lx8/a;-><init>(Landroid/content/Context;ILjava/lang/String;Lcom/android/volley/Response\$Listener;Lcom/android/volley/Response\$ErrorListener;)V"
        } ?: throw PatchException("Unsupported Sync profile request initialization")

        val parse = mutableClassDefBy(constructor.definingClass).methods.singleOrNull {
            it.name == "parseNetworkResponse" &&
                it.parameterTypes == listOf("Lcom/android/volley/NetworkResponse;") &&
                it.returnType == "Lcom/android/volley/Response;"
        } ?: throw PatchException("Unsupported Sync profile response parser")
        val implementation = parse.implementation
            ?: throw PatchException("Missing Sync profile response parser")
        if (implementation.registerCount < 5 || implementation.instructions.isEmpty())
            throw PatchException("Unsupported Sync profile parser registers")

        constructor.addInstructions(init + 1,
            "invoke-static {v0, v3}, $EXTENSION_CLASS_DESCRIPTOR->captureRequest(Ljava/lang/Object;Ljava/lang/String;)V")

        // Stop before Sync reads the response or writes the native listing/cursor. This
        // does not replace the HTTP archive merge or touch the other listing types.
        parse.addInstructions(0, """
            invoke-static/range {p0 .. p0}, $EXTENSION_CLASS_DESCRIPTOR->staleRequest(Ljava/lang/Object;)Z
            move-result v0
            if-eqz v0, :current_profile_request
            invoke-virtual/range {p0 .. p0}, Lcom/android/volley/Request;->cancel()V
            new-instance v0, Lcom/android/volley/VolleyError;
            invoke-direct {v0}, Lcom/android/volley/VolleyError;-><init>()V
            invoke-static {v0}, Lcom/android/volley/Response;->error(Lcom/android/volley/VolleyError;)Lcom/android/volley/Response;
            move-result-object v0
            return-object v0
        """.trimIndent(), ExternalLabel("current_profile_request", implementation.instructions[0]))

        Fingerprint(
            definingClass = EXTENSION_CLASS_DESCRIPTOR,
            name = "isPatchIncluded",
        ).method.returnEarly(true)
    }
}
