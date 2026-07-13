package sk.alfi.alfinotes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import sk.alfi.alfinotes.ui.AlfiNotesScreen
import sk.alfi.alfinotes.ui.AlfiNotesTheme
import sk.alfi.alfinotes.ui.MainViewModel
import sk.alfi.alfinotes.ui.MainViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = (application as AlfiNotesApp).repository
        setContent {
            AlfiNotesTheme {
                val model: MainViewModel = viewModel(factory = MainViewModelFactory(repository))
                AlfiNotesScreen(model = model)
            }
        }
    }
}
