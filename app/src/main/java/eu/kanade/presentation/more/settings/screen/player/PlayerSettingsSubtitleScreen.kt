package eu.kanade.presentation.more.settings.screen.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.ui.player.settings.SubtitlePreferences
import eu.kanade.tachiyomi.ui.player.utils.SubtitleTranslator
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.launch
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.Locale
import java.util.MissingResourceException

object PlayerSettingsSubtitleScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = AYMR.strings.pref_player_subtitle

    @Composable
    override fun getPreferences(): List<Preference> {
        val subtitlePreferences = remember { Injekt.get<SubtitlePreferences>() }
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        var testStatus by remember { mutableStateOf("Tap to verify your Gemini / OpenAI API key and model") }
        var isTesting by remember { mutableStateOf(false) }

        val langPref = subtitlePreferences.preferredSubLanguages()
        val whitelist = subtitlePreferences.subtitleWhitelist()
        val blacklist = subtitlePreferences.subtitleBlacklist()

        return listOf(
            Preference.PreferenceItem.EditTextInfoPreference(
                preference = langPref,
                dialogSubtitle = stringResource(AYMR.strings.pref_player_subtitle_lang_info),
                title = stringResource(AYMR.strings.pref_player_subtitle_lang),
                validate = { pref ->
                    val langs = pref.split(",").filter(String::isNotEmpty).map(String::trim)
                    langs.forEach {
                        try {
                            val locale = Locale(it)
                            if (locale.isO3Language == locale.language &&
                                locale.language == locale.getDisplayName(Locale.ENGLISH)
                            ) {
                                throw MissingResourceException("", "", "")
                            }
                        } catch (_: MissingResourceException) {
                            return@EditTextInfoPreference false
                        }
                    }

                    true
                },
                errorMessage = { pref ->
                    val langs = pref.split(",").filter(String::isNotEmpty).map(String::trim)
                    langs.forEach {
                        try {
                            val locale = Locale(it)
                            if (locale.isO3Language == locale.language &&
                                locale.language == locale.getDisplayName(Locale.ENGLISH)
                            ) {
                                throw MissingResourceException("", "", "")
                            }
                        } catch (_: MissingResourceException) {
                            return@EditTextInfoPreference stringResource(
                                AYMR.strings.pref_player_subtitle_invalid_lang,
                                it,
                            )
                        }
                    }
                    ""
                },
            ),
            Preference.PreferenceItem.EditTextInfoPreference(
                preference = whitelist,
                dialogSubtitle = stringResource(AYMR.strings.pref_player_subtitle_whitelist_info),
                title = stringResource(AYMR.strings.pref_player_subtitle_whitelist),
            ),
            Preference.PreferenceItem.EditTextInfoPreference(
                preference = blacklist,
                dialogSubtitle = stringResource(AYMR.strings.pref_player_subtitle_blacklist_info),
                title = stringResource(AYMR.strings.pref_player_subtitle_blacklist),
            ),
            Preference.PreferenceGroup(
                title = "Subtitle Translator",
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = subtitlePreferences.enableSubtitleTranslator(),
                        title = "Enable Subtitle Translator",
                        subtitle = "Show in-player subtitle translation tools; disable to save memory",
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = subtitlePreferences.subtitleTranslationProvider(),
                        entries = persistentMapOf(
                            "google" to "Google Translate (Free, No Key)",
                            "gemini" to "Google Gemini (Natural AI Dialogue)",
                            "openai" to "OpenAI-Compatible (Natural AI Dialogue)",
                        ),
                        title = "Translation Engine",
                    ),
                    Preference.PreferenceItem.EditTextInfoPreference(
                        preference = subtitlePreferences.subtitleTranslationApiKey(),
                        dialogSubtitle = "Optional API key for Gemini (Google AI Studio) or OpenAI-compatible services. Leave empty to use free Google Translate.",
                        title = "AI API Key (Optional)",
                    ),
                    Preference.PreferenceItem.EditTextInfoPreference(
                        preference = subtitlePreferences.subtitleTranslationModel(),
                        dialogSubtitle = "Optional custom model name. Defaults to gemini-2.0-flash (Gemini) or gpt-4o-mini (OpenAI).",
                        title = "AI Model Name (Optional)",
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = "Test AI API Key",
                        subtitle = testStatus,
                        onClick = {
                            if (isTesting) return@TextPreference
                            isTesting = true
                            testStatus = "Testing API key..."
                            scope.launch {
                                val res = SubtitleTranslator.testAiConnection(
                                    client = Injekt.get<NetworkHelper>().client,
                                    provider = subtitlePreferences.subtitleTranslationProvider().get(),
                                    apiKey = subtitlePreferences.subtitleTranslationApiKey().get(),
                                    model = subtitlePreferences.subtitleTranslationModel().get(),
                                )
                                val msg = res.getOrElse { "Failed: ${it.message}" }
                                withUIContext {
                                    testStatus = msg
                                    isTesting = false
                                    context.toast(msg)
                                }
                            }
                        },
                    ),
                ),
            ),
        )
    }
}
