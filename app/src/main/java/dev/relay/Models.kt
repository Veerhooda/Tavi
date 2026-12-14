package dev.relay

import android.content.Context
import android.graphics.*
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.io.File
import java.util.concurrent.Executors

object Models{
    const val CHAT_FILE = "qwen3.5-4b.gguf"
    const val CHAT_NAME = "Qwen 3.5 4B"
    val worker=Executors.newSingleThreadExecutor()
    fun file(c:Context,name:String)=File(c.filesDir,name)
    private external fun cancel()
    fun interrupt(){runCatching{cancel()}}
    private external fun generate(path:ByteArray,input:ByteArray,limit:Int,grammar:ByteArray?):ByteArray?
    private external fun transcribe(path:ByteArray,samples:FloatArray):ByteArray?
    private fun path(c:Context,name:String):ByteArray{
        val f=file(c,name)
        require(f.isFile){"Install $name using scripts/install.sh"}
        System.loadLibrary("relay")
        return f.path.toByteArray()
    }
    fun complete(c:Context,prompt:String,grammar:String):String =
        generate(path(c,CHAT_FILE),prompt.toByteArray(),480,grammar.toByteArray())
            ?.decodeToString()?.trim()?.takeIf{it.isNotBlank()}
            ?:error("No valid generation. Shorten input or check the model.")
    internal fun hostTurn(path:String,prompt:String,grammar:String):String =
        requireNotNull(generate(path.toByteArray(),prompt.toByteArray(),480,grammar.toByteArray())).decodeToString()
    internal fun hostSpeech(path:String,pcm:FloatArray):String =
        requireNotNull(transcribe(path.toByteArray(),pcm)).decodeToString()
    internal fun smoke(c:Context)=generate(path(c,CHAT_FILE),"One, two,".toByteArray(),2,null)?.decodeToString()
    fun hear(c:Context,samples:FloatArray)=transcribe(path(c,"whisper-small.bin"),samples)?.decodeToString()?.trim()
        ?.takeIf{it.isNotBlank()}?:error("No speech recognized. Try again or type.")
    data class Scan(val text:String,val objects:String,val preview:Bitmap)
    fun scan(c:Context,uri:Uri):Scan{
        require(uri.scheme=="content")
        val bitmap=ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver,uri)){decoder,info,_->
            decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired=true
            val max=maxOf(info.size.width,info.size.height)
            decoder.setTargetSampleSize((max+1599)/1600)
        }
        val reader=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val text=try{Tasks.await(reader.process(InputImage.fromBitmap(bitmap,0))).text}finally{reader.close()}
        val objects=runCatching{
            val bytes=c.assets.open("detect.tflite").use{it.readBytes()}
            val labels=c.assets.open("labels.txt").bufferedReader().use{it.readLines()}
            fun buffer(n:Int)=ByteBuffer.allocateDirect(n).order(ByteOrder.nativeOrder())
            val model=buffer(bytes.size).apply{put(bytes);rewind()}
            val rgb=buffer(320*320*3)
            val pixels=IntArray(320*320)
            Bitmap.createScaledBitmap(bitmap,320,320,true).getPixels(pixels,0,320,0,0,320,320)
            for(p in pixels){rgb.put((p shr 16).toByte());rgb.put((p shr 8).toByte());rgb.put(p.toByte())}
            rgb.rewind()
            Interpreter(model,Interpreter.Options().setUseXNNPACK(false).setNumThreads(2)).use{engine->
                engine.allocateTensors()
                val n=engine.getOutputTensor(0).shape()[1]
                val boxes=Array(1){Array(n){FloatArray(4)}}
                val classes=Array(1){FloatArray(n)}
                val scores=Array(1){FloatArray(n)}
                val count=FloatArray(1)
                engine.runForMultipleInputsOutputs(arrayOf(rgb),mapOf(0 to boxes,1 to classes,2 to scores,3 to count))
                val canvas=Canvas(bitmap)
                val paint=Paint().apply{style=Paint.Style.STROKE;strokeWidth=5f;color=mint}
                (0 until count[0].toInt().coerceAtMost(n)).filter{scores[0][it]>.42f}.take(5).joinToString { i->
                    val b=boxes[0][i]
                    canvas.drawRect(b[1]*bitmap.width,b[0]*bitmap.height,b[3]*bitmap.width,b[2]*bitmap.height,paint)
                    labels.getOrElse(classes[0][i].toInt()){"object"}
                }.ifEmpty{"No confident objects"}
            }
        }.getOrElse{"Object detection unavailable • ${it.message?.take(90)}"}
        return Scan(text,objects,bitmap)
    }
}
