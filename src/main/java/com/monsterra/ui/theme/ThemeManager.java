package com.monsterra.ui.theme;

import javafx.scene.Scene;
import javafx.scene.text.Font;

import java.io.InputStream;
import java.net.URL;
import java.util.List;

/**
 * Centralized theme & font loader.
 * Loads crisp Vietnamese pixel font (Pixelcraft.otf) for Main Menu buttons
 * and JetBrains Mono for structured subscreens/dialogs.
 */
public final class ThemeManager {

    private static final List<String> FONTS = List.of(
            "/media/font/Pixelcraft.otf",
            "/media/font/VT323-Regular.ttf",
            "/media/font/JetBrainsMono-Regular.ttf",
            "/media/font/JetBrainsMono-Bold.ttf"
    );

    private static final List<String> STYLESHEETS = List.of(
            "/ui/css/tokens.css",
            "/ui/css/app.css",
            "/ui/css/battle.css"
    );

    private static boolean fontsLoaded = false;

    private ThemeManager() {
    }

    public static void ensureFontsLoaded() {
        if (fontsLoaded) {
            return;
        }
        for (String fontPath : FONTS) {
            try (InputStream stream = ThemeManager.class.getResourceAsStream(fontPath)) {
                if (stream != null) {
                    Font.loadFont(stream, 18);
                }
            } catch (Exception ignored) {
            }
        }
        fontsLoaded = true;
    }

    public static void applyTheme(Scene scene) {
        if (scene == null) {
            return;
        }
        ensureFontsLoaded();
        scene.getStylesheets().clear();
        for (String path : STYLESHEETS) {
            URL resource = ThemeManager.class.getResource(path);
            if (resource != null) {
                scene.getStylesheets().add(resource.toExternalForm());
            }
        }
    }
}
