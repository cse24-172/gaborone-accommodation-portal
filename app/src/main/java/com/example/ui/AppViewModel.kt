@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AppRepository(application)

    // --- Authentication State ---
    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    private val _authStateError = MutableStateFlow<String?>(null)
    val authStateError: StateFlow<String?> = _authStateError.asStateFlow()

    // --- Listings State ---
    val allListings: StateFlow<List<Listing>> = repository.allListings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // --- Search & Filtering State ---
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedLocation = MutableStateFlow("All")
    val selectedLocation = _selectedLocation.asStateFlow()

    private val _maxPriceFilter = MutableStateFlow(5000f) // Max of slider
    val maxPriceFilter = _maxPriceFilter.asStateFlow()

    private val _minPriceFilter = MutableStateFlow(0f)
    val minPriceFilter = _minPriceFilter.asStateFlow()

    private val _selectedType = MutableStateFlow("All")
    val selectedType = _selectedType.asStateFlow()

    private val _selectedAvailabilityDate = MutableStateFlow("") // empty means Any
    val selectedAvailabilityDate = _selectedAvailabilityDate.asStateFlow()

    // Calculated filtered listings
    val filteredListings: StateFlow<List<Listing>> = combine(
        allListings,
        _searchQuery,
        _selectedLocation,
        _minPriceFilter,
        _maxPriceFilter
    ) { listings, query, loc, minP, maxP ->
        listings.filter { listing ->
            val matchesQuery = query.isBlank() || listing.title.contains(query, ignoreCase = true) || listing.location.contains(query, ignoreCase = true)
            val matchesLoc = loc == "All" || listing.location.equals(loc, ignoreCase = true)
            val matchesPrice = listing.price >= minP && listing.price <= maxP
            matchesQuery && matchesLoc && matchesPrice
        }
    }.combine(_selectedType) { firstFiltered, rType ->
        firstFiltered.filter { listing ->
            rType == "All" || listing.type.equals(rType, ignoreCase = true)
        }
    }.combine(_selectedAvailabilityDate) { secondFiltered, availDate ->
        secondFiltered.filter { listing ->
            if (availDate.isBlank()) {
                true
            } else {
                try {
                    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    val filterDate = sdf.parse(availDate)
                    val listingDate = sdf.parse(listing.availabilityDate)
                    listingDate != null && filterDate != null && !listingDate.after(filterDate)
                } catch (e: Exception) {
                    true
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Smart Preference Alerts State ---
    val savedAlerts: StateFlow<List<Alert>> = _currentUser.flatMapLatest { user ->
        if (user != null) {
            repository.getAlertsForUser(user.id)
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeAppNotifications = MutableStateFlow<List<String>>(emptyList())
    val activeAppNotifications: StateFlow<List<String>> = _activeAppNotifications.asStateFlow()

    // --- Payment sandbox State ---
    private val _paymentState = MutableStateFlow<PaymentState>(PaymentState.Idle)
    val paymentState: StateFlow<PaymentState> = _paymentState.asStateFlow()

    // --- Selected Listing detail ---
    val selectedListingId = MutableStateFlow<Int?>(null)
    val selectedListing: StateFlow<Listing?> = selectedListingId.flatMapLatest { id ->
        if (id != null) {
            repository.dao.getListingById(id)
        } else {
            flowOf(null)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // --- Favorites State ---
    val favoritedListings: StateFlow<List<Listing>> = _currentUser.flatMapLatest { user ->
        if (user != null) {
            repository.dao.getFavoritesByUserId(user.id).combine(allListings) { favorites, listings ->
                val favIds = favorites.map { it.listingId }.toSet()
                listings.filter { it.id in favIds }
            }
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())


    init {
        // Enforce seeding of 50 students and 50 houses
        viewModelScope.launch {
            repository.checkAndSeedIfNecessary()
        }
    }

    // --- Saved Credentials Persistence ---
    fun saveCredentials(user: String, pass: String) {
        val prefs = getApplication<Application>().getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
        prefs.edit()
            .putString("saved_username", user)
            .putString("saved_password", pass)
            .apply()
    }

    fun getSavedCredentials(): Pair<String, String> {
        val prefs = getApplication<Application>().getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
        return Pair(
            prefs.getString("saved_username", "") ?: "",
            prefs.getString("saved_password", "") ?: ""
        )
    }

    // Simulated Password Reset Emails
    private val _simulatedEmails = MutableStateFlow<List<ResetEmail>>(emptyList())
    val simulatedEmails = _simulatedEmails.asStateFlow()

    data class ResetEmail(
        val email: String,
        val token: String,
        val timestamp: Long = System.currentTimeMillis()
    )

    fun requestPasswordReset(email: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _authStateError.value = null
            if (email.isBlank()) {
                onResult(false, "Please enter your email.")
                return@launch
            }
            val user = repository.getUserByEmail(email.trim().lowercase())
            if (user == null) {
                onResult(false, "No account registered with this email address.")
            } else {
                val token = java.util.UUID.randomUUID().toString().take(6).uppercase()
                val newEmailList = _simulatedEmails.value + ResetEmail(user.email, token)
                _simulatedEmails.value = newEmailList
                
                // Trigger a systems or in-app live feedback notification so the user sees it in real-time
                val notificationMsg = "📧 Reset code sent to ${user.email}: $token (Tap to reset!)"
                _activeAppNotifications.value = _activeAppNotifications.value + notificationMsg
                
                onResult(true, "We have simulated sending a reset email to ${user.email} with verification code $token.")
            }
        }
    }

    fun completePasswordReset(email: String, token: String, newPass: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _authStateError.value = null
            if (email.isBlank() || token.isBlank() || newPass.isBlank()) {
                onResult(false, "All fields are required.")
                return@launch
            }
            val matchedEmail = _simulatedEmails.value.find { 
                it.email.equals(email.trim(), ignoreCase = true) && it.token == token.trim() 
            }
            if (matchedEmail == null) {
                onResult(false, "Invalid verification code.")
                return@launch
            }
            val user = repository.getUserByEmail(email.trim().lowercase())
            if (user != null) {
                val updatedUser = user.copy(password = newPass)
                repository.updateUser(updatedUser)
                // Filter out the used email token
                _simulatedEmails.value = _simulatedEmails.value.filter { it != matchedEmail }
                onResult(true, "Password reset successful! You can now log in.")
            } else {
                onResult(false, "User not found.")
            }
        }
    }

    // --- User Management actions ---
    fun login(username: String, pass: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _authStateError.value = null
            if (username.isBlank() || pass.isBlank()) {
                _authStateError.value = "Credentials cannot be empty."
                return@launch
            }
            val user = repository.loginUser(username.trim(), pass)
            if (user != null) {
                _currentUser.value = user
                // Save credentials on successful login
                saveCredentials(username.trim().lowercase(), pass)
                onSuccess()
                checkForMatchingAlerts(user.id)
            } else {
                _authStateError.value = "Invalid username or password."
            }
        }
    }

    fun register(fullName: String, user: String, pass: String, role: String, email: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _authStateError.value = null
            if (fullName.isBlank() || user.isBlank() || pass.isBlank() || email.isBlank()) {
                _authStateError.value = "All fields (including Email) are required."
                return@launch
            }
            if (pass.length < 4) {
                _authStateError.value = "Password must be at least 4 characters."
                return@launch
            }
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                _authStateError.value = "Please enter a valid email address."
                return@launch
            }
            val existingEmail = repository.getUserByEmail(email.trim().lowercase())
            if (existingEmail != null) {
                _authStateError.value = "Email address already registered."
                return@launch
            }
            val newUser = User(
                username = user.trim().lowercase(), 
                password = pass, 
                fullName = fullName.trim(), 
                role = role,
                email = email.trim().lowercase()
            )
            val result = repository.registerUser(newUser)
            if (result > 0) {
                _currentUser.value = newUser.copy(id = result.toInt())
                // Save credentials on successful register/login
                saveCredentials(user.trim().lowercase(), pass)
                onSuccess()
            } else {
                _authStateError.value = "Username already exists."
            }
        }
    }

    fun logout() {
        _currentUser.value = null
        _activeAppNotifications.value = emptyList()
        _paymentState.value = PaymentState.Idle
    }

    // --- Filters action ---
    fun updateQuery(q: String) { _searchQuery.value = q }
    fun updateLocation(loc: String) { _selectedLocation.value = loc }
    fun updatePriceRange(min: Float, max: Float) {
        _minPriceFilter.value = min
        _maxPriceFilter.value = max
    }
    fun updateType(type: String) { _selectedType.value = type }
    fun updateAvailabilityDate(date: String) { _selectedAvailabilityDate.value = date }

    fun clearFilters() {
        _searchQuery.value = ""
        _selectedLocation.value = "All"
        _selectedType.value = "All"
        _minPriceFilter.value = 0f
        _maxPriceFilter.value = 5000f
        _selectedAvailabilityDate.value = ""
    }

    // --- Preference Alerts Actions ---
    fun saveSearchPreference(maxPrice: Double, location: String, prefType: String) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            repository.saveAlert(user.id, maxPrice, location, prefType)
            checkForMatchingAlerts(user.id)
        }
    }

    fun deleteAlert(alertId: Int) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            repository.deleteAlert(alertId)
            checkForMatchingAlerts(user.id)
        }
    }

    suspend fun checkForMatchingAlerts(userId: Int) {
        val notifications = repository.checkGlobalAlertMatchesForUser(userId)
        _activeAppNotifications.value = notifications
    }

    fun dismissNotification(index: Int) {
        val current = _activeAppNotifications.value.toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            _activeAppNotifications.value = current
        }
    }

    // --- Deposit Payment Actions ---
    fun initiateSimulatedPayment(listing: Listing, cardNum: String, holder: String, expiry: String, cvv: String, mobileMoneyPhone: String, paymentType: String) {
        val user = _currentUser.value ?: return
        if (listing.status == "Reserved") {
            _paymentState.value = PaymentState.Failed("Listing is already reserved by someone else.")
            return
        }

        viewModelScope.launch {
            _paymentState.value = PaymentState.Processing
            
            // Validate input
            if (paymentType == "Card") {
                if (cardNum.length < 16 || holder.isBlank() || expiry.isBlank() || cvv.length < 3) {
                    _paymentState.value = PaymentState.Failed("Invalid card credentials. Card number must be 16 digits, with valid expiry and cvv.")
                    return@launch
                }
            } else {
                if (mobileMoneyPhone.length < 8) {
                    _paymentState.value = PaymentState.Failed("Invalid Mobile Money phone number. Must be at least 8 digits.")
                    return@launch
                }
            }

            // Simulate Network Delay for sandbox payment
            kotlinx.coroutines.delay(1800)

            val result = repository.processDepositAndReserve(
                listingId = listing.id,
                userId = user.id,
                userName = user.fullName,
                depositAmount = listing.depositAmount
            )

            _paymentState.value = when (result) {
                is ReservationResult.Success -> {
                    PaymentState.Success(
                        receiptNumber = result.receiptNumber,
                        depositBWP = listing.depositAmount,
                        propertyName = listing.title,
                        locationName = listing.location
                    )
                }
                is ReservationResult.Error -> {
                    PaymentState.Failed(result.message)
                }
            }
        }
    }

    fun clearPaymentState() {
        _paymentState.value = PaymentState.Idle
    }

    // --- Private Messaging Actions ---
    fun getChatMessages(listing: Listing): Flow<List<Message>> {
        val user = _currentUser.value ?: return flowOf(emptyList())
        // Landlord chats with specific student, student chats with landlord
        return if (user.role == "Landlord") {
            // Find messages on this listing
            repository.getChatForListing(listing.id)
        } else {
            // Student chats directly with Landlord
            repository.getChatBetweenUsers(user.id, listing.landlordId, listing.id)
        }
    }

    fun sendChatMessage(listing: Listing, textText: String) {
        val user = _currentUser.value ?: return
        if (textText.trim().isBlank()) return
        
        viewModelScope.launch {
            val receiverId = if (user.role == "Landlord") {
                // Simple assumption: reply to the other conversational partner (or last message sender)
                // For a sandbox, they reply back to the students interested in that listing.
                // We find the last message sent by a student, or if empty, dummy first student.
                val messages = repository.dao.getMessagesForListing(listing.id).firstOrNull()
                val otherParticipant = messages?.firstOrNull { it.senderId != user.id }?.senderId ?: 1
                otherParticipant
            } else {
                listing.landlordId
            }
            repository.sendMessage(
                senderId = user.id,
                receiverId = receiverId,
                listingId = listing.id,
                text = textText.trim()
            )
        }
    }

    // --- Favorites Helper Actions ---
    fun toggleFavorite(listingId: Int) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            val existing = repository.dao.getFavoriteDirect(user.id, listingId)
            if (existing != null) {
                repository.dao.deleteFavorite(user.id, listingId)
            } else {
                repository.dao.insertFavorite(Favorite(userId = user.id, listingId = listingId))
            }
        }
    }

    fun isFavorite(listingId: Int): Flow<Boolean> {
        val user = _currentUser.value ?: return flowOf(false)
        return repository.dao.isFavorite(user.id, listingId)
    }

    // --- Profile Editing Action ---
    fun updateUserProfile(fullName: String, major: String, yearOfStudy: String, preferredAmenities: String, onSuccess: () -> Unit) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            val updated = user.copy(
                fullName = fullName,
                major = major,
                yearOfStudy = yearOfStudy,
                preferredAmenities = preferredAmenities
            )
            repository.dao.updateUser(updated)
            _currentUser.value = updated
            onSuccess()
        }
    }

    // --- Landlord Actions ---
    fun saveListing(
        id: Int?, // if null, add listing
        title: String,
        price: Double,
        location: String,
        type: String,
        amenitiesList: String,
        availabilityDate: String,
        depositAmount: Double,
        imageResName: String,
        onSuccess: () -> Unit
    ) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            val listing = if (id != null) {
                val existing = repository.dao.getListingByIdDirect(id)
                existing?.copy(
                    title = title,
                    price = price,
                    location = location,
                    type = type,
                    amenitiesList = amenitiesList,
                    availabilityDate = availabilityDate,
                    depositAmount = depositAmount,
                    imageResName = imageResName
                )
            } else {
                val nextHomeIdx = ((allListings.value.size) % 10) + 1
                Listing(
                    title = title,
                    price = price,
                    location = location,
                    type = type,
                    amenitiesList = amenitiesList,
                    availabilityDate = availabilityDate,
                    depositAmount = depositAmount,
                    imageResName = "house_$nextHomeIdx",
                    status = "Available",
                    landlordId = user.id,
                    landlordName = user.fullName
                )
            }
            if (listing != null) {
                repository.dao.insertListing(listing)
            }
            onSuccess()
        }
    }

    fun deleteListing(listing: Listing, onSuccess: () -> Unit) {
        viewModelScope.launch {
            repository.dao.deleteListing(listing)
            onSuccess()
        }
    }
}


sealed interface PaymentState {
    object Idle : PaymentState
    object Processing : PaymentState
    data class Success(
        val receiptNumber: String,
        val depositBWP: Double,
        val propertyName: String,
        val locationName: String
    ) : PaymentState
    data class Failed(val message: String) : PaymentState
}
