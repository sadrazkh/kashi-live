package ir.kashi.live

import java.io.ByteArrayOutputStream

/** Pass only authorized, public news HLS URLs as arguments. The sample stays in memory. */
fun main(args:Array<String>) {
    for ((index,url) in args.withIndex()) {
        val sink=ByteArrayOutputStream()
        var complete=false
        var mp4=false
        val end=System.nanoTime()+25_000_000_000L
        val result=runCatching {
            HlsRecorder.recordWith(url,sink,{complete || System.nanoTime()>=end},
                { require(it<=8*1024*1024) },850000,{mp4=it},{error("gap")}) { complete=it>0 }
            check(complete)
            val process=ProcessBuilder("ffmpeg","-v","error","-nostdin","-protocol_whitelist","pipe",
                "-f",if(mp4)"mov" else "mpegts","-i","pipe:0","-threads","2","-map","0:v:0","-map","0:a:0",
                "-vf","scale=64:36,fps=2","-ac","1","-ar","8000","-f","framemd5","pipe:1")
                .redirectError(ProcessBuilder.Redirect.DISCARD).start()
            val writer=kotlin.concurrent.thread { process.outputStream.use(sink::writeTo) }
            val hashes=process.inputStream.bufferedReader().use { it.readLines() }
            writer.join()
            val frames=hashes.filter { it.startsWith("0,") }.map { it.substringAfterLast(',') }.distinct().size
            val audio=hashes.count { it.startsWith("1,") }
            check(process.waitFor()==0 && frames>=2 && audio>0)
            "video=$frames audio=$audio"
        }.getOrElse { it.javaClass.simpleName+" line "+it.stackTrace.firstOrNull()?.lineNumber }
        println("${index+1} ${java.net.URI(url).host} ${sink.size()} bytes $result")
    }
}
