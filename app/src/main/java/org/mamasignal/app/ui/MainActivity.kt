package org.mamasignal.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

val Berry = Color(0xFF8A1C4A)
val Blush = Color(0xFFFBE7EF)
val Pink = Color(0xFFF7B3CC)

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MamaTheme { App(vm) } }
    }
}

@Composable
fun MamaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Berry, onPrimary = Color.White,
            primaryContainer = Blush, onPrimaryContainer = Berry,
            secondary = Berry, secondaryContainer = Blush, onSecondaryContainer = Berry,
            background = Color.White, surface = Color.White,
        ),
        content = content,
    )
}

@Composable
fun App(vm: AppViewModel) {
    if (!vm.pins.isSetUp || !vm.signedIn) {
        if (!vm.pins.isSetUp) SetupScreen(vm) else SignInScreen(vm)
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
            MotherScreen(vm, id, onBack = { nav.popBackStack() }, onCheck = { nav.navigate("check/$id") }, onReferral = { nav.navigate("referral/$it") })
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
