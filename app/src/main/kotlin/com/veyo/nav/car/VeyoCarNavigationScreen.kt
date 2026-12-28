package com.veyo.nav.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarText
import androidx.car.app.model.DateTimeWithZone
import androidx.car.app.model.Distance
import androidx.car.app.model.Template
import androidx.car.app.navigation.NavigationManager
import androidx.car.app.navigation.model.Maneuver
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.navigation.model.RoutingInfo
import androidx.car.app.navigation.model.Step
import androidx.car.app.navigation.model.TravelEstimate
import androidx.car.app.navigation.model.Trip
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.domain.model.RouteBarPresentationPolicy
import com.veyo.nav.state.NavigationController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.TimeZone

class VeyoCarNavigationScreen(
    carContext: CarContext,
    private val controller: NavigationController,
) : Screen(carContext), DefaultLifecycleObserver {

    private var scope: CoroutineScope? = null
    private var collectJob: Job? = null
    private var navStartedSent = false
    private val navManager = carContext.getCarService(NavigationManager::class.java)

    init {
        lifecycle.addObserver(this)
    }

    override fun onStart(owner: LifecycleOwner) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope = s
        collectJob = s.launch {
            controller.uiState.collect { ui ->
                val isNav = ui.activeRoute != null && ui.isActivelyNavigating
                if (isNav && !navStartedSent) {
                    runCatching { navManager.navigationStarted() }
                    navStartedSent = true
                } else if (!isNav && navStartedSent) {
                    runCatching { navManager.navigationEnded() }
                    navStartedSent = false
                }
                if (isNav) {
                    runCatching { navManager.updateTrip(buildTrip(ui)) }
                }
                invalidate()
            }
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        collectJob?.cancel()
        collectJob = null
        scope?.cancel()
        scope = null
    }

    override fun onGetTemplate(): Template {
        val ui = controller.uiState.value
        val activeRoute = ui.activeRoute
        val actionStripBuilder = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("Places")
                    .setOnClickListener { screenManager.push(VeyoCarPlacesScreen(carContext, controller)) }
                    .build(),
            )

        if (activeRoute != null && ui.isActivelyNavigating) {
            actionStripBuilder.addAction(
                Action.Builder()
                    .setTitle("Stop")
                    .setBackgroundColor(CarColor.RED)
                    .setOnClickListener { controller.stopLiveNavigation() }
                    .build(),
            )
            val instruction = ui.activeInstruction
            val maneuverType = mapManeuverType(instruction?.maneuver ?: ManeuverType.STRAIGHT)
            val stepText = instruction?.displayText ?: ui.destinationLabel ?: "Continue"
            val stepDistM = (instruction?.distanceToManeuverMeters ?: 0.0).coerceAtLeast(0.0)
            val step = Step.Builder(stepText)
                .setManeuver(Maneuver.Builder(maneuverType).build())
                .setCue(RouteBarPresentationPolicy.formatTurnDistance(stepDistM))
                .build()
            val routingInfo = RoutingInfo.Builder()
                .setCurrentStep(step, toCarDistance(stepDistM))
                .build()

            return NavigationTemplate.Builder()
                .setNavigationInfo(routingInfo)
                .setDestinationTravelEstimate(buildTravelEstimate(ui.remainingDistanceMeters, activeRoute.totalDistanceMeters, activeRoute.estimatedDurationSeconds))
                .setActionStrip(actionStripBuilder.build())
                .build()
        }

        if (activeRoute != null) {
            actionStripBuilder.addAction(
                Action.Builder()
                    .setTitle("Start")
                    .setBackgroundColor(CarColor.GREEN)
                    .setOnClickListener { controller.startLiveNavigation() }
                    .build(),
            )
        }

        return NavigationTemplate.Builder()
            .setActionStrip(actionStripBuilder.build())
            .build()
    }

    private fun buildTrip(ui: com.veyo.nav.state.NavigationUiState): Trip {
        val route = ui.activeRoute ?: return Trip.Builder().build()
        val instr = ui.activeInstruction
        val step = Step.Builder(instr?.displayText ?: "Continue")
            .setManeuver(Maneuver.Builder(mapManeuverType(instr?.maneuver ?: ManeuverType.STRAIGHT)).build())
            .build()
        val est = buildTravelEstimate(
            remainingMeters = ui.remainingDistanceMeters,
            totalMeters = route.totalDistanceMeters,
            totalDurationSec = route.estimatedDurationSeconds,
        )
        return Trip.Builder()
            .addStep(step, est)
            .setCurrentRoad(ui.destinationLabel ?: "Route")
            .build()
    }

    private fun buildTravelEstimate(
        remainingMeters: Double,
        totalMeters: Double,
        totalDurationSec: Long,
    ): TravelEstimate {
        val remM = remainingMeters.coerceAtLeast(0.0)
        val remSec = if (totalMeters > 1.0) {
            (totalDurationSec * (remM / totalMeters).coerceIn(0.0, 1.0)).toLong().coerceAtLeast(60L)
        } else {
            totalDurationSec.coerceAtLeast(60L)
        }
        val arrivalEpochMs = System.currentTimeMillis() + remSec * 1_000L
        val tz = TimeZone.getDefault()
        return TravelEstimate.Builder(
            toCarDistance(remM),
            DateTimeWithZone.create(arrivalEpochMs, tz),
        )
            .setRemainingTimeSeconds(remSec)
            .setRemainingTimeColor(CarColor.GREEN)
            .build()
    }

    private fun toCarDistance(meters: Double): Distance =
        if (meters >= 1_000.0) {
            Distance.create(meters / 1_000.0, Distance.UNIT_KILOMETERS_P1)
        } else {
            Distance.create(meters, Distance.UNIT_METERS)
        }

    private fun mapManeuverType(type: ManeuverType): Int = when (type) {
        ManeuverType.DEPART -> Maneuver.TYPE_DEPART
        ManeuverType.STRAIGHT -> Maneuver.TYPE_STRAIGHT
        ManeuverType.KEEP_LEFT -> Maneuver.TYPE_KEEP_LEFT
        ManeuverType.KEEP_RIGHT -> Maneuver.TYPE_KEEP_RIGHT
        ManeuverType.SLIGHT_LEFT -> Maneuver.TYPE_TURN_SLIGHT_LEFT
        ManeuverType.SLIGHT_RIGHT -> Maneuver.TYPE_TURN_SLIGHT_RIGHT
        ManeuverType.LEFT -> Maneuver.TYPE_TURN_NORMAL_LEFT
        ManeuverType.RIGHT -> Maneuver.TYPE_TURN_NORMAL_RIGHT
        ManeuverType.SHARP_LEFT -> Maneuver.TYPE_TURN_SHARP_LEFT
        ManeuverType.SHARP_RIGHT -> Maneuver.TYPE_TURN_SHARP_RIGHT
        ManeuverType.UTURN -> Maneuver.TYPE_U_TURN_LEFT
        ManeuverType.ROUNDABOUT_ENTER -> Maneuver.TYPE_ROUNDABOUT_ENTER_CCW
        ManeuverType.ROUNDABOUT_EXIT -> Maneuver.TYPE_ROUNDABOUT_EXIT_CCW
        ManeuverType.FERRY_BOARD -> Maneuver.TYPE_FERRY_BOAT
        ManeuverType.FERRY_EXIT -> Maneuver.TYPE_FERRY_BOAT
        ManeuverType.MERGE -> Maneuver.TYPE_MERGE_SIDE_UNSPECIFIED
        ManeuverType.ARRIVE -> Maneuver.TYPE_DESTINATION
    }
}
