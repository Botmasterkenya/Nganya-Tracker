package com.nganya.passenger.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.bottomsheet.BottomSheetDialog
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.Marker
import com.nganya.passenger.R
import com.nganya.passenger.databinding.ActivityMainBinding
import com.nganya.passenger.model.Vehicle
import com.nganya.passenger.repository.VehicleRepository

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var mapLibreMap: MapLibreMap
    private val repo = VehicleRepository()

    private val markerMap = mutableMapOf<String, Marker>()       // vehicleId -> Marker
    private val vehicleByMarkerId = mutableMapOf<Long, Vehicle>() // markerId  -> Vehicle
    private var allVehicles = listOf<Vehicle>()

    // ── Replace this with your MapTiler API key ────────────────────────────────
    private val MAPTILER_KEY = "YOUR_MAPTILER_API_KEY"
    private val MAP_STYLE_URL = "https://api.maptiler.com/maps/streets/style.json?key=$MAPTILER_KEY"

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Must initialise MapLibre before setContentView
        MapLibre.getInstance(this)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.map.onCreate(savedInstanceState)
        binding.map.getMapAsync { map ->
            mapLibreMap = map

            map.setStyle(Style.Builder().fromUri(MAP_STYLE_URL)) {
                // Centre on Nairobi CBD
                map.cameraPosition = CameraPosition.Builder()
                    .target(LatLng(-1.2921, 36.8219))
                    .zoom(12.0)
                    .build()

                requestLocationPermission()
                startListeningToVehicles()
            }

            // Tap a pin → show nganya details bottom sheet
            map.setOnMarkerClickListener { marker ->
                val vehicle = vehicleByMarkerId[marker.id]
                if (vehicle != null) showNganyaBottomSheet(vehicle)
                true
            }
        }

        setupSearch()
    }

    private fun startListeningToVehicles() {
        binding.tvStatus.visibility = View.VISIBLE
        binding.tvStatus.text = "Connecting..."

        repo.startListening { vehicles ->
            allVehicles = vehicles
            runOnUiThread {
                updateMapPins(vehicles)
                binding.tvStatus.text = if (vehicles.isEmpty())
                    "No nganyas online right now"
                else
                    "${vehicles.size} nganya${if (vehicles.size == 1) "" else "s"} online"
            }
        }
    }

    private fun updateMapPins(vehicles: List<Vehicle>) {
        val incoming = vehicles.associateBy { it.id }

        // Remove pins for vehicles that went offline
        val toRemove = markerMap.keys.filter { it !in incoming }
        toRemove.forEach { id ->
            val marker = markerMap[id]
            vehicleByMarkerId.remove(marker?.id)
            marker?.remove()
            markerMap.remove(id)
        }

        // Add or move pins for active vehicles
        vehicles.forEach { vehicle ->
            val position = LatLng(vehicle.lat, vehicle.lng)
            val existing = markerMap[vehicle.id]

            if (existing != null) {
                existing.position = position
                vehicleByMarkerId[existing.id] = vehicle
            } else {
                val marker = mapLibreMap.addMarker(
                    MarkerOptions()
                        .position(position)
                        .title(vehicle.name)
                )
                markerMap[vehicle.id] = marker
                vehicleByMarkerId[marker.id] = vehicle
            }
        }
    }

    // ── Bottom sheet shown when passenger taps a pin ──────────────────────────

    private fun showNganyaBottomSheet(vehicle: Vehicle) {
        val dialog = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.bottom_sheet_nganya, null)

        view.findViewById<TextView>(R.id.tv_nganya_name).text = vehicle.name
        view.findViewById<TextView>(R.id.tv_last_seen).text = "Location updated just now"

        view.findViewById<android.widget.Button>(R.id.btn_share).setOnClickListener {
            val mapsUrl = "https://maps.google.com/?q=${vehicle.lat},${vehicle.lng}"
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "Find ${vehicle.name} here: $mapsUrl")
            }
            startActivity(Intent.createChooser(shareIntent, "Share nganya location"))
            dialog.dismiss()
        }

        dialog.setContentView(view)
        dialog.show()
    }

    // ── Search ────────────────────────────────────────────────────────────────

    private fun setupSearch() {
        binding.btnSearch.setOnClickListener {
            val query = binding.etSearch.text.toString().trim().lowercase()
            if (query.isEmpty()) {
                updateMapPins(allVehicles)
                return@setOnClickListener
            }
            val filtered = allVehicles.filter { it.name.lowercase().contains(query) }
            if (filtered.isEmpty()) {
                Toast.makeText(this, "No nganya found matching \"$query\"", Toast.LENGTH_SHORT).show()
            } else {
                updateMapPins(filtered)
                val first = filtered.first()
                mapLibreMap.cameraPosition = CameraPosition.Builder()
                    .target(LatLng(first.lat, first.lng))
                    .zoom(15.0)
                    .build()
            }
        }

        binding.btnClear.setOnClickListener {
            binding.etSearch.setText("")
            updateMapPins(allVehicles)
        }
    }

    // ── Location permission ───────────────────────────────────────────────────

    private fun requestLocationPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) {
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    // ── MapLibre lifecycle — required ─────────────────────────────────────────

    override fun onStart()    { super.onStart();    binding.map.onStart() }
    override fun onResume()   { super.onResume();   binding.map.onResume() }
    override fun onPause()    { super.onPause();    binding.map.onPause() }
    override fun onStop()     { super.onStop();     binding.map.onStop() }
    override fun onLowMemory(){ super.onLowMemory();binding.map.onLowMemory() }

    override fun onDestroy() {
        super.onDestroy()
        repo.stopListening()
        binding.map.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        binding.map.onSaveInstanceState(outState)
    }
}
