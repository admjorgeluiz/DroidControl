package com.jorgenascimento.droidcontrol

object Constants {
    const val NOTIFICATION_CHANNEL_ID = "ForegroundServiceChannel"
    const val NOTIFICATION_ID = 1

    // Ações para controlar o ciclo de vida do serviço
    const val ACTION_START_SERVICE = "ACTION_START_SERVICE"
    const val ACTION_STOP_SERVICE = "ACTION_STOP_SERVICE"

    // Ações para controlar o loop de supressão
    const val ACTION_START_SUPPRESSION = "ACTION_START_SUPPRESSION"
    const val ACTION_STOP_SUPPRESSION = "ACTION_STOP_SUPPRESSION"
}