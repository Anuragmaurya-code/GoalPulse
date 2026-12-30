package dev.goalpulse;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/**
 * Keep the changeable launcher component out of the editor's task. Some Android
 * versions finish a task whose original launcher was disabled, even with DONT_KILL_APP.
 */
public final class LauncherEntry extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        startActivity(new Intent(this, PulseActivity.class)
                .setAction(Intent.ACTION_MAIN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish();
    }
}
