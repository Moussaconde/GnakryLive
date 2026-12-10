package com.gnakrylive.app.domain

import com.gnakrylive.app.R

/** Lieux favoris proposés (au plus un de chaque) ; [code] est stocké en base. */
enum class FavoriteKind(val code: String, val icon: String, val label: Int) {
    HOME("home", "🏠", R.string.favorite_home),
    WORK("work", "💼", R.string.favorite_work),
    SHOP("shop", "🏪", R.string.favorite_shop);

    companion object {
        fun of(code: String) = entries.firstOrNull { it.code == code }
    }
}
