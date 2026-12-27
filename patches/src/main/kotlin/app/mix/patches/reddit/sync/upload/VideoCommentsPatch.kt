/*
 * Copyright 2026 IMXEren.
 * https://gitlab.com/IMXEren/mix-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */
package app.mix.patches.reddit.sync.upload

import app.mix.patches.reddit.sync.settings.featureSwitch
import app.mix.patches.reddit.sync.fixes.fixCommentSubmissionPatch
import app.mix.patches.reddit.sync.shared.Constants.COMPATIBILITY_SYNC
import app.mix.patches.reddit.sync.web.webSessionFallbackPatch
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.classDefBy
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.smali.ExternalLabel
import app.morphe.patcher.util.getReference
import app.morphe.util.indexOfFirstInstructionOrThrow
import app.morphe.util.indexOfFirstInstructionReversedOrThrow
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

import app.mix.patches.reddit.sync.fixes.CommentResponseFingerprint
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.util.returnEarly
import app.morphe.patches.reddit.customclients.sync.syncforreddit.fix.upload.uploadToRedditPatch
import com.android.tools.smali.dexlib2.builder.BuilderOffsetInstruction

private const val UPLOADS = "Lapp/mix/extension/syncforreddit/upload/MediaUploads;"
private const val EDIT_FRAGMENT = "Lcom/laurencedawson/reddit_sync/ui/fragment_dialogs/EditFragment;"

private const val NETWORK_RESPONSE = "Lcom/android/volley/NetworkResponse;"
private const val COMMENT_SUBMISSION = "Lapp/mix/extension/syncforreddit/fixes/CommentSubmission;"

@Suppress("unused")
val videoCommentsPatch = patch(
    name = "Upload MP4 videos in comments",
    description = "Attach one MP4 to a new comment using the selected account's Reddit web session.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_SYNC)
    dependsOn(featureSwitch(
        "morphe_feature_video_upload", "media", "MP4 uploads in new comments",
        "Require a matching Reddit web session. Turn off to hide MP4 selection and prevent video submission.",
    ))
    dependsOn(app.morphe.patches.reddit.customclients.sync.syncforreddit.ui.pictures.editorPickerHook)
    dependsOn(uploadToRedditPatch, fixCommentSubmissionPatch, webSessionFallbackPatch, app.unified.credits.attributionPatch)
    execute {
        Fingerprint(definingClass = UPLOADS, name = "isPatchIncluded").method.returnEarly(true)
        installPicker()
        // The status patch has already replaced StringUtils.contains with hasNoErrors.
        CommentResponseFingerprint.method.apply {
            val statusCheck = indexOfFirstInstructionOrThrow {
                getReference<MethodReference>()?.let {
                    it.definingClass == COMMENT_SUBMISSION && it.name == "hasNoErrors"
                } == true
            }
            val drafts = classDefBy { it.sourceFile == "DraftManager.java" }.type
            val clearDraft = indexOfFirstInstructionOrThrow {
                getReference<MethodReference>()?.definingClass == drafts
            }
            check(clearDraft > 0 && getInstruction(clearDraft - 1).opcode == Opcode.IGET_OBJECT)
            val success = indexOfFirstInstructionOrThrow {
                getReference<MethodReference>()?.let {
                    it.definingClass == "Lcom/android/volley/Response;" && it.name == "success"
                } == true
            }
            val result = getInstruction<FiveRegisterInstruction>(success).registerC
            val responseBranch = implementation!!.instructions.indices.first {
                it > statusCheck && getInstruction(it).opcode == Opcode.IF_NEZ
            }
            val decode = getInstruction<BuilderOffsetInstruction>(responseBranch).target.location.index + 1
            check(decode in (responseBranch + 1) until clearDraft && result < 16)
            addInstructions(decode, """
                invoke-static {p1}, $COMMENT_SUBMISSION->posted($NETWORK_RESPONSE)Z
                move-result t0
                if-eqz t0, :decode
                const/4 v$result, 0x0
                goto :complete
            """.trimIndent(), ExternalLabel("decode", getInstruction(decode)),
                ExternalLabel("complete", getInstruction(clearDraft - 1)))
        }
    }
}

private fun installPicker() {
    // The comment editor's thread and whether it edits an existing comment decide video eligibility.
    val subredditGetter = classDefBy { it.sourceFile == "AutoValue_Post.java" }.methods.single {
        it.returnType == "Landroid/content/ContentValues;" && it.parameters.isEmpty()
    }.implementation!!.instructions.toList().let { instructions ->
        val key = instructions.indexOfFirst { it.getReference<StringReference>()?.string == "subreddit" }
        (key downTo 0).firstNotNullOf { index ->
            instructions[index].getReference<MethodReference>()
                ?.takeIf { it.parameterTypes.isEmpty() && it.returnType == "Ljava/lang/String;" }
        }.name
    }
    mutableClassDefBy(EDIT_FRAGMENT).apply {
        val post = fields.single { field ->
            methods.any { method ->
                method.implementation?.instructions?.toList()?.let { instructions ->
                    val key = instructions.indexOfFirst { it.getReference<StringReference>()?.string == "post_parent" }
                    key >= 0 && instructions.drop(key).firstNotNullOfOrNull {
                        it.takeIf { it.opcode == Opcode.IPUT_OBJECT }?.getReference<FieldReference>()
                    }?.name == field.name
                } == true
            }
        }
        val editing = fields.single { it.type == "Z" }
        // The view setup ends by recording whether the editor edits an existing comment.
        methods.single { method ->
            method.returnType == "Landroid/view/View;" && method.implementation?.instructions?.any {
                it.opcode == Opcode.IPUT_BOOLEAN && it.getReference<FieldReference>()?.name == editing.name
            } == true
        }.apply {
            val exit = indexOfFirstInstructionReversedOrThrow(Opcode.RETURN_OBJECT)
            val root = getInstruction<OneRegisterInstruction>(exit).registerA
            addInstructions(
                exit,
                """
                    iget-object t1, p0, $EDIT_FRAGMENT->${post.name}:${post.type}
                    iget-boolean t2, p0, $EDIT_FRAGMENT->${editing.name}:Z
                    const-string t0, "$subredditGetter"
                    move-object/from16 t3, v$root
                    invoke-static {t3, t1, t2, t0}, $UPLOADS->composing(Landroid/view/View;Ljava/lang/Object;ZLjava/lang/String;)V
                """.trimIndent(),
            )
        }
    }
}
