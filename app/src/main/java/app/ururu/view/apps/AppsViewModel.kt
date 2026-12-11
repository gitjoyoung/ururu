package app.ururu.view.apps

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import app.ururu.bean.AppInfo
import app.ururu.data.AppsRepository
import app.ururu.view.base.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.niunaijun.blackbox.BlackBoxCore


class AppsViewModel(private val repo: AppsRepository) : BaseViewModel() {

    val appsLiveData = MutableLiveData<List<AppInfo>>()

    val resultLiveData = MutableLiveData<String>()
    val pendingInstall = MutableLiveData<AppsRepository.InstallOutcome?>()

    private var loadJob: Job? = null

    
    val updateSortLiveData = MutableLiveData<Boolean>()

    fun getInstalledApps(userId: Int) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            repeat(4) { attempt ->
                val (apps, ready) = withContext(Dispatchers.IO) {
                    repo.getVmInstalledApps(userId) to BlackBoxCore.get().isServicesAvailable
                }
                appsLiveData.value = apps
                if (ready || apps.isNotEmpty() || attempt == 3) return@launch
                delay(500)
            }
        }
    }

    fun install(source: String, userID: Int, addShortcut: Boolean) {
        launchOnUI {
            pendingInstall.postValue(repo.installApk(source, userID, addShortcut))
        }
    }

    fun unInstall(packageName: String, userID: Int) {
        launchOnUI {
            resultLiveData.postValue(repo.deleteClone(packageName, userID))
        }
    }

    fun clearApkData(packageName: String,userID: Int){
        launchOnUI {
            repo.clearApkData(packageName,userID,resultLiveData)
        }
    }

    fun rename(app: AppInfo, userId: Int, name: String) {
        launchOnUI {
            resultLiveData.postValue(repo.renameClone(app, userId, name))
        }
    }

    fun updateApkOrder(userID: Int,dataList:List<AppInfo>){
        launchOnUI {
            repo.updateApkOrder(userID,dataList)
        }
    }
}