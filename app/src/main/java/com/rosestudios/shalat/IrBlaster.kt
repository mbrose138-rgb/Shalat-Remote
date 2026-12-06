package com.rosestudios.shalat

import android.content.Context
import android.hardware.ConsumerIrManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class IrStatus { READY, NO_EMITTER, NO_38KHZ }

/** Thin wrapper around the phone's IR LED. All transmits run on one background thread, in order. */
class IrBlaster(context: Context) {
    private val ir = context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager

    @OptIn(ExperimentalCoroutinesApi::class)
    private val irThread = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + irThread)

    val status: IrStatus = when {
        ir == null || !ir.hasIrEmitter() -> IrStatus.NO_EMITTER
        !supports38k(ir) -> IrStatus.NO_38KHZ
        else -> IrStatus.READY
    }

    private fun supports38k(ir: ConsumerIrManager): Boolean {
        val ranges = runCatching { ir.carrierFrequencies }.getOrNull() ?: return true
        if (ranges.isEmpty()) return true
        return ranges.any { SamsungIr.CARRIER_HZ in it.minFrequency..it.maxFrequency }
    }

    /** Fire-and-forget single press. */
    fun send(key: Key, frames: Int) {
        if (status == IrStatus.NO_EMITTER) return
        scope.launch { transmit(key, frames) }
    }

    /** Blocking transmit used by the hold-to-repeat loop, so repeats never pile up. */
    suspend fun sendAndWait(key: Key, frames: Int) = withContext(irThread) { transmit(key, frames) }

    private fun transmit(key: Key, frames: Int) {
        val mgr = ir ?: return
        runCatching { mgr.transmit(SamsungIr.CARRIER_HZ, SamsungIr.frames(key.code, frames)) }
    }
}
