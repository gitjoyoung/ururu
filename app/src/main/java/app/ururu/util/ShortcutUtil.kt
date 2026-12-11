package app.ururu.util

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import app.ururu.R
import app.ururu.app.AppManager
import app.ururu.bean.AppInfo
import app.ururu.util.ContextUtil.openAppSystemSettings
import app.ururu.view.main.ShortcutActivity
import com.afollestad.materialdialogs.MaterialDialog
import com.afollestad.materialdialogs.input.input
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object ShortcutUtil {

    fun supportsShortcuts(context: Context): Boolean =
        ShortcutManagerCompat.isRequestPinShortcutSupported(context)

    fun createShortcut(activity: FragmentActivity, userId: Int, app: AppInfo) {
        if (!supportsShortcuts(activity)) {
            activity.toast(activity.getString(R.string.cannot_create_shortcut))
            return
        }

        val defaultName = shortcutName(activity, userId, app)
        MaterialDialog(activity).show {
            title(res = R.string.app_shortcut)
            input(hintRes = R.string.shortcut_name, prefill = defaultName) { _, input ->
                val label = input.toString().trim().ifEmpty { defaultName }
                activity.lifecycleScope.launch {
                    if (requestShortcut(activity, userId, app, label)) {
                        showAllowPermissionDialog(activity)
                    } else {
                        activity.toast(activity.getString(R.string.shortcut_request_failed))
                    }
                }
            }
            positiveButton(R.string.done)
            negativeButton(R.string.cancel)
        }
    }

    suspend fun requestShortcut(
        context: Context,
        userId: Int,
        app: AppInfo,
        label: String = shortcutName(context, userId, app),
        skipIfPinned: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        if (!supportsShortcuts(context)) return@withContext false

        try {
            val pinned = pinnedForClone(context, userId, app.packageName)
                .firstOrNull()
            if (skipIfPinned && pinned?.isEnabled == true &&
                AppManager.isCloneShortcutAllowed(userId, app.packageName)
            ) {
                return@withContext true
            }
            val id = pinned?.id ?: shortcutId(app.packageName, userId)

            val intent = Intent(context, ShortcutActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .putExtra("pkg", app.packageName)
                .putExtra("userId", userId)
            val icon = runCatching { app.icon?.toBitmap(96, 96) }.getOrNull()?.let {
                IconCompat.createWithBitmap(it)
            } ?: IconCompat.createWithResource(context, R.mipmap.ic_launcher)
            val shortcut = ShortcutInfoCompat.Builder(context, id)
                .setIntent(intent)
                .setShortLabel(label)
                .setLongLabel(label)
                .setIcon(icon)
                .build()

            val accepted = if (pinned != null) {
                if (!pinned.isEnabled) ShortcutManagerCompat.enableShortcuts(context, listOf(shortcut))
                ShortcutManagerCompat.updateShortcuts(context, listOf(shortcut))
            } else {
                ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
            }
            if (accepted) AppManager.setCloneShortcutAllowed(userId, app.packageName, true)
            accepted
        } catch (e: RuntimeException) {
            Log.w("ShortcutUtil", "Could not request shortcut for ${app.packageName} in space $userId", e)
            false
        }
    }

    private fun shortcutId(packageName: String, userId: Int) = "$packageName:$userId"

    private fun pinnedForClone(context: Context, userId: Int, packageName: String): List<ShortcutInfoCompat> =
        ShortcutManagerCompat.getShortcuts(context, ShortcutManagerCompat.FLAG_MATCH_PINNED)
            .filter {
                it.id == shortcutId(packageName, userId) ||
                    (it.intent.getStringExtra("pkg") == packageName &&
                        it.intent.getIntExtra("userId", -1) == userId)
            }

    fun disableDeletedClone(context: Context, userId: Int, packageName: String) {
        runCatching {
            val ids = pinnedForClone(context, userId, packageName).map { it.id }
            if (ids.isNotEmpty()) {
                ShortcutManagerCompat.disableShortcuts(context, ids, context.getString(R.string.shortcut_clone_missing))
            }
        }.onFailure { Log.w("ShortcutUtil", "Could not disable a removed clone's shortcut", it) }
    }

    fun updateDefaultName(
        context: Context,
        userId: Int,
        packageName: String,
        oldAppName: String,
        oldSpaceName: String,
        newAppName: String,
        newSpaceName: String
    ) {
        val oldLabel = context.getString(R.string.clone_shortcut_name, oldAppName, oldSpaceName)
        val newLabel = context.getString(R.string.clone_shortcut_name, newAppName, newSpaceName)
        if (oldLabel == newLabel) return
        runCatching {
            val updates = pinnedForClone(context, userId, packageName)
                .filter { it.isEnabled && it.shortLabel.toString() == oldLabel }
                .map {
                    ShortcutInfoCompat.Builder(it)
                        .setShortLabel(newLabel)
                        .setLongLabel(newLabel)
                        .build()
                }
            if (updates.isNotEmpty()) ShortcutManagerCompat.updateShortcuts(context, updates)
        }.onFailure { Log.w("ShortcutUtil", "Could not update a renamed clone's shortcut", it) }
    }

    private fun shortcutName(context: Context, userId: Int, app: AppInfo): String =
        context.getString(R.string.clone_shortcut_name, app.name, AppManager.spaceName(context, userId))

    private fun showAllowPermissionDialog(context: Context) {
        if (!AppManager.mBlackBoxLoader.showShortcutPermissionDialog()) return

        MaterialDialog(context).show {
            title(R.string.try_add_shortcut)
            message(R.string.add_shortcut_fail_msg)
            positiveButton(R.string.done)
            negativeButton(R.string.permission_setting) { context.openAppSystemSettings() }
            neutralButton(R.string.no_reminders) {
                AppManager.mBlackBoxLoader.invalidShortcutPermissionDialog(false)
            }
        }
    }
}
