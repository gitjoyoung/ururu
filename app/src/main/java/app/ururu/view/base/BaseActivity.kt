package app.ururu.view.base

import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat


open class BaseActivity : AppCompatActivity() {

    protected fun initToolbar(toolbar: Toolbar,title:Int, showBack: Boolean = false, onBack: (() -> Unit)? = null) {
        setSupportActionBar(toolbar)
        toolbar.setTitle(title)
        applyTopSystemBarInset(toolbar)
        if (showBack) {
            supportActionBar?.let {
                it.setDisplayHomeAsUpEnabled(true)
                toolbar.setNavigationOnClickListener {
                    if (onBack != null) {
                        onBack()
                    }
                    finish()
                }
            }
        }
    }

    /** Preserves initial padding while adding top status bar / cutout inset if present. */
    protected fun applyTopSystemBarInset(view: View) {
        val initialTop = view.paddingTop
        val initialBottom = view.paddingBottom
        val initialStart = view.paddingStart
        val initialEnd = view.paddingEnd
        ViewCompat.setOnApplyWindowInsetsListener(view) { target, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            target.setPaddingRelative(initialStart, initialTop + bars.top, initialEnd, initialBottom)
            insets
        }
    }

    /** Preserves initial padding while adding bottom navigation bar / gesture inset. */
    protected fun applyBottomSystemBarInset(view: View) {
        val initialTop = view.paddingTop
        val initialBottom = view.paddingBottom
        val initialStart = view.paddingStart
        val initialEnd = view.paddingEnd
        ViewCompat.setOnApplyWindowInsetsListener(view) { target, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            target.setPaddingRelative(initialStart, initialTop, initialEnd, initialBottom + bars.bottom)
            insets
        }
    }

    protected fun currentUserID():Int{
        return intent.getIntExtra("userID", 0)
    }
}