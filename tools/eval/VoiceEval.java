import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.sawiq.voicenormalizer.dsp.FrameLeveler;
import org.sawiq.voicenormalizer.dsp.GuardSettings;

/**
 * Puts real speech through the normalizer the way a voice mod would, and
 * measures what a listener would notice: how far apart three very different
 * speakers end up, whether the hiss between a quiet speaker's words is pumped
 * up, how loud the first moment of a clipping scream gets, whether a normal
 * speaker is left alone, and how much the limiter bends the waveform.
 *
 *   java -cp <compiled main classes> tools/eval/VoiceEval.java <out dir> quiet.wav normal.wav scream.wav
 *
 * The three inputs are 48 kHz mono 16-bit speech (any voice; Windows' own
 * speech synthesizer works). Writes before.wav and after.wav to listen to.
 */
public final class VoiceEval {
    private static final int RATE = 48_000;
    private static final int FRAME = 960;
    private static final GuardSettings BALANCED = new GuardSettings(true, -20.0, 18.0, -18.0, -6.0);
    private static final GuardSettings CEILING_ONLY = new GuardSettings(false, -20.0, 10.0, -18.0, -6.0);

    private record Speaker(String name, double[] clean, double[] heard) {
    }

    public static void main(String[] args) throws IOException {
        Path out = Path.of(args[0]);
        Random random = new Random(7);
        double[] gap = new double[RATE * 6 / 10];

        // A quiet microphone in a room with a fan: speech at -40 dB, hiss at -62 dB.
        double[] quiet = withPauses(scaleTo(readWav(Path.of(args[1])), -40.0), gap);
        double[] quietHeard = addNoise(quiet, -62.0, random);
        // An ordinary speaker right at the target.
        double[] normal = withPauses(scaleTo(readWav(Path.of(args[2])), -20.0), gap);
        // Someone screaming into a microphone that clips.
        double[] scream = withPauses(scaleTo(readWav(Path.of(args[3])), -4.0), gap);
        double[] screamHeard = clip(scream);

        List<Speaker> speakers = List.of(
                new Speaker("quiet mic + fan", quiet, quietHeard),
                new Speaker("normal", normal, normal.clone()),
                new Speaker("clipping scream", scream, screamHeard));

        List<double[]> before = new ArrayList<>();
        List<double[]> after = new ArrayList<>();
        double lowest = Double.MAX_VALUE;
        double highest = -Double.MAX_VALUE;
        double lowestBefore = Double.MAX_VALUE;
        double highestBefore = -Double.MAX_VALUE;
        System.out.printf("%-17s %10s %10s %12s %12s %10s%n", "speaker", "speech in", "speech out", "pauses in", "pauses out", "peak out");
        for (Speaker speaker : speakers) {
            double[] processed = run(speaker.heard(), BALANCED);
            boolean[] active = activeFrames(speaker.clean());
            double in = level(speaker.heard(), active, true);
            double outLevel = level(processed, active, true);
            double pausesIn = level(speaker.heard(), active, false);
            double pausesOut = level(processed, active, false);
            System.out.printf("%-17s %8.1f dB %8.1f dB %10.1f dB %10.1f dB %8.1f dB%n",
                    speaker.name(), in, outLevel, pausesIn, pausesOut, peakDb(processed));
            lowest = Math.min(lowest, outLevel);
            highest = Math.max(highest, outLevel);
            lowestBefore = Math.min(lowestBefore, in);
            highestBefore = Math.max(highestBefore, in);
            before.add(speaker.heard());
            after.add(processed);
        }
        System.out.printf("spread between speakers: %.1f dB before, %.1f dB after%n", highestBefore - lowestBefore, highest - lowest);

        reportScreamOnset(screamHeard, scream);
        reportPumping(normal);
        reportLimiterDistortion();

        writeWav(out.resolve("before.wav"), join(before, gap));
        writeWav(out.resolve("after.wav"), join(after, gap));
    }

    /** How loud the first 100 ms of the scream are, after a stretch of normal talk from the same person. */
    private static void reportScreamOnset(double[] screamHeard, double[] screamClean) {
        FrameLeveler leveler = new FrameLeveler();
        double[] warmUp = scaleTo(screamClean, -20.0);
        process(leveler, warmUp, BALANCED);
        double[] onset = screamHeard.clone();
        process(leveler, onset, BALANCED);
        boolean[] active = activeFrames(screamClean);
        int first = firstActiveSample(screamClean) / FRAME;
        double onsetDb = levelOver(onset, active, first, first + 5);
        double laterDb = levelOver(onset, active, first + 25, first + 150);
        System.out.printf("scream after normal talk: first 100 ms %.1f dB, 0.5-3 s in %.1f dB (target -20)%n", onsetDb, laterDb);
    }

