package ir.kashi.live

import java.io.File

/** Run against a fresh directory of six synthetic, two-second TS segments. */
fun main(args:Array<String>) {
    val base=File(args.single())
    val window=ShiftWindow(File(base,"cache"),8000,16*1024*1024L)
    var poll=0
    HlsRecorder.capture("https://tv.example/test.m3u8",window,{false},{},{ uri ->
        if (uri.path.endsWith(".m3u8")) {
            val first=maxOf(0,poll-2)
            buildString {
                appendLine("#EXTM3U")
                appendLine("#EXT-X-MEDIA-SEQUENCE:$first")
                for (i in first..poll) {
                    appendLine("#EXTINF:2.0,")
                    appendLine("sample$i.ts")
                }
                if(++poll==6) appendLine("#EXT-X-ENDLIST")
            }.byteInputStream()
        } else File(base,uri.path.substringAfterLast('/')).inputStream()
    },{},0,window::format,{error("unexpected gap")},window::commit)
    val (length,files)=window.pin()
    check(length==8000L && files.size==4)
    check(!File(window.dir,"0.ts").exists() && !File(window.dir,"1.ts").exists())
    File(base,"copy.ts").outputStream().use { out -> files.forEach { file ->
        file.inputStream().use { it.copyTo(out) }
    } }
    // Freeze the live snapshot as VOD for the independent host decoder.
    File(window.dir,"snapshot.m3u8").writeText(window.index.readText()+"#EXT-X-ENDLIST\n")
    window.release()
    println("window=$length, retained=${files.size}, bytes=${window.bytes}")
}
