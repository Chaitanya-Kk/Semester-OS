package com.semesteros.app
import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import java.io.File

/** Experimental opt-in backend; never needed to compile or run the core app. */
fun createLocalInferenceBackend(context: Context): LocalInferenceBackend = object : LocalInferenceBackend {
    override val supported = true
    private var engine: Engine? = null
    override fun generate(model: File, prompt: String): String {
        if (engine == null) {
            val fresh = Engine(EngineConfig(modelPath = model.absolutePath, backend = Backend.CPU(), cacheDir = context.cacheDir.absolutePath))
            try { fresh.initialize(); engine = fresh } catch(t:Throwable) { runCatching { fresh.close() }; throw t }
        }
        return engine!!.createConversation().use { it.sendMessage(prompt).toString() }
    }
    override fun close() { engine?.close(); engine = null }
}
