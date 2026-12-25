package it.navigatore.italia

import android.app.Application
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.utils.Utils
import org.maplibre.android.MapLibre

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        Utils.init()
        Gltfio.init()
    }
}
