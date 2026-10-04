package com.programmesport.adaptive

/** Built from the checked-out CI commit, not a manually maintained APK filename. */
internal object RecipeIdentity {
    val label: String get() = "Programme Sport ${BuildConfig.VERSION_NAME} / ${BuildConfig.VERSION_CODE} · " +
        (if(BuildConfig.RECIPE_RUN=="LOCAL")"build local · base " else "recette ${BuildConfig.RECIPE_RUN} · source ") +
        BuildConfig.SOURCE_REVISION.take(12)
}
