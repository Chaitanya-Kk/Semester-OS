package com.semesteros.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Xml
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

object StudyDocuments {
    private const val MAX_BYTES = 80L * 1024 * 1024
    private const val MAX_PAGES = 300
    private const val MAX_CHARS = 1_000_000
    data class Result(val markdown: String, val warnings: List<String>)

    fun copyBounded(stream: InputStream, file: File, max: Long = MAX_BYTES) {
        stream.use { input -> file.outputStream().use { out ->
            val buffer = ByteArray(256 * 1024); var total = 0L
            while (true) { val n = input.read(buffer); if (n < 0) break; total += n; require(total <= max) { "File exceeds the import limit" }; out.write(buffer,0,n) }
        } }
    }

    fun convert(context: Context, name: String, input: InputStream): Result {
        val ext = name.substringAfterLast('.', "").lowercase()
        val file = File.createTempFile("study_", ".$ext", context.cacheDir)
        try {
            copyBounded(input,file)
            val result = when (ext) {
                "pdf" -> pdf(context,file)
                "docx","pptx" -> office(file,ext)
                "md","markdown" -> Result(file.readText().take(MAX_CHARS), if(file.length()>MAX_CHARS) listOf("Large file; text may have been truncated.") else emptyList())
                "txt","csv","log" -> Result("# ${name.substringBeforeLast('.')}\n\n"+file.readText().take(MAX_CHARS), if(file.length()>MAX_CHARS) listOf("Large file; text may have been truncated.") else emptyList())
                else -> error("Supported formats: PDF, DOCX, PPTX, Markdown, TXT and CSV.")
            }
            require(result.markdown.isNotBlank()) { "No readable text found." }
            return result
        } finally { file.delete() }
    }

    private fun pdf(context:Context,file:File):Result {
        PDFBoxResourceLoader.init(context)
        val warnings = mutableListOf<String>()
        val texts = mutableListOf<String>()
        var total = 0
        PDDocument.load(file).use { doc ->
            total=doc.numberOfPages
            val stripper=PDFTextStripper().apply { sortByPosition=true }
            for (page in 1..minOf(total,MAX_PAGES)) {
                stripper.startPage=page; stripper.endPage=page
                texts.add(stripper.getText(doc).trim())
            }
        }
        if(total>MAX_PAGES) warnings.add("Only the first $MAX_PAGES of $total pages were imported.")
        val candidates=texts.indices.filter { texts[it].count(Char::isLetterOrDigit)<25 }
        if (candidates.isNotEmpty()) {
            val recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            try {
                ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                    PdfRenderer(fd).use { renderer ->
                        for (index in candidates.take(50)) {
                            if(index>=renderer.pageCount) continue
                            renderer.openPage(index).use { page ->
                                val scale=minOf(2.0, 1800.0/maxOf(page.width,page.height))
                                val bitmap=Bitmap.createBitmap(maxOf(1,(page.width*scale).toInt()),maxOf(1,(page.height*scale).toInt()),Bitmap.Config.ARGB_8888)
                                try {
                                    bitmap.eraseColor(Color.WHITE); page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    val recognized=Tasks.await(recognizer.process(InputImage.fromBitmap(bitmap,0)),35,TimeUnit.SECONDS).text.trim()
                                    if(recognized.length>texts[index].length) texts[index]=recognized
                                } catch (_:Exception) { warnings.add("OCR failed on page ${index+1}.") } finally { bitmap.recycle() }
                            }
                        }
                    }
                }
            } catch (_:Exception) { warnings.add("Scanned-page OCR unavailable for this PDF.") } finally { recognizer.close() }
            warnings.add("Low-text pages were considered for Latin-script OCR; verify equations and diagrams. OCR limit: 50 pages per import.")
            if(candidates.size>50) warnings.add("Some scanned pages exceeded the OCR limit.")
            if(candidates.any { texts[it].count(Char::isLetterOrDigit)<25 }) warnings.add("Some pages still have little or no extracted text.")
        }
        require(texts.any { it.isNotBlank() }) { "No readable text found; try a clearer PDF or text export." }
        val markdown=texts.mapIndexed { i,text -> "## Page ${i+1}\n\n${text.ifBlank { "[No extractable text]" }}" }.joinToString("\n\n---\n\n")
        if(markdown.length>MAX_CHARS) warnings.add("Text truncated at one million characters.")
        warnings.add("Text extraction is approximate; inspect original tables, equations, and diagrams.")
        return Result(markdown.take(MAX_CHARS),warnings)
    }

    private fun office(file:File,ext:String):Result {
        val output=StringBuilder()
        ZipFile(file).use { zip ->
            val entries=zip.entries().asSequence().filter { e -> if(ext=="docx") e.name=="word/document.xml" else Regex("ppt/slides/slide[0-9]+\\.xml").matches(e.name) }.sortedBy { Regex("[0-9]+").find(it.name)?.value?.toIntOrNull()?:0 }.take(300).toList()
            require(entries.isNotEmpty()) { "Office document has no readable content." }
            for ((i,entry) in entries.withIndex()) {
                require(entry.size in 0..20_000_000) { "Office XML part is too large." }
                if(ext=="pptx") output.append("## Slide ${i+1}\n\n")
                zip.getInputStream(entry).use { stream ->
                    val parser=Xml.newPullParser(); parser.setInput(stream,"UTF-8")
                    var event=parser.eventType; var inText=false
                    while(event!=XmlPullParser.END_DOCUMENT && output.length<MAX_CHARS) {
                        if(event==XmlPullParser.START_TAG && parser.name=="t") inText=true
                        if(event==XmlPullParser.TEXT && inText) output.append(parser.text)
                        if(event==XmlPullParser.END_TAG) { if(parser.name=="t") inText=false; if(parser.name=="p") output.append("\n") }
                        event=parser.next()
                    }
                }
                output.append("\n\n")
                if(output.length>=MAX_CHARS) break
            }
        }
        return Result(output.toString().take(MAX_CHARS),listOf("Office extraction retains text and slide boundaries, not layouts or diagrams."))
    }
}
