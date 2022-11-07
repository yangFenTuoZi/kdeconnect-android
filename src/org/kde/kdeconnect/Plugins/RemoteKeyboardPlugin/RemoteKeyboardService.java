/*
 * SPDX-FileCopyrightText: 2017 Holger Kaelberer <holger.k@elberer.de>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.Plugins.RemoteKeyboardPlugin;

import android.content.Intent;
import android.content.res.Configuration;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.Handler;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import org.kde.kdeconnect.UserInterface.MainActivity;
import org.kde.kdeconnect.UserInterface.PluginSettingsActivity;
import org.kde.kdeconnect.UserInterface.ThemeUtil;
import org.kde.kdeconnect_tp.R;
import org.kde.kdeconnect_tp.databinding.RemotekeyboardActionsBinding;
import org.kde.kdeconnect_tp.databinding.RemotekeyboardDetailsBinding;

import java.util.ArrayList;

/**
 * This is an implementation of a custom input method that allows remote input. It is responsible
 * for providing the keyboard view(s) to the Android system and managing the state of the UI.
 * The remote keyboard plugin can trigger an UI update via {@link #updateViews}. Additionally,
 * the service calls this method on keyboard view creation for initial state sync.
 *
 * The keyboard view system in Android has two main parts: (i) "input" view and (ii) "candidates"
 * view. These reflect actual keyboards; the input view should represent the main keyboard UI and
 * the candidates view is meant for corrections or suggestions for the user.
 *
 * With this in mind, we can use the input view for our base UI, which consists of single-row
 * images/buttons that represent actions and remote keyboard state. We can dynamically show
 * additional details with the candidates view.
 */
