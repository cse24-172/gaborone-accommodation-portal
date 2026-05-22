package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.core.app.ActivityScenario
import com.example.data.AppRepository
import com.example.ui.AppViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `verify MainActivity launches without crash`() {
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      assertNotNull(scenario)
    }
  }

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Gaborone Accommodation Portal", appName)
  }

  @Test
  fun `verify ViewModel initialization`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val viewModel = AppViewModel(app)
    assertNotNull(viewModel)
  }

  @Test
  fun `verify Database seeding and querying`() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val repository = AppRepository(app)
    
    // Explicitly run the seeding routine
    repository.checkAndSeedIfNecessary()
    
    // Verify students are seeded correctly
    val count = repository.dao.getStudentsCount()
    assertEquals(50, count)
    
    // Verify landlords are seeded correctly
    val allUsers = repository.dao.getAllUsers()
    val landlordCount = allUsers.count { it.role == "Landlord" }
    assertEquals(5, landlordCount)
    
    // Verify listings are seeded correctly
    val listings = repository.allListings.first()
    assertEquals(50, listings.size)
    
    // Verify an user query by email matches
    val user = repository.getUserByEmail("landlord1@unirent.com")
    assertNotNull(user)
    assertEquals("landlord1", user?.username)
  }
}
