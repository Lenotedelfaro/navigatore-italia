package it.navigatore.italia

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.utils.Utils
import org.maplibre.android.MapLibre

/** Il motore della navigazione è uno solo, per lo schermo del telefono e per quello dell'auto: resta acceso finché lo usa almeno uno dei due. */
class App : Application(), ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
    private val chi = HashSet<Any>()

    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        Utils.init()
        Gltfio.init()
        DalSito.apri(this)
    }

    /** Il motore, per [per]: una schermata del telefono oppure il collegamento con l'auto. */
    fun motore(per: Any): Motore { chi += per; return ViewModelProvider(this, ViewModelProvider.AndroidViewModelFactory.getInstance(this))[Motore::class.java] }
    /** [per] non lo usa più. Con [rinasce] vero sta per tornare, per esempio perché il telefono è stato girato. */
    fun lascia(per: Any, rinasce: Boolean = false) { chi -= per; if (chi.isEmpty() && !rinasce) viewModelStore.clear() }
}
