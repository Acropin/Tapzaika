package com.acropin.owner.ui

import android.os.Bundle
import androidx.lifecycle.AbstractSavedStateViewModelFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.savedstate.SavedStateRegistryOwner
import com.acropin.owner.data.model.ThemeApiFailure
import com.acropin.owner.data.model.ThemePreset
import com.acropin.owner.data.repository.ThemeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CustomerMenuThemeUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val presets: List<ThemePreset> = emptyList(),
    val currentThemeId: String = "restaurant",
    val selectedThemeId: String = "restaurant",
    val liveMenuUrl: String? = null,
    val error: ThemeApiFailure? = null,
    val saveSuccessMessage: Boolean = false
) {
    val hasUnsavedChanges: Boolean
        get() = selectedThemeId != currentThemeId && presets.isNotEmpty()
}

class CustomerMenuThemeViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val repository: ThemeRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CustomerMenuThemeUiState(
            selectedThemeId = savedStateHandle.get<String>(KEY_PENDING_THEME_ID) ?: "restaurant"
        )
    )
    val uiState: StateFlow<CustomerMenuThemeUiState> = _uiState.asStateFlow()

    init {
        loadThemes()
    }

    fun loadThemes() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            repository.loadThemes()
                .onSuccess { snapshot ->
                    val pendingId = savedStateHandle.get<String>(KEY_PENDING_THEME_ID)
                    val resolvedSelected = if (!pendingId.isNullOrBlank() && snapshot.presets.any { it.id == pendingId }) {
                        pendingId
                    } else {
                        snapshot.currentThemeId
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            presets = snapshot.presets,
                            currentThemeId = snapshot.currentThemeId,
                            selectedThemeId = resolvedSelected,
                            liveMenuUrl = snapshot.liveMenuUrl,
                            error = null
                        )
                    }
                }
                .onFailure { failure ->
                    val themeError = (failure as? ThemeApiFailure)
                        ?: ThemeApiFailure.ServerError(500, failure.message ?: "Error")
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = themeError
                        )
                    }
                }
        }
    }

    fun selectTheme(themeId: String) {
        savedStateHandle[KEY_PENDING_THEME_ID] = themeId
        _uiState.update {
            it.copy(
                selectedThemeId = themeId,
                saveSuccessMessage = false,
                error = null
            )
        }
    }

    fun saveSelectedTheme() {
        val targetId = _uiState.value.selectedThemeId
        if (_uiState.value.isSaving || targetId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null, saveSuccessMessage = false) }
            repository.updateTheme(targetId)
                .onSuccess { outcome ->
                    savedStateHandle.remove<String>(KEY_PENDING_THEME_ID)
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            currentThemeId = outcome.themeId,
                            selectedThemeId = outcome.themeId,
                            saveSuccessMessage = true,
                            error = null
                        )
                    }
                }
                .onFailure { failure ->
                    val themeError = (failure as? ThemeApiFailure)
                        ?: ThemeApiFailure.ServerError(500, failure.message ?: "Error")
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            error = themeError,
                            saveSuccessMessage = false
                        )
                    }
                }
        }
    }

    companion object {
        const val KEY_PENDING_THEME_ID = "pending_theme_id"

        fun provideFactory(
            repository: ThemeRepository,
            owner: SavedStateRegistryOwner,
            defaultArgs: Bundle? = null
        ): AbstractSavedStateViewModelFactory = object : AbstractSavedStateViewModelFactory(owner, defaultArgs) {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(
                key: String,
                modelClass: Class<T>,
                handle: SavedStateHandle
            ): T {
                return CustomerMenuThemeViewModel(handle, repository) as T
            }
        }
    }
}
