package top.lilink.app.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally

/**
 * Transitions for the auth stack (login → register / reset password).
 *
 * A push is deliberately two-speed: the page being covered drifts left by a quarter of its width
 * over [PushExitMillis], while the new page sweeps in over the full width in [PushEnterMillis]. The
 * new page is opaque and drawn on top, so by the time it lands the old one has moved only a little —
 * that difference in speed is what reads as depth instead of a plain slide.
 *
 * The incoming page starts fast and settles: most of the travel happens early, then it eases into
 * place. A constant speed felt mechanical over a full screen width, while the drawer's steeper
 * curve covered too much ground in the first frames and read as a snap.
 *
 * Popping is quicker than pushing ([PopOutMillis] / [PopEnterMillis]): going back is an undo, the
 * user already knows what is underneath, so the motion should get out of the way.
 */
object AuthTransitions {
    /** Full width of the new page, at a readable pace. */
    const val PushEnterMillis = 340

    /** The covered page drifts a quarter width; slightly longer so both settle together. */
    const val PushExitMillis = 360

    /** Pop: the top page leaves quickly — one step back should not feel like a replay. */
    const val PopOutMillis = 220

    /** Pop: the page underneath returns from its quarter-width offset, still decelerating. */
    const val PopEnterMillis = 240

    /** How far the covered page travels, as a fraction of its width. */
    const val UnderlyingShift = 0.24f

    /** Decelerating: quick off the mark, gentle at the end. */
    private val EnterEasing = LinearOutSlowInEasing

    private val DriftEasing = LinearOutSlowInEasing

    private val PopOutEasing = FastOutLinearInEasing

    /** New page: from one full width to the right, on top, fast then settling. */
    fun forwardEnter(): EnterTransition = slideInHorizontally(
        animationSpec = tween(PushEnterMillis, easing = EnterEasing),
        initialOffsetX = { width -> width },
    )

    /** Page being covered: drifts left a little, slowly. */
    fun forwardExit(): ExitTransition = slideOutHorizontally(
        animationSpec = tween(PushExitMillis, easing = DriftEasing),
        targetOffsetX = { width -> -(width * UnderlyingShift).toInt() },
    )

    /** Pop: the page underneath comes back from its offset. */
    fun backEnter(): EnterTransition = slideInHorizontally(
        animationSpec = tween(PopEnterMillis, easing = DriftEasing),
        initialOffsetX = { width -> -(width * UnderlyingShift).toInt() },
    )

    /** Pop: the top page leaves to the right, quickly. */
    fun backExit(): ExitTransition = slideOutHorizontally(
        animationSpec = tween(PopOutMillis, easing = PopOutEasing),
        targetOffsetX = { width -> width },
    )
}
