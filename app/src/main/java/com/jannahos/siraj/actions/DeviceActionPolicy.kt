package com.jannahos.siraj.actions

/**
 * The policy layer is evaluated before any Android API is called.
 * All state-changing actions require a separate, explicit user confirmation.
 * Missing OS capabilities block execution; an AI model cannot grant them.
 */
object DeviceActionPolicy {
    fun evaluate(
        action: SirajDeviceAction,
        capabilities: DeviceCapabilities,
        userConfirmed: Boolean,
        nowMillis: Long
    ): ActionDecision {
        val capabilityFailure = when (action) {
            is SirajDeviceAction.ScheduleReminder -> when {
                action.title.isBlank() -> "A reminder needs a title."
                action.triggerAtMillis <= nowMillis -> "The reminder time must be in the future."
                !capabilities.notificationsAllowed -> "Notification permission is required."
                !capabilities.exactAlarmsAllowed -> "Exact-alarm access is required for this reminder."
                else -> null
            }

            is SirajDeviceAction.SetDoNotDisturb ->
                if (!capabilities.notificationPolicyAccess) {
                    "Do Not Disturb access must be granted in Android settings."
                } else null

            is SirajDeviceAction.SetSalahShield ->
                if (action.enabled && !capabilities.notificationListenerEnabled) {
                    "Allow SIRAJ notification access in Android settings so Salah Shield can hold notifications during prayer."
                } else null

            is SirajDeviceAction.StartPrayNow -> when {
                action.minutes !in 5..120 -> "Prayer time must be between 5 and 120 minutes."
                !capabilities.notificationListenerEnabled ->
                    "Allow SIRAJ notification access in Android settings so notifications can be held while you pray."
                else -> null
            }
        }

        if (capabilityFailure != null) return ActionDecision.Blocked(capabilityFailure)
        return if (userConfirmed) ActionDecision.Allowed else ActionDecision.NeedsConfirmation
    }
}
