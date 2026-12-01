package com.cablejudge.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cablejudge.app.battery.BatteryReader
import com.cablejudge.app.battery.BatteryStatus
import com.cablejudge.app.battery.ChargeStatus
import com.cablejudge.app.data.CableStore
import com.cablejudge.app.data.SavedCable
import com.cablejudge.app.judge.Grade
import com.cablejudge.app.judge.Judge
import com.cablejudge.app.judge.Sample
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** What the Test screen is showing. */
sealed interface TestState {
    data object Idle : TestState
    data class Running(val samples: List<Sample>, val secondsLeft: Int) : TestState
    data class Done(val watts: Double, val grade: Grade) : TestState
    data class Failed(val reason: String) : TestState
}

/**
 * Holds the app's state and survives screen rotation.
 * The UI only reads the StateFlows and calls the functions below.
 */
class CableJudgeViewModel(app: Application) : AndroidViewModel(app) {
    private val reader = BatteryReader(app)
    private val store = CableStore(app)

    private val _battery = MutableStateFlow(reader.read())
    val battery: StateFlow<BatteryStatus> = _battery.asStateFlow()

    private val _test = MutableStateFlow<TestState>(TestState.Idle)
    val test: StateFlow<TestState> = _test.asStateFlow()

    private val _cables = MutableStateFlow(store.load())
    val cables: StateFlow<List<SavedCable>> = _cables.asStateFlow()

    private var testJob: Job? = null

    init {
        // Live readout: refresh the battery once a second.
        viewModelScope.launch {
            while (isActive) {
                _battery.value = reader.read()
                delay(1000)
            }
        }
    }

    fun startTest() {
        if (testJob?.isActive == true) return
        testJob = viewModelScope.launch {
            val samples = mutableListOf<Sample>()
            for (i in 0 until Judge.TEST_SECONDS) {
                val b = reader.read()
                _battery.value = b
                when {
                    b.plug == null -> return@launch fail("Unplugged during the test. Plug in and try again.")
                    b.currentMa == null -> return@launch fail("This phone doesn't report charging current, so it can't judge cables. Sorry!")
                    b.status == ChargeStatus.FULL -> return@launch fail("Battery is full, so the phone isn't charging. Test again when it's below 75%.")
                    b.status == ChargeStatus.NOT_CHARGING -> return@launch fail("The phone has paused charging (battery protection / charge limit, or too hot). Turn that off or test at a lower battery level.")
                }
                // Plugged in but still discharging = the cable can't even keep up with the phone. Counts as 0 W.
                val ma = if (b.status == ChargeStatus.CHARGING) b.currentMa ?: 0 else 0
                samples += Sample(ma, b.voltageMv)
                _test.value = TestState.Running(samples.toList(), Judge.TEST_SECONDS - i - 1)
                delay(1000)
            }
            val watts = Judge.summarize(samples) ?: 0.0
            _test.value = TestState.Done(watts, Judge.grade(watts))
        }
    }

    private fun fail(reason: String) {
        _test.value = TestState.Failed(reason)
    }

    fun cancelTest() {
        testJob?.cancel()
        _test.value = TestState.Idle
    }

    /** Save the finished result. Re-using a name replaces that cable's old result (a re-test). */
    fun saveResult(name: String) {
        val done = _test.value as? TestState.Done ?: return
        val cleanName = name.trim().ifEmpty { "Unnamed cable" }
        val cable = SavedCable(
            id = System.currentTimeMillis(),
            name = cleanName,
            watts = done.watts,
            grade = done.grade,
            testedAt = System.currentTimeMillis(),
        )
        val updated = _cables.value.filterNot { it.name.equals(cleanName, ignoreCase = true) } + cable
        _cables.value = updated
        store.save(updated)
        _test.value = TestState.Idle
    }

    fun deleteCable(id: Long) {
        val updated = _cables.value.filterNot { it.id == id }
        _cables.value = updated
        store.save(updated)
    }
}
