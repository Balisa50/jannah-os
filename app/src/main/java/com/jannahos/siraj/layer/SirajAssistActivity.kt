package com.jannahos.siraj.layer

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.jannahos.MainActivity

/**
 * Entry point when SIRAJ is chosen as the phone's digital assistant
 * (Settings > Apps > Default apps > Digital assistant app). Holding the
 * power or home button then opens SIRAJ listening, over whatever app is open.
 */
class SirajAssistActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(MainActivity.EXTRA_START_VOICE, true)
        )
        finish()
    }
}
