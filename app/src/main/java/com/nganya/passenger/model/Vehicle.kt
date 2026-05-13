package com.nganya.passenger.model

data class Vehicle(
    val id: String = "",
    val name: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val isActive: Boolean = false
)