    /** A speaker already at the target should not have their gain wobble from word to word. */
    private static void reportPumping(double[] normal) {
        double[] processed = run(normal, BALANCED);
        boolean[] active = activeFrames(normal);
        double sum = 0;
        double sumSquares = 0;
        int count = 0;
        for (int frame = 0; frame < active.length; frame++) {
            if (!active[frame]) {
                continue;
            }
            double in = rmsDb(normal, frame * FRAME, (frame + 1) * FRAME);
            double outDb = rmsDb(processed, frame * FRAME, (frame + 1) * FRAME);
            double gain = outDb - in;
            sum += gain;
            sumSquares += gain * gain;
            count++;
        }
        double mean = sum / count;
        double deviation = Math.sqrt(Math.max(0, sumSquares / count - mean * mean));
        System.out.printf("normal speaker: average change %+.1f dB, wobble %.1f dB%n", mean, deviation);
    }

    /** A sudden 0 dB tone through the ceiling alone: what is left after removing the best-fitting clean copy. */
    private static void reportLimiterDistortion() {
        double[] tone = new double[RATE / 10 + 15 * FRAME];
        for (int i = RATE / 10; i < tone.length; i++) {
            tone[i] = 0.999 * Math.sin(2 * Math.PI * 220.0 * i / RATE);
        }
        double[] processed = run(tone, CEILING_ONLY);
        double worst = Double.NEGATIVE_INFINITY;
        for (int start = RATE / 10; start + FRAME <= tone.length; start += FRAME) {
            double dot = 0;
            double energy = 0;
            for (int i = start; i < start + FRAME; i++) {
                dot += processed[i] * tone[i];
                energy += tone[i] * tone[i];
            }
            double scale = dot / energy;
            double residual = 0;
            double signal = 0;
            for (int i = start; i < start + FRAME; i++) {
                double error = processed[i] - scale * tone[i];
                residual += error * error;
                signal += processed[i] * processed[i];
            }
            worst = Math.max(worst, 10 * Math.log10(residual / signal + 1e-12));
        }
        System.out.printf("limiter on a sudden 0 dB tone: worst frame distortion %.1f dB below the signal, peak %.1f dB%n",
                -worst, peakDb(processed));
    }

    private static double[] run(double[] signal, GuardSettings settings) {
        double[] copy = signal.clone();
        process(new FrameLeveler(), copy, settings);
        return copy;
    }

    private static void process(FrameLeveler leveler, double[] signal, GuardSettings settings) {
        short[] frame = new short[FRAME];
        for (int start = 0; start + FRAME <= signal.length; start += FRAME) {
            for (int i = 0; i < FRAME; i++) {
                frame[i] = (short) Math.clamp(Math.round(signal[start + i] * 32767.0), Short.MIN_VALUE, Short.MAX_VALUE);
            }
            leveler.process(frame, 1, RATE, settings, 0.0);
            for (int i = 0; i < FRAME; i++) {
                signal[start + i] = frame[i] / 32768.0;
            }
        }
    }

    /** Frames where the clean speech is within 30 dB of its loudest stretch count as talking. */
    private static boolean[] activeFrames(double[] clean) {
        int frames = clean.length / FRAME;
        double loudest = -200;
        double[] levels = new double[frames];
        for (int frame = 0; frame < frames; frame++) {
            levels[frame] = rmsDb(clean, frame * FRAME, (frame + 1) * FRAME);
            loudest = Math.max(loudest, levels[frame]);
        }
        boolean[] active = new boolean[frames];
        for (int frame = 0; frame < frames; frame++) {
            active[frame] = levels[frame] > loudest - 30;
        }
        return active;
    }

    private static double level(double[] signal, boolean[] active, boolean talking) {
        double sum = 0;
        long count = 0;
        for (int frame = 0; frame < active.length; frame++) {
            if (active[frame] != talking) {
                continue;
            }
            for (int i = frame * FRAME; i < (frame + 1) * FRAME; i++) {
                sum += signal[i] * signal[i];
                count++;
            }
        }
        return count == 0 ? -120 : 10 * Math.log10(sum / count + 1e-12);
    }

