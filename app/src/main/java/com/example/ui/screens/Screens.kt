package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.ui.graphics.Brush
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Date
import kotlinx.coroutines.flow.flowOf
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag
import com.example.data.Listing
import com.example.data.User
import com.example.data.Alert
import com.example.data.Message
import com.example.ui.AppViewModel
import com.example.ui.PaymentState
import com.example.ui.components.PropertyImageRenderer
import kotlinx.coroutines.launch

sealed class Screen {
    object Login : Screen()
    object Dashboard : Screen()
    data class Detail(val listingId: Int) : Screen()
    data class Payment(val listingId: Int) : Screen()
    object Alerts : Screen()
    data class Chat(val listingId: Int) : Screen()
    data class EditListing(val listingId: Int? = null) : Screen()
    object Favorites : Screen()
    object Profile : Screen()
}

@Composable
fun MainAppContainer(
    viewModel: AppViewModel,
    modifier: Modifier = Modifier
) {
    // Elegant, type-safe manual navigation state to avoid configuration crashes
    var currentScreen by remember { mutableStateOf<Screen>(Screen.Login) }
    val backStack = remember { mutableStateListOf<Screen>(Screen.Login) }

    fun navigateTo(screen: Screen) {
        backStack.add(screen)
        currentScreen = screen
    }

    fun navigateBack() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.size - 1)
            currentScreen = backStack.last()
        }
    }

    val currentUser by viewModel.currentUser.collectAsState()
    val notifications by viewModel.activeAppNotifications.collectAsState()

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (val screen = currentScreen) {
                is Screen.Login -> LoginScreen(viewModel) {
                    navigateTo(Screen.Dashboard)
                }
                is Screen.Dashboard -> ListingsDashboardScreen(
                    viewModel = viewModel,
                    onNavigateToDetail = { id -> navigateTo(Screen.Detail(id)) },
                    onNavigateToAlerts = { navigateTo(Screen.Alerts) },
                    onNavigateToFavorites = { navigateTo(Screen.Favorites) },
                    onNavigateToProfile = { navigateTo(Screen.Profile) },
                    onNavigateToEditListing = { id -> navigateTo(Screen.EditListing(id)) },
                    onLogout = {
                        viewModel.logout()
                        backStack.clear()
                        backStack.add(Screen.Login)
                        currentScreen = Screen.Login
                    }
                )
                is Screen.Detail -> PropertyDetailScreen(
                    listingId = screen.listingId,
                    viewModel = viewModel,
                    onNavigateToPayment = { id -> navigateTo(Screen.Payment(id)) },
                    onNavigateToChat = { id -> navigateTo(Screen.Chat(id)) },
                    onNavigateToEditListing = { id -> navigateTo(Screen.EditListing(id)) },
                    onBack = { navigateBack() }
                )
                is Screen.Payment -> PaymentSandboxScreen(
                    listingId = screen.listingId,
                    viewModel = viewModel,
                    onBack = { navigateBack() },
                    onPaymentSuccess = {
                        // After success, go back to details to see 'Reserved' status
                        navigateBack()
                    }
                )
                is Screen.Alerts -> AlertsCenterScreen(
                    viewModel = viewModel,
                    onBack = { navigateBack() }
                )
                is Screen.Chat -> ChatScreen(
                    listingId = screen.listingId,
                    viewModel = viewModel,
                    onBack = { navigateBack() }
                )
                is Screen.Favorites -> FavoritesScreen(
                    viewModel = viewModel,
                    onNavigateToDetail = { id -> navigateTo(Screen.Detail(id)) },
                    onBack = { navigateBack() }
                )
                is Screen.Profile -> ProfileScreen(
                    viewModel = viewModel,
                    onBack = { navigateBack() }
                )
                is Screen.EditListing -> EditListingScreen(
                    listingId = screen.listingId,
                    viewModel = viewModel,
                    onBack = { navigateBack() }
                )
            }

            // Global floating notification banners for matching saved filters
            if (currentUser != null && notifications.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 72.dp)
                        .align(Alignment.TopCenter)
                ) {
                    ElevatedCard(
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = "Alerts Matched",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Smart Match Found!",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = notifications.firstOrNull() ?: "",
                                    fontSize = 13.sp,
                                    lineHeight = 16.sp
                                )
                            }
                            IconButton(onClick = { viewModel.dismissNotification(0) }) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "Dismiss")
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 1. LOGIN & REGISTER SCREEN
// ==========================================
@Composable
fun LoginScreen(
    viewModel: AppViewModel,
    onLoginSuccess: () -> Unit
) {
    var isRegisterMode by remember { mutableStateOf(false) }
    var fullName by remember { mutableStateOf("") }

    // Auto populate saved credentials
    val savedCreds = remember { viewModel.getSavedCredentials() }
    var username by remember { mutableStateOf(savedCreds.first) }
    var password by remember { mutableStateOf(savedCreds.second) }
    var email by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("Student") } // "Student" or "Landlord"
    var showPassword by remember { mutableStateOf(false) }

    // Password reset dialog state
    var showForgotPasswordDialog by remember { mutableStateOf(false) }
    var resetEmailInput by remember { mutableStateOf("") }
    var resetTokenInput by remember { mutableStateOf("") }
    var resetNewPasswordInput by remember { mutableStateOf("") }
    var resetStep by remember { mutableStateOf(1) } // 1: request, 2: reset
    var resetStatusMsg by remember { mutableStateOf("") }
    var resetErrorMsg by remember { mutableStateOf("") }

    val authError by viewModel.authStateError.collectAsState()

    Scaffold(
        modifier = Modifier.testTag("login_screen")
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .widthIn(max = 450.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Banner Logo
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.HomeWork,
                        contentDescription = "App Logo",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = if (isRegisterMode) "Create Account" else "Accommodation Finder",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (isRegisterMode) "Registration" else "Gaborone Accommodation Portal",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(24.dp))

                if (authError != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                    ) {
                        Text(
                            text = authError ?: "",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                if (isRegisterMode) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth().testTag("reg_fullname_input"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Address") },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth().testTag("reg_email_input"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        placeholder = { Text("e.g. name@domain.com") }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Student/Provider Username") },
                    leadingIcon = { Icon(Icons.Default.AccountBox, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth().testTag("username_input"),
                    singleLine = true,
                    placeholder = { Text("e.g. student1") }
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("password_input"),
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )

                if (isRegisterMode) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Register Role",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start
                    ) {
                        RadioButton(
                            selected = role == "Student",
                            onClick = { role = "Student" }
                        )
                        Text("Student", fontSize = 14.sp)
                        Spacer(modifier = Modifier.width(20.dp))
                        RadioButton(
                            selected = role == "Landlord",
                            onClick = { role = "Landlord" }
                        )
                        Text("Landlord (Provider)", fontSize = 14.sp)
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = {
                        if (isRegisterMode) {
                            viewModel.register(fullName, username, password, role, email, onLoginSuccess)
                        } else {
                            viewModel.login(username, password, onLoginSuccess)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("auth_submit_button")
                ) {
                    Text(
                        text = if (isRegisterMode) "Register" else "Login securely",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (!isRegisterMode) {
                    TextButton(
                        onClick = {
                            resetEmailInput = ""
                            resetTokenInput = ""
                            resetNewPasswordInput = ""
                            resetStep = 1
                            resetStatusMsg = ""
                            resetErrorMsg = ""
                            showForgotPasswordDialog = true
                        }
                    ) {
                        Text(
                            text = "Forgot Password?",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                TextButton(
                    onClick = { isRegisterMode = !isRegisterMode }
                ) {
                    Text(
                        text = if (isRegisterMode) "Already registered? Log in" else "Create Account"
                    )
                }
            }
        }
    }

    // Interactive Password Reset Dialog (Simulating reset email reception)
    if (showForgotPasswordDialog) {
        AlertDialog(
            onDismissRequest = { showForgotPasswordDialog = false },
            title = {
                Text(
                    text = if (resetStep == 1) "Request Password Reset" else "Set New Password",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (resetErrorMsg.isNotBlank()) {
                        Text(text = resetErrorMsg, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                    }
                    if (resetStatusMsg.isNotBlank()) {
                        Text(text = resetStatusMsg, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                    }

                    if (resetStep == 1) {
                        Text(
                            text = "Enter your registered email address to receive an in-app simulation token for resetting your password.",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = resetEmailInput,
                            onValueChange = { resetEmailInput = it },
                            label = { Text("Email Address") },
                            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                        )
                    } else {
                        Text(
                            text = "We have simulated sending a secure reset email to $resetEmailInput. Please check the notifications box at the top or copy the 6-digit verification code below.",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = resetTokenInput,
                            onValueChange = { resetTokenInput = it },
                            label = { Text("Verification Code") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = resetNewPasswordInput,
                            onValueChange = { resetNewPasswordInput = it },
                            label = { Text("New Password") },
                            leadingIcon = { Icon(Icons.Default.Password, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        resetErrorMsg = ""
                        resetStatusMsg = ""
                        if (resetStep == 1) {
                            viewModel.requestPasswordReset(resetEmailInput) { success, msg ->
                                if (success) {
                                    resetStatusMsg = msg
                                    resetStep = 2
                                } else {
                                    resetErrorMsg = msg
                                }
                            }
                        } else {
                            viewModel.completePasswordReset(
                                email = resetEmailInput,
                                token = resetTokenInput,
                                newPass = resetNewPasswordInput
                            ) { success, msg ->
                                if (success) {
                                    showForgotPasswordDialog = false
                                    // Populate Login fields automatically
                                    username = resetEmailInput.substringBefore("@")
                                    password = resetNewPasswordInput
                                    viewModel.saveCredentials(username, password)
                                } else {
                                    resetErrorMsg = msg
                                }
                            }
                        }
                    }
                ) {
                    Text(text = if (resetStep == 1) "Send Code" else "Reset Password")
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgotPasswordDialog = false }) {
                    Text(text = "Cancel")
                }
            }
        )
    }
}

// ==========================================
// 2. LISTINGS DASHBOARD SCREEN
// ==========================================
@Composable
fun ListingsDashboardScreen(
    viewModel: AppViewModel,
    onNavigateToDetail: (Int) -> Unit,
    onNavigateToAlerts: () -> Unit,
    onNavigateToFavorites: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToEditListing: (Int?) -> Unit,
    onLogout: () -> Unit
) {
    val user by viewModel.currentUser.collectAsState()
    val listings by viewModel.filteredListings.collectAsState()

    val shownListings = remember(user, listings) {
        if (user?.role == "Landlord") {
            listings.filter { it.landlordId == user?.id }
        } else {
            listings
        }
    }

    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedLocation by viewModel.selectedLocation.collectAsState()
    val selectedType by viewModel.selectedType.collectAsState()
    val maxPriceFilter by viewModel.maxPriceFilter.collectAsState()
    val selectedAvailDate by viewModel.selectedAvailabilityDate.collectAsState()

    var showFiltersSheet by remember { mutableStateOf(false) }

    val locations = listOf("All", "Phase 2", "Block 6", "Block 8", "Tlokweng", "Broadhurst", "Gaborone West", "Main Mall", "Phase 4", "Maruapula", "Extension 9")
    val types = listOf("All", "Single Room", "Bedsit", "1 Bedroom Flat", "Double Room", "Studio Apartment", "Shared Cottage", "Student Hostel", "2 Bedroom Townhouse")

    Scaffold(
        topBar = {
            @OptIn(ExperimentalMaterial3Api::class)
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "UniRent Gaborone",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${user?.fullName ?: ""} (${user?.role ?: ""})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onNavigateToAlerts,
                        modifier = Modifier.testTag("action_alerts")
                    ) {
                        Icon(imageVector = Icons.Default.SettingsSuggest, contentDescription = "Alert Preferences")
                    }
                    IconButton(
                        onClick = onLogout,
                        modifier = Modifier.testTag("action_logout")
                    ) {
                        Icon(imageVector = Icons.Default.Logout, contentDescription = "Log out")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
                )
            )
        },
        floatingActionButton = {
            if (user?.role == "Landlord") {
                FloatingActionButton(
                    onClick = { onNavigateToEditListing(null) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_listing_fab")
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Add Property Listing")
                }
            }
        },
        bottomBar = {
            NavigationBar(
                modifier = Modifier.navigationBarsPadding()
            ) {
                NavigationBarItem(
                    selected = true,
                    onClick = { /* already home */ },
                    icon = { Icon(imageVector = Icons.Default.Home, contentDescription = "Home") },
                    label = { Text("Home") },
                    modifier = Modifier.testTag("nav_home")
                )
                if (user?.role == "Student") {
                    NavigationBarItem(
                        selected = false,
                        onClick = onNavigateToFavorites,
                        icon = { Icon(imageVector = Icons.Default.Favorite, contentDescription = "Favorites") },
                        label = { Text("Favorites") },
                        modifier = Modifier.testTag("nav_favorites")
                    )
                    NavigationBarItem(
                        selected = false,
                        onClick = onNavigateToAlerts,
                        icon = { Icon(imageVector = Icons.Default.Notifications, contentDescription = "Alerts") },
                        label = { Text("Alerts") },
                        modifier = Modifier.testTag("nav_alerts")
                    )
                } else if (user?.role == "Landlord") {
                    NavigationBarItem(
                        selected = false,
                        onClick = { onNavigateToEditListing(null) },
                        icon = { Icon(imageVector = Icons.Default.AddHome, contentDescription = "Add Listing") },
                        label = { Text("Add Listing") },
                        modifier = Modifier.testTag("nav_add_listing")
                    )
                }
                NavigationBarItem(
                    selected = false,
                    onClick = onNavigateToProfile,
                    icon = { Icon(imageVector = Icons.Default.Person, contentDescription = "Profile") },
                    label = { Text("Profile") },
                    modifier = Modifier.testTag("nav_profile")
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // High UX Quick Search Header
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.updateQuery(it) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        placeholder = { Text("Search location, title...") },
                        modifier = Modifier.fillMaxWidth().testTag("dashboard_search_input"),
                        singleLine = true,
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.updateQuery("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                }
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { showFiltersSheet = !showFiltersSheet },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedLocation != "All" || selectedType != "All" || selectedAvailDate.isNotBlank())
                                    MaterialTheme.colorScheme.secondary
                                else
                                    MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("filter_options_button")
                        ) {
                            Icon(imageVector = Icons.Default.FilterList, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Filters ${if (selectedLocation != "All" || selectedType != "All") "(Active)" else ""}")
                        }

                        if (selectedLocation != "All" || selectedType != "All" || searchQuery.isNotEmpty() || selectedAvailDate.isNotEmpty()) {
                            TextButton(onClick = { viewModel.clearFilters() }) {
                                Text("Reset Filters")
                            }
                        }
                    }
                }
            }

            // Stretched filters drawer if clicked (Adaptive UI for handheld/tablet flexibility)
            AnimatedVisibility(visible = showFiltersSheet) {
                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Refine listings", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(modifier = Modifier.height(12.dp))

                        // Gaborone areas selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Location Area: ", fontSize = 14.sp, modifier = Modifier.width(110.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                var expandedLoc by remember { mutableStateOf(false) }
                                InputChip(
                                    selected = true,
                                    onClick = { expandedLoc = true },
                                    label = { Text(selectedLocation) },
                                    trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) },
                                    modifier = Modifier.fillMaxWidth().testTag("filter_location_chip")
                                )
                                DropdownMenu(
                                    expanded = expandedLoc,
                                    onDismissRequest = { expandedLoc = false }
                                ) {
                                    locations.forEach { l ->
                                        DropdownMenuItem(
                                            text = { Text(l) },
                                            onClick = {
                                                viewModel.updateLocation(l)
                                                expandedLoc = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Room type selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Room Type: ", fontSize = 14.sp, modifier = Modifier.width(110.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                var expandedType by remember { mutableStateOf(false) }
                                InputChip(
                                    selected = true,
                                    onClick = { expandedType = true },
                                    label = { Text(selectedType) },
                                    trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) },
                                    modifier = Modifier.fillMaxWidth().testTag("filter_type_chip")
                                )
                                DropdownMenu(
                                    expanded = expandedType,
                                    onDismissRequest = { expandedType = false }
                                ) {
                                    types.forEach { t ->
                                        DropdownMenuItem(
                                            text = { Text(t) },
                                            onClick = {
                                                viewModel.updateType(t)
                                                expandedType = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Max Price Slider
                        Text("Max Price: P${maxPriceFilter.toInt()} BWP", fontSize = 14.sp)
                        Slider(
                            value = maxPriceFilter,
                            onValueChange = { viewModel.updatePriceRange(0f, it) },
                            valueRange = 800f..5000f,
                            steps = 14,
                            modifier = Modifier.fillMaxWidth().testTag("filter_price_slider")
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Availability date filtering
                        OutlinedTextField(
                            value = selectedAvailDate,
                            onValueChange = { viewModel.updateAvailabilityDate(it) },
                            label = { Text("Available on or before (YYYY-MM-DD)") },
                            modifier = Modifier.fillMaxWidth().testTag("filter_date_input"),
                            singleLine = true,
                            placeholder = { Text("e.g. 2026-07-15") },
                            leadingIcon = { Icon(Icons.Default.DateRange, null) }
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = { showFiltersSheet = false },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Apply Filters")
                        }
                    }
                }
            }

            // Listings List Header / Count
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (user?.role == "Landlord") "My Managed Offerings (${shownListings.size})" else "Accommodations Direct (${shownListings.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (shownListings.isEmpty() && user?.role == "Student") {
                    Text("No results matching", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
            }

            // Scrolling Accommodations
            if (shownListings.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.HomeWork,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (user?.role == "Landlord")
                                "You haven't posted any room listings yet.\nUse the '+' button below to register your first accommodation!"
                            else
                                "No accommodations found matching your search filters.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            lineHeight = 20.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .testTag("listings_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(shownListings) { listing ->
                        ListingCardItem(
                            listing = listing,
                            isLandlord = user?.role == "Landlord",
                            onItemClick = { onNavigateToDetail(listing.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ListingCardItem(
    listing: Listing,
    isLandlord: Boolean = false,
    onItemClick: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onItemClick() }
            .testTag("listing_item_${listing.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 4.dp)
    ) {
        Column {
            // Stylized vector canvas picture placeholder
            PropertyImageRenderer(
                imageResName = listing.imageResName,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Status Badge
                    SuggestionChip(
                        onClick = { },
                        label = { Text(listing.status, fontSize = 12.sp) },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = if (listing.status == "Available")
                                Color(0xFFE8F5E9)
                            else
                                Color(0xFFFFEBEE),
                            labelColor = if (listing.status == "Available")
                                Color(0xFF2E7D32)
                            else
                                Color(0xFFC62828)
                        )
                    )

                    // Price
                    Text(
                        text = "P${listing.price.toInt()} /mo",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = listing.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Location",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = listing.location + ", Gaborone",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Avail: " + listing.availabilityDate,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Deposit BWP: P${listing.depositAmount.toInt()}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isLandlord && listing.status == "Reserved") {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.AssignmentTurnedIn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "RESERVATION SECURED",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Occupant: ${listing.reservedByUserName ?: "Registered Student"}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "Receipt Code: ${listing.receiptNumber ?: "N/A"}",
                                fontSize = 11.sp,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 3. PROPERTY DETAIL SCREEN
// ==========================================
@Composable
fun PropertyDetailScreen(
    listingId: Int,
    viewModel: AppViewModel,
    onNavigateToPayment: (Int) -> Unit,
    onNavigateToChat: (Int) -> Unit,
    onNavigateToEditListing: (Int) -> Unit,
    onBack: () -> Unit
) {
    // Set the selected listing ID
    LaunchedEffect(listingId) {
        viewModel.selectedListingId.value = listingId
    }

    val listing by viewModel.selectedListing.collectAsState()
    val user by viewModel.currentUser.collectAsState()

    Scaffold(
        topBar = {
            @OptIn(ExperimentalMaterial3Api::class)
            TopAppBar(
                title = { Text("Details ID #$listingId") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    listing?.let { item ->
                        if (user?.role == "Landlord" && item.landlordId == user?.id) {
                            IconButton(
                                onClick = { onNavigateToEditListing(item.id) },
                                modifier = Modifier.testTag("action_edit_listing")
                            ) {
                                Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit Listing")
                            }
                        } else if (user?.role == "Student") {
                            val isFav by viewModel.isFavorite(listingId).collectAsState(initial = false)
                            IconButton(
                                onClick = { viewModel.toggleFavorite(listingId) },
                                modifier = Modifier.testTag("action_toggle_favorite")
                            ) {
                                Icon(
                                    imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Save Accommodation",
                                    tint = if (isFav) Color.Red else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
                )
            )
        }
    ) { paddingValues ->
        listing?.let { item ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .testTag("detail_screen")
            ) {
                // Large image banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                ) {
                    PropertyImageRenderer(
                        imageResName = item.imageResName,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Dark fade at bottom
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f))
                                )
                            )
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Header Info
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(item.location + ", Gaborone", fontSize = 14.sp)
                                }
                            }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Text(
                                    text = "P${item.price.toInt()} /mo",
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    // Separation Line
                    item { HorizontalDivider() }

                    // Room Metadata Grid
                    item {
                        Column {
                            ListItem(
                                headlineContent = { Text("Property Status: ${item.status}") },
                                leadingContent = {
                                    Icon(
                                        imageVector = if (item.status == "Available") Icons.Default.CheckCircle else Icons.Default.Close,
                                        contentDescription = null,
                                        tint = if (item.status == "Available") Color(0xFF2E7D32) else Color(0xFFC62828)
                                    )
                                },
                                supportingContent = {
                                    if (item.status == "Reserved") {
                                        Text("Reserved by student: ${item.reservedByUserName ?: "Anonymous"}.\nReceipt reference: ${item.receiptNumber ?: ""}")
                                    } else {
                                        Text("Ready for booking. Required deposit BWP P${item.depositAmount.toInt()}.")
                                    }
                                }
                            )

                            ListItem(
                                headlineContent = { Text("Available from: ${item.availabilityDate}") },
                                leadingContent = { Icon(Icons.Default.DateRange, contentDescription = null) }
                            )

                            ListItem(
                                headlineContent = { Text("Provider: ${item.landlordName}") },
                                leadingContent = { Icon(Icons.Default.Home, contentDescription = null) },
                                supportingContent = { Text("Owner identification token: #${item.landlordId}") }
                            )
                        }
                    }

                    item { HorizontalDivider() }

                    // Amenities checklist
                    item {
                        Column {
                            Text(
                                "Included Amenities",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            val amenities = item.amenitiesList.split(", ")
                            amenities.forEach { amen ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Included",
                                        tint = Color(0xFF2E7D32),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(text = amen, fontSize = 14.sp)
                                }
                            }
                        }
                    }

                    item { HorizontalDivider() }

                    // Safety Warning for Year 2 Lab Guidelines
                    item {
                        ElevatedCard(
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Student Advisory Guide", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(
                                    "Reservations lock listing status in Room automatically. Ensure you discuss with the provider using local chat before initiating your simulated deposits.",
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    }
                }

                // Interactive Bottom buttons (Reservation Payment & Landlord Chat)
                Surface(
                    tonalElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Chat Button
                        OutlinedButton(
                            onClick = { onNavigateToChat(item.id) },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("btn_landlord_chat")
                        ) {
                            Icon(imageVector = Icons.Default.Forum, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Chat (${item.landlordName.take(10)})", fontSize = 13.sp)
                        }

                        // Reserve Book Payment Button or Edit Button based on Role
                        if (user?.role == "Student") {
                            Button(
                                onClick = { onNavigateToPayment(item.id) },
                                enabled = item.status == "Available",
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("btn_reserve_room"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (item.status == "Available")
                                        MaterialTheme.colorScheme.primary
                                    else
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                                )
                            ) {
                                Icon(imageVector = Icons.Default.ShoppingCart, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (item.status == "Available")
                                        "Reserve: P${item.depositAmount.toInt()}"
                                    else
                                        "RESERVED",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            Button(
                                onClick = { onNavigateToEditListing(item.id) },
                                enabled = item.landlordId == user?.id,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("btn_edit_room_landlord"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary
                                )
                            ) {
                                Icon(imageVector = Icons.Default.Edit, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (item.landlordId == user?.id) "Edit Listing" else "Other Landlord",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        } ?: run {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
    }
}

// ==========================================
// 4. RESERVATION & DEPOSIT SANDBOX SCREEN
// ==========================================
@Composable
fun PaymentSandboxScreen(
    listingId: Int,
    viewModel: AppViewModel,
    onBack: () -> Unit,
    onPaymentSuccess: () -> Unit
) {
    val listing by viewModel.selectedListing.collectAsState()
    val paymentState by viewModel.paymentState.collectAsState()

    var paymentType by remember { mutableStateOf("Card") } // "Card" or "MobileMoney"

    // Card states
    var cardNumber by remember { mutableStateOf("") }
    var cardHolder by remember { mutableStateOf("") }
    var cardExpiry by remember { mutableStateOf("") }
    var cardCvv by remember { mutableStateOf("") }

    // Mobile Money states
    var phoneNo by remember { mutableStateOf("") }

    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.clearPaymentState()
    }

    Scaffold(
        topBar = {
            @OptIn(ExperimentalMaterial3Api::class)
            TopAppBar(
                title = { Text("Deposit Secure Sandbox") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)
                )
            )
        }
    ) { paddingValues ->
        listing?.let { item ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                when (val pState = paymentState) {
                    is PaymentState.Idle, is PaymentState.Failed -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                                .widthIn(max = 500.dp)
                        ) {
                            Text(
                                text = "Booking Accommodation. Payment: BWP P${item.depositAmount.toInt()}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = item.title + ", Gaborone Area: " + item.location,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            if (pState is PaymentState.Failed) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                                ) {
                                    Text(
                                        text = pState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            // Payment Selector Box
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Button(
                                    onClick = { paymentType = "Card" },
                                    modifier = Modifier.weight(1f).testTag("pay_card_tab"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (paymentType == "Card") MaterialTheme.colorScheme.primary else Color.Transparent,
                                        contentColor = if (paymentType == "Card") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                ) {
                                    Icon(imageVector = Icons.Default.CreditCard, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Credit/Debit Card")
                                }
                                Button(
                                    onClick = { paymentType = "MobileMoney" },
                                    modifier = Modifier.weight(1f).testTag("pay_mmo_tab"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (paymentType == "MobileMoney") MaterialTheme.colorScheme.primary else Color.Transparent,
                                        contentColor = if (paymentType == "MobileMoney") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                ) {
                                    Icon(imageVector = Icons.Default.PhoneAndroid, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Mobile Money")
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Dynamic payment entry form
                            if (paymentType == "Card") {
                                OutlinedTextField(
                                    value = cardNumber,
                                    onValueChange = { if (it.length <= 16) cardNumber = it },
                                    label = { Text("16-Digit Card Number") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth().testTag("pay_card_num"),
                                    singleLine = true,
                                    placeholder = { Text("4000 1234 5678 9010") }
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedTextField(
                                    value = cardHolder,
                                    onValueChange = { cardHolder = it },
                                    label = { Text("Card Holder Name") },
                                    modifier = Modifier.fillMaxWidth().testTag("pay_card_holder"),
                                    singleLine = true
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OutlinedTextField(
                                        value = cardExpiry,
                                        onValueChange = { cardExpiry = it },
                                        label = { Text("Expiry (MM/YY)") },
                                        modifier = Modifier.weight(1f).testTag("pay_card_expiry"),
                                        singleLine = true,
                                        placeholder = { Text("12/28") }
                                    )
                                    OutlinedTextField(
                                        value = cardCvv,
                                        onValueChange = { if (it.length <= 3) cardCvv = it },
                                        label = { Text("CVV") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f).testTag("pay_card_cvv"),
                                        singleLine = true
                                    )
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = "We support Orange Money, MyZuri, and e-Wallet structures. Enter register phone number below:",
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    OutlinedTextField(
                                        value = phoneNo,
                                        onValueChange = { phoneNo = it },
                                        label = { Text("Orange Money / e-Wallet Phone (+267)") },
                                        prefix = { Text("+267 ") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        modifier = Modifier.fillMaxWidth().testTag("pay_phone_num"),
                                        singleLine = true,
                                        placeholder = { Text("71234567") }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            // Pay action button
                            Button(
                                onClick = {
                                    viewModel.initiateSimulatedPayment(
                                        listing = item,
                                        cardNum = cardNumber,
                                        holder = cardHolder,
                                        expiry = cardExpiry,
                                        cvv = cardCvv,
                                        mobileMoneyPhone = phoneNo,
                                        paymentType = paymentType
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("btn_sandbox_pay")
                            ) {
                                Text(
                                    text = "Pay Secure Deposit (P${item.depositAmount.toInt()} BWP)",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    is PaymentState.Processing -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(strokeWidth = 4.dp, modifier = Modifier.size(54.dp))
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("Processing Sandbox Payment API...", fontWeight = FontWeight.Bold)
                            Text("BWP Gaborone Clearing Sandbox", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    is PaymentState.Success -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Success",
                                tint = Color(0xFF2E7D32),
                                modifier = Modifier.size(72.dp)
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Text("DEPOSIT PROCESSED", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E7D32))
                            Spacer(modifier = Modifier.height(16.dp))

                            // Simulated Receipt Paper Card
                            ElevatedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                colors = CardDefaults.elevatedCardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("OFFICIAL DEPOSIT RECEIPT", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                                    Text("Gaborone Accommodation Reserves", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    HorizontalDivider()
                                    Spacer(modifier = Modifier.height(12.dp))

                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Trans-Reference:", fontSize = 12.sp)
                                        Text(pState.receiptNumber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Property Unit:", fontSize = 12.sp)
                                        Text(pState.propertyName, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Area Location:", fontSize = 12.sp)
                                        Text(pState.locationName + ", Gaborone", fontWeight = FontWeight.Medium, fontSize = 12.sp)
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Paid Deposit Amount:", fontSize = 12.sp)
                                        Text("P${pState.depositBWP.toInt()} BWP", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        "Status: RESERVED AND LOCKED IN ROOM",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = Color(0xFF2E7D32)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(32.dp))

                            Button(
                                onClick = onPaymentSuccess,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("btn_back_details")
                            ) {
                                Text("Return to property details", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } ?: run {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
    }
}

// ==========================================
// 5. PREFERENCE ALERTS SCREEN
// ==========================================
@Composable
fun AlertsCenterScreen(
    viewModel: AppViewModel,
    onBack: () -> Unit
) {
    val alertsList by viewModel.savedAlerts.collectAsState()
    val scope = rememberCoroutineScope()

    var alertLocation by remember { mutableStateOf("All") }
    var alertType by remember { mutableStateOf("All") }
    var alertMaxPrice by remember { mutableStateOf("") }

    val locations = listOf("All", "Phase 2", "Block 6", "Block 8", "Tlokweng", "Broadhurst", "Gaborone West", "Main Mall", "Phase 4", "Maruapula", "Extension 9")
    val types = listOf("All", "Single Room", "Bedsit", "1 Bedroom Flat", "Double Room", "Studio Apartment", "Shared Cottage", "Student Hostel", "2 Bedroom Townhouse")

    Scaffold(
        topBar = {
            @OptIn(ExperimentalMaterial3Api::class)
            TopAppBar(
                title = { Text("Smart Alerts Management") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
                .testTag("alerts_screen")
        ) {
            Text(
                text = "Save Search Preferences",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Specify limits to fire instant live notifications when matching student properties are pre-populated.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Choose Location
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Select Location Area: ", fontSize = 14.sp, modifier = Modifier.width(150.dp))
                Box(modifier = Modifier.weight(1f)) {
                    var expLoc by remember { mutableStateOf(false) }
                    InputChip(
                        selected = true,
                        onClick = { expLoc = true },
                        label = { Text(alertLocation) },
                        trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) },
                        modifier = Modifier.fillMaxWidth().testTag("alert_loc_chip")
                    )
                    DropdownMenu(expanded = expLoc, onDismissRequest = { expLoc = false }) {
                        locations.forEach { l ->
                            DropdownMenuItem(text = { Text(l) }, onClick = { alertLocation = l; expLoc = false })
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Choose Type
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Room Style:", fontSize = 14.sp, modifier = Modifier.width(150.dp))
                Box(modifier = Modifier.weight(1f)) {
                    var expTy by remember { mutableStateOf(false) }
                    InputChip(
                        selected = true,
                        onClick = { expTy = true },
                        label = { Text(alertType) },
                        trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) },
                        modifier = Modifier.fillMaxWidth().testTag("alert_type_chip")
                    )
                    DropdownMenu(expanded = expTy, onDismissRequest = { expTy = false }) {
                        types.forEach { t ->
                            DropdownMenuItem(text = { Text(t) }, onClick = { alertType = t; expTy = false })
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Enter Max price BWP
            OutlinedTextField(
                value = alertMaxPrice,
                onValueChange = { alertMaxPrice = it },
                label = { Text("Maximum Price Limit (BWP)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().testTag("alert_price_input"),
                singleLine = true,
                placeholder = { Text("e.g. 2500") },
                leadingIcon = { Icon(Icons.Default.Payment, null) }
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    val mxPriceValue = alertMaxPrice.toDoubleOrNull() ?: 5000.0
                    viewModel.saveSearchPreference(
                        maxPrice = mxPriceValue,
                        location = if (alertLocation == "All") "" else alertLocation,
                        prefType = if (alertType == "All") "" else alertType
                    )
                    alertMaxPrice = ""
                },
                modifier = Modifier.fillMaxWidth().testTag("btn_save_alert")
            ) {
                Icon(imageVector = Icons.Default.AddAlert, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Verify & Save Alert Tracker")
            }

            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                "Active Preference Trackers (${alertsList.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (alertsList.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No smart trackers saved yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(alertsList) { alertItem ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Location: ${if (alertItem.location.isBlank()) "All Gaborone" else alertItem.location}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "Max Budget: P${alertItem.maxPrice.toInt()} BWP  |  Style: ${if (alertItem.prefType.isBlank()) "All Styles" else alertItem.prefType}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteAlert(alertItem.id) }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Alert",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 6. PRIVATE CHAT SCREEN (EXTENSION FEATURE)
// ==========================================
@Composable
fun ChatScreen(
    listingId: Int,
    viewModel: AppViewModel,
    onBack: () -> Unit
) {
    val listing by viewModel.selectedListing.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val rawMessages by remember(listing) {
        derivedStateOf {
            listing?.let { viewModel.getChatMessages(it) }
        }
    }
    val messages by (rawMessages ?: flowOf(emptyList())).collectAsState(initial = emptyList())

    var responseText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            @OptIn(ExperimentalMaterial3Api::class)
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Provider Room Discussion",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Subject Listing: " + (listing?.title ?: "#$listingId"),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)
                )
            )
        }
    ) { paddingValues ->
        listing?.let { item ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .testTag("chat_screen")
            ) {
                // Header Mini Card displaying Gaborone Location & price
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                        ) {
                            PropertyImageRenderer(item.imageResName, modifier = Modifier.fillMaxSize())
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Monthly Rent: P${item.price.toInt()} BWP", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                // Chat Messages Thread
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    if (messages.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Default.MarkChatUnread,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        "No messages yet. Send a query to ${item.landlordName} to start discussing the room detail!",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 16.sp,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        items(messages) { msg ->
                            val isMe = msg.senderId == currentUser?.id
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = if (isMe) Alignment.CenterEnd else Alignment.CenterStart
                            ) {
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isMe)
                                            MaterialTheme.colorScheme.primary
                                        else
                                            MaterialTheme.colorScheme.surfaceVariant
                                    ),
                                    shape = RoundedCornerShape(
                                        topStart = 12.dp,
                                        topEnd = 12.dp,
                                        bottomStart = if (isMe) 12.dp else 2.dp,
                                        bottomEnd = if (isMe) 2.dp else 12.dp
                                    )
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = msg.text,
                                            fontSize = 14.sp,
                                            color = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        val sdf = SimpleDateFormat("HH:mm a", Locale.US)
                                        Text(
                                            text = sdf.format(Date(msg.timestamp)),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Light,
                                            color = if (isMe)
                                                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
                                            else
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Chat Input box
                Surface(
                    tonalElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = responseText,
                            onValueChange = { responseText = it },
                            placeholder = { Text("Write your query to provider...") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_input_text")
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        IconButton(
                            onClick = {
                                viewModel.sendChatMessage(item, responseText)
                                responseText = ""
                            },
                            modifier = Modifier.testTag("btn_send_chat"),
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(imageVector = Icons.Default.Send, contentDescription = "Send Message")
                        }
                    }
                }
            }
        } ?: run {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
    }
}

// ==========================================
// 8. FAVORITES SCREEN
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    viewModel: AppViewModel,
    onNavigateToDetail: (Int) -> Unit,
    onBack: () -> Unit
) {
    val favorites by viewModel.favoritedListings.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Saved Listings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
                )
            )
        }
    ) { paddingValues ->
        if (favorites.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.FavoriteBorder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                        modifier = Modifier.size(72.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Your Favorites list is currently empty.",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tap the heart icon from any boarding house detailing sheet to bookmark accommodations you would like to follow up later.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        lineHeight = 20.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .testTag("favorites_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(favorites) { listing ->
                    ListingCardItem(
                        listing = listing,
                        isLandlord = false,
                        onItemClick = { onNavigateToDetail(listing.id) }
                    )
                }
            }
        }
    }
}

// ==========================================
// 9. PROFILE SCREEN
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: AppViewModel,
    onBack: () -> Unit
) {
    val user by viewModel.currentUser.collectAsState()

    var fullName by remember { mutableStateOf("") }
    var major by remember { mutableStateOf("") }
    var yearOfStudy by remember { mutableStateOf("") }
    var preferredAmenities by remember { mutableStateOf("") }

    LaunchedEffect(user) {
        user?.let {
            fullName = it.fullName
            major = it.major ?: ""
            yearOfStudy = it.yearOfStudy ?: ""
            preferredAmenities = it.preferredAmenities ?: ""
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My System Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
                )
            )
        }
    ) { paddingValues ->
        user?.let { originalUser ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
                    .testTag("profile_screen"),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header Avatar layout
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = originalUser.fullName.take(2).uppercase(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column {
                        Text(
                            text = originalUser.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Account Role: " + originalUser.role,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Divider(modifier = Modifier.padding(vertical = 8.dp))

                Text(
                    text = "Edit Personal Details",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                // Editable Name
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Display Full Name") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input"),
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Person, null) }
                )

                if (originalUser.role == "Student") {
                    // Editable Major
                    OutlinedTextField(
                        value = major,
                        onValueChange = { major = it },
                        label = { Text("Major / Course of Study") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_major_input"),
                        singleLine = true,
                        placeholder = { Text("e.g. BEng Computer Engineering") },
                        leadingIcon = { Icon(Icons.Default.School, null) }
                    )

                    // Academic studies dropdown choice
                    OutlinedTextField(
                        value = yearOfStudy,
                        onValueChange = { yearOfStudy = it },
                        label = { Text("Current Academic Year") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_year_input"),
                        singleLine = true,
                        placeholder = { Text("e.g. Year 2 / Year 3") },
                        leadingIcon = { Icon(Icons.Default.Timeline, null) }
                    )

                    // Preferences
                    OutlinedTextField(
                        value = preferredAmenities,
                        onValueChange = { preferredAmenities = it },
                        label = { Text("Preferred Amenities") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_amenities_input"),
                        placeholder = { Text("e.g. Wifi, Hot shower, private gate") },
                        leadingIcon = { Icon(Icons.Default.SettingsSuggest, null) }
                    )
                } else {
                    // Landlord Info helper
                    Surface(
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Landlord Authorization Active",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Your profile allows you to directly create, modify, and delete property offerings in Gaborone regions, view student occupant reservations, and reply to client inquiries in real time.",
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        viewModel.updateUserProfile(
                            fullName = fullName,
                            major = major,
                            yearOfStudy = yearOfStudy,
                            preferredAmenities = preferredAmenities
                        ) {
                            onBack()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("btn_save_profile")
                ) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save Changes", fontWeight = FontWeight.Bold)
                }
            }
        } ?: run {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
    }
}

// ==========================================
// 10. EDIT LISTING SCREEN (Landlord Mode)
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditListingScreen(
    listingId: Int?,
    viewModel: AppViewModel,
    onBack: () -> Unit
) {
    val allListings by viewModel.allListings.collectAsState()
    val existing = remember(listingId, allListings) {
        if (listingId != null) {
            allListings.find { it.id == listingId }
        } else {
            null
        }
    }

    var title by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("") }
    var amenitiesList by remember { mutableStateOf("") }
    var availabilityDate by remember { mutableStateOf("") }
    var depositAmount by remember { mutableStateOf("") }

    LaunchedEffect(existing) {
        existing?.let {
            title = it.title
            price = it.price.toInt().toString()
            location = it.location
            type = it.type
            amenitiesList = it.amenitiesList
            availabilityDate = it.availabilityDate
            depositAmount = it.depositAmount.toInt().toString()
        } ?: run {
            if (title.isEmpty()) {
                title = ""
                price = ""
                location = "Block 8"
                type = "Single Room"
                amenitiesList = "Wifi, AC, Parking, Hot Water"
                availabilityDate = "2026-06-01"
                depositAmount = ""
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (listingId == null) "Create Boarding House" else "Modify Booking House") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
                .testTag("edit_listing_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Accommodation Specifications",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            // Title
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Display Listing Title") },
                placeholder = { Text("e.g. Modern Block 8 Double Room Flat") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("listing_title_input"),
                singleLine = true
            )

            // Pricing
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it },
                    label = { Text("Price per Month (BWP)") },
                    prefix = { Text("P") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("listing_price_input"),
                    singleLine = true
                )

                OutlinedTextField(
                    value = depositAmount,
                    onValueChange = { depositAmount = it },
                    label = { Text("Required Deposit (BWP)") },
                    prefix = { Text("P") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("listing_deposit_input"),
                    singleLine = true
                )
            }

            // Location Selection
            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text("Location Area (Gaborone)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("listing_location_input"),
                singleLine = true
            )

            // Accommodation type choice
            OutlinedTextField(
                value = type,
                onValueChange = { type = it },
                label = { Text("Accommodation Type") },
                placeholder = { Text("Single Room, Bedsit, Double Room...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("listing_type_input"),
                singleLine = true
            )

            // Date of availability
            OutlinedTextField(
                value = availabilityDate,
                onValueChange = { availabilityDate = it },
                label = { Text("Date Available (YYYY-MM-DD)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("listing_date_input"),
                singleLine = true
            )

            // Amenities CSV
            OutlinedTextField(
                value = amenitiesList,
                onValueChange = { amenitiesList = it },
                label = { Text("Included Amenities (comma separated)") },
                placeholder = { Text("Wifi, Hot Water, Parking...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("listing_amenities_input")
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Saving Action
            Button(
                onClick = {
                    if (title.isNotBlank() && price.isNotBlank() && location.isNotBlank()) {
                        viewModel.saveListing(
                            id = listingId,
                            title = title,
                            price = price.toDoubleOrNull() ?: 450.0,
                            location = location,
                            type = type,
                            amenitiesList = amenitiesList,
                            availabilityDate = availabilityDate,
                            depositAmount = depositAmount.toDoubleOrNull() ?: price.toDoubleOrNull() ?: 450.0,
                            imageResName = existing?.imageResName ?: "house_1"
                        ) {
                            onBack()
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("btn_save_listing"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(imageVector = Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save and Publish Listing", fontWeight = FontWeight.Bold)
            }

            if (existing != null) {
                // Deleting Action is extremely professional for a landlord dashboard!
                OutlinedButton(
                    onClick = {
                        viewModel.deleteListing(existing) {
                            onBack()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("btn_delete_listing"),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                ) {
                    Icon(imageVector = Icons.Default.Delete, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Delete Property Offering", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

