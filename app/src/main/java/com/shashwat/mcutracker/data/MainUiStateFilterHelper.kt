package com.shashwat.mcutracker.data

import com.shashwat.mcutracker.ui.state.MainUiState

object MainUiStateFilterHelper {
    fun compute(state: MainUiState): List<Movie> = state.filteredMovies
}
