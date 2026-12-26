package com.sophia.music.data.download

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.media3.common.util.UnstableApi
import com.sophia.music.data.model.Song
import com.sophia.music.graph
import com.sophia.music.player.FxPreset
import com.sophia.music.player.FxProcessor
import com.sophia.music.player.FxSettings
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * Downloads a song file, bakes the chosen sound effect into it, and saves it directly to the
 * user's standard Music folder on external storage (via MediaStore / SAF), available to
 * any media player.
 */
@UnstableApi
object ExternalFxDownloader {

    suspend fun exportWithFx(
        context: Context,
        song: Song,
        preset: FxPreset,
        onProgress: (Int) -> Unit = {},
    ): Uri? = withContext(Dispatchers.IO) {
        val graph = context.graph
        val songId = song.id

        // 1. Download source track to a temporary file in cache
        val stream = graph.streams.resolveForDownload(songId)
        val ext = if (stream.mimeType.contains("mp4")) "m4a" else "webm"
        val tmpSource = File(context.cacheDir, "fx_tmp_src_${songId.replace(":", "_")}.$ext")

        try {
            var done = 0L
            var total = 0L
            RandomAccessFile(tmpSource, "rw").use { file ->
                while (true) {
                    val end = done + 4L * 1024 * 1024 - 1
                    val request = Request.Builder().url(stream.url).header("Range", "bytes=$done-$end")
                        .apply { stream.headers.forEach { (k, v) -> header(k, v) } }
                        .build()
                    val read = graph.http.newCall(request).execute().use { resp ->
                        if (resp.code !in 200..299) throw IllegalStateException("HTTP ${resp.code}")
                        total = resp.header("Content-Range")?.substringAfter('/')?.toLongOrNull() ?: resp.body.contentLength()
                        file.seek(done)
                        val bytes = resp.body.bytes()
                        file.write(bytes)
                        bytes.size.toLong()
                    }
                    done += read
                    if (total > 0) onProgress((done * 40 / total).toInt())
                    if (read == 0L || (total > 0 && done >= total)) break
                }
            }

            val safeTitle = song.title.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            val safePreset = preset.label.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            val outFilename = "$safeTitle ($safePreset).m4a"

            // 2. Transcode / process through FX pipeline to PCM -> AAC m4a
            val tmpOut = File(context.cacheDir, "fx_tmp_out_${System.currentTimeMillis()}.m4a")
            applyFxToFile(tmpSource, tmpOut, preset.settings) { pct ->
                onProgress(40 + (pct * 50 / 100))
            }

            // 3. Save to external Music directory via MediaStore or File API
            val savedUri = saveToMusicFolder(context, tmpOut, outFilename)
            onProgress(100)
            savedUri
        } finally {
            tmpSource.delete()
        }
    }

