package com.qqchoke99.spzr.client;

import org.junit.jupiter.api.Test;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.junit.jupiter.api.Assertions.*;

class SoftwareReverbDspTest {
    @Test
    void pcmReverbAddsARealSampleTailAfterTheDrySignal() {
        AudioFormat format = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,
                22050.0f, 16, 1, 2, 22050.0f, false);
        ByteBuffer impulse = ByteBuffer.allocateDirect(2048).order(ByteOrder.LITTLE_ENDIAN);
        impulse.putShort(0, (short) 24000);
        impulse.position(0);

        ByteBuffer result = SoftwareReverbDsp.reverberatePcm16(impulse, format, 100);

        assertNotNull(result);
        assertTrue(result.remaining() > impulse.remaining(), "the processed sample should include reverb decay time");
        ByteBuffer samples = result.duplicate().order(ByteOrder.LITTLE_ENDIAN);
        samples.position(impulse.remaining());
        boolean hasWetTail = false;
        while (samples.remaining() >= Short.BYTES) {
            if (samples.getShort() != 0) {
                hasWetTail = true;
                break;
            }
        }
        assertTrue(hasWetTail, "the appended PCM tail must contain decaying reverb energy");
    }

    @Test
    void measuredRoomDecayChangesTheSoftwareReverbResponse() {
        AudioFormat format = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,
                22050.0f, 16, 1, 2, 22050.0f, false);
        ByteBuffer impulse = ByteBuffer.allocateDirect(2048).order(ByteOrder.LITTLE_ENDIAN);
        impulse.putShort(0, (short) 24000);
        impulse.position(0);

        ByteBuffer compactRoom = SoftwareReverbDsp.reverberatePcm16(impulse, format, 100, 0.30);
        ByteBuffer largeRoom = SoftwareReverbDsp.reverberatePcm16(impulse, format, 100, 2.0);

        assertNotNull(compactRoom);
        assertNotNull(largeRoom);
        assertNotEquals(compactRoom, largeRoom);
        ByteBuffer compactSamples = compactRoom.duplicate();
        ByteBuffer largeSamples = largeRoom.duplicate();
        boolean different = false;
        while (compactSamples.hasRemaining() && largeSamples.hasRemaining()) {
            if (compactSamples.get() != largeSamples.get()) {
                different = true;
                break;
            }
        }
        assertTrue(different, "measured RT60 must change the PCM feedback response");
    }

    @Test
    void zeroStrengthDoesNotChangePcm() {
        AudioFormat format = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,
                22050.0f, 16, 1, 2, 22050.0f, false);
        ByteBuffer impulse = ByteBuffer.allocateDirect(2).order(ByteOrder.LITTLE_ENDIAN);
        impulse.putShort((short) 1000).flip();

        assertNull(SoftwareReverbDsp.reverberatePcm16(impulse, format, 0));
    }

    @Test
    void unsupportedPcmFormatsAreSkipped() {
        AudioFormat format = new AudioFormat(AudioFormat.Encoding.PCM_UNSIGNED,
                22050.0f, 8, 1, 1, 22050.0f, false);
        ByteBuffer sample = ByteBuffer.allocateDirect(1);

        assertNull(SoftwareReverbDsp.reverberatePcm16(sample, format, 100));
    }
}
