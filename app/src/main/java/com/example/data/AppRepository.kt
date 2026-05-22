package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

class AppRepository(context: Context) {
    private val database = AppDatabase.getDatabase(context)
    val dao = database.appDao()

    val allListings: Flow<List<Listing>> = dao.getAllListings()

    suspend fun checkAndSeedIfNecessary() {
        withContext(Dispatchers.IO) {
            val count = dao.getStudentsCount()
            if (count == 0) {
                AppDatabase.seedDatabase(dao)
            }
        }
    }

    suspend fun registerUser(user: User): Long {
        return withContext(Dispatchers.IO) {
            val existing = dao.getUserByUsername(user.username)
            if (existing != null) {
                -1L // Username already taken
            } else {
                dao.insertUser(user)
            }
        }
    }

    suspend fun getUserByEmail(email: String): User? {
        return withContext(Dispatchers.IO) {
            dao.getUserByEmail(email.trim().lowercase())
        }
    }

    suspend fun updateUser(user: User) {
        withContext(Dispatchers.IO) {
            dao.updateUser(user)
        }
    }

    suspend fun loginUser(username: String, pass: String): User? {
        return withContext(Dispatchers.IO) {
            val user = dao.getUserByUsername(username)
            if (user != null && user.password == pass) {
                user
            } else {
                null
            }
        }
    }

    suspend fun getPreferencesMatchedListings(userId: Int): List<Listing> {
        return withContext(Dispatchers.IO) {
            val alerts = dao.getAllAlertsDirect().filter { it.userId == userId }
            if (alerts.isEmpty()) return@withContext emptyList()

            val listings = dao.getAllListingsList()
            val matched = mutableListOf<Listing>()
            
            for (listing in listings) {
                for (alert in alerts) {
                    val matchPrice = alert.maxPrice <= 0 || listing.price <= alert.maxPrice
                    val matchLoc = alert.location.isBlank() || listing.location.equals(alert.location, ignoreCase = true)
                    val matchType = alert.prefType.isBlank() || alert.prefType.equals("All", ignoreCase = true) || listing.type.equals(alert.prefType, ignoreCase = true)
                    
                    if (matchPrice && matchLoc && matchType) {
                        matched.add(listing)
                        break
                    }
                }
            }
            matched
        }
    }

    suspend fun checkGlobalAlertMatchesForUser(userId: Int): List<String> {
        return withContext(Dispatchers.IO) {
            val matches = getPreferencesMatchedListings(userId)
            matches.map { "Matching Listing Found! '${it.title}' in ${it.location} for P${it.price}/month." }
        }
    }

    suspend fun saveAlert(userId: Int, maxPrice: Double, location: String, prefType: String): Long {
        return withContext(Dispatchers.IO) {
            dao.insertAlert(Alert(userId = userId, maxPrice = maxPrice, location = location, prefType = prefType))
        }
    }

    fun getAlertsForUser(userId: Int): Flow<List<Alert>> {
        return dao.getAlertsByUserId(userId)
    }

    suspend fun deleteAlert(alertId: Int) {
        withContext(Dispatchers.IO) {
            dao.deleteAlert(alertId)
        }
    }

    suspend fun processDepositAndReserve(listingId: Int, userId: Int, userName: String, depositAmount: Double): ReservationResult {
        return withContext(Dispatchers.IO) {
            val listing = dao.getListingByIdDirect(listingId)
                ?: return@withContext ReservationResult.Error("Listing not found.")

            if (listing.status == "Reserved") {
                return@withContext ReservationResult.Error("This listing is already reserved by another student.")
            }

            val receiptNo = "REC-BWP${(depositAmount * 1.5).toInt()}-${UUID.randomUUID().toString().uppercase().take(6)}"
            val updatedListing = listing.copy(
                status = "Reserved",
                reservedByUserId = userId,
                reservedByUserName = userName,
                receiptNumber = receiptNo
            )
            dao.updateListing(updatedListing)

            ReservationResult.Success(receiptNo, updatedListing)
        }
    }

    // --- Private Chat ---
    fun getChatForListing(listingId: Int): Flow<List<Message>> {
        return dao.getMessagesForListing(listingId)
    }

    fun getChatBetweenUsers(userAIdx: Int, userBIdx: Int, listingId: Int): Flow<List<Message>> {
        return dao.getMessagesBetweenUsers(userAIdx, userBIdx, listingId)
    }

    suspend fun sendMessage(senderId: Int, receiverId: Int, listingId: Int, text: String): Long {
        return withContext(Dispatchers.IO) {
            dao.insertMessage(
                Message(
                    senderId = senderId,
                    receiverId = receiverId,
                    listingId = listingId,
                    text = text,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }
}

sealed interface ReservationResult {
    data class Success(val receiptNumber: String, val updatedListing: Listing) : ReservationResult
    data class Error(val message: String) : ReservationResult
}
