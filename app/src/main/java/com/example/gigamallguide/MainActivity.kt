package com.example.gigamallguide

import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.ImageButton
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.gigamallguide.data.MockMallRepository
import com.example.gigamallguide.ui.map.MallMapView

class MainActivity : AppCompatActivity() {

    private lateinit var mallMapView: MallMapView
    private lateinit var tvCurrentFloor: TextView
    private lateinit var spinnerFloor: Spinner
    private lateinit var btnFloorDown: ImageButton
    private lateinit var btnFloorUp: ImageButton

    private val floors = MockMallRepository.FLOORS
    private var currentFloorIndex = MockMallRepository.DEFAULT_FLOOR_INDEX

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        mallMapView = findViewById(R.id.mallMapView)
        tvCurrentFloor = findViewById(R.id.tvCurrentFloor)
        spinnerFloor = findViewById(R.id.spinnerFloor)
        btnFloorDown = findViewById(R.id.btnFloorDown)
        btnFloorUp = findViewById(R.id.btnFloorUp)

        setupFloorSwitcher()
        selectFloor(currentFloorIndex, animate = false)
    }

    private fun setupFloorSwitcher() {
        val adapter = ArrayAdapter(this, R.layout.item_floor_spinner, floors)
        adapter.setDropDownViewResource(R.layout.item_floor_spinner)
        spinnerFloor.adapter = adapter
        spinnerFloor.setSelection(currentFloorIndex, false)

        spinnerFloor.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (position != currentFloorIndex) {
                    selectFloor(position, animate = true)
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        btnFloorDown.setOnClickListener {
            selectFloor(currentFloorIndex - 1, animate = true)
        }

        btnFloorUp.setOnClickListener {
            selectFloor(currentFloorIndex + 1, animate = true)
        }
    }

    private fun selectFloor(newIndex: Int, animate: Boolean) {
        val targetIndex = newIndex.coerceIn(0, floors.lastIndex)
        if (animate && targetIndex == currentFloorIndex) return

        currentFloorIndex = targetIndex
        if (spinnerFloor.selectedItemPosition != currentFloorIndex) {
            spinnerFloor.setSelection(currentFloorIndex)
        }

        updateArrowButtons()
        val floor = floors[currentFloorIndex]

        if (animate) {
            animateFloorTransition(floor)
        } else {
            tvCurrentFloor.text = floor
            mallMapView.setBooths(MockMallRepository.getPlaceholderBooths(floor))
        }
    }

    private fun updateArrowButtons() {
        val canGoDown = currentFloorIndex > 0
        val canGoUp = currentFloorIndex < floors.lastIndex

        btnFloorDown.isEnabled = canGoDown
        btnFloorDown.alpha = if (canGoDown) 1f else 0.35f

        btnFloorUp.isEnabled = canGoUp
        btnFloorUp.alpha = if (canGoUp) 1f else 0.35f
    }

    // Fade out the current floor, swap booths/label, then fade back in.
    private fun animateFloorTransition(floor: String) {
        mallMapView.animate().cancel()
        tvCurrentFloor.animate().cancel()

        tvCurrentFloor.animate()
            .alpha(0f)
            .setDuration(FADE_OUT_MS)
            .withEndAction {
                tvCurrentFloor.text = floor
                tvCurrentFloor.animate().alpha(1f).setDuration(FADE_IN_MS).start()
            }
            .start()

        mallMapView.animate()
            .alpha(0f)
            .setDuration(FADE_OUT_MS)
            .withEndAction {
                mallMapView.setBooths(MockMallRepository.getPlaceholderBooths(floor))
                mallMapView.animate().alpha(1f).setDuration(FADE_IN_MS).start()
            }
            .start()
    }

    companion object {
        private const val FADE_OUT_MS = 120L
        private const val FADE_IN_MS = 160L
    }
}
