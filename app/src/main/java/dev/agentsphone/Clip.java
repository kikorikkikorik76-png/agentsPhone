package dev.agentsphone;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.view.Surface;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;

/** Один MP4-файл с куском экрана. Каждый новый кусок записывается поверх прошлого. */
final class Clip {
    static final int FPS = 4;

    private final File file;
    private final MediaCodec codec;
    private final Surface surface;
    private final MediaMuxer muxer;
    private final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
    private final int width, height;
    private int track = -1;
    private int written;
    private boolean released;

    Clip(File file, int screenWidth, int screenHeight) throws IOException {
        this.file = file;
        float k = Math.min(1f, 1280f / Math.max(screenWidth, screenHeight));
        width = Math.round(screenWidth * k / 16) * 16;
        height = Math.round(screenHeight * k / 16) * 16;
        MediaFormat format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height);
        format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
        format.setInteger(MediaFormat.KEY_BIT_RATE, 1_000_000);
        format.setInteger(MediaFormat.KEY_FRAME_RATE, FPS);
        format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2);
        codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
        surface = codec.createInputSurface();
        codec.start();
        muxer = new MediaMuxer(file.getPath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
    }

    void add(Bitmap frame) {
        Canvas canvas = surface.lockHardwareCanvas();
        canvas.drawBitmap(frame, null, new Rect(0, 0, width, height), null);
        surface.unlockCanvasAndPost(canvas);
        drain(false);
    }

    /** Закрывает файл и возвращает его содержимое, или null, если ничего не записалось. */
    byte[] finish() {
        try {
            codec.signalEndOfInputStream();
            drain(true);
            if (written == 0) return null;
            muxer.stop();
            return Files.readAllBytes(file.toPath());
        } catch (IOException | IllegalStateException e) {
            return null;
        } finally {
            release();
        }
    }

    void release() {
        if (released) return;
        released = true;
        try { codec.stop(); } catch (IllegalStateException ignored) { }
        codec.release();
        surface.release();
        try { muxer.release(); } catch (IllegalStateException ignored) { }
        file.delete();
    }

    private void drain(boolean toEnd) {
        int idle = 0;
        while (idle < 50) {
            int i = codec.dequeueOutputBuffer(info, toEnd ? 10_000 : 0);
            if (i == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!toEnd) return;
                idle++;
            } else if (i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                track = muxer.addTrack(codec.getOutputFormat());
                muxer.start();
            } else if (i >= 0) {
                ByteBuffer data = codec.getOutputBuffer(i);
                boolean config = (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0;
                if (data != null && !config && info.size > 0 && track >= 0) {
                    muxer.writeSampleData(track, data, info);
                    written++;
                }
                codec.releaseOutputBuffer(i, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return;
            }
        }
    }
}
