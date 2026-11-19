package com.tertiaryinfotech.tapcard

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tertiaryinfotech.tapcard.ui.AuthScreen
import com.tertiaryinfotech.tapcard.ui.LoadingScreen
import com.tertiaryinfotech.tapcard.ui.LockScreen
import com.tertiaryinfotech.tapcard.ui.RootScreen
import com.tertiaryinfotech.tapcard.ui.WelcomeScreen
import com.tertiaryinfotech.tapcard.ui.theme.TapcardTheme
import com.tertiaryinfotech.tapcard.util.Appearance
import com.tertiaryinfotech.tapcard.vm.CardViewModel

// FragmentActivity (a ComponentActivity) because BiometricPrompt needs one.
class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: CardViewModel = viewModel()
            val dark = when (vm.appearance) {
                Appearance.SYSTEM -> isSystemInDarkTheme()
                Appearance.LIGHT -> false
                Appearance.DARK -> true
            }

            // Re-lock after time away (Settings → Security).
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> vm.onAppBackgrounded()
                        Lifecycle.Event.ON_START -> vm.onAppForegrounded()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            TapcardTheme(darkTheme = dark) {
                when {
                    vm.showAuth && vm.authLanding -> WelcomeScreen(vm)
                    vm.showAuth -> AuthScreen(vm)
                    vm.isLocked -> LockScreen(vm)
                    vm.isBooting -> LoadingScreen()
                    else -> RootScreen(vm)
                }
            }
        }
    }
}
