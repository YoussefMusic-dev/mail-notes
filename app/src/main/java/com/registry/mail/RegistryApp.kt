package com.registry.mail

import android.app.Application
import com.registry.mail.data.Graph
import com.registry.mail.work.Work
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

class RegistryApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Locale.setDefault(Locale("ar"))
        Work.ensureChannel(this)
        Work.schedule(this)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Graph.repo(this@RegistryApp).seedIfNeeded()
            } catch (t: Throwable) {
            }
        }
    }
}
