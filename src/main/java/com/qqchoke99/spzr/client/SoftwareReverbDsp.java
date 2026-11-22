package com.qqchoke99.spzr.client;

import com.mojang.blaze3d.audio.SoundBuffer;
import com.mojang.logging.LogUtils;
import com.qqchoke99.spzr.config.SPZRConfig;
import com.qqchoke99.spzr.mixin.SoundBufferAccessMixin;
import org.lwjgl.openal.AL10;
import org.slf4j.Logger;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/** PCM-domain Schroeder-style reverb for backends without OpenAL EFX. */
public final class SoftwareReverbDsp {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final AtomicBoolean APPLIED_LOGGED = new AtomicBoolean();
    private static final AtomicBoolean UNSUPPORTED_FORMAT_LOGGED = new AtomicBoolean();
    private static final int MAX_INPUT_SECONDS = 10;
    private static final double[] COMB_DELAY_SECONDS = {0.0297, 0.0371, 0.0411, 0.0437};
    // Minecraft can reuse a cached SoundBuffer for many source attachments. Retain the
    // untouched PCM weakly so each attachment is processed from dry audio, not from the
    // already-reverberated buffer; this also lets RT Audio respond as the room changes.
    private static final Map<SoundBuffer, OriginalPcm> ORIGINAL_PCM =
            Collections.synchronizedMap(new WeakHashMap<>());

    private SoftwareReverbDsp() {}

    /**
     * Mutates a positional PCM buffer before each Minecraft attachment to OpenAL. Cached
     * buffers are always reprocessed from their weakly retained dry samples. Streamed,
     * relative, unsupported, and already-uploaded data is not touched.
     */
    public static void processBeforeUpload(SoundBuffer buffer, int sourceId) {
        if (buffer == null || sourceId == 0 || OpenALEfxRoomEffects.isEfxAvailableOnAudioThread()) return;
        if (AL10.alGetSourcei(sourceId, AL10.AL_SOURCE_RELATIVE) != 0) return;
        if (!SPZRConfig.ENABLED.get() || !SPZRConfig.REVERB.get()) return;

        int strength = Math.max(0, Math.min(100, SPZRConfig.REVERB_STRENGTH.get()));
        if (strength == 0 || !(buffer instanceof SoundBufferAccessMixin access)) return;
        ByteBuffer source = access.spzr$getData();
        AudioFormat format = access.spzr$getFormat();
        if (source == null || format == null) return;
        OriginalPcm original;
        synchronized (ORIGINAL_PCM) {
            original = ORIGINAL_PCM.computeIfAbsent(buffer,
                    ignored -> new OriginalPcm(source.duplicate().order(source.order()), format));
        }

        double measuredRoomRt60 = SPZRConfig.RT_AUDIO_BETA.get()
                ? RTAudioRoomState.measuredRt60Seconds() : Double.NaN;
        ByteBuffer reverberated = reverberatePcm16(original.data(), original.format(), strength,
                measuredRoomRt60);
        if (reverberated == null) {
            if (UNSUPPORTED_FORMAT_LOGGED.compareAndSet(false, true)) {
                LOGGER.warn("SPZR: software reverb skipped a sound buffer with an unsupported PCM format.");
            }
            return;
        }

        access.spzr$setData(reverberated);
        if (APPLIED_LOGGED.compareAndSet(false, true)) {
            LOGGER.info("SPZR: applying software PCM reverb because OpenAL EFX is unavailable.");
        }
    }

    /** Pure PCM processor shared with tests; returns null when strength/format is unsupported. */
    static ByteBuffer reverberatePcm16(ByteBuffer source, AudioFormat format, int strengthPercent) {
        return reverberatePcm16(source, format, strengthPercent, Double.NaN);
    }

