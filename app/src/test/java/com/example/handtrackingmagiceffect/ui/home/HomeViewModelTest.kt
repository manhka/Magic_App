package com.example.handtrackingmagiceffect.ui.home

import com.example.handtrackingmagiceffect.domain.catalog.ExperienceCatalog
import com.example.handtrackingmagiceffect.domain.model.EffectCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Kiểm thử HomeViewModel: lọc danh mục, 2 lối tắt Hero và chọn Nhân vật/Vật phẩm trong Popup.
 */
class HomeViewModelTest {

    @Test
    fun heroShortcutsAndCategoryFilteringUpdateModeList() {
        val vm = HomeViewModel()
        assertEquals(EffectCategory.ALL, vm.uiState.value.selectedCategory)
        assertEquals(17, vm.uiState.value.modes.size)

        vm.onGamesHeroClick()
        assertEquals(EffectCategory.GAME, vm.uiState.value.selectedCategory)
        assertTrue(vm.uiState.value.modes.all { it.category == EffectCategory.GAME })

        vm.onFaceMagicHeroClick()
        assertEquals(EffectCategory.FACE, vm.uiState.value.selectedCategory)
        assertTrue(vm.uiState.value.modes.all { it.category == EffectCategory.FACE })
    }

    @Test
    fun openingModeDialogLoadsDefaultLoadoutAndAllowsSwitchingCharacters() {
        val vm = HomeViewModel()
        val fighter = requireNotNull(ExperienceCatalog.byId("game_finger_fighter"))

        vm.openModeDialog(fighter)
        assertEquals(fighter.id, vm.uiState.value.dialogMode?.id)
        assertEquals(false, vm.uiState.value.dialogTwoPlayer)
        vm.selectPlayerMode(true)
        assertEquals(true, vm.uiState.value.dialogTwoPlayer)
        assertEquals("ninja_wind", vm.uiState.value.dialogLoadout.primaryId)
        assertEquals("flame_dragon", vm.uiState.value.dialogLoadout.secondaryId)

        vm.selectPrimaryLoadout("volt_striker")
        vm.selectSecondaryLoadout("void_sorcerer")
        assertEquals("volt_striker", vm.uiState.value.dialogLoadout.primaryId)
        assertEquals("void_sorcerer", vm.uiState.value.dialogLoadout.secondaryId)

        vm.dismissDialog()
        assertNull(vm.uiState.value.dialogMode)
    }
}
