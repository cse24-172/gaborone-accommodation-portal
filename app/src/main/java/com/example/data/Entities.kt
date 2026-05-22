package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class User(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val username: String,
    val password: String,
    val fullName: String,
    val role: String, // "Student" or "Landlord"
    val major: String? = null,
    val yearOfStudy: String? = null,
    val preferredAmenities: String? = null,
    val email: String = ""
)

@Entity(tableName = "listings")
data class Listing(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val price: Double, // in BWP
    val location: String, // Gaborone area
    val type: String,
    val amenitiesList: String, // Comma-separated or serialized
    val availabilityDate: String, // YYYY-MM-DD
    val depositAmount: Double, // in BWP
    val imageResName: String, // visual representation
    val status: String, // "Available" or "Reserved"
    val reservedByUserId: Int? = null,
    val reservedByUserName: String? = null,
    val receiptNumber: String? = null,
    val landlordId: Int,
    val landlordName: String
)

@Entity(tableName = "alerts")
data class Alert(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userId: Int,
    val maxPrice: Double,
    val location: String,
    val prefType: String
)

@Entity(tableName = "messages")
data class Message(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val senderId: Int,
    val receiverId: Int,
    val listingId: Int,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "favorites")
data class Favorite(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userId: Int,
    val listingId: Int
)
