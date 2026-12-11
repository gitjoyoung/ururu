package app.ururu.util

import app.ururu.data.AppsRepository
import app.ururu.data.GmsRepository

import app.ururu.view.apps.AppsFactory
import app.ururu.view.gms.GmsFactory
import app.ururu.view.list.ListFactory



object InjectionUtil {

    private val appsRepository = AppsRepository()



    private val gmsRepository = GmsRepository()


    fun getAppsFactory() : AppsFactory {
        return AppsFactory(appsRepository)
    }

    fun getListFactory(): ListFactory {
        return ListFactory(appsRepository)
    }


    fun getGmsFactory():GmsFactory{
        return GmsFactory(gmsRepository)
    }

}