package com.gnakrylive.app.ui.onboarding

import com.gnakrylive.app.domain.FavoriteKind
import com.gnakrylive.app.ui.onboarding.OnboardingState.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingStateTest {

    @Test
    fun cannotLeaveQuartierStepWithoutChoosing() {
        val s = OnboardingState().next()
        assertEquals(Step.QUARTIER, s.step)
        assertFalse(s.canContinue)
        assertEquals(Step.QUARTIER, s.next().step)
    }

    @Test
    fun homeIsPrefilledWithChosenQuartier() {
        val s = OnboardingState().next().selectQuartier("matam-madina").next()
        assertEquals(Step.FAVORITES, s.step)
        assertEquals(mapOf(FavoriteKind.HOME to "matam-madina"), s.favorites)
        assertTrue(s.canContinue)
    }

    @Test
    fun editedFavoritesAreKeptWhenGoingBackAndForth() {
        val s = OnboardingState().next().selectQuartier("matam-madina").next()
            .setFavorite(FavoriteKind.HOME, null)
            .setFavorite(FavoriteKind.WORK, "ratoma-kipe")
            .back().next()
        assertEquals(mapOf(FavoriteKind.WORK to "ratoma-kipe"), s.favorites)
    }

    @Test
    fun changingQuartierMovesPrefilledHome() {
        val s = OnboardingState().next().selectQuartier("ratoma-kipe").next()
            .back().selectQuartier("matam-madina").next()
        assertEquals(mapOf(FavoriteKind.HOME to "matam-madina"), s.favorites)
    }

    @Test
    fun changingQuartierKeepsAHomeChosenByHand() {
        val s = OnboardingState().next().selectQuartier("ratoma-kipe").next()
            .setFavorite(FavoriteKind.HOME, "matoto-enta")
            .back().selectQuartier("matam-madina").next()
        assertEquals(mapOf(FavoriteKind.HOME to "matoto-enta"), s.favorites)
    }

    @Test
    fun atLeastOneFavoriteIsRequired() {
        val s = OnboardingState().next().selectQuartier("matam-madina").next().setFavorite(FavoriteKind.HOME, null)
        assertFalse(s.canContinue)
    }

    @Test
    fun threeFavoritesAreAllowed() {
        val s = OnboardingState(step = Step.FAVORITES)
            .setFavorite(FavoriteKind.HOME, "a").setFavorite(FavoriteKind.WORK, "b").setFavorite(FavoriteKind.SHOP, "c")
        assertTrue(s.canContinue)
        assertEquals(Step.MEASURE, s.next().step)
    }

    @Test
    fun lastStepAndBackBounds() {
        assertEquals(Step.DONE, OnboardingState(step = Step.MEASURE).next().step)
        val last = OnboardingState(step = Step.DONE)
        assertTrue(last.isLast)
        assertEquals(last, last.next())
        assertEquals(OnboardingState(), OnboardingState().back())
    }

    @Test
    fun consentIsOnByDefaultAndCanBeRefused() {
        assertTrue(OnboardingState().measureConsent)
        assertFalse(OnboardingState().setMeasureConsent(false).measureConsent)
    }

    @Test
    fun editStartsAtQuartierAndCannotGoBackToWelcome() {
        val s = OnboardingState.forEdit("a", mapOf(FavoriteKind.HOME to "a", FavoriteKind.WORK to "b"), measureConsent = false)
        assertEquals(OnboardingState.Step.QUARTIER, s.step)
        assertEquals(1, s.stepNumber)
        assertEquals(3, s.stepCount)
        assertEquals(false, s.canGoBack)
        assertEquals(s, s.back())
        val last = s.next().next()
        assertEquals(OnboardingState.Step.MEASURE, last.step)
        assertEquals(3, last.stepNumber)
        assertTrue(last.isLast)
        assertEquals(true, last.editing)
        // Les lieux enregistrés sont gardés tels quels (pas de pré-remplissage par-dessus).
        assertEquals(mapOf(FavoriteKind.HOME to "a", FavoriteKind.WORK to "b"), s.next().favorites)
    }

    @Test
    fun firstOpenNumbersFiveSteps() {
        val s = OnboardingState()
        assertEquals(1, s.stepNumber)
        assertEquals(5, s.stepCount)
        assertEquals(false, s.canGoBack)
    }
}
