package app.paper.launcher.core

object FavoritesFeedback {
    const val STORAGE_UNAVAILABLE = "Favorites storage unavailable — changes not saved"

    fun toggleSuccess(added: Boolean, acceptedForSaving: Boolean): String? =
        if (acceptedForSaving) {
            if (added) "Added to favorites" else "Removed from favorites"
        } else {
            null
        }
}
