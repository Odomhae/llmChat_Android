package com.odom.llmchat.model

sealed class AvatarState {
    object Idle : AvatarState()
    object Listening : AvatarState()
    object Thinking : AvatarState()
    data class Speaking(val mouthOpenFraction: Float) : AvatarState()
}

