package top.lilink.app.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally

/**
 * Transitions for the auth stack (login → register / reset password).
 *
 * A push is deliberately two-speed: the page being covered drifts left by a quarter of its width
 * over [OutgoingMillis], while the new page sweeps in over the full width in [IncomingMillis]. The
 * new page is opaque and drawn on top, so by the time it lands the old one has moved only a little —
 * that difference in speed is what reads as depth instead of a plain slide.
 *
 * Popping runs the same idea backwards: the top page leaves to the right quickly, the page
 * underneath returns from its quarter-width offset slowly.
 */
object AuthTransitions {
    /** Fast enough to feel like a decision, slow enough to see the direction. */
    const val IncomingMillis = 240

    /** The underlying page keeps moving after it is already covered; the drift is the slow part. */
    const val OutgoingMillis = 320

    /** How far the covered page travels, as a fraction of its width. */
    const val UnderlyingShift = 0.24f

    /** Fast off the mark, long settle — the same curve the drawer uses to open. */
    private val IncomingEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    private val OutgoingEasing = LinearOutSlowInEasing

    private val PopOutEasing = FastOutLinearInEasing

    /** New page: from one full width to the right, on top, fast. */
    fun forwardEnter(): EnterTransition = slideInHorizontally(
        animationSpec = tween(IncomingMillis, easing = IncomingEasing),
        initialOffsetX = { width -> width },
    )

    /** Page being covered: drifts left a little, slowly. */
    fun forwardExit(): ExitTransition = slideOutHorizontally(
        animationSpec = tween(OutgoingMillis, easing = OutgoingEasing),
        targetOffsetX = { width -> -(width * UnderlyingShift).toInt() },
    )

    /** Pop: the page underneath comes back from its offset, at the same slow pace. */
    fun backEnter(): EnterTransition = slideInHorizontally(
        animationSpec = tween(OutgoingMillis, easing = OutgoingEasing),
        initialOffsetX = { width -> -(width * UnderlyingShift).toInt() },
    )

    /** Pop: the top page leaves to the right, quickly. */
    fun backExit(): ExitTransition = slideOutHorizontally(
        animationSpec = tween(IncomingMillis, easing = PopOutEasing),
        targetOffsetX = { width -> width },
    )
}
