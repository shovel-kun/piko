/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.crimera.patches.newx.timeline

import app.crimera.bytecode.Target
import app.crimera.bytecode.insertHook
import app.crimera.patches.common.requireExactlyOne
import app.crimera.patches.common.scopedMatchAll
import app.crimera.patches.newx.misc.postoptions.resolveKotlinUnitField
import app.crimera.patches.newx.settings.Categories
import app.crimera.patches.newx.settings.newXToggle
import app.crimera.patches.newx.utils.Constants.COMPATIBILITY_NEW_X
import app.crimera.patches.newx.utils.unsupportedOnMount
import app.crimera.patches.settings.injectRead
import app.crimera.patches.settings.settingStrings
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.patch
import app.morphe.patcher.string

// X calls this method only when a post action fails with error 144 (the post no longer exists).
// It deletes the post from the local table that feeds the timeline.
private object NewXRemoveMissingPostFingerprint : Fingerprint(
    definingClass = "Lcom/x/repositories/post/actions/",
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Lcom/x/durableactions/", "Lkotlin/coroutines/jvm/internal/ContinuationImpl;"),
    filters = listOf(string("via_repost_id")),
)

@Suppress("unused")
val keepDeletedPostsPatch =
    patch(
        name = "NewX: Keep deleted posts",
        description = "Keeps a loaded post in NewX timelines when you interact with it after its author deleted it.",
    ) {
        unsupportedOnMount()
        compatibleWith(COMPATIBILITY_NEW_X)
        category("NewX patches")

        val keepDeletedPosts =
            newXToggle(
                id = "newx.timeline.keep_deleted_posts",
                category = Categories.TIMELINE,
                strings = settingStrings("piko_newx_keep_deleted_posts_title", summary = "piko_newx_keep_deleted_posts_summary"),
                order = 160,
                defaultValue = true,
            )

        execute {
            val method = requireExactlyOne(
                "NewX missing-post removal",
                NewXRemoveMissingPostFingerprint.scopedMatchAll(),
            ) { it.originalMethod.toString() }.method
            val read = keepDeletedPosts.injectRead(method, 0)
            method.insertHook(read.nextIndex, relocateBranchTargets = false) {
                ifEqz(read.register, Target.Original)
                sget(read.register, resolveKotlinUnitField())
                returnObject(read.register)
            }
        }
    }