    /** Level of the talking frames between two frame numbers. */
    private static double levelOver(double[] signal, boolean[] active, int fromFrame, int toFrame) {
        double sum = 0;
        long count = 0;
        for (int frame = fromFrame; frame < Math.min(toFrame, active.length); frame++) {
            if (!active[frame]) {
                continue;
            }
            for (int i = frame * FRAME; i < (frame + 1) * FRAME; i++) {
                sum += signal[i] * signal[i];
                count++;
            }
        }
        return count == 0 ? -120 : 10 * Math.log10(sum / count + 1e-12);
    }

    private static int firstActiveSample(double[] clean) {
        boolean[] active = activeFrames(clean);
        for (int frame = 0; frame < active.length; frame++) {
            if (active[frame]) {
                return frame * FRAME;
            }
        }
        return 0;
    }

    private static double rmsDb(double[] signal, int from, int to) {
        double sum = 0;
        for (int i = from; i < to; i++) {
            sum += signal[i] * signal[i];
        }
        return 10 * Math.log10(sum / Math.max(1, to - from) + 1e-12);
    }

    private static double peakDb(double[] signal) {
        double peak = 0;
        for (double sample : signal) {
            peak = Math.max(peak, Math.abs(sample));
        }
        return 20 * Math.log10(peak + 1e-12);
    }

    /** Scales speech so its talking frames sit at {@code targetDb} RMS. */
    private static double[] scaleTo(double[] speech, double targetDb) {
        double current = level(speech, activeFrames(speech), true);
        double gain = Math.pow(10, (targetDb - current) / 20);
        double[] scaled = new double[speech.length];
        for (int i = 0; i < speech.length; i++) {
            scaled[i] = speech[i] * gain;
        }
        return scaled;
    }

    /** Pads with pauses on both sides and to whole frames, the only size the voice mods send. */
    private static double[] withPauses(double[] speech, double[] gap) {
        double[] padded = join(List.of(gap, speech, gap), new double[0]);
        return java.util.Arrays.copyOf(padded, (padded.length / FRAME + 1) * FRAME);
    }

    private static double[] addNoise(double[] signal, double noiseDb, Random random) {
        double amplitude = Math.pow(10, noiseDb / 20);
        double[] noisy = signal.clone();
        double low = 0;
        for (int i = 0; i < noisy.length; i++) {
            // Slightly darkened white noise, like a fan or a cheap preamp.
            low = 0.7 * low + 0.3 * random.nextGaussian();
            noisy[i] += amplitude * low * 1.6;
        }
        return noisy;
    }

    private static double[] clip(double[] signal) {
        double[] clipped = new double[signal.length];
        for (int i = 0; i < signal.length; i++) {
            clipped[i] = Math.clamp(signal[i], -1.0, 1.0);
        }
        return clipped;
    }

    private static double[] join(List<double[]> parts, double[] gap) {
        int length = 0;
        for (double[] part : parts) {
            length += part.length + gap.length;
        }
        double[] joined = new double[length];
        int at = 0;
        for (double[] part : parts) {
            System.arraycopy(part, 0, joined, at, part.length);
            at += part.length + gap.length;
        }
        return joined;
    }

    private static double[] readWav(Path path) throws IOException {
        ByteBuffer bytes = ByteBuffer.wrap(Files.readAllBytes(path)).order(ByteOrder.LITTLE_ENDIAN);
        int at = 12;
        while (at + 8 <= bytes.limit()) {
            String id = new String(new byte[] {bytes.get(at), bytes.get(at + 1), bytes.get(at + 2), bytes.get(at + 3)});
            int size = bytes.getInt(at + 4);
            if (id.equals("data")) {
                int samples = Math.min(size, bytes.limit() - at - 8) / 2;
                double[] signal = new double[samples];
                for (int i = 0; i < samples; i++) {
                    signal[i] = bytes.getShort(at + 8 + 2 * i) / 32768.0;
                }
                return signal;
            }
            at += 8 + size + (size & 1);
        }
        throw new IOException("no data chunk in " + path);
    }

    private static void writeWav(Path path, double[] signal) throws IOException {
        ByteBuffer bytes = ByteBuffer.allocate(44 + signal.length * 2).order(ByteOrder.LITTLE_ENDIAN);
        bytes.put("RIFF".getBytes()).putInt(36 + signal.length * 2).put("WAVE".getBytes());
        bytes.put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1)
                .putInt(RATE).putInt(RATE * 2).putShort((short) 2).putShort((short) 16);
        bytes.put("data".getBytes()).putInt(signal.length * 2);
        for (double sample : signal) {
            bytes.putShort((short) Math.clamp(Math.round(sample * 32767.0), Short.MIN_VALUE, Short.MAX_VALUE));
        }
        Files.write(path, bytes.array());
    }
}
