package app.streamtube.android.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.LocaleList
import app.streamtube.android.data.AppLanguage
import java.util.Locale

/**
 * Wraps [this] context with the resources of the language chosen in Settings. Called from
 * `Activity.attachBaseContext`, so every `stringResource` in the app resolves in that language.
 */
fun Context.withAppLanguage(language: AppLanguage): Context {
    val systemLocales = resources.configuration.locales
    if (language.tag.isEmpty()) {
        // Restore the system locale in case another language was used earlier in this process.
        LocaleList.setDefault(systemLocales)
        return this
    }

    val locale = Locale.forLanguageTag(language.tag)
    val configuration = Configuration(resources.configuration).apply {
        setLocales(LocaleList(locale))
        setLayoutDirection(locale)
    }
    LocaleList.setDefault(LocaleList(locale))
    return createConfigurationContext(configuration)
}

/** Finds the activity hosting a (possibly wrapped) composable context. */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
