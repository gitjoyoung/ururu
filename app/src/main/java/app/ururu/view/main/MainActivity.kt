package app.ururu.view.main

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.PopupMenu
import androidx.core.content.edit
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.viewpager2.widget.ViewPager2
import com.afollestad.materialdialogs.MaterialDialog
import com.afollestad.materialdialogs.input.input
import top.niunaijun.blackbox.BlackBoxCore
import app.ururu.R
import app.ururu.app.AppFreezeManager
import app.ururu.app.AppManager
import app.ururu.data.AppsRepository
import app.ururu.databinding.ActivityMainBinding
import app.ururu.util.ShortcutUtil
import app.ururu.util.inflate
import app.ururu.util.toast
import app.ururu.view.apps.AppsFragment
import app.ururu.view.apps.CloneDialogs
import app.ururu.view.base.LoadingActivity
import app.ururu.view.list.ListActivity
import app.ururu.view.setting.SettingActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : LoadingActivity() {

    private val viewBinding: ActivityMainBinding by inflate()

    private lateinit var mViewPagerAdapter: ViewPagerAdapter

    private var spaceIds: List<Int> = emptyList()

    private var currentUser = 0
    private val overviewRepository = AppsRepository()
    private val overviewAdapter = CloneOverviewAdapter(
        ::showSpace,
        { row -> launchClone(row.app.packageName, row.userId) },
        ::showCloneMenu
    )
    private var overviewJob: Job? = null
    private var launchJob: Job? = null
    private var mutationJob: Job? = null
    private var pickerOpen = false
    private var installingClone = false
    private var pendingClone: CloneRequest? = null
    private val spaceBackCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            showSpaceTab(false)
            refreshOverview()
        }
    }

    private data class CloneRequest(val userId: Int, val source: String, val addShortcut: Boolean)

    companion object {
        private const val TAG = "MainActivity"
        private const val STORAGE_PERMISSION_REQUEST_CODE = 1001
        private const val STATE_SPACE_TAB = "spaceTab"
        private const val STATE_PICKER_OPEN = "pickerOpen"
        private const val STATE_CLONE_SOURCE = "cloneSource"
        private const val STATE_CLONE_USER = "cloneUser"
        private const val STATE_CLONE_SHORTCUT = "cloneShortcut"

        fun start(context: Context) {
            val intent = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            context.startActivity(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        try {
            super.onCreate(savedInstanceState)

            try {
                BlackBoxCore.get().onBeforeMainActivityOnCreate(this)
            } catch (e: Exception) {
                Log.e(TAG, "Error in onBeforeMainActivityOnCreate: ${e.message}")
            }

            setContentView(viewBinding.root)
            onBackPressedDispatcher.addCallback(this, spaceBackCallback)
            initToolbar(viewBinding.toolbarLayout.toolbar, R.string.app_name)
            applyBottomSystemBarInset(viewBinding.overview)
            val fabInitialBottom = (viewBinding.fab.layoutParams as? android.view.ViewGroup.MarginLayoutParams)?.bottomMargin ?: 0
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(viewBinding.fab) { view, insets ->
                val bottom = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars()).bottom
                (view.layoutParams as? android.view.ViewGroup.MarginLayoutParams)?.let { params ->
                    if (params.bottomMargin != fabInitialBottom + bottom) {
                        params.bottomMargin = fabInitialBottom + bottom
                        view.layoutParams = params
                    }
                }
                insets
            }
            pickerOpen = savedInstanceState?.getBoolean(STATE_PICKER_OPEN) == true
            savedInstanceState?.getString(STATE_CLONE_SOURCE)?.let { source ->
                pendingClone = CloneRequest(
                    savedInstanceState.getInt(STATE_CLONE_USER),
                    source,
                    savedInstanceState.getBoolean(STATE_CLONE_SHORTCUT)
                )
            }
            initViewPager()
            initOverview(savedInstanceState?.getBoolean(STATE_SPACE_TAB) == true)
            initSpaceRename()
            viewBinding.fab.setOnClickListener {
                val userId = if (viewBinding.spaceTab.isSelected) currentUser else spaceIds.lastOrNull()
                if (userId != null) openAppPicker(userId)
            }

            
            checkStoragePermission()

            

            try {
                BlackBoxCore.get().onAfterMainActivityOnCreate(this)
            } catch (e: Exception) {
                Log.e(TAG, "Error in onAfterMainActivityOnCreate: ${e.message}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Critical error in onCreate: ${e.message}")
            
            showErrorDialog("Failed to initialize app: ${e.message}")
        }
    }

    override fun onResume() {
        super.onResume()
        if (viewBinding.overview.adapter != null) refreshOverview()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(STATE_SPACE_TAB, viewBinding.spaceTab.isSelected)
        outState.putBoolean(STATE_PICKER_OPEN, pickerOpen)
        pendingClone?.let {
            outState.putString(STATE_CLONE_SOURCE, it.source)
            outState.putInt(STATE_CLONE_USER, it.userId)
            outState.putBoolean(STATE_CLONE_SHORTCUT, it.addShortcut)
        }
        super.onSaveInstanceState(outState)
    }

    private fun checkStoragePermission() {
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                
                if (!android.os.Environment.isExternalStorageManager()) {
                    Log.w(TAG, "MANAGE_EXTERNAL_STORAGE permission not granted")
                    showStoragePermissionDialog()
                } else {
                    maybePromptInitialClonePermissions()
                }
            } else {
                
                if (androidx.core.content.ContextCompat.checkSelfPermission(
                                this,
                                android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                        ) != android.content.pm.PackageManager.PERMISSION_GRANTED ||
                                androidx.core.content.ContextCompat.checkSelfPermission(
                                        this,
                                        android.Manifest.permission.READ_EXTERNAL_STORAGE
                                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    Log.w(
                            TAG,
                            "Storage permissions not granted on Android ${android.os.Build.VERSION.SDK_INT}"
                    )
                    requestLegacyStoragePermission()
                } else {
                    maybePromptInitialClonePermissions()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking storage permission: ${e.message}")
        }
    }

    private fun requestLegacyStoragePermission() {
        try {
            androidx.core.app.ActivityCompat.requestPermissions(
                    this,
                    arrayOf(
                            android.Manifest.permission.READ_EXTERNAL_STORAGE,
                            android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                    ),
                    STORAGE_PERMISSION_REQUEST_CODE
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error requesting storage permission: ${e.message}")
        }
    }

    override fun onRequestPermissionsResult(
            requestCode: Int,
            permissions: Array<out String>,
            grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == STORAGE_PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() &&
                            grantResults.all {
                                it == android.content.pm.PackageManager.PERMISSION_GRANTED
                            }
            ) {
                Log.d(TAG, "Storage permissions granted")
            } else {
                Log.w(TAG, "Storage permissions denied")
            }
            maybePromptInitialClonePermissions()
        }
    }

    private fun showStoragePermissionDialog() {
        try {
            MaterialDialog(this).show {
                title(text = "파일 접근 권한이 필요해요")
                message(
                        text =
                                "복제한 앱이 제대로 동작하려면 '모든 파일 접근' 권한이 필요합니다. 다음 화면에서 허용해 주세요."
                )
                positiveButton(text = "허용하러 가기") { openAllFilesAccessSettings() }
                negativeButton(text = "나중에") { Log.w(TAG, "User postponed storage permission") }
                cancelable(false)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error showing storage permission dialog: ${e.message}")
        }
    }

    private fun openAllFilesAccessSettings() {
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                val intent =
                        Intent(
                                android.provider.Settings
                                        .ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION
                        )
                intent.data = Uri.parse("package:$packageName")
                storagePermissionResult.launch(intent)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error opening storage settings: ${e.message}")
            
            try {
                val intent =
                        Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                storagePermissionResult.launch(intent)
            } catch (e2: Exception) {
                Log.e(TAG, "Error opening fallback storage settings: ${e2.message}")
            }
        }
    }

    private val storagePermissionResult =
            registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                try {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                        if (android.os.Environment.isExternalStorageManager()) {
                            Log.d(TAG, "Storage permission granted!")
                            maybePromptInitialClonePermissions()
                        } else {
                            Log.w(TAG, "Storage permission still not granted")
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error handling storage permission result: ${e.message}")
                }
            }

    private val initialPermissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
        }

    private fun maybePromptInitialClonePermissions() {
        if (isFinishing || isDestroyed) return
        if (!app.ururu.util.ClonePermissionHelper.shouldPromptInitialPermissions(this)) return
        val missing = app.ururu.util.ClonePermissionHelper.getMissingClonePermissions(this)
        if (missing.isEmpty()) return
        app.ururu.util.ClonePermissionHelper.markInitialPermissionsPrompted(this)
        AlertDialog.Builder(this)
            .setTitle(R.string.clone_permissions_dialog_title)
            .setMessage(R.string.clone_permissions_dialog_message)
            .setPositiveButton(R.string.clone_permissions_grant_now) { _, _ ->
                initialPermissionsLauncher.launch(missing.toTypedArray())
            }
            .setNegativeButton(R.string.clone_permissions_open_settings) { _, _ ->
                app.ururu.util.ClonePermissionHelper.openAppPermissionSettings(this)
            }
            .setNeutralButton(R.string.cancel, null)
            .show()
    }

    
    private fun showErrorDialog(message: String) {
        try {
            MaterialDialog(this).show {
                title(text = "오류")
                message(text = message)
                positiveButton(text = "확인") { finish() }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error showing error dialog: ${e.message}")
            finish()
        }
    }

    private fun initSpaceRename() {
        updateUserRemark(currentUser)
        viewBinding.renameSpace.setOnClickListener {
            val userId = currentUser
            val oldName = AppManager.spaceName(this, userId)
            MaterialDialog(this).show {
                title(res = R.string.userRemark)
                input(
                    hintRes = R.string.userRemark,
                    prefill = AppManager.spaceName(this@MainActivity, userId)
                ) { _, input ->
                    AppManager.mRemarkSharedPreferences.edit {
                        putString("Remark$userId", input.toString().trim())
                    }
                    updateUserRemark(currentUser)
                    val newName = AppManager.spaceName(this@MainActivity, userId)
                    refreshOverview()
                    lifecycleScope.launch(Dispatchers.IO) {
                        for (app in overviewRepository.getVmInstalledApps(userId)) {
                            ensureActive()
                            ShortcutUtil.updateDefaultName(
                                this@MainActivity, userId, app.packageName, app.name, oldName, app.name, newName
                            )
                        }
                    }
                }
                positiveButton(res = R.string.done)
                negativeButton(res = R.string.cancel)
            }
        }
    }

    private fun initViewPager() {
        try {
            mViewPagerAdapter = ViewPagerAdapter(this)
            viewBinding.viewPager.adapter = mViewPagerAdapter
            updateSpacePages(BlackBoxCore.get().users.map { it.id })
            viewBinding.viewPager.offscreenPageLimit = 1
            viewBinding.previousSpace.setOnClickListener {
                viewBinding.viewPager.currentItem--
            }
            viewBinding.nextSpace.setOnClickListener {
                viewBinding.viewPager.currentItem++
            }
            updateSpaceNavigation()
            viewBinding.viewPager.registerOnPageChangeCallback(
                    object : ViewPager2.OnPageChangeCallback() {
                        override fun onPageSelected(position: Int) {
                            try {
                                super.onPageSelected(position)
                                currentUser = spaceIds.getOrNull(position) ?: return
                                updateUserRemark(currentUser)
                                updateSpaceNavigation()
                            } catch (e: Exception) {
                                Log.e(TAG, "Error in onPageSelected: ${e.message}")
                            }
                        }
                    }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error in initViewPager: ${e.message}")
        }
    }

    private fun initOverview(openSpaceTab: Boolean) {
        viewBinding.overview.layoutManager = LinearLayoutManager(this)
        viewBinding.overview.adapter = overviewAdapter
        viewBinding.overviewTab.setOnClickListener {
            showSpaceTab(false)
            refreshOverview()
        }
        viewBinding.spaceTab.setOnClickListener { showSpaceTab(true) }
        showSpaceTab(openSpaceTab)
        viewBinding.overviewState.showLoading()
        viewBinding.fab.isEnabled = false
    }

    private fun refreshOverview() {
        overviewJob?.cancel()
        overviewJob = lifecycleScope.launch {
            val (installedSpaces, rows) = withContext(Dispatchers.IO) {
                val ids = BlackBoxCore.get().users.map { it.id }
                val overview = buildList {
                    for (id in ids.sortedDescending()) {
                        ensureActive()
                        val apps = overviewRepository.getVmInstalledApps(id)
                        if (apps.isEmpty()) continue
                        add(OverviewRow.Space(id, AppManager.spaceName(this@MainActivity, id), apps.size))
                        apps.forEach { add(OverviewRow.App(id, it)) }
                    }
                }
                ids to overview
            }
            updateSpacePages(installedSpaces)
            updateAddButton()
            val newestSpace = rows.firstOrNull()?.userId
            val addedSpace = newestSpace != null &&
                newestSpace > (overviewAdapter.currentList.firstOrNull()?.userId ?: -1)
            overviewAdapter.submitList(rows) {
                if (addedSpace) viewBinding.overview.scrollToPosition(0)
            }
            val spaces = rows.count { it is OverviewRow.Space }
            val appCount = rows.size - spaces
            viewBinding.toolbarLayout.toolbar.subtitle = if (appCount > 0) {
                getString(R.string.main_summary_subtitle, appCount, spaces)
            } else {
                null
            }
            if (rows.isEmpty()) {
                viewBinding.overviewState.showEmpty(R.string.no_clones_yet)
            } else {
                viewBinding.overviewState.showContent()
            }
        }
    }

    private fun showSpaceTab(showSpace: Boolean) {
        viewBinding.spaceTab.isSelected = showSpace
        viewBinding.overviewTab.isSelected = !showSpace
        viewBinding.spacePage.visibility = if (showSpace) View.VISIBLE else View.INVISIBLE
        viewBinding.overviewPage.isVisible = !showSpace
        spaceBackCallback.isEnabled = showSpace
    }

    private fun showSpace(userId: Int) {
        if (selectSpace(userId)) showSpaceTab(true)
    }

    private fun selectSpace(userId: Int): Boolean {
        val index = spaceIds.indexOf(userId)
        if (index < 0) return false
        viewBinding.viewPager.setCurrentItem(index, false)
        return true
    }

    internal fun launchClone(packageName: String, userId: Int) {
        if (installingClone || pendingClone != null) {
            toast(R.string.clone_in_progress)
            return
        }
        if (launchJob?.isActive == true || mutationJob?.isActive == true) return
        launchJob = lifecycleScope.launch {
            showLoading()
            try {
                val launched = withContext(Dispatchers.IO) {
                    BlackBoxCore.get().launchApk(packageName, userId)
                }
                app.ururu.util.LocalLogCollector.recordEvent(
                    this@MainActivity,
                    "Launch",
                    "pkg=$packageName userId=$userId launched=$launched"
                )
                if (!launched) toast(R.string.start_fail)
            } catch (e: RuntimeException) {
                Log.w(TAG, "Could not launch $packageName in space $userId", e)
                app.ururu.util.LocalLogCollector.recordEvent(
                    this@MainActivity,
                    "LaunchException",
                    "pkg=$packageName userId=$userId err=${e.message}"
                )
                toast(R.string.start_fail)
            } finally {
                hideLoading()
            }
        }
    }

    private fun showCloneMenu(anchor: View, row: OverviewRow.App) {
        PopupMenu(this, anchor).apply {
            menu.add(0, R.id.app_rename, 0, R.string.rename_clone)
            menu.add(0, R.id.app_shortcut, 1, R.string.app_shortcut)
            menu.add(0, R.id.app_remove, 2, R.string.app_remove)
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    R.id.app_rename -> CloneDialogs.rename(this@MainActivity, row.app) { name ->
                        changeClone(row.userId) { overviewRepository.renameClone(row.app, row.userId, name) }
                    }
                    R.id.app_shortcut -> ShortcutUtil.createShortcut(this@MainActivity, row.userId, row.app)
                    R.id.app_remove -> CloneDialogs.delete(this@MainActivity, row.app) {
                        changeClone(row.userId) { overviewRepository.deleteClone(row.app.packageName, row.userId) }
                    }
                    else -> return@setOnMenuItemClickListener false
                }
                true
            }
        }.show()
    }

    private fun changeClone(userId: Int, operation: () -> String) {
        if (mutationJob?.isActive == true || installingClone) return
        mutationJob = lifecycleScope.launch {
            showLoading()
            try {
                toast(withContext(Dispatchers.IO) { operation() })
                supportFragmentManager.fragments.filterIsInstance<AppsFragment>()
                    .firstOrNull { it.userID == userId }?.refreshApps()
                refreshOverview()
            } finally {
                hideLoading()
            }
        }
    }

    private fun openAppPicker(userId: Int) {
        if (pickerOpen || installingClone || pendingClone != null || !selectSpace(userId)) return
        pickerOpen = true
        updateAddButton()
        val intent = Intent(this, ListActivity::class.java).putExtra("userID", userId)
        apkPathResult.launch(intent)
    }

    private fun updateAddButton() {
        viewBinding.fab.isEnabled = !pickerOpen && !installingClone && pendingClone == null
    }

    private fun toggleFreeze() {
        if (AppFreezeManager.isGlobalAutoFreezeEnabled()) {
            AppFreezeManager.setGlobalAutoFreezeEnabled(false)
            invalidateOptionsMenu()
            toast(R.string.auto_freeze_master_disabled)
        } else {
            AlertDialog.Builder(this)
                .setTitle(R.string.auto_freeze_toggle_title)
                .setMessage(R.string.auto_freeze_toggle_message)
                .setPositiveButton(R.string.enable) { _, _ ->
                    AppFreezeManager.setGlobalAutoFreezeEnabled(true)
                    invalidateOptionsMenu()
                    toast(R.string.auto_freeze_master_enabled)
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }

    fun scanUser() = refreshOverview()

    private fun updateSpacePages(installedIds: List<Int>) {
        val newIds = installedIds.sorted() + ((installedIds.maxOrNull() ?: -1) + 1)
        if (spaceIds == newIds) return
        val selectedId = pendingClone?.userId ?: currentUser
        val index = newIds.indexOf(selectedId).takeIf { it >= 0 }
            ?: viewBinding.viewPager.currentItem.coerceAtMost(newIds.lastIndex)
        spaceIds = newIds
        mViewPagerAdapter.replaceSpaces(newIds)
        viewBinding.viewPager.setCurrentItem(index, false)
        currentUser = newIds[index]
        updateUserRemark(currentUser)
        updateSpaceNavigation()
    }

    private fun updateSpaceNavigation() {
        val position = viewBinding.viewPager.currentItem
        viewBinding.previousSpace.isEnabled = position > 0
        viewBinding.nextSpace.isEnabled = position < mViewPagerAdapter.itemCount - 1
    }

    private fun updateUserRemark(userId: Int) {
        viewBinding.spaceName.text = AppManager.spaceName(this, userId)
    }

    private val apkPathResult =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            pickerOpen = false
            updateAddButton()
            if (result.resultCode != RESULT_OK) return@registerForActivityResult
            val data = result.data ?: return@registerForActivityResult
            val source = data.getStringExtra("source") ?: return@registerForActivityResult
            val userId = data.getIntExtra("userID", 0)
            pendingClone = CloneRequest(userId, source, data.getBooleanExtra(ListActivity.EXTRA_ADD_SHORTCUT, false))
            updateAddButton()
            showSpace(userId)
            val targetFragment = supportFragmentManager.fragments
                .filterIsInstance<AppsFragment>()
                .firstOrNull { it.userID == userId && it.isResumed }
            if (targetFragment != null) {
                deliverInstall(targetFragment)
            } else {
                showLoading()
            }
        }

    internal fun deliverInstall(fragment: AppsFragment) {
        val request = pendingClone?.takeIf { it.userId == fragment.userID } ?: return
        pendingClone = null
        installingClone = true
        updateAddButton()
        fragment.installApk(request.source, request.addShortcut)
    }

    internal fun onInstallFinished() {
        installingClone = false
        updateAddButton()
        hideLoading()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        try {
            menuInflater.inflate(R.menu.menu_main, menu)
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error creating options menu: ${e.message}")
            return false
        }
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        menu.findItem(R.id.main_freeze)?.isChecked = AppFreezeManager.isGlobalAutoFreezeEnabled()
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        try {
            when (item.itemId) {
                R.id.main_freeze -> toggleFreeze()
                R.id.main_setting -> {
                    SettingActivity.start(this)
                }
            }

            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error handling menu item selection: ${e.message}")
            return false
        }
    }
}
