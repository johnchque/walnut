package com.johnchque.musicplayer.core.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.navigationevent.NavigationEvent

/*
 * Screen-to-screen motion modeled on Android's activity transitions: a new screen slides in
 * from the right edge over the current one, which shifts a quarter of the way left (parallax);
 * going back reverses it. During a predictive back swipe the screen follows the finger toward
 * the swiped edge and shrinks slightly, with the previous screen coming back underneath.
 * Used for NavDisplay's transitionSpec / popTransitionSpec / predictivePopTransitionSpec.
 */

/** Opening a screen. */
fun <S> AnimatedContentTransitionScope<S>.slideForward(): ContentTransform =
    slideInHorizontally(screenSpec()) { it } togetherWith
        slideOutHorizontally(screenSpec()) { -it / PARALLAX_DIVISOR }

/** Going back with the back button or a completed gesture: the leaving screen stays on top. */
fun <S> AnimatedContentTransitionScope<S>.slideBack(): ContentTransform =
    (slideInHorizontally(screenSpec()) { -it / PARALLAX_DIVISOR } togetherWith
        slideOutHorizontally(screenSpec()) { it })
        .apply { targetContentZIndex = -1f }

/** Following a predictive back swipe from [swipeEdge] (a `NavigationEvent.EDGE_*` value). */
fun <S> AnimatedContentTransitionScope<S>.slideBackPredictive(swipeEdge: Int): ContentTransform {
    // Swiping from the right edge moves the screen left; otherwise it moves right.
    val direction = if (swipeEdge == NavigationEvent.EDGE_RIGHT) -1 else 1
    val previousScreen = slideInHorizontally(screenSpec()) { -direction * it / PARALLAX_DIVISOR }
    val currentScreen = slideOutHorizontally(screenSpec()) { direction * it } +
        scaleOut(screenSpec(), targetScale = PREDICTIVE_BACK_SCALE)
    return (previousScreen togetherWith currentScreen).apply { targetContentZIndex = -1f }
}

/** Material 3's "emphasized" easing; 400 ms is in the range of the platform's activity transitions. */
private val EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private const val SCREEN_TRANSITION_MS = 400
private const val PARALLAX_DIVISOR = 4
private const val PREDICTIVE_BACK_SCALE = 0.9f

private fun <T> screenSpec() = tween<T>(SCREEN_TRANSITION_MS, easing = EmphasizedEasing)
