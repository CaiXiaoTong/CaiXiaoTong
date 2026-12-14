package io.github.caixiaotong

import androidx.activity.ComponentActivity
import androidx.lifecycle.ViewModelProvider

class HiltUiTestActivity : ComponentActivity() {
    override val defaultViewModelProviderFactory: ViewModelProvider.Factory by lazy {
        (application as YktApplication).appKoin.get()
    }
}
