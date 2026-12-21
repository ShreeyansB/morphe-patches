package io.github.shreeyansb.patches.aerium.tabgroups

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.resource.ResourceType
import app.morphe.patcher.resource.resourceId
import app.morphe.patcher.util.getFreeRegisterProvider
import app.morphe.patcher.util.getReference
import app.morphe.patcher.util.registersUsed
import io.github.shreeyansb.patches.aerium.shared.Constants.COMPATIBILITY_AERIUM
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.TypeReference

@Suppress("unused")
val restoreTabGroupsPatch = bytecodePatch(
    name = "Restore tab groups",
    description = "Restores the menu items that create tab groups, which Aerium removed: " +
        "\"Open in new tab in group\" when long-pressing a link, and \"Add tab to new group\" or " +
        "\"Add tab to group\" when long-pressing a tab in the Grid tab switcher."
) {
    compatibleWith(COMPATIBILITY_AERIUM)

    execute {
        // Link context menu: add the "Open in new tab in group" item after "Open in new tab".
        LinkContextMenuItemsFingerprint.let {
            val createInGroupMatch = it.instructionMatches[3]
            val addMatch = it.instructionMatches[4]
            val createRegisters = createInGroupMatch.instruction.registersUsed
            val (menuRegister, itemRegister) = addMatch.instruction.registersUsed

            // The item register held "Open in new tab", which was just added to the menu.
            it.method.addInstructions(
                addMatch.index + 1,
                """
                    invoke-virtual { ${createRegisters.joinToString { r -> "v$r" }} }, ${createInGroupMatch.methodReference}
                    move-result-object v$itemRegister
                    invoke-virtual { v$menuRegister, v$itemRegister }, ${addMatch.methodReference}
                """
            )
        }

        // Titles and icon of the tab group items, from the menu of the tab switcher button.
        val (iconId, newGroupTitleId, addToGroupTitleId, moveToGroupTitleId) =
            TabSwitcherActionMenuItemFingerprint.instructionMatches.let { matches ->
                listOf(3, 6, 9, 11).map { i ->
                    matches[i].getInstruction<NarrowLiteralInstruction>().narrowLiteral
                }
            }
        val addToNewGroupMenuId = resourceId(ResourceType.ID, "add_to_new_tab_group")
        val addToGroupMenuId = resourceId(ResourceType.ID, "add_to_tab_group")

        // Tab grid context menu: add the tab group item as the first item, like Chromium does.
        TabGridContextMenuItemsFingerprint.let {
            val matches = it.instructionMatches
            val hasOtherGroupsMatch = matches[1]
            val builderType = matches[2].instruction.getReference<TypeReference>()!!.type
            val builderConstructor = matches[3].methodReference
            val titleField = matches[4].fieldReference
            val menuIdField = matches[6].fieldReference
            val iconField = matches[7].fieldReference
            val incognitoMatch = matches[8]
            val incognitoField = incognitoMatch.fieldReference
            val incognitoRegister = incognitoMatch.getInstruction<TwoRegisterInstruction>().registerA
            val buildMethod = matches[9].methodReference
            val addMatch = matches[10]
            val menuRegister = addMatch.instruction.registersUsed[0]
            val tokenRegister = hasOtherGroupsMatch.instruction.registersUsed[1]

            it.method.apply {
                val insertIndex = hasOtherGroupsMatch.index + 1
                val registerProvider = getFreeRegisterProvider(
                    insertIndex,
                    2,
                    tokenRegister,
                    incognitoRegister,
                    menuRegister
                )
                val valueRegister = registerProvider.getFreeRegister()
                val builderRegister = registerProvider.getFreeRegister()

                addInstructions(
                    insertIndex,
                    """
                        move-result v$valueRegister
                        new-instance v$builderRegister, $builderType
                        invoke-direct { v$builderRegister }, $builderConstructor
                        iput-boolean v$incognitoRegister, v$builderRegister, $incognitoField
                        if-nez v$valueRegister, :has_other_groups
                        const v$valueRegister, $newGroupTitleId
                        iput v$valueRegister, v$builderRegister, $titleField
                        const v$valueRegister, $addToNewGroupMenuId
                        goto :set_menu_id
                        :has_other_groups
                        if-nez v$tokenRegister, :in_group
                        const v$valueRegister, $addToGroupTitleId
                        goto :set_title
                        :in_group
                        const v$valueRegister, $moveToGroupTitleId
                        :set_title
                        iput v$valueRegister, v$builderRegister, $titleField
                        const v$valueRegister, $addToGroupMenuId
                        :set_menu_id
                        iput v$valueRegister, v$builderRegister, $menuIdField
                        const v$valueRegister, $iconId
                        iput v$valueRegister, v$builderRegister, $iconField
                        invoke-virtual { v$builderRegister }, $buildMethod
                        move-result-object v$builderRegister
                        invoke-virtual { v$menuRegister, v$builderRegister }, ${addMatch.methodReference}
                    """
                )
            }
        }
    }
}
