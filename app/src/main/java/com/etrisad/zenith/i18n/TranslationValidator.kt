package com.etrisad.zenith.i18n

object TranslationValidator {

    private val placeholderPattern = Regex("""%[0-9]*[$]?[a-zA-Z]|[{][a-zA-Z0-9_]+[}]""")

    enum class Issue {
        EMPTY,
        UNEXPECTED_PLACEHOLDER,
        MISSING_PLACEHOLDER
    }

    data class Validation(
        val issue: Issue? = null,
        val placeholder: String? = null
    ) {
        val isValid: Boolean get() = issue == null
    }

    fun placeholders(text: String): List<String> =
        placeholderPattern.findAll(text).map { it.value }.sorted().toList()

    fun validate(source: String, translation: String): Validation {
        if (translation.isBlank()) return Validation(Issue.EMPTY)
        val sourcePlaceholders = placeholders(source)
        val translationPlaceholders = placeholders(translation)

        val unexpected = translationPlaceholders.firstOrNull { it !in sourcePlaceholders }
        if (unexpected != null) {
            return Validation(Issue.UNEXPECTED_PLACEHOLDER, unexpected)
        }

        val missing = sourcePlaceholders.firstOrNull { it !in translationPlaceholders }
        if (missing != null) {
            return Validation(Issue.MISSING_PLACEHOLDER, missing)
        }

        return Validation()
    }
}
