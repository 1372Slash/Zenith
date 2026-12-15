# Bundled languages

Any `*.json` file in this folder ships with the app as a ready-made language.
`TranslationRepository` copies each file into the app's private
`files/translations/` folder on first launch (once only, so a user's later edits
are never overwritten) and it appears in **Settings → Appearance → Language →
Translation contributions**.

## How a contributed language is added

1. The contributor completes 100% of the strings in the app and uses
   **Translation contributions → ⋮ → Compile submission TXT**.
2. They attach that `zenith-<locale>-translation.txt` file to a Zenith issue.
3. Take the JSON object that follows the `#` comment header and save it here as
   `<locale>.json` (for example `ru.json`, `pt-BR.json`), keeping the schema:

   ```json
   {
     "locale": "ru",
     "name": "Russian",
     "author": "Dark",
     "notes": "Reviewed by two native speakers",
     "version": 1,
     "strings": {
       "hub.categories": "Категории"
     }
   }
   ```

4. Check that every `%1$s` / `%1$d` / `{count}` placeholder in the English source
   still appears in the translation; the app marks mismatches as
   `Invalid placeholder` and refuses to count them as translated.
5. Rebuild. The language is seeded automatically; no Kotlin code changes are
   needed for a new locale.

## Exporting English for translation

The manual editor is still the source of truth, but a translation tool can
produce the first pass so only review is left:

1. On the language list screen, tap the download icon in the top action group
   (next to the import icon). If more than one unfinished language exists, pick
   one from the menu. The file contains only missing or invalid strings, with a
   comment header asking to keep keys, the locale, and placeholders such as
   `%1$s` / `%1$d` / `{count}` unchanged.
2. Translate the `strings` values into the target language. The header asks for
   a bare JSON reply, but a fenced code block is also accepted on import.
3. Save the reply as a `.json` or `.txt` file and use the import icon in the same
   group, or **Restore from file** in the language card menu. Only known keys are
   merged, and already translated strings are not part of the export, so the
   reply normally only fills the gaps.
4. Review the result with the **Invalid** filter, then finish any remaining
   strings manually.

## Notes

- `locale` must be a valid BCP-47 tag (`xx`, `xx-YY`). It is the file name and
  the id used by the active-language preference.
- `name` and `author` are the metadata the app requires before strings can be
  translated; `notes` is optional. The submission file carries all three.
- The same file can be imported back into the app with
  **Restore from file** (JSON, compiled TXT, backup bundle, or an Android
  `strings.xml` whose `name` attributes are catalog keys such as
  `hub.categories` / `hub_categories`).
