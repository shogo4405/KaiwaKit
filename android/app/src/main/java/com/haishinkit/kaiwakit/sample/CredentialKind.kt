package com.haishinkit.kaiwakit.sample

import com.haishinkit.kaiwakit.conversation.ConversationProvider

internal enum class CredentialKind {
    API_KEY,
    CLIENT_SECRET,
    ;

    fun label(provider: ConversationProvider): Int =
        if (this == API_KEY) {
            R.string.api_key
        } else if (provider == ConversationProvider.OPENAI) {
            R.string.realtime_secret
        } else {
            R.string.ephemeral_token
        }
}
