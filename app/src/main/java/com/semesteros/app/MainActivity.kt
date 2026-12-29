package com.semesteros.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.view.WindowInsets
import android.provider.OpenableColumns
import android.util.AtomicFile
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var tutor: Tutor
    private val worker=Executors.newSingleThreadExecutor()
    private val store by lazy { AtomicFile(File(filesDir,"semester-state.json")) }
    private var pickerSubject=""
    private var pickerKind="notes"
    private var pendingExport:String?=null
    private var disposed=false
    companion object {const val DOCS=101; const val MODEL=102; const val BACKUP=103; const val EXPORT=104; const val STATE_LIMIT=35*1024*1024}

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        tutor=Tutor(this)
        web=WebView(this)
        web.settings.apply {javaScriptEnabled=true;domStorageEnabled=false;allowFileAccess=false;allowContentAccess=false;blockNetworkLoads=true;javaScriptCanOpenWindowsAutomatically=false;setSupportMultipleWindows(false)}
        web.webViewClient=object:WebViewClient(){
            override fun shouldOverrideUrlLoading(view:WebView?,request:WebResourceRequest?)=true
            override fun shouldInterceptRequest(view:WebView?,request:WebResourceRequest?):WebResourceResponse? {
                val target=request?.url?.toString().orEmpty()
                return if(target.startsWith("file:///android_asset/")) null else WebResourceResponse("text/plain","UTF-8",ByteArrayInputStream(byteArrayOf()))
            }
        }
        web.addJavascriptInterface(Bridge(),"Native")
        setContentView(web)
        if (Build.VERSION.SDK_INT >= 30) {
            web.setOnApplyWindowInsetsListener { view, insets ->
                val bars=insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                val ime=insets.getInsets(WindowInsets.Type.ime())
                view.setPadding(bars.left,bars.top,bars.right,maxOf(bars.bottom,ime.bottom))
                insets
            }
            web.requestApplyInsets()
        }
        web.loadUrl("file:///android_asset/index.html")
    }
    @Synchronized private fun loadState():String=try{store.openRead().bufferedReader().use{it.readText()}}catch(e:java.io.FileNotFoundException){if(store.baseFile.exists())throw e else ""}
    @Synchronized private fun saveState(value:String) {
        require(value.toByteArray(Charsets.UTF_8).size<=STATE_LIMIT) {"Study database is full; export a backup and remove unused documents."}
        JSONObject(value)
        val output=store.startWrite()
        try { output.write(value.toByteArray(Charsets.UTF_8));store.finishWrite(output) } catch(t:Throwable){store.failWrite(output);throw t}
    }
    private fun emit(type:String,data:JSONObject=JSONObject()) {
        val event=JSONObject().put("type",type).put("data",data)
        runOnUiThread{if(!disposed)web.evaluateJavascript("window.receiveNative(${JSONObject.quote(event.toString())})",null)}
    }
    private fun failure(message:String)=emit("error",JSONObject().put("message",message))
    private fun launchChooser(code:Int,type:String,allowMultiple:Boolean=false,types:Array<String>?=null){
        val intent=Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,allowMultiple)
        if(types!=null)intent.putExtra(Intent.EXTRA_MIME_TYPES,types)
        try {startActivityForResult(intent,code)}catch(t:Throwable){failure(t.message?:"Could not open file selector")}
    }
    private fun friendlyName(uri:Uri):String=contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())it.getString(0) else null}?:"Imported document"
    private fun readBounded(uri:Uri, max:Long):String {
        val file=File.createTempFile("read_",".tmp",cacheDir)
        try {StudyDocuments.copyBounded(contentResolver.openInputStream(uri)?:error("Cannot open file"),file,max);return file.readText()}finally{file.delete()}
    }
    inner class Bridge {
        @JavascriptInterface fun load():String=try{loadState()}catch(t:Throwable){JSONObject().put("loadError",t.message?:"Cannot read database").toString()}
        @JavascriptInterface fun save(value:String):String=try{saveState(value);""}catch(t:Throwable){t.message?:"Unable to save"}
        @JavascriptInterface fun status():String=JSONObject().put("localSupported",tutor.localSupported).put("modelReady",tutor.localSupported && tutor.modelFile.exists()).put("hasKey",tutor.hasKey()).toString()
        @JavascriptInterface fun importDocuments(subject:String,kind:String){runOnUiThread{pickerSubject=subject;pickerKind=kind;launchChooser(DOCS,"*/*",true)}}
        @JavascriptInterface fun importModel(){runOnUiThread{if(tutor.localSupported) launchChooser(MODEL,"*/*") else failure("Local inference is disabled in this core build")}}
        @JavascriptInterface fun importBackup(){runOnUiThread{launchChooser(BACKUP,"*/*")}}
        @JavascriptInterface fun setCloudKey(key:String){worker.execute{try{tutor.setKey(key);emit("status",JSONObject(status()))}catch(t:Throwable){failure(t.message?:"Couldn't save key")}}}
        @JavascriptInterface fun ask(id:String,mode:String,prompt:String,endpoint:String,model:String){
            worker.execute{try{
                require(prompt.length<=32000){"Prompt is too long"}
                val answer=when(mode){"local"->tutor.local(prompt);"cloud"->tutor.cloud(prompt,endpoint,model);else->error("Invalid provider")}
                emit("answer",JSONObject().put("id",id).put("answer",answer).put("mode",mode))
            }catch(t:Throwable){emit("answerError",JSONObject().put("id",id).put("message",t.message?:"Tutor unavailable"))}}
        }
        @JavascriptInterface fun exportFile(name:String,mime:String,value:String){runOnUiThread{
            if(pendingExport!=null){failure("Finish the previous export first");return@runOnUiThread}
            pendingExport=value
            try{startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(mime).putExtra(Intent.EXTRA_TITLE,name.take(120)),EXPORT)}catch(t:Throwable){pendingExport=null;failure(t.message?:"Unable to export")}
        }}
        @JavascriptInterface fun shareText(text:String){runOnUiThread{startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text.take(100000)),"Share study context"))}}
    }
    @Deprecated("Activity result API supported for this minimal Android shell")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
        super.onActivityResult(requestCode,resultCode,data)
        if(resultCode!=RESULT_OK||data==null){if(requestCode==EXPORT)pendingExport=null;return}
        when(requestCode){
            DOCS->{
                val uris=if(data.clipData!=null)(0 until data.clipData!!.itemCount).map{data.clipData!!.getItemAt(it).uri} else listOfNotNull(data.data)
                val subject=pickerSubject;val kind=pickerKind
                emit("busy",JSONObject().put("message","Converting documents; scanned PDFs can take several minutes…"))
                worker.execute{
                    val docs=JSONArray();val errors=JSONArray()
                    for(uri in uris.take(30))try{
                        val name=friendlyName(uri)
                        val result=StudyDocuments.convert(this,name,contentResolver.openInputStream(uri)?:error("Cannot open document"))
                        docs.put(JSONObject().put("title",name).put("markdown",result.markdown).put("warnings",JSONArray(result.warnings)).put("subject",subject).put("kind",kind))
                    }catch(t:Throwable){errors.put((runCatching{friendlyName(uri)}.getOrDefault("Document"))+": "+(t.message?:"Import failed"))}
                    if(uris.size>30)errors.put("Only 30 documents can be imported at a time.")
                    emit("documents",JSONObject().put("docs",docs).put("errors",errors))
                }
            }
            MODEL->{val uri=data.data?:return;emit("busy",JSONObject().put("message","Copying model to private storage…"));worker.execute{
                val tmp=File(filesDir,"study-model.importing")
                try{require(friendlyName(uri).lowercase().endsWith(".litertlm")){"Choose a .litertlm model file"};StudyDocuments.copyBounded(contentResolver.openInputStream(uri)?:error("Cannot open model"),tmp,6L*1024*1024*1024);require(tmp.length()>1_000_000){"Model appears incomplete"};tutor.reset();Files.move(tmp.toPath(),tutor.modelFile.toPath(),StandardCopyOption.REPLACE_EXISTING);emit("model",JSONObject().put("message","Model copied. Run a tutor message to test compatibility."))}catch(t:Throwable){failure(t.message?:"Model import failed")}finally{tmp.delete()}
            }}
            BACKUP->{val uri=data.data?:return;worker.execute{try{emit("backup",JSONObject().put("text",readBounded(uri,STATE_LIMIT.toLong())))}catch(t:Throwable){failure(t.message?:"Unable to read backup")}}}
            EXPORT->{val uri=data.data;val value=pendingExport;pendingExport=null;if(uri!=null&&value!=null)worker.execute{try{contentResolver.openOutputStream(uri,"wt")?.use{it.write(value.toByteArray(Charsets.UTF_8))}?:error("Cannot write file");emit("notice",JSONObject().put("message","Export saved"))}catch(t:Throwable){failure(t.message?:"Export failed")}}}
        }
    }
    override fun onDestroy(){disposed=true;worker.execute{runCatching{tutor.reset()}};worker.shutdown();web.removeJavascriptInterface("Native");web.destroy();super.onDestroy()}
}
