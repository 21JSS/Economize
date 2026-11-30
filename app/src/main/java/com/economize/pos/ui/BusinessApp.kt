package com.economize.pos.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.economize.pos.*
import com.economize.pos.R
import com.economize.pos.data.*
import com.economize.pos.domain.*
import com.economize.pos.feature.balance.FinanceScreen
import com.economize.pos.feature.balance.MovementForm
import com.economize.pos.feature.catalog.CatalogScreen
import com.economize.pos.feature.customization.ProfileScreen
import com.economize.pos.feature.sales.SalesScreen
import com.economize.pos.feature.sales.playSaleTone
import android.content.Context
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

@Composable
fun BusinessLogo(encoded: String?, size: Dp) {
    val bitmap by
        produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, encoded) {
            value =
                encoded?.let {
                    withContext(Dispatchers.Default) {
                        runCatching { Logo.decode(it).asImageBitmap() }.getOrNull()
                    }
                }
        }
    Surface(shape = RoundedCornerShape(12.dp), modifier = Modifier.size(size)) {
        val image = bitmap
        if (image != null) Image(image, s(R.string.business_logo), Modifier.fillMaxSize())
        else
            Image(
                painterResource(R.drawable.ic_store),
                s(R.string.business_logo),
                Modifier.fillMaxSize(),
            )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessApp(vm: BusinessViewModel, updateNotice: @Composable () -> Unit = {},
                onSaleRecorded: suspend (Context) -> Unit = ::playSaleTone) {
    val state by vm.state.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val b = (state as? LoadState.Ready)?.business
    val snack = remember { SnackbarHostState() }
    val context = androidx.compose.ui.platform.LocalContext.current
    val saleFeedback by rememberUpdatedState(onSaleRecorded)
    LaunchedEffect(vm) {
        vm.messages.collectLatest { notice ->
            if (notice == R.string.sale_recorded) launch { saleFeedback(context) }
            snack.showSnackbar(context.getString(notice))
        }
    }
    BrandTheme(b?.profile?.seed ?: palette.first(), b?.profile?.appearance ?: "system") {
        val activity = LocalActivity.current
        val view = LocalView.current
        val lightBars = MaterialTheme.colorScheme.surface.luminance() > 0.5f
        SideEffect {
            activity?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = lightBars
                    isAppearanceLightNavigationBars = lightBars
                }
            }
        }
        val nav = rememberNavController()
        val entry by nav.currentBackStackEntryAsState()
        val route = entry?.destination?.route ?: "home"
        val configured = b?.profile?.configured == true
        var newMovement by rememberSaveable { mutableStateOf<String?>(null) }
        var choosingAction by rememberSaveable { mutableStateOf(false) }
        fun navigate(key: String) {
            if (key == nav.currentDestination?.route) return
            if (key == "home" && nav.popBackStack("home", inclusive = false, saveState = true))
                return
            nav.navigate(key) {
                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
        Scaffold(
            topBar = {
                if (configured)
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    b.profile.name,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (b.profile.trade.isNotBlank())
                                    Text(
                                        b.profile.trade,
                                        maxLines = 1,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                            }
                        },
                        navigationIcon = {
                            Box(Modifier.padding(horizontal = 10.dp)) {
                                BusinessLogo(b.profile.logo, 38.dp)
                            }
                        },
                        actions = {
                            IconButton({ navigate("settings") }) {
                                Icon(Icons.Default.Settings, label("settings"))
                            }
                        },
                    )
            },
            bottomBar = {
                if (configured)
                    NavigationBar {
                        listOf(
                                "home" to Icons.Default.Home,
                                "pos" to Icons.Default.ShoppingCart,
                                "catalog" to Icons.AutoMirrored.Filled.List,
                                "balance" to Icons.Default.DateRange,
                            )
                            .forEach { (key, icon) ->
                                NavigationBarItem(
                                    selected = route == key,
                                    onClick = { navigate(key) },
                                    icon = { Icon(icon, null) },
                                    label = { Text(label(key)) },
                                )
                            }
                    }
            },
            floatingActionButton = {
                if (configured && route in listOf("home", "balance"))
                    FloatingActionButton({ if (route == "home") choosingAction = true else newMovement = "income" }) {
                        Icon(Icons.Default.Add, s(if (route == "home") R.string.new_record else R.string.record_movement))
                    }
            },
        ) { inset ->
            Column(
                Modifier.fillMaxSize().padding(inset),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SnackbarHost(snack)
                if (configured && route == "home") updateNotice()
                Box(Modifier.widthIn(max = 900.dp).fillMaxSize()) {
                    when {
                        state is LoadState.Failed ->
                            Column(Modifier.padding(24.dp)) {
                                Text(s(R.string.load_failed))
                                Button(vm::reload) { Text(s(R.string.retry)) }
                            }
                        b == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                        !configured -> ProfileScreen(b, vm, true) {}
                        else ->
                            NavHost(nav, startDestination = "home") {
                                composable("home") {
                                    FinanceScreen(
                                        b,
                                        vm,
                                        false,
                                    )
                                }
                                composable("balance") {
                                    FinanceScreen(
                                        b,
                                        vm,
                                        true,
                                    )
                                }
                                composable("pos") { SalesScreen(b, vm) { newMovement = "income" } }
                                composable("catalog") { CatalogScreen(b, vm) }
                                composable("settings") {
                                    ProfileScreen(b, vm, false) { navigate("home") }
                                }
                            }
                    }
                    if (busy)
                        LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
                }
            }
            if (choosingAction && configured) {
                Sheet(s(R.string.new_record), { choosingAction = false }) {
                    Button({ choosingAction = false; navigate("pos") }, Modifier.fillMaxWidth()) {
                        Text(s(R.string.new_sale))
                    }
                    OutlinedButton({ choosingAction = false; newMovement = "income" }, Modifier.fillMaxWidth()) {
                        Text(s(R.string.add_income))
                    }
                    OutlinedButton({ choosingAction = false; newMovement = "expense" }, Modifier.fillMaxWidth()) {
                        Text(s(R.string.record_expense))
                    }
                }
            }
            if (b != null && newMovement != null)
                MovementForm(b, vm, null, newMovement == "income") { newMovement = null }
            val error by vm.error.collectAsStateWithLifecycle()
            error?.let { message ->
                AlertDialog(
                    onDismissRequest = vm::dismissError,
                    text = { Text(s(message)) },
                    confirmButton = {
                        TextButton(vm::dismissError) { Text(s(R.string.acknowledge)) }
                    },
                )
            }
        }
    }
}
