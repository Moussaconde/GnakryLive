package com.gnakrylive.app.ui.onboarding

import com.gnakrylive.app.domain.FavoriteKind

/**
 * État de la première ouverture, sans dépendance Android (testé unitairement).
 * Étapes : bienvenue -> quartier -> favoris -> mesure réseau -> « c'est parti » (pas en modification).
 */
data class OnboardingState(
    val step: Step = Step.WELCOME,
    /** Id du quartier choisi (référentiel). */
    val quartierId: String? = null,
    /** Favoris : type -> id de quartier. La maison reprend le quartier choisi par défaut. */
    val favorites: Map<FavoriteKind, String> = emptyMap(),
    val measureConsent: Boolean = true,
    /** Modification depuis la carte : on commence au quartier et on ne revient pas à la bienvenue. */
    val editing: Boolean = false,
) {
    enum class Step { WELCOME, QUARTIER, FAVORITES, MEASURE, DONE }

    val canContinue: Boolean
        get() = when (step) {
            Step.QUARTIER -> quartierId != null
            Step.FAVORITES -> favorites.size in 1..MAX_FAVORITES
            else -> true
        }

    val isLast: Boolean get() = step == lastStep

    /** En modification, on enregistre dès la mesure réseau (pas d'écran « c'est parti »). */
    val lastStep: Step get() = if (editing) Step.MEASURE else Step.DONE

    fun next(): OnboardingState {
        if (!canContinue || isLast) return this
        val nextStep = Step.entries[step.ordinal + 1]
        // En arrivant aux favoris, la maison est pré-remplie avec le quartier choisi.
        val favs = if (nextStep == Step.FAVORITES && favorites.isEmpty() && quartierId != null) {
            mapOf(FavoriteKind.HOME to quartierId)
        } else favorites
        return copy(step = nextStep, favorites = favs)
    }

    /** En modification, « Retour » depuis le quartier quitte l'écran (voir [canGoBack]). */
    val canGoBack: Boolean get() = step != firstStep

    val firstStep: Step get() = if (editing) Step.QUARTIER else Step.WELCOME

    /** Numéro d'étape affiché (1..[stepCount]). */
    val stepNumber: Int get() = step.ordinal - firstStep.ordinal + 1
    val stepCount: Int get() = lastStep.ordinal - firstStep.ordinal + 1

    fun back(): OnboardingState = if (!canGoBack) this else copy(step = Step.entries[step.ordinal - 1])

    /** Si la maison reprenait l'ancien quartier, elle suit le nouveau choix. */
    fun selectQuartier(id: String): OnboardingState {
        val home = favorites[FavoriteKind.HOME]
        val favs = if (home != null && home == quartierId) favorites + (FavoriteKind.HOME to id) else favorites
        return copy(quartierId = id, favorites = favs)
    }

    fun setFavorite(kind: FavoriteKind, quartierId: String?) =
        copy(favorites = if (quartierId == null) favorites - kind else favorites + (kind to quartierId))

    fun setMeasureConsent(on: Boolean) = copy(measureConsent = on)

    companion object {
        const val MAX_FAVORITES = 3

        /** Reprend les réglages enregistrés pour les modifier (bouton ⚙️ de la carte). */
        fun forEdit(quartierId: String?, favorites: Map<FavoriteKind, String>, measureConsent: Boolean) =
            OnboardingState(Step.QUARTIER, quartierId, favorites.entries.take(MAX_FAVORITES).associate { it.toPair() }, measureConsent, editing = true)
    }
}
