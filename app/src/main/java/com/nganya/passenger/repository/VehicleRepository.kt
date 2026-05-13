package com.nganya.passenger.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.nganya.passenger.model.Vehicle

class VehicleRepository {

    private val db = FirebaseFirestore.getInstance()
    private var listener: ListenerRegistration? = null

    fun startListening(onUpdate: (List<Vehicle>) -> Unit) {
        listener = db.collection("vehicles")
            .whereEqualTo("isActive", true)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val vehicles = snapshot.documents.mapNotNull { doc ->
                    val name = doc.getString("name") ?: return@mapNotNull null
                    val lat  = doc.getDouble("lat")  ?: return@mapNotNull null
                    val lng  = doc.getDouble("lng")  ?: return@mapNotNull null
                    Vehicle(id = doc.id, name = name, lat = lat, lng = lng, isActive = true)
                }
                onUpdate(vehicles)
            }
    }

    fun stopListening() {
        listener?.remove()
        listener = null
    }
}
