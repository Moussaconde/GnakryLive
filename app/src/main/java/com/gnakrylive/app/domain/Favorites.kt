package com.gnakrylive.app.domain

/** Lieux favoris proposés (au plus un de chaque) ; [code] est stocké en base. */
enum class FavoriteKind(val code: String, val icon: String) {
    HOME("home", "🏠"),
    WORK("work", "💼"),
    SHOP("shop", "🏪");

    companion object {
        fun of(code: String) = entries.firstOrNull { it.code == code }
    }
}
