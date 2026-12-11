package app.ururu.view.apps

import android.content.Context
import app.ururu.R
import app.ururu.bean.AppInfo
import com.afollestad.materialdialogs.MaterialDialog
import com.afollestad.materialdialogs.input.input

internal object CloneDialogs {
    fun rename(context: Context, app: AppInfo, onRename: (String) -> Unit) {
        MaterialDialog(context).show {
            title(R.string.rename_clone)
            input(hintRes = R.string.clone_name, prefill = app.name) { _, text ->
                if (text.isNotBlank()) onRename(text.toString())
            }
            positiveButton(R.string.done)
            negativeButton(R.string.cancel)
            neutralButton(R.string.reset_clone_name) { onRename("") }
        }
    }

    fun delete(context: Context, app: AppInfo, onDelete: () -> Unit) {
        MaterialDialog(context).show {
            title(R.string.uninstall_app)
            message(text = context.getString(R.string.uninstall_app_hint, app.name))
            positiveButton(R.string.app_remove) { onDelete() }
            negativeButton(R.string.cancel)
        }
    }
}
