package com.litephone.app.tools

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.litephone.app.phone.DialerActivity

class SmsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val intent = Intent(this, DialerActivity::class.java).apply {
            putExtra("initialTab", "MESSAGES")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        startActivity(intent)
        finish()
    }
}
