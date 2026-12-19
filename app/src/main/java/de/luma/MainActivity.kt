package de.luma

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import de.luma.ui.*
import de.luma.update.UpdateViewModel

class MainActivity : ComponentActivity() {
    private val vm by viewModels<LearningViewModel>()
    private val updates by viewModels<UpdateViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { LumaApp(vm, if (BuildConfig.APPLICATION_ID == "de.luma") updates else null) }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshDay()
    }
}
