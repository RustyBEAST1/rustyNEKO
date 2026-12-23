package com.rustyneko.app.ui.screens.achievements

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rustyneko.app.data.local.entity.AchievementEntity
import com.rustyneko.app.domain.achievements.AchievementEvaluator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class AchievementsUiState(
    val isLoading: Boolean = true,
    val achievements: List<AchievementEntity> = emptyList(),
) {
    val unlockedCount: Int get() = achievements.count { it.unlockedAt != null }
}

@HiltViewModel
class AchievementsViewModel @Inject constructor(
    private val evaluator: AchievementEvaluator,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AchievementsUiState())
    val uiState: StateFlow<AchievementsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            evaluator.refreshAchievements()
        }
        viewModelScope.launch {
            evaluator.observeAchievements().collectLatest { list ->
                val sorted = list.sortedWith(
                    compareByDescending<AchievementEntity> { it.unlockedAt != null }
                        .thenByDescending { if (it.target > 0) it.progress.toFloat() / it.target else 0f }
                        .thenBy { it.title },
                )
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        achievements = sorted,
                    )
                }
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            evaluator.refreshAchievements()
        }
    }
}