public class RemoteKeyboardService
        extends InputMethodService {

    /**
     * Reference to our instance
     * null if this InputMethod is not currently selected.
     */
    public static RemoteKeyboardService instance = null;

    /**
     * Whether this InputMethod is currently visible.
     */
    public boolean visible = false;

    Handler handler;

    // The main view binding of the keyboard with actions
    private RemotekeyboardActionsBinding actionsBinding = null;

    // The details view binding with connection information that can be shown when needed
    private RemotekeyboardDetailsBinding detailsBinding = null;

    // Internal state flag for details visibility
    private boolean detailsShown = false;

    // Internal state flag for dark theme; if we detect a change, we must recreate views
    private boolean darkTheme = false;

    // Update the state of the main view (actions view) and the details view based on
    // the current connection state.
    void updateViews() {
        boolean connected = RemoteKeyboardPlugin.isConnected();
//        Log.d("RemoteKeyboardService", "Updating views, connected=" + connected);
        updateState(connected);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        visible = false;
        instance = this;
        handler = new Handler();
        darkTheme = isDarkThemePreferred();
        Log.d("RemoteKeyboardService", "Remote keyboard initialized");
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        instance = null;
        Log.d("RemoteKeyboardService", "Destroyed");
    }

    @Override
    public View onCreateInputView() {
//        Log.d("RemoteKeyboardService", "onCreateInputView");
        actionsBinding = RemotekeyboardActionsBinding.inflate(getThemedLayoutInflater());
        actionsBinding.remotekeyboardState.setOnClickListener(v -> onStatePressed());
        actionsBinding.remotekeyboardSwitch.setOnClickListener(v -> onSwitchPressed());
        actionsBinding.remotekeyboardSettings.setOnClickListener(v -> onSettingsPressed());
        // Update the details visibility to handle configuration change scenarios. For example,
        // the flag detailsShown might still be set to true, but due to a configuration change,
        // the input view will be recreated without the candidates view. Because of this, we
        // need to sync our internal state with the UI state and show the details view if needed.
        updateDetailsVisibility();
        updateViews();
        return actionsBinding.getRoot();
    }

    @Override
    public void onStartInputView(EditorInfo attribute, boolean restarting) {
//        Log.d("RemoteKeyboardService", "onStartInputView");
        // Check if uiMode preference has changed
        recreateViewsIfNeeded();
        visible = true;
        ArrayList<RemoteKeyboardPlugin> instances = RemoteKeyboardPlugin.acquireInstances();
        try {
            for (RemoteKeyboardPlugin i : instances)
                i.notifyKeyboardState(true);
        } finally {
            RemoteKeyboardPlugin.releaseInstances();
        }

        getWindow().getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override
    public void onFinishInputView(boolean finishingInput) {
//        Log.d("RemoteKeyboardService", "onFinishInputView");
        super.onFinishInputView(finishingInput);
        visible = false;
        ArrayList<RemoteKeyboardPlugin> instances = RemoteKeyboardPlugin.acquireInstances();
        try {
            for (RemoteKeyboardPlugin i : instances)
                i.notifyKeyboardState(false);
        } finally {
            RemoteKeyboardPlugin.releaseInstances();
        }

        getWindow().getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override
    public View onCreateCandidatesView() {
        detailsBinding = RemotekeyboardDetailsBinding.inflate(getThemedLayoutInflater());
        updateViews();
        return detailsBinding.getRoot();
    }

    @Override
    public void onStartCandidatesView(EditorInfo info, boolean restarting) {
        // Check if uiMode preference has changed
        recreateViewsIfNeeded();
    }

    private void onSwitchPressed() {
        // When the user presses the switch key, we show the system picker for the input method
        InputMethodManager imm = ContextCompat.getSystemService(this, InputMethodManager.class);
        imm.showInputMethodPicker();
    }

    private void onStatePressed() {
        // When the user presses the status key, we expand or hide additional status info
        detailsShown = !detailsShown;
        updateDetailsVisibility();
    }

    private void onSettingsPressed() {
        // When the user presses the settings key, we either access settings of RemoteKeyboardPlugin
        // if there is only one plugin instance. If there are no instances or there are multiple
        // instances, we notify the user.
        ArrayList<RemoteKeyboardPlugin> instances = RemoteKeyboardPlugin.acquireInstances();
        try {
            if (instances.size() == 1) {  // single instance of RemoteKeyboardPlugin -> access its settings
                RemoteKeyboardPlugin plugin = instances.get(0);
                if (plugin != null) {
                    Intent intent = new Intent(this, PluginSettingsActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    intent.putExtra(PluginSettingsActivity.EXTRA_DEVICE_ID, plugin.getDeviceId());
                    intent.putExtra(PluginSettingsActivity.EXTRA_PLUGIN_KEY, plugin.getPluginKey());
                    startActivity(intent);
                }
            } else { // != 1 instance of plugin -> show main activity view
                Intent intent = new Intent(this, MainActivity.class);
                intent.putExtra("forceOverview", true);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
                if (instances.size() < 1)
                    Toast.makeText(this, R.string.remotekeyboard_not_connected, Toast.LENGTH_SHORT).show();
                else // instances.size() > 1
                    Toast.makeText(this, R.string.remotekeyboard_multiple_connections, Toast.LENGTH_SHORT).show();
            }
        } finally {
            RemoteKeyboardPlugin.releaseInstances();
        }
    }

    private void updateDetailsVisibility() {
        int duration = getResources().getInteger(android.R.integer.config_mediumAnimTime);
        if (detailsShown) {
            setCandidatesViewShown(true);
            if (detailsBinding != null) {
                detailsBinding.getRoot().setAlpha(0f);
                detailsBinding.getRoot().animate().alpha(1f).setDuration(duration).start();
            }
            if (actionsBinding != null)
                actionsBinding.remotekeyboardActionsDivider.animate()
                        .alpha(0f).setDuration(duration).start();
        } else {
            setCandidatesViewShown(false);
            if (actionsBinding != null)
                actionsBinding.remotekeyboardActionsDivider.animate()
                        .alpha(1f).setDuration(duration).start();
        }
    }

    private void updateState(boolean connected) {
        // Update the main actions view
        if (actionsBinding != null) {
            if (connected) {
                actionsBinding.remotekeyboardState
                        .setImageResource(R.drawable.ic_phonelink_36dp);
            } else {
                actionsBinding.remotekeyboardState
                        .setImageResource(R.drawable.ic_phonelink_off_36dp);
            }
        }
        // Update the details view
        if (detailsBinding != null) {
            if (connected) {
                detailsBinding.remotekeyboardTitle
                        .setText(R.string.remotekeyboard_connected_title);
                detailsBinding.remotekeyboardDescription
                        .setText(R.string.remotekeyboard_connected);
            } else {
                detailsBinding.remotekeyboardTitle
                        .setText(R.string.remotekeyboard_not_connected_title);
                detailsBinding.remotekeyboardDescription
                        .setText(R.string.remotekeyboard_not_connected);
            }
        }
    }

    // Returns a LayoutInflater for uiMode that respects the app theme.
    private LayoutInflater getThemedLayoutInflater() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
            boolean darkTheme = isDarkThemePreferred();
            Configuration config = new Configuration(getResources().getConfiguration());
            // uiMode mask has type bits and night bits; we leave type bits as they are
            int uiModeTypeBits = config.uiMode & Configuration.UI_MODE_TYPE_MASK;
            if (darkTheme) config.uiMode = Configuration.UI_MODE_NIGHT_YES | uiModeTypeBits;
            else config.uiMode = Configuration.UI_MODE_NIGHT_NO | uiModeTypeBits;
            return LayoutInflater.from(createConfigurationContext(config));
        } else {
            return getLayoutInflater();
        }
    }

    private boolean isDarkThemePreferred() {
        String userPreference = ThemeUtil.getUserPreferredTheme(this);
        switch (userPreference) {
            case ThemeUtil.LIGHT_MODE:
                return false;
            case ThemeUtil.DARK_MODE:
                return true;
            default:
                return ThemeUtil.isNightMode(this);
        }
    }

    private void recreateViewsIfNeeded() {
        boolean newDarkTheme = isDarkThemePreferred();
        if (newDarkTheme != darkTheme) {
            setCandidatesView(onCreateCandidatesView());
            setInputView(onCreateInputView());
            darkTheme = newDarkTheme;
        }
    }
}
