package com.starnook.app.data.repository

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.starnook.app.data.local.ImageStorageManager
import com.starnook.app.data.local.PreferencesStore
import com.starnook.app.data.local.StarNookDatabase
import com.starnook.app.data.sync.CloudUserProfile
import com.starnook.app.domain.model.AuthProvider
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.ProfessionalAccountType
import com.starnook.app.domain.model.ProfessionalProfile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class MultiAccountIsolationTest {

    private lateinit var context: Context
    private lateinit var database: StarNookDatabase
    private lateinit var repository: StarNookRepository
    private lateinit var prefsStore: PreferencesStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, StarNookDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefsStore = PreferencesStore(context)
        repository = StarNookRepository(
            context = context,
            database = database,
            preferencesStore = prefsStore,
            imageStorage = ImageStorageManager(context),
        )
    }

    @After
    fun tearDown() = runTest {
        prefsStore.resetAll()
        database.close()
    }

    @Test
    fun addingSecondGmailAccountDoesNotInheritGoogleAvatarBioOrProProfile() = runTest {
        // Create an owned local photo file for Account A
        val photoDir = File(context.filesDir, "photos").apply { mkdirs() }
        val accountAAvatar = File(photoDir, "avatar_google_a.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }

        // 1. Sign in with Account A (Google) and customize its profile + Pro account
        repository.signIn(
            provider = AuthProvider.GOOGLE,
            displayName = "Alice Google",
            handle = "@alice.google",
            identifier = "alice@gmail.com",
            isBackendVerified = true,
        )
        repository.updateProfile(
            displayName = "Alice Google",
            handle = "@alice.google",
            bio = "Specialty espresso lover in Paris",
            homeCity = "Paris",
            preferredCategories = setOf(PlaceCategory.CAFE),
            avatarPath = accountAAvatar.absolutePath,
        )
        repository.saveProfessionalProfile(
            ProfessionalProfile(
                accountType = ProfessionalAccountType.VENUE,
                businessName = "Atelier Alice",
                city = "Paris",
            ),
        )

        val stateA = repository.preferencesFlow.first()
        assertEquals(accountAAvatar.absolutePath, stateA.avatarPath)
        assertEquals("Specialty espresso lover in Paris", stateA.bio)
        assertTrue(stateA.hasPromptedProfileSetup)
        assertEquals(ProfessionalAccountType.VENUE, stateA.professionalProfile.accountType)

        // 2. Add Account B (brand-new Gmail OTP account)
        repository.signIn(
            provider = AuthProvider.GMAIL,
            displayName = "Bob Gmail",
            handle = "@bob.gmail",
            identifier = "bob@gmail.com",
            isBackendVerified = true,
        )

        val stateB = repository.preferencesFlow.first()
        assertEquals("@bob.gmail", stateB.handle)
        assertNull("New account must NOT inherit previous account avatar", stateB.avatarPath)
        assertEquals("New account must NOT inherit previous account bio", "", stateB.bio)
        assertFalse("New account must get its own first-time profile setup prompt", stateB.hasPromptedProfileSetup)
        assertEquals(ProfessionalAccountType.PERSONAL, stateB.professionalProfile.accountType)

        // 3. Switch back to Account A and confirm Alice's exact avatar, bio & Pro profile are intact!
        val aliceLinked = stateB.linkedAccounts.first { it.identifier == "alice@gmail.com" }
        repository.switchAccount(aliceLinked)

        val restoredA = repository.preferencesFlow.first()
        assertEquals("@alice.google", restoredA.handle)
        assertEquals(accountAAvatar.absolutePath, restoredA.avatarPath)
        assertEquals("Specialty espresso lover in Paris", restoredA.bio)
        assertEquals("Paris", restoredA.homeCity)
        assertEquals(ProfessionalAccountType.VENUE, restoredA.professionalProfile.accountType)
        assertEquals("Atelier Alice", restoredA.professionalProfile.businessName)
    }

    @Test
    fun signOutAndReSignInRestoresExistingProfileLocallyAndFromCloudWithoutRePromptingSetup() = runTest {
        val photoDir = File(context.filesDir, "photos").apply { mkdirs() }
        val localAvatar = File(photoDir, "avatar_user.webp").apply { writeBytes(byteArrayOf(5, 6, 7, 8)) }

        // 1. User signs in and completes their profile
        repository.signIn(
            provider = AuthProvider.GOOGLE,
            displayName = "Anass",
            handle = "@anass",
            identifier = "anass@gmail.com",
            isBackendVerified = true,
        )
        repository.updateProfile(
            displayName = "Anass Nassiry",
            handle = "@anass.n",
            bio = "Coffee hunter in Rabat",
            homeCity = "Rabat",
            preferredCategories = setOf(PlaceCategory.CAFE),
            avatarPath = localAvatar.absolutePath,
        )

        // 2. User signs out
        repository.signOut()
        val guestState = repository.preferencesFlow.first()
        assertFalse(guestState.isSignedIn)
        assertNull(guestState.avatarPath)

        // 3. User signs back in with the same email (even via Email OTP instead of Google)
        repository.signIn(
            provider = AuthProvider.GMAIL,
            displayName = "anass",
            handle = "@anass",
            identifier = "ANASS@GMAIL.COM",
            isBackendVerified = true,
        )
        val restored = repository.preferencesFlow.first()
        assertTrue(restored.isSignedIn)
        assertEquals("Anass Nassiry", restored.displayName)
        assertEquals("@anass.n", restored.handle)
        assertEquals(localAvatar.absolutePath, restored.avatarPath)
        assertEquals("Coffee hunter in Rabat", restored.bio)
        assertTrue("Returning user must NOT be prompted to set up profile again", restored.hasPromptedProfileSetup)

        // 4. Fresh-device sign-in with remote Supabase profile hydrates HTTPS avatar & skips setup prompt
        prefsStore.resetAll()
        val cloudProfile = CloudUserProfile(
            userId = "uuid-cloud-1",
            handle = "@anass.cloud",
            displayName = "Anass Cloud",
            bio = "Synced from Supabase",
            homeCity = "Marrakech",
            avatarPath = "https://supabase.co/storage/v1/object/public/starnook-photos/uuid-cloud-1/avatars/me.webp",
            preferredCategories = setOf(PlaceCategory.CAFE, PlaceCategory.BAKERY),
        )
        repository.signIn(
            provider = AuthProvider.GOOGLE,
            displayName = "Default Name",
            handle = "@default",
            identifier = "anass@gmail.com",
            isBackendVerified = true,
            remoteProfile = cloudProfile,
        )
        val cloudRestored = repository.preferencesFlow.first()
        assertEquals("Anass Cloud", cloudRestored.displayName)
        assertEquals("@anass.cloud", cloudRestored.handle)
        assertEquals(cloudProfile.avatarPath, cloudRestored.avatarPath)
        assertEquals("Synced from Supabase", cloudRestored.bio)
        assertEquals("Marrakech", cloudRestored.homeCity)
        assertTrue("Cloud-hydrated user must NOT be prompted to set up profile again", cloudRestored.hasPromptedProfileSetup)
    }
}
