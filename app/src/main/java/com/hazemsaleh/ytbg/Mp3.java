package com.hazemsaleh.ytbg;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;

import javax.sound.sampled.AudioFormat;

import de.sciss.jump3r.lowlevel.LameEncoder;

/** Decodes the fetched audio (m4a/webm) and encodes it to a real MP3 with a pure-Java LAME port. */
public class Mp3 {

    public interface P { void pct(int p); }

    public static final int[] VALID = {32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320};

    public static int nearest(int kbps) {
        if (kbps <= 0) return 320;
        int best = VALID[0];
        int diff = Math.abs(kbps - best);
        for (int v : VALID) {
            int d = Math.abs(kbps - v);
            if (d < diff) { diff = d; best = v; }
        }
        return best;
    }

    public static boolean encode(File in, File out, int kbps, P cb) {
        MediaExtractor ex = new MediaExtractor();
        MediaCodec dec = null;
        FileOutputStream fos = null;
        LameEncoder enc = null;
        boolean ok = false;
        try {
            ex.setDataSource(in.getPath());
            int track = -1;
            MediaFormat fmt = null;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat f = ex.getTrackFormat(i);
                String m = f.containsKey(MediaFormat.KEY_MIME) ? f.getString(MediaFormat.KEY_MIME) : null;
                if (m != null && m.startsWith("audio/")) { track = i; fmt = f; break; }
            }
            if (track < 0 || fmt == null) return false;
            ex.selectTrack(track);
            String mime = fmt.getString(MediaFormat.KEY_MIME);
            int sampleRate = fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE) ? fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) : 44100;
            int channels = fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT) ? fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : 2;
            if (channels < 1) channels = 1;
            if (channels > 2) channels = 2;
            long durationUs = fmt.containsKey(MediaFormat.KEY_DURATION) ? fmt.getLong(MediaFormat.KEY_DURATION) : 0;

            AudioFormat pcm = new AudioFormat(new AudioFormat.Encoding("PCM_SIGNED"), sampleRate, 16,
                    channels, channels * 2, sampleRate, false);
            int mode = channels == 1 ? LameEncoder.CHANNEL_MODE_MONO : LameEncoder.CHANNEL_MODE_JOINT_STEREO;
            enc = new LameEncoder(pcm, nearest(kbps), mode, LameEncoder.QUALITY_MIDDLE, false);
            byte[] mp3buf = new byte[Math.max(enc.getMP3BufferSize(), 1 << 16)];

            dec = MediaCodec.createDecoderByType(mime);
            dec.configure(fmt, null, null, 0);
            dec.start();

            fos = new FileOutputStream(out);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inputDone = false, outputDone = false;
            while (!outputDone) {
                if (!inputDone) {
                    int ii = dec.dequeueInputBuffer(10000);
                    if (ii >= 0) {
                        ByteBuffer ib = dec.getInputBuffer(ii);
                        int sz = ex.readSampleData(ib, 0);
                        if (sz < 0) {
                            dec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            long pts = ex.getSampleTime();
                            dec.queueInputBuffer(ii, 0, sz, pts, 0);
                            ex.advance();
                        }
                    }
                }
                int oi = dec.dequeueOutputBuffer(info, 10000);
                if (oi >= 0) {
                    if (info.size > 0) {
                        ByteBuffer ob = dec.getOutputBuffer(oi);
                        if (ob != null) {
                            byte[] pcmBytes = new byte[info.size];
                            ob.position(info.offset);
                            ob.limit(info.offset + info.size);
                            ob.get(pcmBytes);
                            int n = enc.encodeBuffer(pcmBytes, 0, pcmBytes.length, mp3buf);
                            if (n > 0) fos.write(mp3buf, 0, n);
                        }
                        if (cb != null && durationUs > 0) {
                            int pct = (int) Math.min(100, info.presentationTimeUs * 100 / durationUs);
                            cb.pct(pct);
                        }
                    }
                    dec.releaseOutputBuffer(oi, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true;
                }
            }
            int n = enc.encodeFinish(mp3buf);
            if (n > 0) fos.write(mp3buf, 0, n);
            fos.getFD().sync();
            fos.close();
            fos = null;
            enc.close();
            enc = null;
            ok = out.length() > 1024;
        } catch (Throwable t) {
            ok = false;
        } finally {
            try { if (fos != null) fos.close(); } catch (Exception ignored) {}
            try { if (dec != null) { dec.stop(); dec.release(); } } catch (Exception ignored) {}
            try { ex.release(); } catch (Exception ignored) {}
            try { if (enc != null) enc.close(); } catch (Throwable ignored) {}
            if (!ok && out.exists()) out.delete();
        }
        return ok;
    }
}
