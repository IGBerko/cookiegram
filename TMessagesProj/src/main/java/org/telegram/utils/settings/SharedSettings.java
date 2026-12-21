package org.telegram.utils.settings;

import org.telegram.messenger.BuildConfig;
import org.telegram.utils.recorder.round.RoundVideoSession;
import org.telegram.utils.recorder.audio.AudioRecordingSession;

public final class SharedSettings {

    public static final BooleanSetting experimentalSettingsAllowed =
        BooleanSetting.of("experimental_settings_allowed", BuildConfig.DEBUG_VERSION);

    public static final BooleanSetting audioRecorderV2Enabled =
        BooleanSetting.of("audio_recorder_v2_enabled", BuildConfig.DEBUG_VERSION);

    public static final EnumSetting<AudioRecordingSession.NoiseSuppression> audioRecorderNoiseSuppression =
        EnumSetting.of("audio_recorder_noise_suppression", AudioRecordingSession.NoiseSuppression.DISABLED);

    public static final BooleanSetting roundVideoCamera2Enabled =
        BooleanSetting.of("round_video_camera2_enabled", BuildConfig.DEBUG_VERSION);

    public static final EnumSetting<RoundVideoSession.OutputResolution> roundVideoOutputResolution =
        EnumSetting.of("round_video_output_resolution", RoundVideoSession.OutputResolution.P480);

    public static final EnumSetting<RoundVideoSession.CameraResolution> roundVideoCameraResolution =
        EnumSetting.of("round_video_camera_resolution", RoundVideoSession.CameraResolution.HIGH);

    public static final EnumSetting<RoundVideoSession.FrameRate> roundVideoFrameRate =
        EnumSetting.of("round_video_frame_rate", RoundVideoSession.FrameRate.FPS_30);

    public static final IntSetting roundVideoVideoBitrate =
        IntSetting.of("round_video_video_bitrate", 1_200_000);

    public static final BooleanSetting roundVideoComposition =
        BooleanSetting.of("round_video_composition", true);

    public static final EnumSetting<RoundVideoSession.CameraFacing> roundVideoLastCamera =
        EnumSetting.of("round_video_last_camera", RoundVideoSession.CameraFacing.FRONT);

    public static final BooleanSetting oldDesign =
            BooleanSetting.of("old_design", true);
    /** Comss DNS (DNS-over-HTTPS) for the in-app browser and web views */
    public static final BooleanSetting comssDns =
            BooleanSetting.of("comss_dns", true);


    /** Side menu items order/visibility, see CookiegramDrawerConfig. null = default. */
    public static final StringSetting drawerItems =
            StringSetting.of("drawer_items", null);

    // Material Design 3: master switch + individual parts
    public static final BooleanSetting md3Enabled =
            BooleanSetting.of("md3_enabled", true);
    public static final BooleanSetting md3Slider =
            BooleanSetting.of("md3_slider", true);
    public static final BooleanSetting md3Player =
            BooleanSetting.of("md3_player", true);
    public static final BooleanSetting md3Fab =
            BooleanSetting.of("md3_fab", true);
    public static final BooleanSetting md3Switches =
            BooleanSetting.of("md3_switches", true);

    /** "128*8=" in the input field turns into "128*8=1024" */
    public static final BooleanSetting calcInInput =
            BooleanSetting.of("calc_in_input", true);

    /** easter egg: tap the version in Cookiegram settings 7 times */
    public static final BooleanSetting megatronUnlocked =
            BooleanSetting.of("megatron_unlocked", false);

    /** true if the given Material 3 part is on (master switch AND the part itself). */
    public static boolean md3(BooleanSetting part) {
        return md3Enabled.get() && part.get();
    }

    private SharedSettings() {
    }
}
