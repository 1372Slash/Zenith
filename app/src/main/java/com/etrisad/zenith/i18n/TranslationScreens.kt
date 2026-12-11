package com.etrisad.zenith.i18n

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.ui.graphics.vector.ImageVector

data class TranslationScreenGroup(
    val id: String,
    val labelKey: String,
    val moduleId: String,
    val icon: ImageVector,
    val matches: (String) -> Boolean
)

object TranslationScreens {

    private val languageSettingsKeys = setOf(
        StringKey.Language.title,
        StringKey.Language.subtitle,
        StringKey.Language.activeLanguage,
        StringKey.Language.appLanguage,
        StringKey.Language.systemDefault,
        StringKey.Language.english,
        StringKey.Language.translation,
        StringKey.Language.contributions,
        StringKey.Language.contributionsDesc,
        StringKey.Language.note,
        StringKey.Language.save,
        StringKey.Language.cancel,
        StringKey.Language.estimateNew
    )

    private val languageStringsKeys = setOf(
        StringKey.Language.searchHint,
        StringKey.Language.filterAll,
        StringKey.Language.filterMissing,
        StringKey.Language.filterTranslated,
        StringKey.Language.filterInvalid,
        StringKey.Language.statusTranslated,
        StringKey.Language.statusMissing,
        StringKey.Language.statusInvalid,
        StringKey.Language.fillNext,
        StringKey.Language.noneFound,
        StringKey.Language.zenMode,
        StringKey.Language.zenDesc,
        StringKey.Language.zenSaveNext,
        StringKey.Language.zenSkip,
        StringKey.Language.zenDoneTitle,
        StringKey.Language.zenDoneBody,
        StringKey.Language.zenClose,
        StringKey.Language.zenRemaining,
        StringKey.Language.encourage,
        StringKey.Language.encourageStart,
        StringKey.Language.encourageDone,
        StringKey.Language.fixInvalid,
        StringKey.Language.moduleKeys,
        StringKey.Language.screenSettings,
        StringKey.Language.screenLanguages,
        StringKey.Language.screenStrings,
        StringKey.Language.screenEditor,
        StringKey.Language.moduleHub,
        StringKey.Language.moduleGeneral,
        StringKey.Language.moduleAppearance,
        StringKey.Language.moduleFeatures,
        StringKey.Language.modulePrivacy,
        StringKey.Language.moduleAbout,
        StringKey.Language.moduleLanguage,
        StringKey.Language.moduleHome,
        StringKey.Language.moduleFocus,
        StringKey.Language.moduleOverlay,
        StringKey.Language.moduleNotifications,
        StringKey.Language.moduleWidgets,
        StringKey.Language.moduleAlarm,
        StringKey.Language.modulePomodoro,
        StringKey.Language.moduleBedtime
    )

    private val languageEditorKeys = setOf(
        StringKey.Language.englishSource,
        StringKey.Language.yourTranslation,
        StringKey.Language.placeholders,
        StringKey.Language.resetToEnglish,
        StringKey.Language.saveString,
        StringKey.Language.saved,
        StringKey.Language.previous,
        StringKey.Language.next,
        StringKey.Language.placeholderMissing,
        StringKey.Language.placeholderUnexpected,
        StringKey.Language.saving,
        StringKey.Language.autosaveOn,
        StringKey.Language.position
    )

