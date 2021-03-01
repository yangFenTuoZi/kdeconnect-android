package org.kde.kdeconnect.UserInterface;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.preference.PreferenceManager;


/**
 * Utilities for working with android {@link android.content.res.Resources.Theme Themes}.
 */
public class ThemeUtil {

    public static final String LIGHT_MODE = "light";
    public static final String DARK_MODE = "dark";
    public static final String DEFAULT_MODE = "default";

    public static void applyTheme(@NonNull String themePref) {
        switch (themePref) {
            case LIGHT_MODE: {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                break;
            }
            case DARK_MODE: {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                break;
            }
            default: {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                } else {
                    AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_AUTO_BATTERY);
                }
                break;
            }
        }
    }

    /**
    * Called when an activity is created for the first time to reliably load correct theme.
    **/
    public static void setUserPreferredTheme(Activity activity) {
        String appTheme = PreferenceManager.getDefaultSharedPreferences(activity)
                .getString("theme_pref", DEFAULT_MODE);
        applyTheme(appTheme);
    }

    /**
     * Returns the user-set theme from the preferences.
     */
    public static String getUserPreferredTheme(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getString("theme_pref", DEFAULT_MODE);
    }

    /**
     * Returns true if the configuration has night mode set and false otherwise.
     */
    public static boolean isNightMode(Context context) {
        Configuration config = context.getResources().getConfiguration();
        return (config.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }
}
