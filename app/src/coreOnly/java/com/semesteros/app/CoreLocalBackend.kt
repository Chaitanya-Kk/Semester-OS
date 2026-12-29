package com.semesteros.app
import android.content.Context
import java.io.File

@Suppress("UNUSED_PARAMETER")
fun createLocalInferenceBackend(context: Context): LocalInferenceBackend = object : LocalInferenceBackend {
    override val supported = false
    override fun generate(model: File, prompt: String): String = error("No local inference backend in the core build")
    override fun close() = Unit
}
