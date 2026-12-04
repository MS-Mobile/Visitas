package com.msmobile.visitas.routing

import com.msmobile.visitas.util.DispatcherProvider
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Orders visits into a walking route entirely on the device. Householder coordinates are personal
 * data of people who never agreed to share them, so they must not be sent to a routing service;
 * the map draws straight segments between the ordered stops instead of a road-following line.
 */
@Singleton
class RouteOptimizer @Inject constructor(
    private val dispatcherProvider: DispatcherProvider
) {
    suspend fun optimizeVisitRoute(
        currentLocation: Pair<Double, Double>,
        visitLocations: List<Pair<Double, Double>>
    ): List<OptimizedVisit> = withContext(dispatcherProvider.io) {
        orderByNearestNeighbor(currentLocation, visitLocations)
    }

    private fun orderByNearestNeighbor(
        startLocation: Pair<Double, Double>,
        visitLocations: List<Pair<Double, Double>>
    ): List<OptimizedVisit> {
        val unvisited = visitLocations.mapIndexed { index, location -> index to location }.toMutableList()
        val orderedVisits = mutableListOf<OptimizedVisit>()
        var currentPosition = startLocation

        while (unvisited.isNotEmpty()) {
            val closest = unvisited.minBy { (_, location) -> distanceInKm(currentPosition, location) }
            unvisited.remove(closest)
            val (originalIndex, location) = closest
            orderedVisits.add(
                OptimizedVisit(
                    originalIndex = originalIndex,
                    optimizedOrder = orderedVisits.size,
                    latitude = location.first,
                    longitude = location.second
                )
            )
            currentPosition = location
        }

        return orderedVisits
    }

    // Haversine distance
    private fun distanceInKm(point1: Pair<Double, Double>, point2: Pair<Double, Double>): Double {
        val (lat1, lon1) = point1
        val (lat2, lon2) = point2
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
        return EARTH_RADIUS_KM * 2 * atan2(sqrt(a), sqrt(1 - a))
    }

    data class OptimizedVisit(
        val originalIndex: Int,
        val optimizedOrder: Int,
        val latitude: Double,
        val longitude: Double
    )

    private companion object {
        const val EARTH_RADIUS_KM = 6371.0
    }
}
