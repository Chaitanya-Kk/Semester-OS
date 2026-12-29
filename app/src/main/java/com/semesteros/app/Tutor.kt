package com.semesteros.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class Tutor(private val context:Context) {
    private val localBackend = createLocalInferenceBackend(context)
    private val prefs=context.getSharedPreferences("tutor_secret",Context.MODE_PRIVATE)
    val modelFile=File(context.filesDir,"study-model.litertlm")
    val localSupported get() = localBackend.supported
    fun reset() = localBackend.close()
    fun local(prompt:String):String {
        require(localSupported) { "Local AI is not included in this core build. Export the prompt or enable the optional inference build later." }
        require(modelFile.exists()) { "Import a compatible .litertlm model in Settings first." }
        return localBackend.generate(modelFile,prompt)
    }
    private fun encryptionKey():SecretKey {
        val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing=ks.getKey("semesteros-cloud",null) as? SecretKey
        if(existing!=null)return existing
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder("semesteros-cloud",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    fun setKey(value:String) {
        if(value.isBlank()) {prefs.edit().remove("key").apply();return}
        val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply{init(Cipher.ENCRYPT_MODE,encryptionKey())}
        val bytes=cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        prefs.edit().putString("key", Base64.encodeToString(cipher.iv+bytes,Base64.NO_WRAP)).apply()
    }
    fun hasKey()=prefs.contains("key")
    private fun key():String {
        val all=Base64.decode(prefs.getString("key",null)?:error("Set your cloud API key in Settings."),Base64.NO_WRAP)
        require(all.size>12)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply{init(Cipher.DECRYPT_MODE,encryptionKey(),GCMParameterSpec(128,all.copyOfRange(0,12)))}
        return String(cipher.doFinal(all.copyOfRange(12,all.size)),Charsets.UTF_8)
    }
    fun cloud(prompt:String, endpoint:String, model:String):String {
        val url=URL(endpoint)
        require(url.protocol=="https" && url.host.isNotBlank() && url.userInfo==null) { "Enter a valid HTTPS chat-completions endpoint." }
        require(model.isNotBlank()) { "Set a cloud model identifier." }
        val body=JSONObject().put("model",model).put("messages",JSONArray().put(JSONObject().put("role","user").put("content",prompt))).toString()
        val connection=url.openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects=false;connection.connectTimeout=20000;connection.readTimeout=90000;connection.requestMethod="POST";connection.doOutput=true
            connection.setRequestProperty("Authorization","Bearer ${key()}");connection.setRequestProperty("Content-Type","application/json")
            connection.outputStream.use{it.write(body.toByteArray(Charsets.UTF_8))}
            val code=connection.responseCode
            require(code in 200..299){"Cloud provider returned HTTP $code. Check the model, key, endpoint or quota."}
            val json=JSONObject(connection.inputStream.bufferedReader().use{it.readText()})
            return json.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
        } finally{connection.disconnect()}
    }
}
