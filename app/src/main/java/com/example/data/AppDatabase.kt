package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(entities = [User::class, Listing::class, Alert::class, Message::class, Favorite::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appDao(): AppDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "student_accommodation_db"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }

        suspend fun seedDatabase(dao: AppDao) {
            // Check if already seeded to prevent duplicate inserts
            if (dao.getStudentsCount() > 0) return

            val studentNames = listOf(
                "Lame", "Tshepo", "Keone", "Kabelo", "Amogelang", "Thabo", "Bosa", "Botho", "Neo", "Boago",
                "Karabo", "Mpho", "Refilwe", "Lesedi", "Kutlo", "One", "Laone", "Katlego", "Leano", "Letlhogonolo",
                "Kago", "Palesa", "Gofaone", "Segomotso", "Bakang", "Keneilwe", "Tiro", "Gape", "Ontiretse", "Ofentse",
                "Koketso", "Phemo", "Seneo", "Wame", "Rorisang", "Tlhalefang", "Kelebogile", "Pelonomi", "Baboloki", "Masego",
                "Gorata", "Goitseone", "Dumisani", "Khumo", "Bokamoso", "Lorato", "Malebogo", "Bame", "Boitumelo", "Onalenna"
            )

            val surnames = listOf(
                "Tlou", "Motsamai", "Lekgowe", "Segaetsho", "Sebonego", "Molebatsi", "Masilo", "Modise", "Molefe", "Sebabole"
            )

            // 1. Seed 50 Students
            val students = ArrayList<User>()
            for (i in 1..50) {
                val nameIdx = (i - 1) % studentNames.size
                val surIdx = (i - 1) % surnames.size
                val fullName = "${studentNames[nameIdx]} ${surnames[surIdx]}"
                students.add(
                    User(
                        id = i,
                        username = "student$i",
                        password = "password123", // Simple default password for laboratory testing
                        fullName = fullName,
                        role = "Student",
                        email = "student$i@gaborone.edu"
                    )
                )
            }
            dao.insertUsers(students)

            // 2. Seed 5 Landlords (Provider accounts placed with IDs 51 to 55)
            val landlords = listOf(
                User(id = 51, username = "landlord1", password = "password123", fullName = "Mr. Molefe (Provider)", role = "Landlord", email = "landlord1@unirent.com"),
                User(id = 52, username = "landlord2", password = "password123", fullName = "Mrs. Nkosi (Provider)", role = "Landlord", email = "landlord2@unirent.com"),
                User(id = 53, username = "landlord3", password = "password123", fullName = "Dr. Baloyi (Provider)", role = "Landlord", email = "landlord3@unirent.com"),
                User(id = 54, username = "landlord4", password = "password123", fullName = "Mr. Phiri (Provider)", role = "Landlord", email = "landlord4@unirent.com"),
                User(id = 55, username = "landlord5", password = "password123", fullName = "Ms. Sibanda (Provider)", role = "Landlord", email = "landlord5@unirent.com")
            )
            dao.insertUsers(landlords)

            // 3. Seed 50 Diverse Listings
            val locations = listOf(
                "Phase 2", "Block 6", "Block 8", "Tlokweng", "Broadhurst", 
                "Gaborone West", "Main Mall", "Phase 4", "Maruapula", "Extension 9"
            )

            val types = listOf(
                "Single Room", "Bedsit", "1 Bedroom Flat", "Double Room", 
                "Studio Apartment", "Shared Cottage", "Student Hostel", "2 Bedroom Townhouse"
            )

            val amenitiesPool = listOf(
                "WiFi", "Air Conditioning", "Secured Parking", "24/7 Security Patrol", 
                "Shared Kitchen", "Study Room Desk", "Hot Water Shower", "Laundry Machine", "Gym Access"
            )

            val listings = ArrayList<Listing>()
            for (i in 1..50) {
                val loc = locations[(i - 1) % locations.size]
                val type = types[(i - 1) % types.size]
                
                // Realistic Gaborone student rent ranges from 1000 to 4500 BWP
                val price = 1000.0 + ((i * 7) % 8) * 450.0
                val deposit = (price * 0.7).toInt().toDouble() // 70% deposit rate
                
                val landlord = landlords[(i - 1) % landlords.size]
                
                // Shuffle amenities per listing deterministically
                val listAmenities = ArrayList<String>()
                listAmenities.add("Water inclusive")
                if (i % 2 == 0) listAmenities.add("WiFi")
                if (i % 3 == 0) listAmenities.add("Study Room Desk")
                if (i % 4 == 0) listAmenities.add("24/7 Security Patrol")
                if (i % 5 == 0) listAmenities.add("Laundry Machine")
                if (i % 6 == 0) listAmenities.add("Air Conditioning")
                if (listAmenities.size < 3) {
                    listAmenities.add("Secured Parking")
                    listAmenities.add("Hot Water Shower")
                }
                
                // Availability dates staggered across summer/fall 2026 Gaborone semesters
                val day = 1 + ((i * 3) % 28)
                val dayStr = if (day < 10) "0$day" else "$day"
                val month = 6 + (i % 3) // June, July, August
                val monthStr = if (month < 10) "0$month" else "$month"
                val availDate = "2026-$monthStr-$dayStr"
                
                // Visual image reference (e.g., matching local vector rendering code)
                val imageResName = "house_${((i - 1) % 10) + 1}"

                listings.add(
                    Listing(
                        id = i,
                        title = "$type in Gaborone $loc",
                        price = price,
                        location = loc,
                        type = type,
                        amenitiesList = listAmenities.joinToString(", "),
                        availabilityDate = availDate,
                        depositAmount = deposit,
                        imageResName = imageResName,
                        status = if (i == 17) "Reserved" else "Available", // Seed with 1 already reserved for visual state demo
                        reservedByUserId = if (i == 17) 1 else null,
                        reservedByUserName = if (i == 17) "Lame Tlou" else null,
                        receiptNumber = if (i == 17) "REC-BWP8764-55" else null,
                        landlordId = landlord.id,
                        landlordName = landlord.fullName
                    )
                )
            }
            dao.insertListings(listings)
        }
    }
}
