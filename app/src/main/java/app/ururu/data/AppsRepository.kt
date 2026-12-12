package app.ururu.data

import android.content.pm.ApplicationInfo
import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import androidx.lifecycle.MutableLiveData
import java.io.File
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.utils.AbiUtils
import app.ururu.R
import app.ururu.app.App
import app.ururu.app.AppManager
import app.ururu.bean.AppInfo
import app.ururu.bean.InstalledAppBean
import app.ururu.util.MemoryManager
import app.ururu.util.ShortcutUtil
import app.ururu.util.getString


class AppsRepository {
    val TAG: String = "AppsRepository"
    private var mInstalledList = mutableListOf<AppInfo>()

    
    private fun safeLoadAppLabel(applicationInfo: ApplicationInfo): String {
        return try {
            BlackBoxCore.getPackageManager().getApplicationLabel(applicationInfo).toString()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load label for ${applicationInfo.packageName}: ${e.message}")
            applicationInfo.packageName 
        }
    }

    
    private fun safeLoadAppIcon(
            applicationInfo: ApplicationInfo
    ): android.graphics.drawable.Drawable? {
        return try {
            
            if (MemoryManager.shouldSkipIconLoading()) {
                Log.w(
                        TAG,
                        "Memory usage high (${MemoryManager.getMemoryUsagePercentage()}%), skipping icon for ${applicationInfo.packageName}"
                )
                return null
            }

            val icon = BlackBoxCore.getPackageManager().getApplicationIcon(applicationInfo)

            
            if (icon is android.graphics.drawable.BitmapDrawable) {
                val bitmap = icon.bitmap
                
                if (bitmap.width > 96 || bitmap.height > 96) {
                    try {
                        val scaledBitmap =
                                android.graphics.Bitmap.createScaledBitmap(bitmap, 96, 96, true)
                        android.graphics.drawable.BitmapDrawable(
                                BlackBoxCore.getPackageManager()
                                        .getResourcesForApplication(applicationInfo.packageName),
                                scaledBitmap
                        )
                    } catch (e: Exception) {
                        Log.w(
                                TAG,
                                "Failed to scale icon for ${applicationInfo.packageName}: ${e.message}"
                        )
                        icon
                    }
                } else {
                    icon
                }
            } else {
                icon
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load icon for ${applicationInfo.packageName}: ${e.message}")
            null 
        }
    }

    fun previewInstallList() {
        try {
            synchronized(mInstalledList) {
                val installedApplications: List<ApplicationInfo> =
                        BlackBoxCore.getPackageManager().getInstalledApplications(0)
                val installedList = mutableListOf<AppInfo>()

                for (installedApplication in installedApplications) {
                    try {
                        val file = File(installedApplication.sourceDir)

                        if ((installedApplication.flags and ApplicationInfo.FLAG_SYSTEM) != 0)
                                continue

                        if (!AbiUtils.isSupport(file)) continue

                        
                        if (BlackBoxCore.get().isBlackBoxApp(installedApplication.packageName)) {
                            Log.d(
                                    TAG,
                                    "Filtering out BlackBox app: ${installedApplication.packageName}"
                            )
                            continue
                        }


                        val info =
                                AppInfo(
                                        safeLoadAppLabel(installedApplication),
                                        safeLoadAppIcon(
                                                installedApplication
                                        ), 
                                        installedApplication.packageName,
                                        installedApplication.sourceDir
                                )
                        installedList.add(info)
                    } catch (e: Exception) {
                        Log.e(
                                TAG,
                                "Error processing app ${installedApplication.packageName}: ${e.message}"
                        )
                    }
                }
                this.mInstalledList.clear()
                this.mInstalledList.addAll(installedList)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in previewInstallList: ${e.message}")
        }
    }

    fun getInstalledAppList(
            userID: Int,
            loadingLiveData: MutableLiveData<Boolean>,
            appsLiveData: MutableLiveData<List<InstalledAppBean>>
    ) {
        try {
            loadingLiveData.postValue(true)
            synchronized(mInstalledList) {
                if (mInstalledList.isEmpty()) {
                    previewInstallList()
                }
                val blackBoxCore = BlackBoxCore.get()
                Log.d(TAG, mInstalledList.joinToString(","))
                val newInstalledList =
                        mInstalledList.map {
                            InstalledAppBean(
                                    it.name,
                                    it.icon, 
                                    it.packageName,
                                    it.sourceDir,
                                    blackBoxCore.isInstalled(it.packageName, userID)
                            )
                        }
                appsLiveData.postValue(newInstalledList)
                loadingLiveData.postValue(false)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in getInstalledAppList: ${e.message}")
            loadingLiveData.postValue(false)
            appsLiveData.postValue(emptyList())
        }
    }

    fun getVmInstalledApps(userId: Int): List<AppInfo> {
        return try {
            
            if (MemoryManager.isMemoryCritical()) {
                Log.w(
                        TAG,
                        "Memory critical (${MemoryManager.getMemoryUsagePercentage()}%), forcing garbage collection"
                )
                MemoryManager.forceGarbageCollectionIfNeeded()
            }

            val blackBoxCore = BlackBoxCore.get()

            
            val sortListData = AppManager.mRemarkSharedPreferences.getString("AppList$userId", "")
            val sortList = sortListData?.split(",")

            
            var applicationList: List<ApplicationInfo>? = null
            var retryCount = 0
            val maxRetries = 3

            while (applicationList == null && retryCount < maxRetries) {
                try {
                    applicationList = blackBoxCore.getInstalledApplications(0, userId)
                    if (applicationList == null) {
                        Log.w(
                                TAG,
                                "getVmInstallList: Attempt ${retryCount + 1} returned null, retrying..."
                        )
                        retryCount++
                        Thread.sleep(100) 
                    }
                } catch (e: Exception) {
                    Log.e(
                            TAG,
                            "getVmInstallList: Error getting applications on attempt ${retryCount + 1}: ${e.message}"
                    )
                    retryCount++
                    if (retryCount < maxRetries) {
                        Thread.sleep(200) 
                    }
                }
            }

            
            if (applicationList == null) {
                Log.e(
                        TAG,
                        "getVmInstallList: applicationList is null for userId=$userId after $maxRetries attempts"
                )
                return emptyList()
            }

            
            Log.d(
                    TAG,
                    "getVmInstallList: userId=$userId, applicationList.size=${applicationList.size}"
            )
            if (applicationList.isNotEmpty()) {
                Log.d(TAG, "First app: ${applicationList.first().packageName}")
            } else {
                Log.w(TAG, "getVmInstallList: No applications found for userId=$userId")
            }

            val appInfoList = mutableListOf<AppInfo>()

            
            val sortedApplicationList =
                    if (!sortList.isNullOrEmpty()) {
                        try {
                            applicationList.sortedWith(AppsSortComparator(sortList))
                        } catch (e: Exception) {
                            Log.e(TAG, "getVmInstallList: Error sorting applications: ${e.message}")
                            applicationList 
                        }
                    } else {
                        applicationList
                    }

            
            sortedApplicationList.forEachIndexed { index, applicationInfo ->
                try {
                    
                    if (index > 0 && index % 25 == 0) {
                        if (MemoryManager.isMemoryCritical()) {
                            Log.w(TAG, "Memory critical during processing, forcing GC")
                            MemoryManager.forceGarbageCollectionIfNeeded()
                        }
                    }

                    
                    if (applicationInfo == null) {
                        Log.w(
                                TAG,
                                "getVmInstallList: Skipping null applicationInfo at index $index"
                        )
                        return@forEachIndexed
                    }

                    
                    if (applicationInfo.packageName.isNullOrBlank()) {
                        Log.w(
                                TAG,
                                "getVmInstallList: Skipping app with null/blank package name at index $index"
                        )
                        return@forEachIndexed
                    }

                    val info =
                            AppInfo(
                                    AppManager.cloneName(userId, applicationInfo.packageName, safeLoadAppLabel(applicationInfo)),
                                    safeLoadAppIcon(
                                            applicationInfo
                                    ), 
                                    applicationInfo.packageName,
                                    applicationInfo.sourceDir ?: ""
                            )

                    appInfoList.add(info)

                    
                    if (index > 0 && index % 50 == 0) {
                        Log.d(
                                TAG,
                                "getVmInstallList: Processed $index/${sortedApplicationList.size} apps - ${MemoryManager.getMemoryInfo()}"
                        )
                    }
                } catch (e: Exception) {
                    Log.e(
                            TAG,
                            "getVmInstallList: Error processing app at index $index (${applicationInfo?.packageName}): ${e.message}"
                    )
                    
                }
            }

            Log.d(
                    TAG,
                    "getVmInstallList: processed ${appInfoList.size} apps - ${MemoryManager.getMemoryInfo()}"
            )

            
            
            if (appInfoList.isEmpty()) {
                Log.d(
                        TAG,
                        "getVmInstallList: No virtual apps found for userId=$userId, showing empty list (correct for new users)"
                )
            } else {
                Log.d(
                        TAG,
                        "getVmInstallList: Showing ${appInfoList.size} virtual apps for userId=$userId"
                )
            }

            
            appInfoList
        } catch (e: Exception) {
            Log.e(TAG, "Error in getVmInstalledApps", e)
            emptyList()
        }
    }

    data class InstallOutcome(val message: String, val shortcutApp: AppInfo? = null)

    fun installApk(source: String, userId: Int, addShortcut: Boolean): InstallOutcome {
        return try {
            val normalizedSource = normalizeApkSource(source)
            val parsedUri = runCatching { Uri.parse(normalizedSource) }.getOrNull()
            val scheme = parsedUri?.scheme
            val looksLikeApkPath =
                    normalizedSource.endsWith(".apk", ignoreCase = true) ||
                            normalizedSource.contains(".apk?", ignoreCase = true) ||
                            normalizedSource.endsWith(".apks", ignoreCase = true) ||
                            normalizedSource.contains(".apks?", ignoreCase = true)
            val localFile = if (scheme.isNullOrEmpty()) File(normalizedSource) else null
            val isLocalFilePath = localFile?.exists() == true || looksLikeApkPath
            val isContentOrFileUri = scheme == ContentResolver.SCHEME_CONTENT || scheme == ContentResolver.SCHEME_FILE

            Log.i(
                TAG,
                "installApk: userId=$userId scheme=${scheme ?: "<none>"} " +
                    "isContentOrFileUri=$isContentOrFileUri isLocalFilePath=$isLocalFilePath " +
                    "source=$normalizedSource"
            )

            
            if (normalizedSource.contains("blackbox") ||
                            normalizedSource.contains("niunaijun") ||
                            normalizedSource.contains("vspace") ||
                            normalizedSource.contains("virtual")
            ) {
                
                try {
                    val blackBoxCore = BlackBoxCore.get()
                    val hostPackageName = BlackBoxCore.getHostPkg()

                    // For local file paths we can pre-check the archive; for content/file Uris the core
                    // install path will still reject the host package after parsing.
                    if (isLocalFilePath) {
                        val file = localFile ?: File(normalizedSource)
                        if (file.exists()) {
                            val packageInfo =
                                    BlackBoxCore.getPackageManager()
                                            .getPackageArchiveInfo(file.absolutePath, 0)
                            if (packageInfo != null && packageInfo.packageName == hostPackageName) {
                                return InstallOutcome(getString(R.string.install_host_app_error))
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Could not verify if this is BlackBox app: ${e.message}")
                }
            }

            val blackBoxCore = BlackBoxCore.get()
            if (!isContentOrFileUri && !isLocalFilePath &&
                BlackBoxCore.getBPackageManager().serviceWithFallback?.isInstalled(normalizedSource, userId) == true
            ) {
                return InstallOutcome(getString(R.string.clone_already_installed))
            }

            val installResult = when {
                isContentOrFileUri && parsedUri != null -> {
                    blackBoxCore.installPackageAsUser(parsedUri, userId)
                }

                isLocalFilePath -> {
                    val file = localFile ?: File(normalizedSource)
                    blackBoxCore.installPackageAsUser(file, userId)
                }

                else -> {
                    // Treat as package-name cloning (installed-on-host -> install-by-system).
                    blackBoxCore.installPackageAsUser(normalizedSource, userId)
                }
            }

            if (!installResult.success) {
                app.ururu.util.LocalLogCollector.recordEvent(
                    App.getContext(),
                    "CloneFail",
                    "source=$normalizedSource userId=$userId msg=${installResult.msg}"
                )
                return InstallOutcome(getString(R.string.install_fail, installResult.msg))
            }

            val packageName = installResult.packageName
            app.ururu.util.LocalLogCollector.recordEvent(
                App.getContext(),
                "CloneSuccess",
                "pkg=$packageName userId=$userId"
            )
            updateAppSortList(userId, packageName, true)
            scanUser()

            val shortcutApp = if (addShortcut && !packageName.isNullOrBlank()) {
                runCatching {
                    val packageManager = BlackBoxCore.getBPackageManager()
                    val app = packageManager.getApplicationInfo(packageName, 0, userId)
                    if (app == null || packageManager.getLaunchIntentForPackage(packageName, userId) == null) {
                        null
                    } else {
                        AppInfo(safeLoadAppLabel(app), safeLoadAppIcon(app), packageName, app.sourceDir ?: "")
                    }
                }.onFailure { Log.w(TAG, "Could not prepare the shortcut for $packageName", it) }.getOrNull()
            } else {
                null
            }
            InstallOutcome(getString(R.string.install_success), shortcutApp)
        } catch (e: Exception) {
            Log.e(TAG, "Error installing APK: ${e.message}")
            app.ururu.util.LocalLogCollector.recordEvent(
                App.getContext(),
                "CloneException",
                "source=$source userId=$userId err=${e.message}"
            )
            InstallOutcome(getString(R.string.install_fail, e.message.orEmpty()))
        }
    }

    private fun normalizeApkSource(source: String): String {
        val s = source.trim()
        if (s.isEmpty()) return s

        // Some pickers/providers return malformed forms like:
        // - "content:/authority/..." (missing second slash)
        // - "/content:/authority/..." (File.absolutePath of the malformed form)
        if (s.startsWith("/content:/")) {
            return "content://" + s.removePrefix("/content:/")
        }
        if (s.startsWith("content:/") && !s.startsWith("content://")) {
            return "content://" + s.removePrefix("content:/")
        }
        if (s.startsWith("/file:/")) {
            return "file://" + s.removePrefix("/file:/")
        }
        if (s.startsWith("file:/") && !s.startsWith("file://")) {
            return "file://" + s.removePrefix("file:/")
        }
        return s
    }

    fun deleteClone(packageName: String, userId: Int): String = try {
        val service = checkNotNull(BlackBoxCore.getBPackageManager().serviceWithFallback)
        service.uninstallPackageAsUser(packageName, userId)
        check(!service.isInstalled(packageName, userId))

        AppManager.setCloneShortcutAllowed(userId, packageName, false)
        ShortcutUtil.disableDeletedClone(App.getContext(), userId, packageName)
        AppManager.saveCloneName(userId, packageName, "")
        updateAppSortList(userId, packageName, false)
        scanUser()
        getString(R.string.uninstall_success)
    } catch (e: Exception) {
        Log.w(TAG, "Could not delete $packageName in space $userId", e)
        getString(R.string.uninstall_fail)
    }

    fun renameClone(app: AppInfo, userId: Int, name: String): String = try {
        val service = checkNotNull(BlackBoxCore.getBPackageManager().serviceWithFallback)
        check(service.isInstalled(app.packageName, userId))
        val installed = checkNotNull(service.getApplicationInfo(app.packageName, 0, userId))
        val originalName = safeLoadAppLabel(installed)

        AppManager.saveCloneName(userId, app.packageName, name)
        val newName = AppManager.cloneName(userId, app.packageName, originalName)
        val context = App.getContext()
        val spaceName = AppManager.spaceName(context, userId)
        ShortcutUtil.updateDefaultName(context, userId, app.packageName, app.name, spaceName, newName, spaceName)
        getString(R.string.clone_rename_success)
    } catch (e: Exception) {
        Log.w(TAG, "Could not rename ${app.packageName} in space $userId", e)
        getString(R.string.clone_rename_failed)
    }

    fun clearApkData(packageName: String, userID: Int, resultLiveData: MutableLiveData<String>) {
        try {
            BlackBoxCore.get().clearPackage(packageName, userID)
            resultLiveData.postValue(getString(R.string.clear_success))
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing APK data: ${e.message}")
            resultLiveData.postValue("Clear failed: ${e.message}")
        }
    }

    
    private fun scanUser() {
        try {
            val blackBoxCore = BlackBoxCore.get()
            val userList = blackBoxCore.users

            if (userList.isEmpty()) {
                return
            }

            val id = userList.last().id

            if (blackBoxCore.getInstalledApplications(0, id).isEmpty()) {
                blackBoxCore.deleteUser(id)
                AppManager.mRemarkSharedPreferences.edit().apply {
                    remove("Remark$id")
                    remove("AppList$id")
                    apply()
                }
                scanUser()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in scanUser: ${e.message}")
        }
    }

    
    private fun updateAppSortList(userID: Int, pkg: String, isAdd: Boolean) {
        try {
            val savedSortList = AppManager.mRemarkSharedPreferences.getString("AppList$userID", "")

            val sortList = linkedSetOf<String>()
            if (savedSortList != null) {
                sortList.addAll(savedSortList.split(","))
            }

            if (isAdd) {
                sortList.add(pkg)
            } else {
                sortList.remove(pkg)
            }

            AppManager.mRemarkSharedPreferences.edit().apply {
                putString("AppList$userID", sortList.joinToString(","))
                apply()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error updating app sort list: ${e.message}")
        }
    }

    
    fun updateApkOrder(userID: Int, dataList: List<AppInfo>) {
        try {
            AppManager.mRemarkSharedPreferences.edit().apply {
                putString("AppList$userID", dataList.joinToString(",") { it.packageName })
                apply()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error updating APK order: ${e.message}")
        }
    }
}
