package app.ururu.view.list

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import cbfg.rvadapter.RVAdapter
import app.ururu.R
import app.ururu.app.AppManager
import app.ururu.bean.InstalledAppBean
import app.ururu.databinding.ActivityListBinding
import app.ururu.util.InjectionUtil
import app.ururu.util.ShortcutUtil
import app.ururu.util.inflate
import app.ururu.util.toast
import app.ururu.view.base.BaseActivity

class ListActivity : BaseActivity() {

    private val viewBinding: ActivityListBinding by inflate()

    private lateinit var mAdapter: RVAdapter<InstalledAppBean>

    private lateinit var viewModel: ListViewModel

    private var finishedWithSelection = false

    private var appList: List<InstalledAppBean> = ArrayList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(viewBinding.root)
        viewBinding.root.requestFocus()

        initToolbar(viewBinding.toolbarLayout.toolbar, R.string.choose_app, true)
        viewBinding.targetSpace.text = getString(
            R.string.clone_target,
            AppManager.spaceName(this, currentUserID())
        )
        viewBinding.addShortcut.isEnabled = ShortcutUtil.supportsShortcuts(this)
        if (!viewBinding.addShortcut.isEnabled) {
            viewBinding.addShortcut.isChecked = false
            viewBinding.addShortcut.setText(R.string.cannot_create_shortcut)
        }

        mAdapter =
                RVAdapter<InstalledAppBean>(this, ListAdapter())
                        .bind(viewBinding.recyclerView)
                        .setItemClickListener { _, item, _ ->
                            if (item.isInstall) {
                                toast(R.string.clone_already_installed)
                            } else {
                                finishWithResult(item.packageName)
                            }
                        }

        viewBinding.recyclerView.layoutManager = LinearLayoutManager(this)
        applyBottomSystemBarInset(viewBinding.recyclerView)

        initSearchView()
        initViewModel()
    }

    private fun initSearchView() {
        viewBinding.clearSearch.isVisible = !viewBinding.appSearch.text.isNullOrEmpty()
        viewBinding.clearSearch.setOnClickListener {
            viewBinding.appSearch.text?.clear()
        }
        viewBinding.appSearch.doAfterTextChanged { text ->
            viewBinding.clearSearch.isVisible = !text.isNullOrEmpty()
            filterApps()
        }
        viewBinding.appSearch.setOnEditorActionListener { view, action, _ ->
            if (action != EditorInfo.IME_ACTION_SEARCH) return@setOnEditorActionListener false
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
                .hideSoftInputFromWindow(view.windowToken, 0)
            true
        }
    }

    private fun initViewModel() {
        viewModel = ViewModelProvider(this, InjectionUtil.getListFactory())[ListViewModel::class.java]

        viewModel.loadingLiveData.observe(this) { loading ->
            if (loading) viewBinding.stateView.showLoading() else filterApps()
        }

        viewModel.appsLiveData.observe(this) { apps ->
            appList = apps.orEmpty()
            filterApps()
            if (appList.isNotEmpty()) viewModel.previewInstalledList()
        }
        viewModel.getInstallAppList(currentUserID())
    }

    private fun filterApps() {
        if (viewModel.loadingLiveData.value == true) return
        val query = viewBinding.appSearch.text.toString().trim()
        val apps = appList.filter {
            it.name.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
        }
        mAdapter.setItems(apps)
        if (apps.isEmpty()) {
            viewBinding.stateView.showEmpty(R.string.no_apps_found)
        } else {
            viewBinding.stateView.showContent()
        }
    }

    private val openDocumentedResult =
            registerForActivityResult(ActivityResultContracts.GetContent()) {
                it?.run {
                    val raw = it.toString()
                    val fixed =
                            when {
                                raw.startsWith("/content:/") -> "content://" + raw.removePrefix("/content:/")
                                raw.startsWith("content:/") && !raw.startsWith("content://") -> "content://" + raw.removePrefix("content:/")
                                raw.startsWith("/file:/") -> "file://" + raw.removePrefix("/file:/")
                                raw.startsWith("file:/") && !raw.startsWith("file://") -> "file://" + raw.removePrefix("file:/")
                                else -> raw
                            }
                    finishWithResult(fixed)
                }
            }

    private fun finishWithResult(source: String) {
        if (finishedWithSelection) return
        finishedWithSelection = true
        intent.putExtra("source", source)
        intent.putExtra(EXTRA_ADD_SHORTCUT, viewBinding.addShortcut.isChecked)
        setResult(Activity.RESULT_OK, intent)
        val imm: InputMethodManager = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        window.peekDecorView()?.run { imm.hideSoftInputFromWindow(windowToken, 0) }
        finish()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId != R.id.list_choose) return super.onOptionsItemSelected(item)
        // Some providers expose APK and APKS files with a generic MIME type.
        openDocumentedResult.launch("*/*")
        return true
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_list, menu)
        return true
    }

    companion object {
        const val EXTRA_ADD_SHORTCUT = "addShortcut"

        fun start(context: Context) {
            val intent = Intent(context, ListActivity::class.java)
            context.startActivity(intent)
        }
    }
}
