package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // --- User Queries ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: User): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUsers(users: List<User>)

    @Query("SELECT * FROM users WHERE id = :id")
    suspend fun getUserById(id: Int): User?

    @Query("SELECT * FROM users WHERE username = :username LIMIT 1")
    suspend fun getUserByUsername(username: String): User?

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getUserByEmail(email: String): User?

    @Update
    suspend fun updateUser(user: User)

    @Query("SELECT COUNT(*) FROM users WHERE role = 'Student'")
    suspend fun getStudentsCount(): Int

    @Query("SELECT * FROM users")
    suspend fun getAllUsers(): List<User>

    // --- Listing Queries ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertListing(listing: Listing): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertListings(listings: List<Listing>)

    @Query("SELECT * FROM listings")
    fun getAllListings(): Flow<List<Listing>>

    @Query("SELECT * FROM listings")
    suspend fun getAllListingsList(): List<Listing>

    @Query("SELECT * FROM listings WHERE id = :id")
    fun getListingById(id: Int): Flow<Listing?>

    @Query("SELECT * FROM listings WHERE id = :id")
    suspend fun getListingByIdDirect(id: Int): Listing?

    @Update
    suspend fun updateListing(listing: Listing)

    @Delete
    suspend fun deleteListing(listing: Listing)

    // --- Alert Queries ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: Alert): Long

    @Query("SELECT * FROM alerts WHERE userId = :userId")
    fun getAlertsByUserId(userId: Int): Flow<List<Alert>>

    @Query("SELECT * FROM alerts")
    suspend fun getAllAlertsDirect(): List<Alert>

    @Query("DELETE FROM alerts WHERE id = :alertId")
    suspend fun deleteAlert(alertId: Int)

    // --- Message Queries ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: Message): Long

    @Query("SELECT * FROM messages WHERE listingId = :listingId ORDER BY timestamp ASC")
    fun getMessagesForListing(listingId: Int): Flow<List<Message>>

    @Query("""
        SELECT * FROM messages 
        WHERE listingId = :listingId 
          AND ((senderId = :userA AND receiverId = :userB) OR (senderId = :userB AND receiverId = :userA))
        ORDER BY timestamp ASC
    """)
    fun getMessagesBetweenUsers(userA: Int, userB: Int, listingId: Int): Flow<List<Message>>

    // --- Favorite Queries ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(favorite: Favorite): Long

    @Query("DELETE FROM favorites WHERE userId = :userId AND listingId = :listingId")
    suspend fun deleteFavorite(userId: Int, listingId: Int)

    @Query("SELECT * FROM favorites WHERE userId = :userId")
    fun getFavoritesByUserId(userId: Int): Flow<List<Favorite>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE userId = :userId AND listingId = :listingId)")
    fun isFavorite(userId: Int, listingId: Int): Flow<Boolean>

    @Query("SELECT * FROM favorites WHERE userId = :userId AND listingId = :listingId LIMIT 1")
    suspend fun getFavoriteDirect(userId: Int, listingId: Int): Favorite?
}

