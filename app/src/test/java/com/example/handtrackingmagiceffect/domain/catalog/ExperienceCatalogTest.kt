package com.example.handtrackingmagiceffect.domain.catalog

import com.example.handtrackingmagiceffect.domain.model.EffectCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Kiểm thử danh mục 16 chế độ AR, tính duy nhất của ID và bộ chọn Nhân vật / Vật phẩm.
 */
class ExperienceCatalogTest {

    @Test
    fun catalogHasSeventeenUniqueModesAcrossAllFiveRealCategories() {
        val all = ExperienceCatalog.allModes
        assertEquals(17, all.size)
        assertEquals(17, all.map { it.id }.distinct().size)

        assertTrue(ExperienceCatalog.byCategory(EffectCategory.GAME).size >= 6)
        assertTrue(ExperienceCatalog.byCategory(EffectCategory.ANIME).size >= 4)
        assertTrue(ExperienceCatalog.byCategory(EffectCategory.FACE).size >= 2)
        assertTrue(ExperienceCatalog.byCategory(EffectCategory.FINGER).size >= 2)
        assertTrue(ExperienceCatalog.byCategory(EffectCategory.MAGIC).size >= 3)
    }

    @Test
    fun miniGamesProvideCharacterAndItemLoadoutOptions() {
        val fighter = requireNotNull(ExperienceCatalog.byId("game_finger_fighter"))
        assertTrue(fighter.isMiniGame)
        assertTrue(fighter.primaryLoadoutOptions.size >= 4)
        assertTrue(fighter.secondaryLoadoutOptions.size >= 4)

        val goalkeeper = requireNotNull(ExperienceCatalog.byId("game_goalkeeper"))
        assertTrue(goalkeeper.primaryLoadoutOptions.size >= 4)
        assertTrue(goalkeeper.secondaryLoadoutOptions.size >= 3)

        val defaultLoadout = goalkeeper.defaultLoadout()
        assertNotNull(ExperienceCatalog.findLoadoutOption(goalkeeper, defaultLoadout.primaryId))
        assertNotNull(ExperienceCatalog.findLoadoutOption(goalkeeper, defaultLoadout.secondaryId))
    }

    @Test
    fun rasenshurikenChidoriHasExactThreeStepJutsuSequence() {
        val effect = requireNotNull(ExperienceCatalog.byId("rasenshuriken_chidori"))
        assertEquals(
            listOf("Ushi (Ox)", "U (Hare)", "Saru (Monkey)"),
            effect.sequence.map { it.label },
        )
    }
}
