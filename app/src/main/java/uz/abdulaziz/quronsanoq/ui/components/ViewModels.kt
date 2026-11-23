package uz.abdulaziz.quronsanoq.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import uz.abdulaziz.quronsanoq.AppContainer
import uz.abdulaziz.quronsanoq.QuronApp

/** Konteynerdan bog'liqliklarni olib ViewModel yaratadi (Hilt'siz qo'lda DI). */
@Composable
inline fun <reified VM : ViewModel> appViewModel(
    key: String? = null,
    crossinline create: (AppContainer) -> VM
): VM {
    val container = (LocalContext.current.applicationContext as QuronApp).container
    return viewModel(
        key = key,
        factory = viewModelFactory { initializer { create(container) } }
    )
}

@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as QuronApp).container
