package com.foldworkout.wear

import android.content.Context
import android.content.Intent
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class WearWorkoutState(
    val exerciseName: String = "Open FoldWorkout on Phone",
    val roundLabel: String = "Waiting for sync...",
    val weightLbs: Double = 0.0,
    val reps: Int = 0,
    val isTimeBased: Boolean = false,
    val durationSeconds: Int = 0,
    val stage: String = "STRENGTH",
    val cardioMachine: String = "",
    val cardioIsActive: Boolean = false,
    val cardioIsRunning: Boolean = false,
    val cardioIsCompleted: Boolean = false,
    val cardioPhase: String = "",
    val cardioLabel: String = "",
    val cardioRemainingSec: Int = 0,
    val cardioElapsedSec: Int = 0,
    val cardioCue: String = "",
    val isConnected: Boolean = false
)

object WearWorkoutStore {
    private val _state = MutableStateFlow(WearWorkoutState())
    val state: StateFlow<WearWorkoutState> = _state.asStateFlow()

    private val _shouldClose = MutableStateFlow(false)
    val shouldClose: StateFlow<Boolean> = _shouldClose.asStateFlow()

    @Volatile
    var lastPhoneContactAtMs: Long = System.currentTimeMillis()
        private set

    fun markActive() {
        lastPhoneContactAtMs = System.currentTimeMillis()
        _shouldClose.value = false
    }

    fun requestClose() {
        _shouldClose.value = true
    }

    fun updateFromDataMap(map: com.google.android.gms.wearable.DataMap) {
        lastPhoneContactAtMs = System.currentTimeMillis()
        _state.value = WearWorkoutState(
            exerciseName = map.getString("exerciseName") ?: "Workout",
            roundLabel = map.getString("roundLabel") ?: "",
            weightLbs = map.getDouble("weightLbs", 0.0),
            reps = map.getInt("reps", 0),
            isTimeBased = map.getBoolean("isTimeBased", false),
            durationSeconds = map.getInt("durationSeconds", 0),
            stage = map.getString("stage") ?: "STRENGTH",
            cardioMachine = map.getString("cardioMachine") ?: "",
            cardioIsActive = map.getBoolean("cardioIsActive", false),
            cardioIsRunning = map.getBoolean("cardioIsRunning", false),
            cardioIsCompleted = map.getBoolean("cardioIsCompleted", false),
            cardioPhase = map.getString("cardioPhase") ?: "",
            cardioLabel = map.getString("cardioLabel") ?: "",
            cardioRemainingSec = map.getInt("cardioRemainingSec", 0),
            cardioElapsedSec = map.getInt("cardioElapsedSec", 0),
            cardioCue = map.getString("cardioCue") ?: "",
            isConnected = true
        )
    }
}

object WearActionSender {
    private const val PATH_ACTION = "/workout/action"
    private const val PATH_CURRENT_STATE = "/workout/current_state"

    fun sendAction(context: Context, action: String) {
        val nodeClient = Wearable.getNodeClient(context)
        val msgClient = Wearable.getMessageClient(context)
        nodeClient.connectedNodes.addOnSuccessListener { nodes ->
            val bytes = action.toByteArray(Charsets.UTF_8)
            nodes.forEach { node ->
                msgClient.sendMessage(node.id, PATH_ACTION, bytes)
            }
        }
    }

    fun pullLatestState(context: Context) {
        Wearable.getDataClient(context).dataItems.addOnSuccessListener { items ->
            try {
                for (item in items) {
                    if (item.uri.path == PATH_CURRENT_STATE) {
                        val map = DataMapItem.fromDataItem(item).dataMap
                        WearWorkoutStore.updateFromDataMap(map)
                    }
                }
            } finally {
                items.release()
            }
        }
        sendAction(context, "REQUEST_SYNC")
    }
}

class WearDataListenerService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        when (messageEvent.path) {
            "/workout/open_watch" -> {
                WearWorkoutStore.markActive()
                val launchIntent = Intent(this, WearMainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                startActivity(launchIntent)
            }
            "/workout/close_watch" -> {
                WearWorkoutStore.requestClose()
            }
        }
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED &&
                event.dataItem.uri.path == "/workout/current_state"
            ) {
                val map = DataMapItem.fromDataItem(event.dataItem).dataMap
                WearWorkoutStore.updateFromDataMap(map)
            }
        }
    }
}
