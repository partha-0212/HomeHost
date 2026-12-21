package com.homehost.remotelab;

import android.content.Context;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.WindowManager;

import org.webrtc.DefaultVideoEncoderFactory;
import org.webrtc.HardwareVideoEncoderFactory;
import org.webrtc.SoftwareVideoEncoderFactory;
import org.webrtc.VideoCodecInfo;

import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

/**
 * Device-local encoder inventory for RC-LAB-00.
 *
 * This reports codec declarations and WebRTC factory support. It deliberately does not claim
 * that a codec has sustained a real-time encode; that requires an active capture/encode test.
 */
public final class EncoderDiagnostics {
    private EncoderDiagnostics() { }

    public static String collect(Context context) {
        StringBuilder out = new StringBuilder(8192);
        appendHeader(out, context);
        appendWebRtcFactories(out);
        appendAndroidMediaCodecs(out, context);
        appendInterpretation(out);
        return out.toString();
    }

    private static void appendHeader(StringBuilder out, Context context) {
        DisplayMetrics metrics = new DisplayMetrics();
        try {
            WindowManager manager = context.getSystemService(WindowManager.class);
            if (manager != null) manager.getDefaultDisplay().getRealMetrics(metrics);
        } catch (Exception ignored) {
            // The resource metrics below remain a useful fallback.
        }
        if (metrics.widthPixels <= 0 || metrics.heightPixels <= 0) {
            metrics.setTo(context.getResources().getDisplayMetrics());
        }

        out.append("HOMEHOST REMOTE CONTROL LAB — ENCODER REPORT\n");
        out.append("Generated: ").append(new SimpleDateFormat(
                "yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).format(new Date())).append("\n");
        out.append("App: com.homehost.remotelab\n");
        out.append("WebRTC artifact: io.github.webrtc-sdk:android:150.7871.10\n");
        out.append("WebRTC source: livekit/libwebrtc@45da21b2e48019b9b7c4ef158e73aad7cfb7793e\n");
        out.append("Manufacturer: ").append(Build.MANUFACTURER).append("\n");
        out.append("Model: ").append(Build.MODEL).append("\n");
        out.append("Device: ").append(Build.DEVICE).append("\n");
        out.append("Hardware: ").append(Build.HARDWARE).append("\n");
        out.append("Android: ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        out.append("Supported ABIs: ").append(Arrays.toString(Build.SUPPORTED_ABIS)).append("\n");
        out.append("Display: ").append(metrics.widthPixels).append('x').append(metrics.heightPixels)
                .append(" px\n");
        out.append("Current lab capture cap: long edge <= 1280 px; current requested capture rate: 18 fps\n");
        out.append("Note: ScreenCapturerAndroid.startCapture() ignores its framerate argument in this SDK.\n\n");
    }

    private static void appendWebRtcFactories(StringBuilder out) {
        out.append("WEBRTC FACTORY ADVERTISED CODECS\n");
        try {
            HardwareVideoEncoderFactory hardware = new HardwareVideoEncoderFactory(
                    null, true, true);
            appendCodecList(out, "HardwareVideoEncoderFactory", hardware.getSupportedCodecs());
        } catch (Throwable error) {
            out.append("HardwareVideoEncoderFactory: unavailable — ")
                    .append(error.getClass().getSimpleName()).append(": ")
                    .append(safeMessage(error)).append("\n");
        }

        try {
            SoftwareVideoEncoderFactory software = new SoftwareVideoEncoderFactory();
            appendCodecList(out, "SoftwareVideoEncoderFactory", software.getSupportedCodecs());
        } catch (Throwable error) {
            out.append("SoftwareVideoEncoderFactory: unavailable — ")
                    .append(error.getClass().getSimpleName()).append(": ")
                    .append(safeMessage(error)).append("\n");
        }

        try {
            DefaultVideoEncoderFactory combined = new DefaultVideoEncoderFactory(null, true, true);
            appendCodecList(out, "DefaultVideoEncoderFactory (combined)", combined.getSupportedCodecs());
            out.append("Default factory policy: hardware is primary when available; software is fallback.\n");
        } catch (Throwable error) {
            out.append("DefaultVideoEncoderFactory: unavailable — ")
                    .append(error.getClass().getSimpleName()).append(": ")
                    .append(safeMessage(error)).append("\n");
        }
        out.append("\n");
    }

    private static void appendCodecList(StringBuilder out, String label, VideoCodecInfo[] codecs) {
        out.append(label).append(": ");
        if (codecs == null || codecs.length == 0) {
            out.append("none reported\n");
            return;
        }
        for (int i = 0; i < codecs.length; i++) {
            if (i > 0) out.append(", ");
            out.append(codecs[i].name);
            if (codecs[i].params != null && !codecs[i].params.isEmpty()) {
                out.append(" ").append(codecs[i].params);
            }
        }
        out.append("\n");
    }

    private static void appendAndroidMediaCodecs(StringBuilder out, Context context) {
        out.append("ANDROID MEDIA CODEC ENCODERS\n");
        try {
            MediaCodecInfo[] codecs = new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos();
            int encoderCount = 0;
            for (MediaCodecInfo codec : codecs) {
                if (codec != null && codec.isEncoder()) encoderCount++;
            }
            out.append("Encoder entries: ").append(encoderCount).append("\n");

            for (MediaCodecInfo codec : codecs) {
                if (codec == null || !codec.isEncoder()) continue;
                out.append("\n- ").append(codec.getName());
                if (Build.VERSION.SDK_INT >= 29) {
                    out.append(" [")
                            .append(codec.isHardwareAccelerated() ? "hardware" :
                                    codec.isSoftwareOnly() ? "software" : "other")
                            .append(codec.isVendor() ? ", vendor" : ", non-vendor")
                            .append("]");
                } else {
                    out.append(" [hardware classification not exposed by this Android API]");
                }
                out.append("\n");

                for (String mime : codec.getSupportedTypes()) {
                    if (mime == null || !mime.toLowerCase(Locale.US).startsWith("video/")) continue;
                    out.append("  MIME: ").append(mime).append("\n");
                    try {
                        MediaCodecInfo.CodecCapabilities caps = codec.getCapabilitiesForType(mime);
                        out.append("  Surface input: ")
                                .append(hasColorFormat(caps.colorFormats,
                                        MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                                        ? "yes" : "not advertised").append("\n");
                        if (Build.VERSION.SDK_INT >= 23) {
                            out.append("  Max simultaneous instances: ")
                                    .append(caps.getMaxSupportedInstances()).append("\n");
                        }
                        MediaCodecInfo.VideoCapabilities video = caps.getVideoCapabilities();
                        if (video != null) {
                            out.append("  Width range: ").append(video.getSupportedWidths()).append("\n");
                            out.append("  Height range: ").append(video.getSupportedHeights()).append("\n");
                            out.append("  Frame-rate range: ").append(video.getSupportedFrameRates()).append("\n");
                            appendSizeRateChecks(out, video);
                        }
                    } catch (Exception error) {
                        out.append("  Capability query failed: ")
                                .append(error.getClass().getSimpleName()).append(": ")
                                .append(safeMessage(error)).append("\n");
                    }
                }
            }
        } catch (Throwable error) {
            out.append("MediaCodecList query failed: ")
                    .append(error.getClass().getSimpleName()).append(": ")
                    .append(safeMessage(error)).append("\n");
        }
        out.append("\n");
    }

    private static void appendSizeRateChecks(StringBuilder out, MediaCodecInfo.VideoCapabilities video) {
        int[][] sizes = new int[][] {
                {576, 1280},   // Current 720x1600 portrait target after the lab's 1280px long-edge cap.
                {720, 1280},
                {1280, 720},
                {1920, 1080}
        };
        int[] rates = new int[] {18, 30, 60};
        for (int[] size : sizes) {
            out.append("  ").append(size[0]).append('x').append(size[1]).append(": ");
            for (int i = 0; i < rates.length; i++) {
                if (i > 0) out.append(", ");
                int fps = rates[i];
                boolean supported;
                try {
                    supported = video.areSizeAndRateSupported(size[0], size[1], fps);
                } catch (Exception ignored) {
                    supported = false;
                }
                out.append(fps).append("fps=")
                        .append(supported ? "advertised" : "not-advertised");
            }
            out.append("\n");
        }
    }

    private static boolean hasColorFormat(int[] formats, int wanted) {
        if (formats == null) return false;
        for (int format : formats) if (format == wanted) return true;
        return false;
    }

    private static String safeMessage(Throwable error) {
        String message = error.getMessage();
        if (message == null || message.trim().isEmpty()) return "no detail";
        return message.replace('\n', ' ').replace('\r', ' ');
    }

    private static void appendInterpretation(StringBuilder out) {
        out.append("HOW TO READ THIS REPORT\n");
        out.append("- Advertised codec/rate support is a declaration, not proof of sustained real-time encoding.\n");
        out.append("- Repeat on both phones and retain both reports for codec intersection.\n");
        out.append("- A real session test must measure negotiated codec, actual encoder implementation, encoded FPS, bitrate, dropped frames, thermal state and input-to-visible latency.\n");
        out.append("- This report contains no Firebase UID, account email, password or stable Remote Control Lab device ID.\n");
    }
}
