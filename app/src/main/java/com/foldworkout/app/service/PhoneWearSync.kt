package com.foldworkout.app.service

import android.content.Context
import com.foldworkout.app.ui.viewmodel.ActiveSessionState
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object WearActionBus {
    private val _actions = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val actions: SharedFlow<String> = _actions.asSharedFlow()

    fun emit(action: String) {
        _actions.tryEmit(action)
    }
}

object PhoneWearSyncManager {
    const val PATH_CURRENT_STATE = "/workout/current_state"
    const val PATH_ACTION = "/workout/action"

    fun pushState(context: Context, session: ActiveSessionState) {
        val ex = session.currentExercise
        val req = PutDataMapRequest.create(PATH_CURRENT_STATE).apply {
            dataMap.putString("exerciseName", ex?.exerciseName ?: session.cardioPlan.machineName)
            dataMap.putString("roundLabel", "Circuit ${session.activeCircuit} • R${session.currentRound}/3")
            dataMap.putDouble("weightLbs", ex?.weightLbs ?: 0.0)
            dataMap.putInt("reps", ex?.reps ?: 0)
            dataMap.putBoolean("isTimeBased", ex?.isTimeBased ?: false)
            dataMap.putInt("durationSeconds", ex?.durationSeconds ?: 0)
            dataMap.putString("stage", session.stage.name)
            dataMap.putLong("updatedAt", System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()

        runCatching {
            Wearable.getDataClient(context.applicationContext).putDataItem(req)
        }
    }
}

class PhoneWearListenerService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path == PhoneWearSyncManager.PATH_ACTION) {
            val action = String(messageEvent.data, Charsets.UTF_8)
            WearActionBus.emit(action)
        }
    }
}