    static ByteBuffer reverberatePcm16(ByteBuffer source, AudioFormat format, int strengthPercent,
                                       double measuredRoomRt60Seconds) {
        int strengthValue = Math.max(0, Math.min(100, strengthPercent));
        if (strengthValue == 0 || source == null || format == null
                || !AudioFormat.Encoding.PCM_SIGNED.equals(format.getEncoding())
                || format.getSampleSizeInBits() != 16) return null;

        int channels = format.getChannels();
        int sampleRate = Math.round(format.getSampleRate());
        int frameSize = format.getFrameSize();
        if ((channels != 1 && channels != 2) || sampleRate < 8000 || sampleRate > 192000
                || frameSize != channels * 2) return null;

        ByteBuffer input = source.duplicate().order(format.isBigEndian()
                ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN);
        int originalBytes = input.remaining();
        int originalFrames = originalBytes / frameSize;
        if (originalFrames <= 0 || originalFrames > sampleRate * MAX_INPUT_SECONDS) return null;

        double strength = strengthValue / 100.0;
        double rt60Seconds = 0.30 + 1.50 * strength;
        if (Double.isFinite(measuredRoomRt60Seconds) && measuredRoomRt60Seconds > 0.0) {
            double measured = Math.max(0.30, Math.min(measuredRoomRt60Seconds, 2.10));
            rt60Seconds = 0.30 + (measured - 0.30) * Math.sqrt(strength);
        }
        int tailFrames = Math.min(sampleRate * 2,
                (int) Math.ceil(sampleRate * (0.20 + 1.80 * strength)));
        int totalFrames = originalFrames + tailFrames;
        long outputBytes = (long) totalFrames * frameSize;
        if (outputBytes > Integer.MAX_VALUE) return null;

        float[][] drySamples = new float[channels][originalFrames];
        for (int frame = 0; frame < originalFrames; frame++) {
            for (int channel = 0; channel < channels; channel++) {
                drySamples[channel][frame] = input.getShort() / 32768.0f;
            }
        }

        float[][] reverberated = new float[channels][totalFrames];
        for (int channel = 0; channel < channels; channel++) {
            CombFilter[] combs = new CombFilter[COMB_DELAY_SECONDS.length];
            for (int i = 0; i < combs.length; i++) {
                int delay = Math.max(1, (int) Math.round(sampleRate * COMB_DELAY_SECONDS[i]));
                float feedback = (float) Math.pow(0.001, delay / (sampleRate * rt60Seconds));
                combs[i] = new CombFilter(delay, feedback);
            }
            AllPassFilter diffuserA = new AllPassFilter(Math.max(1, sampleRate / 200), 0.67f);
            AllPassFilter diffuserB = new AllPassFilter(Math.max(1, sampleRate / 570), 0.71f);

            for (int frame = 0; frame < totalFrames; frame++) {
                float dry = frame < originalFrames ? drySamples[channel][frame] : 0.0f;
                float wet = 0.0f;
                for (CombFilter comb : combs) wet += comb.process(dry);
                wet *= 0.25f;
                wet = diffuserB.process(diffuserA.process(wet));
                reverberated[channel][frame] = clamp(dry * (1.0f - 0.20f * (float) strength)
                        + wet * (0.55f * (float) strength));
            }
        }

        ByteBuffer output = ByteBuffer.allocateDirect((int) outputBytes).order(input.order());
        for (int frame = 0; frame < totalFrames; frame++) {
            for (int channel = 0; channel < channels; channel++) {
                int sample = Math.round(reverberated[channel][frame] * 32767.0f);
                output.putShort((short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, sample)));
            }
        }
        output.flip();
        return output;
    }

    private static float clamp(float value) {
        return Math.max(-1.0f, Math.min(1.0f, value));
    }

    private static final class CombFilter {
        private final float[] delayLine;
        private final float feedback;
        private int index;

        private CombFilter(int delay, float feedback) {
            this.delayLine = new float[delay];
            this.feedback = feedback;
        }

        private float process(float input) {
            float delayed = delayLine[index];
            delayLine[index] = input + delayed * feedback;
            if (++index == delayLine.length) index = 0;
            return delayed;
        }
    }

    private record OriginalPcm(ByteBuffer data, AudioFormat format) {}

    private static final class AllPassFilter {
        private final float[] inputDelay;
        private final float[] outputDelay;
        private final float coefficient;
        private int index;

        private AllPassFilter(int delay, float coefficient) {
            this.inputDelay = new float[delay];
            this.outputDelay = new float[delay];
            this.coefficient = coefficient;
        }

        private float process(float input) {
            float output = -coefficient * input + inputDelay[index]
                    + coefficient * outputDelay[index];
            inputDelay[index] = input;
            outputDelay[index] = output;
            if (++index == inputDelay.length) index = 0;
            return output;
        }
    }
}
