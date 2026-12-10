package com.monsterra.ui.audio;

import com.monsterra.common.settings.GameSettings;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;

import java.net.URL;

public final class BgmPlayer {
    private static MediaPlayer mediaPlayer;
    private static GameSettings activeSettings;

    private BgmPlayer() {
    }

    public static void start(GameSettings settings) {
        activeSettings = settings;
        try {
            URL resource = BgmPlayer.class.getResource("/media/audio/valley_theme.wav");
            if (resource == null) {
                return;
            }
            Media media = new Media(resource.toExternalForm());
            if (mediaPlayer != null) {
                mediaPlayer.stop();
            }
            mediaPlayer = new MediaPlayer(media);
            mediaPlayer.setCycleCount(MediaPlayer.INDEFINITE);
            updateVolume();
            mediaPlayer.play();
        } catch (Exception e) {
            // Gracefully handle headless / audio codec absence in CI environments
            System.err.println("BGM playback not available: " + e.getMessage());
        }
    }

    public static void updateVolume() {
        if (mediaPlayer != null && activeSettings != null) {
            try {
                mediaPlayer.setVolume(activeSettings.getMusicVolume());
            } catch (Exception ignored) {
            }
        }
    }

    public static void stop() {
        if (mediaPlayer != null) {
            try {
                mediaPlayer.stop();
            } catch (Exception ignored) {
            }
        }
    }
}
