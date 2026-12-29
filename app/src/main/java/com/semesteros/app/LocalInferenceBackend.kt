package com.semesteros.app
import java.io.File

/** Stable boundary between the study app and swappable local inference engines. */
interface LocalInferenceBackend {
    val supported: Boolean
    fun generate(model: File, prompt: String): String
    fun close()
}
