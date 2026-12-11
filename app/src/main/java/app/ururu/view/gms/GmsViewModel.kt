package app.ururu.view.gms

import androidx.lifecycle.MutableLiveData
import app.ururu.bean.GmsBean
import app.ururu.bean.GmsInstallBean
import app.ururu.data.GmsRepository
import app.ururu.view.base.BaseViewModel


class GmsViewModel(private val mRepo: GmsRepository) : BaseViewModel() {

    val mInstalledLiveData = MutableLiveData<List<GmsBean>>()

    val mUpdateInstalledLiveData = MutableLiveData<GmsInstallBean>()

    fun getInstalledUser() {
        launchOnUI {
            mRepo.getGmsInstalledList(mInstalledLiveData)
        }
    }

    fun installGms(userID: Int) {
        launchOnUI {
            mRepo.installGms(userID,mUpdateInstalledLiveData)
        }
    }

    fun uninstallGms(userID: Int) {
        launchOnUI {
            mRepo.uninstallGms(userID,mUpdateInstalledLiveData)
        }
    }

    fun wipeGms(userID: Int) {
        launchOnUI {
            mRepo.wipeGms(userID, mUpdateInstalledLiveData)
        }
    }
}