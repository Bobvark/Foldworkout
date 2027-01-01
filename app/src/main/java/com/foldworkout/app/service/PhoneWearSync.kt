package com.foldworkout.app.service

import android.content.Context
import com.foldworkout.app.domain.model.CardioInterval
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
    const val PATH_OPEN_WATCH = "/workout/open_watch"
    const val PATH_CLOSE_WATCH = "/workout/close_watch"

    fun openWatchApp(context: Context) {
        val appCtx = context.applicationContext
        val nodeClient = Wearable.getNodeClient(appCtx)
        val msgClient = Wearable.getMessageClient(appCtx)
        nodeClient.connectedNodes.addOnSuccessListener { nodes ->
            nodes.forEach { node ->
                msgClient.sendMessage(node.id, PATH_OPEN_WATCH, ByteArray(0))
            }
        }
    }

    fun closeWatchApp(context: Context) {
        val appCtx = context.applicationContext
        val nodeClient = Wearable.getNodeClient(appCtx)
        val msgClient = Wearable.getMessageClient(appCtx)
        nodeClient.connectedNodes.addOnSuccessListener { nodes ->
            nodes.forEach { node ->
                msgClient.sendMessage(node.id, PATH_CLOSE_WATCH, ByteArray(0))
            }
        }
    }

    fun pushState(
        context: Context,
        session: ActiveSessionState,
        cardioTimer: CardioTimerState = CardioTimerStateHolder.state.value
    ) {
        val ex = session.currentExercise
        val interval = cardioTimer.currentInterval ?: session.cardioPlan.intervals.firstOrNull()
        val remaining = if (cardioTimer.isActive) cardioTimer.remainingSeconds else (interval?.durationSeconds ?: 0)

        val req = PutDataMapRequest.create(PATH_CURRENT_STATE).apply {
            dataMap.putString("exerciseName", ex?.exerciseName ?: session.cardioPlan.machineName)
            dataMap.putString("roundLabel", "Circuit ${session.activeCircuit} • R${session.currentRound}/3")
            dataMap.putDouble("weightLbs", ex?.weightLbs ?: 0.0)
            dataMap.putInt("reps", ex?.reps ?: 0)
            dataMap.putBoolean("isTimeBased", ex?.isTimeBased ?: false)
            dataMap.putInt("durationSeconds", ex?.durationSeconds ?: 0)
            dataMap.putString("stage", session.stage.name)

            dataMap.putString("cardioMachine", session.cardioPlan.machineName)
            dataMap.putBoolean("cardioIsActive", cardioTimer.isActive)
            dataMap.putBoolean("cardioIsRunning", cardioTimer.isRunning)
            dataMap.putBoolean("cardioIsCompleted", cardioTimer.isCompleted)
            dataMap.putString("cardioPhase", interval?.phase?.badgeText ?: "")
            dataMap.putString("cardioLabel", interval?.label ?: "")
            dataMap.putInt("cardioRemainingSec", remaining)
            dataMap.putInt("cardioElapsedSec", cardioTimer.totalElapsedSeconds)
            dataMap.putString("cardioCue", buildCue(interval))
            dataMap.putLong("updatedAt", System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()

        runCatching {
            Wearable.getDataClient(context.applicationContext).putDataItem(req)
        }
    }

    fun pushCardioTick(context: Context, cardioTimer: CardioTimerState) {
        val interval = cardioTimer.currentInterval
        val req = PutDataMapRequest.create(PATH_CURRENT_STATE).apply {
            dataMap.putString("exerciseName", cardioTimer.machineName)
            dataMap.putString("roundLabel", "Cardio")
            dataMap.putString("stage", if (cardioTimer.isCompleted) "CARDIO_READY" else "CARDIO_ACTIVE")
            dataMap.putString("cardioMachine", cardioTimer.machineName)
            dataMap.putBoolean("cardioIsActive", cardioTimer.isActive)
            dataMap.putBoolean("cardioIsRunning", cardioTimer.isRunning)
            dataMap.putBoolean("cardioIsCompleted", cardioTimer.isCompleted)
            dataMap.putString("cardioPhase", interval?.phase?.badgeText ?: "")
            dataMap.putString("cardioLabel", interval?.label ?: "")
            dataMap.putInt("cardioRemainingSec", cardioTimer.remainingSeconds)
            dataMap.putInt("cardioElapsedSec", cardioTimer.totalElapsedSeconds)
            dataMap.putString("cardioCue", buildCue(interval))
            dataMap.putLong("updatedAt", System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()

        runCatching {
            Wearable.getDataClient(context.applicationContext).putDataItem(req)
        }
    }

    private fun buildCue(interval: CardioInterval?): String {
        if (interval == null) return ""
        return listOfNotNull(
            interval.speedCue.takeIf { it.isNotBlank() },
            interval.inclineCue.takeIf { it.isNotBlank() }?.let { "Inc $it" },
            interval.resistanceCue.takeIf { it.isNotBlank() }?.let { "Res $it" }
        ).joinToString(" • ")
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
