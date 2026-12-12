package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ShopPinHasher
import com.example.data.ShopProfileEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app_name matches TradeLedger and firestore_database_id is configured`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("TradeLedger", context.getString(R.string.app_name))
        assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
    }

    @Test
    fun `shop profile defaults to INR currency and access pin check works`() {
        val profile = ShopProfileEntity(businessName = "Amina Fresh Mart")
        assertEquals("₹", profile.currencySymbol)
        assertFalse(profile.hasAccessPin)

        val salt = ShopPinHasher.generateSaltHex()
        val hash = ShopPinHasher.hashPin("2468", salt)
        val lockedProfile = profile.copy(accessPinHash = hash, accessPinSalt = salt)
        assertTrue(lockedProfile.hasAccessPin)
        assertTrue(ShopPinHasher.verifyPin("2468", lockedProfile.accessPinSalt, lockedProfile.accessPinHash))
        assertFalse(ShopPinHasher.verifyPin("0000", lockedProfile.accessPinSalt, lockedProfile.accessPinHash))
    }
}
