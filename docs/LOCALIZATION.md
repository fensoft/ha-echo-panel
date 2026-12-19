# Localization

Echo Panel 2.3.1 supports English (fallback) and French. The language preference is
stored as `language` in the private `device` preferences: `system`, `en` or `fr`.
Change it in Settings → Display → Language and save. Invalid imported values are
rejected before preferences are written. Older configuration exports select `en`.

English is the default when no language has been saved. Explicit French or Automatic
choices remain unchanged on updates.

## Architecture

- [English resources](../launcher/res/values/strings.xml) are the complete fallback.
- [French resources](../launcher/res/values-fr/strings.xml) use the same keys.
- [LanguagePolicy](../launcher/src/com/fensoft/echopanel/LanguagePolicy.java) resolves the
  explicit choice or system language. Unsupported system languages use English.
- [ScaledActivity](../launcher/src/com/fensoft/echopanel/ScaledActivity.java) combines an
  activity-scoped locale with density scaling. Returning activities recreate if the
  effective language changed. The process-wide default locale is not modified.
- [UiText](../launcher/src/com/fensoft/echopanel/UiText.java) adapts legacy app-generated
  validation/status messages at native UI boundaries. It does not process user text.
- The build generates `R.java` with `aapt` before compiling Java sources.

Home Assistant uses its own language settings. No translation is applied to Alexa
commands, saved favorites, notifications, weather text or installed app labels.
MQTT discovery names and machine-readable state values intentionally stay unchanged;
raw diagnostic codes and platform exceptions are not a translated user interface.
The internal Alexa test activity is a developer diagnostic, not a localized product screen.

## Adding a language

Add a complete `values-<language>/strings.xml`, then extend the supported codes in
LanguagePolicy, AppLanguage and the Settings selector, plus tests. Do not translate
preference keys, JSON keys, MQTT topics or commands. Preserve formatting placeholders
and significant whitespace. Extend the resource parity test for the new language.

## Validation

The normal build runs language policy tests and the English/French resource parity,
placeholder and reference checks. The JSON test runner checks supported languages,
invalid types/values, and compatibility with older exports.

Physical acceptance checks (not yet run: the target Echo was not connected):

1. Select English and save; verify dashboard toolbar, all settings tabs, app list,
   Alexa controls, notifications, validation errors and screensaver date.
2. Select French and repeat. Check 100% and 175% scaling for clipped controls.
3. Relaunch/reboot and verify the saved choice and kiosk state.
4. Choose Automatic; verify French system locale and a non-French fallback.
5. Export/import a language choice; import an older export and verify English.
6. Confirm HA login/page, favorites and MQTT entity IDs are unchanged.
