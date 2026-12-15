package ma.qallidi.hadir

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class HadirApp : Application() {

    @Inject lateinit var startup: Startup

    override fun onCreate() {
        super.onCreate()
        startup.run()
    }
}
