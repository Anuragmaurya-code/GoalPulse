package dev.goalpulse;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** Route existing launcher entries and older pinned shortcuts into the editor's task. */
public final class LauncherEntry extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        startActivity(new Intent(this, PulseActivity.class)
                .setAction(Intent.ACTION_MAIN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish();
    }
}
