package com.example.drishtijava.ui.face

import android.app.Application
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.drishtijava.R
import com.example.drishtijava.face.FaceProfile
import com.example.drishtijava.face.FaceProfileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

sealed interface KnownPeopleStatus {
    data object Loading : KnownPeopleStatus
    data object Checking : KnownPeopleStatus
    data object Empty : KnownPeopleStatus
    data object OneSaved : KnownPeopleStatus
    data class ManySaved(val count: Int) : KnownPeopleStatus
    data class Error(@param:StringRes val messageRes: Int) : KnownPeopleStatus
}

@Immutable
data class KnownPeopleUiState(
    val profiles: List<FaceProfile> = emptyList(),
    val status: KnownPeopleStatus = KnownPeopleStatus.Loading,
    val nameInput: String = "",
    @param:StringRes val nameErrorRes: Int? = null,
    val isBusy: Boolean = false,
    val pendingConsentName: String? = null,
    val pendingDeleteProfile: FaceProfile? = null
)

class KnownPeopleViewModel(application: Application) : AndroidViewModel(application) {
    private val profileStore = FaceProfileStore(application)
    private val _uiState = MutableStateFlow(KnownPeopleUiState())
    val uiState: StateFlow<KnownPeopleUiState> = _uiState.asStateFlow()

    private val _removedProfileEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val removedProfileEvents: SharedFlow<String> = _removedProfileEvents.asSharedFlow()

    init {
        loadProfiles()
    }

    fun loadProfiles() {
        _uiState.update { it.copy(status = KnownPeopleStatus.Loading) }
        viewModelScope.launch {
            try {
                val profiles = withContext(Dispatchers.IO) { profileStore.load() }
                _uiState.update {
                    it.copy(
                        profiles = profiles,
                        status = statusForProfiles(profiles)
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(status = KnownPeopleStatus.Error(R.string.saved_people_unavailable))
                }
            }
        }
    }

    fun onNameChanged(value: String) {
        _uiState.update { it.copy(nameInput = value, nameErrorRes = null) }
    }

    fun requestAddPerson() {
        val name = _uiState.value.nameInput.trim()
        if (name.isEmpty()) {
            _uiState.update { it.copy(nameErrorRes = R.string.enter_name_first) }
            return
        }
        if (name.length > 40) {
            _uiState.update { it.copy(nameErrorRes = R.string.name_too_long) }
            return
        }
        _uiState.update { it.copy(isBusy = true, status = KnownPeopleStatus.Checking, nameErrorRes = null) }
        viewModelScope.launch {
            try {
                val profiles = withContext(Dispatchers.IO) { profileStore.load() }
                val alreadySaved = profiles.any {
                    it.name.trim().lowercase(Locale.ROOT) == name.lowercase(Locale.ROOT)
                }
                if (alreadySaved) {
                    _uiState.update {
                        it.copy(
                            profiles = profiles,
                            isBusy = false,
                            nameErrorRes = R.string.duplicate_saved_name,
                            status = KnownPeopleStatus.Error(R.string.duplicate_known_person)
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            profiles = profiles,
                            isBusy = false,
                            status = statusForProfiles(profiles),
                            pendingConsentName = name
                        )
                    }
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        status = KnownPeopleStatus.Error(R.string.saved_people_check_failed)
                    )
                }
            }
        }
    }

    fun dismissConsentDialog() {
        _uiState.update { it.copy(pendingConsentName = null) }
    }

    fun requestDelete(profile: FaceProfile) {
        _uiState.update { it.copy(pendingDeleteProfile = profile) }
    }

    fun dismissDeleteDialog() {
        _uiState.update { it.copy(pendingDeleteProfile = null) }
    }

    fun confirmDelete() {
        val profile = _uiState.value.pendingDeleteProfile ?: return
        _uiState.update { it.copy(pendingDeleteProfile = null) }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { profileStore.delete(profile.id) }
                _removedProfileEvents.tryEmit(profile.name)
                loadProfiles()
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(status = KnownPeopleStatus.Error(R.string.delete_person_failed))
                }
            }
        }
    }

    private fun statusForProfiles(profiles: List<FaceProfile>): KnownPeopleStatus = when {
        profiles.isEmpty() -> KnownPeopleStatus.Empty
        profiles.size == 1 -> KnownPeopleStatus.OneSaved
        else -> KnownPeopleStatus.ManySaved(profiles.size)
    }
}
