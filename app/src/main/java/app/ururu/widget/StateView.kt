package app.ururu.widget

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import android.widget.ProgressBar
import android.widget.TextView
import app.ururu.R

/** Placeholder shown while a list is loading or empty. Takes no space while content is shown. */
class StateView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    FrameLayout(context, attrs) {

    private val progress = ProgressBar(context)
    private val empty = TextView(context).apply {
        gravity = Gravity.CENTER
        setTextColor(ContextCompat.getColor(context, R.color.secondary_text))
        textSize = 15f
    }
    private val emptyContent = LinearLayout(context).apply {
        gravity = Gravity.CENTER
        orientation = LinearLayout.VERTICAL
        val illustrationSize = (resources.displayMetrics.density * 96).toInt()
        addView(ImageView(context).apply { setImageResource(R.drawable.ic_empty) },
            LinearLayout.LayoutParams(illustrationSize, illustrationSize))
        addView(empty)
    }

    init {
        val centered = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        addView(progress, centered)
        addView(emptyContent, LayoutParams(centered))
        showContent()
    }

    fun showLoading() = show(loading = true, isEmpty = false)

    fun showEmpty(@StringRes message: Int = R.string.state_empty) {
        empty.setText(message)
        show(loading = false, isEmpty = true)
    }

    fun showContent() = show(loading = false, isEmpty = false)

    private fun show(loading: Boolean, isEmpty: Boolean) {
        progress.visibility = if (loading) VISIBLE else GONE
        emptyContent.visibility = if (isEmpty) VISIBLE else GONE
        visibility = if (loading || isEmpty) VISIBLE else GONE
    }
}