    private val languageLanguagesKeys = setOf(
        StringKey.Language.languagesTitle,
        StringKey.Language.languagesDesc,
        StringKey.Language.add,
        StringKey.Language.addCustom,
        StringKey.Language.customHint,
        StringKey.Language.empty,
        StringKey.Language.draft,
        StringKey.Language.complete,
        StringKey.Language.edit,
        StringKey.Language.exportJson,
        StringKey.Language.exportXml,
        StringKey.Language.exportEnglish,
        StringKey.Language.exportEnglishDesc,
        StringKey.Language.exportNothing,
        StringKey.Language.share,
        StringKey.Language.delete,
        StringKey.Language.deleteTitle,
        StringKey.Language.deleteBody,
        StringKey.Language.importJson,
        StringKey.Language.importFailed,
        StringKey.Language.importSuccess,
        StringKey.Language.exportFailed,
        StringKey.Language.exported,
        StringKey.Language.invalidLocale,
        StringKey.Language.restore,
        StringKey.Language.compileTxt,
        StringKey.Language.compileIncomplete,
        StringKey.Language.compileDone,
        StringKey.Language.restoreSuccess,
        StringKey.Language.metadataTitle,
        StringKey.Language.metadataDesc,
        StringKey.Language.metadataName,
        StringKey.Language.metadataLocale,
        StringKey.Language.metadataAuthor,
        StringKey.Language.metadataNotes,
        StringKey.Language.metadataSave,
        StringKey.Language.metadataRequired,
        StringKey.Language.editDetails,
        StringKey.Language.byAuthor,
        StringKey.Language.metadataFirst,
        StringKey.Language.percent,
        StringKey.Language.resume,
        StringKey.Language.notStarted,
        StringKey.Language.addDesc,
        StringKey.Language.estimateLeft,
        StringKey.Language.backupTitle,
        StringKey.Language.backupBody,
        StringKey.Language.backupAll,
        StringKey.Language.backupDone,
        StringKey.Language.backupFailed,
        StringKey.Language.exit,
        StringKey.Language.stay,
        StringKey.Language.draftsSaved
    )

    private val icons: Map<String, ImageVector> = mapOf(
        "hub" to Icons.Outlined.Settings,
        "general" to Icons.Outlined.Tune,
        "appearance" to Icons.Outlined.Palette,
        "features" to Icons.Outlined.Extension,
        "privacy" to Icons.Outlined.Lock,
        "about" to Icons.Outlined.Info,
        "home" to Icons.Outlined.Home,
        "focus" to Icons.Outlined.Timer,
        "alarm" to Icons.Outlined.Alarm,
        "pomodoro" to Icons.Outlined.Timer,
        "bedtime" to Icons.Outlined.Bedtime,
        "overlay" to Icons.Outlined.Layers,
        "notifications" to Icons.Outlined.Notifications,
        "widgets" to Icons.Outlined.Widgets,
        "language_settings" to Icons.Outlined.Translate,
        "language_languages" to Icons.Outlined.Public,
        "language_strings" to Icons.Outlined.FormatListBulleted,
        "language_editor" to Icons.Outlined.Edit
    )

    fun iconFor(groupId: String): ImageVector = icons[groupId] ?: Icons.Outlined.Settings

    fun languageScreenOf(key: String): String = when (key) {
        in languageSettingsKeys -> "language_settings"
        in languageStringsKeys -> "language_strings"
        in languageEditorKeys -> "language_editor"
        in languageLanguagesKeys -> "language_languages"
        else -> "language_settings"
    }

    val all: List<TranslationScreenGroup> = buildList {
        TranslationModules.all.forEach { module ->
            if (module.id != "language") {
                add(
                    TranslationScreenGroup(
                        id = module.id,
                        labelKey = module.labelKey,
                        moduleId = module.id,
                        icon = iconFor(module.id)
                    ) { key -> TranslationModules.moduleOf(key) == module.id }
                )
            }
        }
        listOf(
            "language_settings" to StringKey.Language.screenSettings,
            "language_languages" to StringKey.Language.screenLanguages,
            "language_strings" to StringKey.Language.screenStrings,
            "language_editor" to StringKey.Language.screenEditor
        ).forEach { (id, labelKey) ->
            add(
                TranslationScreenGroup(
                    id = id,
                    labelKey = labelKey,
                    moduleId = "language",
                    icon = iconFor(id)
                ) { key -> languageScreenOf(key) == id }
            )
        }
    }

    fun durationText(strings: AppStrings, minutes: Int): String {
        val safe = minutes.coerceAtLeast(1)
        return if (safe >= 60) {
            strings.t(StringKey.Language.estimateHourUnit, safe / 60, safe % 60)
        } else {
            strings.t(StringKey.Language.estimateMinUnit, safe)
        }
    }

    fun estimateLeftText(strings: AppStrings, minutes: Int): String =
        strings.t(StringKey.Language.estimateLeft, durationText(strings, minutes))

    fun labelOf(groupId: String, strings: AppStrings): String {
        val group = all.firstOrNull { it.id == groupId }
        return if (group != null) strings.t(group.labelKey) else groupId
    }

    fun keysOf(groupId: String): List<String> {
        val group = all.firstOrNull { it.id == groupId } ?: return emptyList()
        return BaseStrings.keys.filter { group.matches(it) }
    }
}
