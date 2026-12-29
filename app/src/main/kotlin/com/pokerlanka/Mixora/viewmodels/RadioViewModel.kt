/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.viewmodels

import android.content.Context
import android.telephony.TelephonyManager
import androidx.core.content.getSystemService
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pokerlanka.innertube.YouTube
import com.pokerlanka.mixora.constants.CountryCodeToName
import com.pokerlanka.mixora.models.RadioStation
import com.pokerlanka.mixora.utils.RadioBrowser
import com.pokerlanka.mixora.utils.RadioQuery
import com.pokerlanka.mixora.utils.keptStations
import com.pokerlanka.mixora.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class RadioTab { MINE, NEAR_YOU, WORLD }

data class RadioFilter(
    /** Null until it is known whether the user keeps any stations. */
    val tab: RadioTab? = null,
    val name: String = "",
    val genre: String? = null,
    val language: String? = null,
    val countryCode: String? = null,
)

sealed interface RadioStations {
    data object Loading : RadioStations

    data object Failed : RadioStations

    data class Loaded(
        val stations: List<RadioStation>,
    ) : RadioStations
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RadioViewModel
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val radioBrowser: RadioBrowser,
) : ViewModel() {
    /** Where the phone is, which its network knows better than the language and content settings. */
    val nearCountryCode: String =
        context.getSystemService<TelephonyManager>().let { telephony ->
            sequenceOf(telephony?.networkCountryIso, telephony?.simCountryIso)
                .map { it.orEmpty().uppercase() }
                .firstOrNull { it in CountryCodeToName }
                ?: YouTube.locale.gl
        }

    private val _filter = MutableStateFlow(RadioFilter())
    val filter = _filter.asStateFlow()

    private val attempt = MutableStateFlow(0)

    /** What the directory has for the filter. My stations are not in it: those are in the app. */
    val stations: StateFlow<RadioStations> =
        combine(_filter, attempt) { filter, _ -> filter }
            .transformLatest<RadioFilter, RadioStations> { filter ->
                if (filter.tab == null || filter.tab == RadioTab.MINE) return@transformLatest
                val query =
                    RadioQuery(
                        name = filter.name.trim(),
                        genre = filter.genre,
                        language = filter.language,
                        countryCode = if (filter.tab == RadioTab.NEAR_YOU) nearCountryCode else filter.countryCode,
                    )
                radioBrowser.cached(query)?.let {
                    emit(RadioStations.Loaded(it))
                    return@transformLatest
                }
                emit(RadioStations.Loading)
                if (query.name.isNotEmpty()) delay(TYPING_PAUSE_MS)
                emit(
                    radioBrowser
                        .stations(query)
                        .onFailure { reportException(it) }
                        .fold<RadioStations, _>({ RadioStations.Loaded(it) }, { RadioStations.Failed }),
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RadioStations.Loading)

    init {
        viewModelScope.launch {
            val tab = if (context.keptStations.first().isEmpty()) RadioTab.NEAR_YOU else RadioTab.MINE
            _filter.update { if (it.tab == null) it.copy(tab = tab) else it }
        }
    }

    fun retry() {
        attempt.value++
    }

    fun setTab(tab: RadioTab) =
        _filter.update { if (tab == RadioTab.MINE) RadioFilter(tab) else it.copy(tab = tab, countryCode = null) }

    /** My stations are few enough to see at once, so a name typed there is looked for in the world. */
    fun setName(name: String) =
        _filter.update {
            it.copy(name = name, tab = if (it.tab == RadioTab.MINE && name.isNotBlank()) RadioTab.WORLD else it.tab)
        }

    fun setGenre(genre: String?) = _filter.update { it.copy(genre = genre) }

    fun setLanguage(language: String?) = _filter.update { it.copy(language = language) }

    fun setCountry(countryCode: String?) = _filter.update { it.copy(tab = RadioTab.WORLD, countryCode = countryCode) }

    private companion object {
        const val TYPING_PAUSE_MS = 350L
    }
}
