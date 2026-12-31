/*
 * Copyright 2026 IMXEren.
 * https://gitlab.com/IMXEren/mix-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */
package app.mix.patches.reddit.sync.subreddit

import app.mix.patches.reddit.sync.settings.define
import app.mix.patches.reddit.sync.shared.Constants.COMPATIBILITY_SYNC
import app.mix.patches.reddit.sync.shared.installOkHttpInterceptor
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.resource.ResourceType
import app.morphe.patcher.resource.resourceId
import app.morphe.patcher.util.getReference
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference

private const val HEADER = "Lcom/laurencedawson/reddit_sync/sections/posts/toolbar/PostsLargeSubredditToolbarView;"
private const val STATS = "Lapp/mix/extension/syncforreddit/subreddit/WeeklyStats;"

@Suppress("unused")
val subredditWeeklyStatsPatch = patch(
    name = "Show subreddit weekly stats",
    description = "Shows weekly visitors and contributions in place of the online count Reddit no " +
            "longer returns. Requires Use Reddit web session. Shows members alone if counts are unavailable.",
    default = true,
) {
    dependsOn(app.unified.credits.attributionPatch)
    compatibleWith(COMPATIBILITY_SYNC)
    dependsOn(app.mix.patches.reddit.sync.shared.apiClientHook)
    dependsOn(subredditPagePatch)

    execute {
        installOkHttpInterceptor("Lapp/mix/extension/syncforreddit/subreddit/WeeklyStatsInterceptor;")

        val counts = HeaderCountsFingerprint.method
        val drawsCounts: Instruction.() -> Boolean = {
            getReference<MethodReference>()?.toString() == counts.toString()
        }
        // Both views check the String field naming their subreddit before drawing its counts.
        listOf(HEADER, "Lcom/laurencedawson/reddit_sync/ui/fragments/sidebar/AboutFragment;").forEach { type ->
            mutableClassDefBy(type).methods.single { method ->
                method.implementation?.instructions?.any(drawsCounts) == true
            }.apply {
                val draw = instructions.indexOfFirst(drawsCounts)
                val name = instructions.take(draw).mapNotNull { it.getReference<FieldReference>() }
                    .last { it.definingClass == type && it.type == "Ljava/lang/String;" }
                val view = getInstruction<FiveRegisterInstruction>(draw).registerC
                addInstructions(
                    draw,
                    """
                        iget-object t0, p0, $name
                        invoke-static {v$view, t0}, $STATS->bind(Landroid/widget/TextView;Ljava/lang/String;)V
                    """,
                )
            }
        }
        mutableClassDefBy(STATS).define(
            "draw", listOf("Landroid/widget/TextView;", "I", "I"), "V",
            """
                check-cast p0, ${counts.definingClass}
                invoke-virtual {p0, p1, p2}, $counts
                return-void
            """.trimIndent(),
            AccessFlags.PRIVATE.value or AccessFlags.STATIC.value,
        )

        HeaderCountsFingerprint.method.apply {
            val calls = implementation!!.instructions.mapNotNull { it.getReference<MethodReference>() }
            val builder = calls.first { it.parameterTypes.isEmpty() && it.returnType.startsWith("L") }
            val icon = calls.first { it.definingClass == builder.returnType && it.parameterTypes.size == 2 }
            val text = calls.first { it.definingClass == builder.returnType && it.parameterTypes.size == 1 }
            val format = calls.first {
                it.parameterTypes.map(CharSequence::toString) == listOf("I") &&
                        it.returnType == "Ljava/lang/String;"
            }
            val commit = calls.last { it.parameterTypes.isEmpty() && it.returnType == "V" }
            val span = implementation!!.instructions.first { it.opcode == Opcode.NEW_INSTANCE }
                .getReference<TypeReference>()!!.type

            // An icon sized like Sync's own (1.2× the line height), a space, then the number in t6.
            fun segment(key: String, drawable: String, value: String) = """
                new-array t2, t1, [Ljava/lang/Object;
                new-instance t3, $span
                invoke-virtual/range {p0 .. p0}, Landroid/widget/TextView;->getLineHeight()I
                move-result t4
                int-to-float t4, t4
                const t5, 0x3f99999a
                mul-float/2addr t4, t5
                float-to-int t4, t4
                const t5, ${"0x%08x".format(resourceId(ResourceType.DRAWABLE, drawable))}
                invoke-direct {t3, t5, t4}, $span-><init>(II)V
                const/4 t4, 0x0
                aput-object t3, t2, t4
                const-string t3, "$key"
                invoke-virtual {t0, t3, t2}, $icon
                const-string t2, " "
                invoke-virtual {t0, t2}, $text
                $value
                invoke-static {t6}, $format
                move-result-object t2
                invoke-virtual {t0, t2}, $text
            """

            // Members, then the weekly counts once the shared page is ready.
            addInstructions(
                0,
                """
                invoke-virtual/range {p0 .. p0}, $builder
                move-result-object t0
                const/4 t1, 0x1
                ${segment("subscribers", "outline_person_24", "move/from16 t6, p1")}
                invoke-static/range {p0 .. p1}, $STATS->ready(Landroid/widget/TextView;I)Z
                move-result t6
                if-eqz t6, :counts_done
                const-string t2, "  "
                invoke-virtual {t0, t2}, $text
                ${segment("visitors", "ic_remove_red_eye_white_24dp",
                    "invoke-static/range {p0 .. p0}, $STATS->visitors(Landroid/widget/TextView;)I\nmove-result t6")}
                const-string t2, "  "
                invoke-virtual {t0, t2}, $text
                ${segment("contributions", "outline_edit_24",
                    "invoke-static/range {p0 .. p0}, $STATS->contributions(Landroid/widget/TextView;)I\nmove-result t6")}
                :counts_done
                invoke-virtual/range {p0 .. p0}, $commit
                invoke-static/range {p0 .. p0}, $STATS->drawn(Landroid/widget/TextView;)V
                return-void
                """,
            )
        }
    }
}
