package app.ururu.view.base

import android.view.KeyEvent
import com.roger.catloadinglibrary.CatLoadingView
import app.ururu.R


abstract class LoadingActivity : BaseActivity() {

    private lateinit var loadingView: CatLoadingView
    private var loadingRequested = false

    fun showLoading() {
        if (isFinishing || isDestroyed) return
        loadingRequested = true
        if (supportFragmentManager.isStateSaved) {
            window.decorView.post {
                if (loadingRequested && !isFinishing && !isDestroyed && !supportFragmentManager.isStateSaved) {
                    showLoadingNow()
                }
            }
            return
        }
        showLoadingNow()
    }

    private fun showLoadingNow() {
        if (!this::loadingView.isInitialized) {
            loadingView = CatLoadingView()
        }

        if (!loadingView.isAdded) {
            loadingView.setBackgroundColor(R.color.primary)
            loadingView.show(supportFragmentManager, "loading")
            supportFragmentManager.executePendingTransactions()
            loadingView.setClickCancelAble(false)
            loadingView.dialog?.setCancelable(false)
            loadingView.dialog?.setCanceledOnTouchOutside(false)
            loadingView.dialog?.setOnKeyListener { _, keyCode, _ ->
                if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) {
                    return@setOnKeyListener true
                }
                false
            }
        }
    }

    fun hideLoading() {
        loadingRequested = false
        if (this::loadingView.isInitialized && (loadingView.isAdded || loadingView.dialog != null)) {
            runCatching { loadingView.dismissAllowingStateLoss() }
        }
    }
}