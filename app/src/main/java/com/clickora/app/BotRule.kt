package com.clickora.app

/**
 * A locally configured automation rule. This is configuration only;
 * Telegram execution is provided by the TDLib integration layer.
 */
data class BotRule(
    val id: String,
    val botUsername: String,
    val chatId: Long? = null,
    val messageText: String,
    val callbackButtonText: String,
    val enabled: Boolean = true,
    val exactMessageMatch: Boolean = true,
    val exactButtonMatch: Boolean = true,
    val checkIntervalSeconds: Int = 3,
    val requireConfirmation: Boolean = false
) {
    init {
        require(botUsername.matches(Regex("@?[A-Za-z0-9_]{5,32}"))) {
            "Enter a Telegram bot username"
        }
        require(checkIntervalSeconds in 2..300) {
            "Check interval must be between 2 and 300 seconds"
        }
    }
}
