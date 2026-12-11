package app.ururu.view.main

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import app.ururu.R
import app.ururu.app.AppManager
import app.ururu.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.niunaijun.blackbox.BlackBoxCore

class ShortcutActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val packageName = intent.getStringExtra("pkg")
        val userId = intent.getIntExtra("userId", -1)
        if (packageName.isNullOrBlank() || userId < 0) {
            finish()
            return
        }

        lifecycleScope.launch {
            val error = withContext(Dispatchers.IO) {
                val core = BlackBoxCore.get()
                try {
                    if (!AppManager.isCloneShortcutAllowed(userId, packageName) ||
                        !core.isInstalled(packageName, userId)
                    ) {
                        R.string.shortcut_clone_missing
                    } else if (!core.launchApk(packageName, userId)) {
                        R.string.start_fail
                    } else {
                        null
                    }
                } catch (e: RuntimeException) {
                    android.util.Log.w("ShortcutActivity", "Could not open $packageName in space $userId", e)
                    R.string.start_fail
                }
            }
            if (error != null) toast(error)
            finish()
        }
    }
}
