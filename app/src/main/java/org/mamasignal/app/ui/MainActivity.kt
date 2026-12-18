package org.mamasignal.app.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import org.mamasignal.app.MamaApp

val Berry = Color(0xFF8A1C4A)
val Blush = Color(0xFFFBE7EF)
val Pink = Color(0xFFF7B3CC)

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val crash = MamaApp.crashFile(this)
        if (crash.exists()) {
            // Show the last crash instead of starting the app, without touching the database or anything else that may have failed.
            val text = runCatching { crash.readText() }.getOrDefault("(could not read the crash report)")
            setContent {
                MamaTheme {
                    CrashScreen(
                        text = text,
                        onShare = {
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                            startActivity(Intent.createChooser(send, "Share crash report"))
                        },
                        onRetry = { crash.delete(); recreate() },
                    )
                }
            }
            return
        }
        setContent { MamaTheme { App(vm) } }
    }
}

@Composable
private fun CrashScreen(text: String, onShare: () -> Unit, onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("MamaSignal stopped last time", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Berry)
        Text("Please share this report with the developer, then try again.")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onShare, modifier = Modifier.weight(1f)) { Text("Share report") }
            OutlinedButton(onClick = onRetry, modifier = Modifier.weight(1f)) { Text("Try again") }
        }
        SelectionContainer(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            Text(text, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        }
    }
}


@Composable
fun App(vm: AppViewModel) {
    // Read signedIn first, every time. Compose only redraws this screen when a value it read last time changes.
    // Before 0.7.1 the check stopped at "not set up yet" and never read signedIn, so tapping "Save and start"
    // saved the details but the screen never moved on until the app was reopened.
    val signedIn = vm.signedIn
    val setUp = vm.pins.isSetUp
    if (!setUp || !signedIn) {
        if (!setUp) SetupScreen(vm) else SignInScreen(vm)
        return
    }
    val nav = rememberNavController()
    val idArg = listOf(navArgument("id") { type = NavType.LongType })
    NavHost(navController = nav, startDestination = "mothers") {
        composable("mothers") {
            MothersScreen(vm, onOpen = { nav.navigate("mother/$it") }, onRegister = { nav.navigate("register") }, onFacilities = { nav.navigate("facilities") }, onSettings = { nav.navigate("settings") })
        }
        composable("register") {
            RegisterScreen(vm, onBack = { nav.popBackStack() }, onOpen = { id -> nav.navigate("mother/$id") { popUpTo("mothers") } }, onCheck = { id -> nav.navigate("check/$id") { popUpTo("mothers") } })
        }
        composable("facilities") { FacilitiesScreen(vm, onBack = { nav.popBackStack() }) }
        composable("settings") { SettingsScreen(vm, onBack = { nav.popBackStack() }) }
        composable("mother/{id}", idArg) { e ->
            val id = e.arguments!!.getLong("id")
            MotherScreen(vm, id, onBack = { nav.popBackStack() }, onCheck = { nav.navigate("check/$id") }, onReferral = { nav.navigate("referral/$it") }, onEdit = { nav.navigate("edit/$id") }, onProfile = { nav.navigate("profile/$id") })
        }
        composable("profile/{id}", idArg) { e ->
            ProfileScreen(vm, e.arguments!!.getLong("id"), onDone = { nav.popBackStack() })
        }
        composable("edit/{id}", idArg) { e ->
            EditMotherScreen(vm, e.arguments!!.getLong("id"), onDone = { nav.popBackStack() })
        }
        composable("check/{id}", idArg) { e ->
            val id = e.arguments!!.getLong("id")
            CheckScreen(vm, id, onBack = { nav.popBackStack() }, onDone = { referralId ->
                if (referralId != null) nav.navigate("referral/$referralId") { popUpTo("mother/$id") }
                else nav.popBackStack()
            })
        }
        composable("referral/{id}", idArg) { e ->
            ReferralScreen(vm, e.arguments!!.getLong("id"), onBack = { nav.popBackStack() })
        }
    }
}
