/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pokerlanka.mixora.utils.ChartsCache
import com.pokerlanka.mixora.utils.MoodAndGenresCache
import com.pokerlanka.mixora.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Loads the slow pages behind the Explore cards ahead of time, so they open at once. */
@HiltViewModel
class ExploreViewModel
@Inject
constructor(
    chartsCache: ChartsCache,
    moodAndGenresCache: MoodAndGenresCache,
) : ViewModel() {
    init {
        viewModelScope.launch { moodAndGenresCache.load().onFailure(::reportException) }
        viewModelScope.launch { chartsCache.charts().onFailure(::reportException) }
    }
}
