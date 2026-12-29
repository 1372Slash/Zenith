package com.etrisad.zenith.service

import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ShieldEntity

object ShieldLaunchPolicy {
    fun shouldBypassLaunchOverlay(
        shield: ShieldEntity,
        totalUsageMillis: Long,
        isMindfulGateway: Boolean = false
    ): Boolean {
        if (isMindfulGateway) return false
        if (shield.type != FocusType.SHIELD) return false
        if (shield.isSessionPromptEnabled) return false
        val limitMillis = shield.timeLimitMinutes * 60_000L
        return limitMillis > 0L && totalUsageMillis < limitMillis
    }

    fun isShieldBlockingNow(
        shield: ShieldEntity,
        totalUsageMillis: Long
    ): Boolean {
        if (shield.type != FocusType.SHIELD) return false
        if (shield.isSessionPromptEnabled) return true
        val limitMillis = shield.timeLimitMinutes * 60_000L
        return limitMillis <= 0L || totalUsageMillis >= limitMillis
    }
}
