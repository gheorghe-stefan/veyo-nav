package com.veyo.nav.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import com.veyo.nav.state.NavigationController

class VeyoCarPlacesScreen(
    carContext: CarContext,
    private val controller: NavigationController,
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val places = controller.uiState.value.savedPlaces
        val listBuilder = ItemList.Builder()
        if (places.isEmpty()) {
            listBuilder.setNoItemsMessage("No saved places yet — add places in Veyo on your phone.")
        } else {
            places.take(6).forEach { place ->
                val row = Row.Builder()
                    .setTitle(place.name)
                    .apply {
                        place.address?.takeIf { it.isNotBlank() }?.let { addText(it) }
                    }
                    .setOnClickListener {
                        controller.onSavedPlaceClicked(place, centerCamera = true)
                        controller.routeToPendingTap()
                        screenManager.pop()
                    }
                    .build()
                listBuilder.addItem(row)
            }
        }
        return ListTemplate.Builder()
            .setTitle("Saved Places")
            .setHeaderAction(Action.BACK)
            .setSingleList(listBuilder.build())
            .build()
    }
}
