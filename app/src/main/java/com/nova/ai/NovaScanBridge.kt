
package com.nova.ai

object NovaScanBridge {

    var onResult: ((String) -> Unit)? = null

    fun deliver(text: String) {
        onResult?.invoke(text)
    }
}
