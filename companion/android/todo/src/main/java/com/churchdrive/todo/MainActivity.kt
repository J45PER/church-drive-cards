package com.churchdrive.todo

import android.os.Bundle
import androidx.activity.ComponentActivity
import com.churchdrive.app.ui.installExitGuard
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.churchdrive.app.ui.ChurchDriveTheme
import com.churchdrive.app.ui.SignInForm
import com.churchdrive.app.ui.TodoDeepLink

/** Church Drive To-Do: sign in to the house, pick a list, tick tasks off, add new ones. */
class MainActivity : ComponentActivity() {
    private val vm: TodoModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        readLink(intent)
        val exitGuard = installExitGuard()
        setContent {
            ChurchDriveTheme {
                com.churchdrive.app.ui.ExitGuardDialog(exitGuard, "Clive Tasks")
                Surface(modifier = Modifier.fillMaxSize(), color = com.churchdrive.app.ui.pageColour(), contentColor = MaterialTheme.colorScheme.onBackground) {
                    if (!vm.signedIn) {
                        SignInForm(
                            title = "Clive Tasks",
                            blurb = "Sign in with your Home Assistant login.",
                            busy = vm.busy, needCode = vm.needCode, error = vm.loginError, changeAddress = true,
                            onLogin = vm::login, onCode = vm::submitCode,
                        )
                    } else {
                        androidx.compose.runtime.CompositionLocalProvider(com.churchdrive.app.ui.LocalHaApi provides vm.haApi) { TodoApp(vm) }
                    }
                }
            }
            com.churchdrive.app.ui.BrandSplash(com.churchdrive.app.ui.LogoKind.Todo, "Tasks")
        }
    }

    /** The task the Church Drive app's Home page asked to open (its list and uid), if this intent has one. */
    private fun readLink(intent: android.content.Intent?) {
        // The house's "Google connected" page sends people back here (clivetasks://calendar): show the new account.
        if (intent?.data?.scheme == "clivetasks") {
            intent.data = null
            vm.calendar.load()
        }
        if (intent?.getBooleanExtra(TodoDeepLink.EXTRA_SHOP, false) == true) {
            intent.removeExtra(TodoDeepLink.EXTRA_SHOP)
            vm.openShoppingMode()
        }
        intent?.getStringExtra(TodoDeepLink.EXTRA_TAB)?.let { name ->
            intent.removeExtra(TodoDeepLink.EXTRA_TAB)
            vm.openTab(name)
        }
        val list = intent?.getStringExtra(TodoDeepLink.EXTRA_LIST) ?: return
        val uid = intent.getStringExtra(TodoDeepLink.EXTRA_UID) ?: return
        vm.openFromLink(list, uid)
        intent.removeExtra(TodoDeepLink.EXTRA_LIST)
        intent.removeExtra(TodoDeepLink.EXTRA_UID)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readLink(intent)
    }

    override fun onResume() {
        super.onResume()
        // Back from the browser (Microsoft or Google sign-in): check at once rather than waiting for the next poll.
        if (vm.signedIn) vm.calendar.checkOutlook()
    }

    override fun onStart() {
        super.onStart()
        vm.onForeground()
    }

    override fun onStop() {
        super.onStop()
        // When it went away, so coming back after a minute or more reads the house again.
        vm.onBackground()
    }
}
