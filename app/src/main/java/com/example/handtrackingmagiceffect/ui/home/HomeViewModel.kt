package com.example.handtrackingmagiceffect.ui.home

import androidx.lifecycle.ViewModel
import com.example.handtrackingmagiceffect.domain.catalog.ExperienceCatalog
import com.example.handtrackingmagiceffect.domain.model.EffectCategory
import com.example.handtrackingmagiceffect.domain.model.ExperienceMode
import com.example.handtrackingmagiceffect.domain.model.SelectedLoadout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Trạng thái bất biến của màn hình Trang chủ.
 */
data class HomeUiState(
    val selectedCategory: EffectCategory = EffectCategory.ALL,
    val modes: List<ExperienceMode> = ExperienceCatalog.allModes,
    val dialogMode: ExperienceMode? = null,
    val dialogLoadout: SelectedLoadout = SelectedLoadout(""),
    val dialogTwoPlayer: Boolean = false,
)

/**
 * ViewModel điều phối bộ lọc danh mục, 2 thẻ Hero lối tắt, chọn 1P/2P và chọn Nhân vật/Vật phẩm trước khi vào game.
 */
class HomeViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    fun selectCategory(category: EffectCategory) {
        _uiState.update { state ->
            state.copy(
                selectedCategory = category,
                modes = ExperienceCatalog.byCategory(category),
            )
        }
    }

    fun onGamesHeroClick() = selectCategory(EffectCategory.GAME)

    fun onFaceMagicHeroClick() = selectCategory(EffectCategory.FACE)

    fun openModeDialog(mode: ExperienceMode) {
        _uiState.update { state ->
            state.copy(
                dialogMode = mode,
                dialogLoadout = mode.defaultLoadout(),
                dialogTwoPlayer = false,
            )
        }
    }

    fun dismissDialog() {
        _uiState.update { it.copy(dialogMode = null) }
    }

    fun selectPlayerMode(twoPlayer: Boolean) {
        _uiState.update { it.copy(dialogTwoPlayer = twoPlayer) }
    }

    /** Chuyển đổi nhanh vai trò Người Bắt (Thủ Môn) <-> Người Sút (Tiền Đạo) ngay trong Phòng Chờ! */
    fun selectSoccerRole(playAsGoalkeeper: Boolean) {
        val targetId = if (playAsGoalkeeper) "game_goalkeeper" else "game_soccer_kick"
        val targetMode = ExperienceCatalog.byId(targetId) ?: return
        _uiState.update { state ->
            val keepBall = state.dialogLoadout.primaryId.takeIf { id ->
                targetMode.primaryLoadoutOptions.any { it.id == id }
            } ?: targetMode.defaultLoadout().primaryId
            val keepSecondary = state.dialogLoadout.secondaryId?.takeIf { id ->
                targetMode.secondaryLoadoutOptions.any { it.id == id }
            } ?: targetMode.defaultLoadout().secondaryId
            state.copy(
                dialogMode = targetMode,
                dialogLoadout = SelectedLoadout(primaryId = keepBall, secondaryId = keepSecondary),
            )
        }
    }

    fun selectPrimaryLoadout(optionId: String) {
        _uiState.update { state ->
            state.copy(dialogLoadout = state.dialogLoadout.copy(primaryId = optionId))
        }
    }

    fun selectSecondaryLoadout(optionId: String) {
        _uiState.update { state ->
            state.copy(dialogLoadout = state.dialogLoadout.copy(secondaryId = optionId))
        }
    }
}