    private fun applyFxToFile(
        src: File,
        dst: File,
        settings: FxSettings,
        onProgress: (Int) -> Unit,
    ) {
        if (settings.isFlat) {
            src.copyTo(dst, overwrite = true)
            return
        }

        val extractor = MediaExtractor()
        extractor.setDataSource(src.path)

        var audioTrackIndex = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                audioTrackIndex = i
                format = f
                break
            }
        }
        if (audioTrackIndex < 0 || format == null) {
            src.copyTo(dst, overwrite = true)
            return
        }
        extractor.selectTrack(audioTrackIndex)

        val decoderMime = format.getString(MediaFormat.KEY_MIME)!!
        val decoder = MediaCodec.createDecoderByType(decoderMime)
        decoder.configure(format, null, null, 0)
        decoder.start()

        val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

        // Setup Media3 FxProcessor
        val processor = FxProcessor()
        val pcmFormat = androidx.media3.common.audio.AudioProcessor.AudioFormat(sampleRate, channelCount, androidx.media3.common.C.ENCODING_PCM_16BIT)
        processor.configure(pcmFormat)
        processor.flush()
        processor.settings = settings

        // Encoder setup: AAC in M4A container
        val encoderFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channelCount)
        encoderFormat.setInteger(MediaFormat.KEY_BIT_RATE, 192000)
        encoderFormat.setInteger(MediaFormat.KEY_AAC_PROFILE, android.media.MediaCodecInfo.CodecProfileLevel.AACObjectLC)

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        encoder.configure(encoderFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        encoder.start()

        val muxer = MediaMuxer(dst.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerTrackIndex = -1
        var muxerStarted = false

        val decBufferInfo = MediaCodec.BufferInfo()
        val encBufferInfo = MediaCodec.BufferInfo()

        var sawInputEOS = false
        var sawOutputEOS = false
        val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 1L

        while (!sawOutputEOS) {
            if (!sawInputEOS) {
                val inputBufIndex = decoder.dequeueInputBuffer(10_000)
                if (inputBufIndex >= 0) {
                    val inputBuf = decoder.getInputBuffer(inputBufIndex)!!
                    val sampleSize = extractor.readSampleData(inputBuf, 0)
                    if (sampleSize < 0) {
                        decoder.queueInputBuffer(inputBufIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        sawInputEOS = true
                    } else {
                        val presentationTimeUs = extractor.sampleTime
                        decoder.queueInputBuffer(inputBufIndex, 0, sampleSize, presentationTimeUs, 0)
                        extractor.advance()
                    }
                }
            }

            // Drain decoder, run FxProcessor, feed encoder
            var decOutIndex = decoder.dequeueOutputBuffer(decBufferInfo, 10_000)
            while (decOutIndex >= 0) {
                val outBuf = decoder.getOutputBuffer(decOutIndex)!!
                val chunk = ByteArray(decBufferInfo.size)
                outBuf.get(chunk)
                outBuf.clear()

                if (decBufferInfo.presentationTimeUs > 0) {
                    onProgress((decBufferInfo.presentationTimeUs * 100 / durationUs).toInt().coerceIn(0, 100))
                }

                val inBB = ByteBuffer.wrap(chunk).order(ByteOrder.nativeOrder())
                processor.queueInput(inBB)

                val fxOut = processor.output
                if (fxOut.hasRemaining()) {
                    val fxBytes = ByteArray(fxOut.remaining())
                    fxOut.get(fxBytes)

                    var encInIndex = encoder.dequeueInputBuffer(10_000)
                    while (encInIndex < 0 && !sawOutputEOS) {
                        drainEncoder(encoder, muxer, encBufferInfo, false, muxerStarted) {
                            if (!muxerStarted) {
                                muxerTrackIndex = muxer.addTrack(encoder.outputFormat)
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        encInIndex = encoder.dequeueInputBuffer(10_000)
                    }

                    if (encInIndex >= 0) {
                        val encInBuf = encoder.getInputBuffer(encInIndex)!!
                        encInBuf.clear()
                        encInBuf.put(fxBytes)
                        val isEos = (decBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        encoder.queueInputBuffer(
                            encInIndex, 0, fxBytes.size, decBufferInfo.presentationTimeUs,
                            if (isEos) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0,
                        )
                    }
                }

                decoder.releaseOutputBuffer(decOutIndex, false)
                if ((decBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    break
                }
                decOutIndex = decoder.dequeueOutputBuffer(decBufferInfo, 0)
            }

            // Drain encoder
            drainEncoder(encoder, muxer, encBufferInfo, sawInputEOS, muxerStarted) {
                if (!muxerStarted) {
                    muxerTrackIndex = muxer.addTrack(encoder.outputFormat)
                    muxer.start()
                    muxerStarted = true
                }
            }

            if ((encBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                sawOutputEOS = true
            }
        }

        try {
            decoder.stop(); decoder.release()
            encoder.stop(); encoder.release()
            if (muxerStarted) { muxer.stop(); muxer.release() }
            extractor.release()
        } catch (_: Exception) {}
    }

    private fun drainEncoder(
        encoder: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean,
        muxerStarted: Boolean,
        onFormatChanged: () -> Unit,
    ) {
        var encOutIndex = encoder.dequeueOutputBuffer(bufferInfo, 0)
        while (encOutIndex >= 0) {
            if (encOutIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                onFormatChanged()
            } else if (encOutIndex >= 0 && muxerStarted) {
                val encodedData = encoder.getOutputBuffer(encOutIndex)
                if (encodedData != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size != 0) {
                    encodedData.position(bufferInfo.offset)
                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                    muxer.writeSampleData(0, encodedData, bufferInfo)
                }
                encoder.releaseOutputBuffer(encOutIndex, false)
            }
            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
            encOutIndex = encoder.dequeueOutputBuffer(bufferInfo, 0)
        }
    }

    private fun saveToMusicFolder(context: Context, file: File, displayName: String): Uri? {
        val resolver = context.contentResolver
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, "audio/mp4")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/Sophia")
            }
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    file.inputStream().use { input -> input.copyTo(out) }
                }
            }
            uri
        } else {
            val musicDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "Sophia")
            musicDir.mkdirs()
            val target = File(musicDir, displayName)
            file.copyTo(target, overwrite = true)
            Uri.fromFile(target)
        }
    }
}
