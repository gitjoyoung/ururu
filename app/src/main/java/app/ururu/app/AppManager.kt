package app.ururu.app

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import app.ururu.R
import app.ururu.view.main.BlackBoxLoader


object AppManager {
    private const val TAG = "AppManager"

    @JvmStatic
    val mBlackBoxLoader by lazy {
        try {
            BlackBoxLoader()
        } catch (e: Exception) {
            Log.e(TAG, "Error creating BlackBoxLoader: ${e.message}")

            BlackBoxLoader() 
        }
    }

    @JvmStatic
    val mBlackBoxCore by lazy {
        try {
            mBlackBoxLoader.getBlackBoxCore()
        } catch (e: Exception) {
            Log.e(TAG, "Error getting BlackBoxCore: ${e.message}")
            throw e 
        }
    }

    @JvmStatic
    val mRemarkSharedPreferences: SharedPreferences by lazy {
        try {
            App.getContext().getSharedPreferences("UserRemark", Context.MODE_PRIVATE)
        } catch (e: Exception) {
            Log.e(TAG, "Error creating SharedPreferences: ${e.message}")
            throw e 
        }
    }

    fun spaceName(context: Context, userId: Int): String =
        mRemarkSharedPreferences.getString("Remark$userId", null)
            ?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.clone_space_name, userId)

    private fun cloneNameKey(userId: Int, packageName: String) = "CloneName:$userId:$packageName"

    fun cloneName(userId: Int, packageName: String, original: String): String =
        mRemarkSharedPreferences.getString(cloneNameKey(userId, packageName), null) ?: original

    fun saveCloneName(userId: Int, packageName: String, name: String) {
        val key = cloneNameKey(userId, packageName)
        val editor = mRemarkSharedPreferences.edit()
        if (name.isBlank()) editor.remove(key) else editor.putString(key, name.trim())
        editor.apply()
    }

    fun isCloneShortcutAllowed(userId: Int, packageName: String): Boolean =
        mRemarkSharedPreferences.getBoolean("CloneShortcut:$userId:$packageName", true)

    fun setCloneShortcutAllowed(userId: Int, packageName: String, allowed: Boolean) {
        val key = "CloneShortcut:$userId:$packageName"
        val editor = mRemarkSharedPreferences.edit()
        if (allowed) editor.remove(key) else editor.putBoolean(key, false)
        editor.apply()
    }

    fun doAttachBaseContext(context: Context) {
        try {
            mBlackBoxLoader.attachBaseContext(context)
            mBlackBoxLoader.addLifecycleCallback()
        } catch (e: Exception) {
            Log.e(TAG, "Error in doAttachBaseContext: ${e.message}")
            
        }
    }

    fun doOnCreate(context: Context) {
        try {
            mBlackBoxLoader.doOnCreate(context)
            initThirdService(context)
        } catch (e: Exception) {
            Log.e(TAG, "Error in doOnCreate: ${e.message}")
            
        }
    }

    private fun initThirdService(context: Context) {
        try {
            
            
        } catch (e: Exception) {
            Log.e(TAG, "Error in initThirdService: ${e.message}")
        }
    }
}
