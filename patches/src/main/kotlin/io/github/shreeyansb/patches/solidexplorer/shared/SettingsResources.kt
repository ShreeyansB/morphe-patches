package io.github.shreeyansb.patches.solidexplorer.shared

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourceXml

/**
 * A switch added to the settings screen of the app.
 *
 * @param key Preference key, read by the extension.
 * @param category The title string resource of the settings category to add the switch to.
 */
internal class SettingSwitch(
    val key: String,
    val title: String,
    val summary: String,
    val defaultValue: Boolean,
    val category: String,
)

/**
 * Adds switches to the settings screen of the app. The values are stored in the preferences of the app.
 */
internal fun addSettingSwitches(vararg switches: SettingSwitch) {
    resourceXml("res/values/strings.xml").use { strings ->
        switches.forEach { switch ->
            listOf(
                "${switch.key}_title" to switch.title,
                "${switch.key}_summary" to switch.summary,
            ).forEach { (name, value) ->
                if (strings.resourceOrNull(name) == null) {
                    strings.root.appendChild("string") {
                        setAttribute("name", name)
                        text = value
                    }
                }
            }
        }
    }

    resourceXml("res/xml/preferences_main.xml").use { preferences ->
        switches.forEach { switch ->
            if (preferences.elements().any { it.attribute("android:key") == switch.key }) {
                return@forEach
            }

            val category = preferences.elements("PreferenceCategory").firstOrNull {
                it.attribute("android:title") == "@string/${switch.category}"
            } ?: preferences.elements("PreferenceCategory").lastOrNull()
            ?: throw PatchException("Could not find a settings category to add ${switch.key} to")

            category.appendChild("SwitchPreferenceCompat") {
                setAttribute("android:key", switch.key)
                setAttribute("android:title", "@string/${switch.key}_title")
                setAttribute("android:summary", "@string/${switch.key}_summary")
                setAttribute("android:defaultValue", switch.defaultValue.toString())
            }
        }
    }
}
