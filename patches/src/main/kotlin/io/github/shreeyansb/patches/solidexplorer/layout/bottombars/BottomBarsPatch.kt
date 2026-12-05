package io.github.shreeyansb.patches.solidexplorer.layout.bottombars

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.patch
import io.github.shreeyansb.patches.solidexplorer.shared.Constants.COMPATIBILITY_SOLID_EXPLORER
import io.github.shreeyansb.patches.solidexplorer.shared.Constants.EXTENSION_PACKAGE
import io.github.shreeyansb.patches.solidexplorer.shared.Constants.EXTENSION_PATH
import io.github.shreeyansb.patches.solidexplorer.shared.SettingSwitch
import io.github.shreeyansb.patches.solidexplorer.shared.addSettingSwitches

private const val EXTENSION_CLASS = "$EXTENSION_PACKAGE/BottomBarsPatch;"

@Suppress("unused")
val bottomBarsPatch = patch(
    name = "Bottom toolbar",
    description = "Adds a setting to move the toolbar and the path bar to the bottom of the screen, " +
        "with the floating action button above them."
) {
    compatibleWith(COMPATIBILITY_SOLID_EXPLORER)

    extendWith(EXTENSION_PATH)

    execute {
        addSettingSwitches(
            SettingSwitch(
                key = "morphe_bottom_bars",
                title = "Toolbar at the bottom",
                summary = "Show the toolbar and the path bar at the bottom of the screen",
                defaultValue = false,
                category = "file_lists"
            )
        )

        // Move the bars, and the views at the bottom above them.
        PanelLayoutOnViewAddedFingerprint.method.addInstructions(
            0,
            "invoke-static/range { p0 .. p1 }, $EXTENSION_CLASS->onPanelChildAdded(Landroid/view/ViewGroup;Landroid/view/View;)V"
        )

        // Hide the views moved above the bars completely when scrolling.
        SmartListOverlayConstructorFingerprint.method.addInstructions(
            0,
            """
                invoke-static/range { p2 .. p3 }, $EXTENSION_CLASS->adjustOverlayDistance(Landroid/view/View;I)I
                move-result p3
            """
        )

        // Recreate the main screen when the setting is changed, to apply it.
        MainScreenPreferenceListenerFingerprint.method.addInstructions(
            0,
            """
                invoke-static/range { p2 .. p2 }, $EXTENSION_CLASS->remapPreferenceKey(Ljava/lang/String;)Ljava/lang/String;
                move-result-object p2
            """
        )
    }
}
